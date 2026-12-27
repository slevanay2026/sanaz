package com.tv17.app

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "tv17_prefs"
        private const val KEY_LAST_URL = "last_channel_url"
        private const val KEY_FAVORITES = "favorite_urls"
        private const val KEY_PLAYLIST_URL = "custom_playlist_url"
        private const val SAVED_PLAYLIST_FILE = "saved_playlist.m3u"
        private const val DEFAULT_ONLINE_PLAYLIST = "https://iptv-org.github.io/iptv/languages/kur.m3u"
        private const val DEFAULT_USER_AGENT = "Mozilla/5.0 (Linux; Android TV) TV17/1.0"
        private const val MAX_AUTO_RETRIES = 2
    }

    private lateinit var playerView: PlayerView
    private lateinit var loadingOverlay: View
    private lateinit var loadingText: TextView
    private lateinit var errorOverlay: View
    private lateinit var errorChannelText: TextView
    private lateinit var btnRetry: TextView
    private lateinit var osdBanner: View
    private lateinit var osdNumber: TextView
    private lateinit var osdMonogram: TextView
    private lateinit var osdLogo: ImageView
    private lateinit var osdTitle: TextView
    private lateinit var osdCategory: TextView
    private lateinit var osdQuality: TextView
    private lateinit var osdClock: TextView
    private lateinit var numericTuneText: TextView
    private lateinit var drawerOverlay: View
    private lateinit var headerClock: TextView
    private lateinit var activeFilterBadge: TextView
    private lateinit var emptyListText: TextView
    private lateinit var statusToast: TextView
    private lateinit var categoryRecycler: RecyclerView
    private lateinit var channelRecycler: RecyclerView
    private lateinit var btnMenu: TextView
    private lateinit var btnSearch: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnPlaylist: TextView

    private lateinit var categoryAdapter: CategoryAdapter
    private lateinit var channelAdapter: ChannelAdapter

    private var player: ExoPlayer? = null
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private val clockFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    private var allChannels: List<Channel> = emptyList()
    private var visibleChannels: List<Channel> = emptyList()
    private var categories: List<String> = emptyList()
    private var selectedCategory: String = "All"
    private var searchQuery: String = ""
    private var favorites: MutableSet<String> = mutableSetOf()
    private var currentChannel: Channel? = null

    private var autoRetries = 0
    private var lastBackPressMs = 0L
    private val numericBuffer = StringBuilder()

    private val hideOsdRunnable = Runnable { osdBanner.visibility = View.GONE }
    private val hideToastRunnable = Runnable { statusToast.visibility = View.GONE }
    private val clockTickRunnable = object : Runnable {
        override fun run() {
            val now = clockFormat.format(Date())
            headerClock.text = now
            osdClock.text = now
            handler.postDelayed(this, 15_000L)
        }
    }
    private val commitNumericTuneRunnable = Runnable {
        val number = numericBuffer.toString().toIntOrNull()
        numericBuffer.clear()
        numericTuneText.visibility = View.GONE
        if (number != null) {
            val match = allChannels.firstOrNull { it.number == number }
            if (match != null) {
                playChannel(match, showOsd = true)
            } else {
                showToast("Channel $number not found")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_main)
        enableImmersiveMode()

        bindViews()
        loadFavorites()
        setupLists()
        setupButtons()
        loadInitialPlaylist()
        initPlayer()

        handler.post(clockTickRunnable)

        // Start playback immediately on last watched channel or Rudaw TV (#1)
        val lastUrl = prefs().getString(KEY_LAST_URL, null)
        val startChannel = allChannels.firstOrNull { it.url == lastUrl } ?: allChannels.firstOrNull()
        if (startChannel != null) {
            playChannel(startChannel, showOsd = false)
        }

        // Open channel list overlay on launch so user sees Kurdish channels immediately
        showDrawer()
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        player?.playWhenReady = true
    }

    override fun onPause() {
        super.onPause()
        player?.playWhenReady = false
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
        player?.release()
        player = null
        ioExecutor.shutdownNow()
    }

    private fun bindViews() {
        playerView = findViewById(R.id.playerView)
        loadingOverlay = findViewById(R.id.loadingOverlay)
        loadingText = findViewById(R.id.loadingText)
        errorOverlay = findViewById(R.id.errorOverlay)
        errorChannelText = findViewById(R.id.errorChannelText)
        btnRetry = findViewById(R.id.btnRetry)
        osdBanner = findViewById(R.id.osdBanner)
        osdNumber = findViewById(R.id.osdNumber)
        osdMonogram = findViewById(R.id.osdMonogram)
        osdLogo = findViewById(R.id.osdLogo)
        osdTitle = findViewById(R.id.osdTitle)
        osdCategory = findViewById(R.id.osdCategory)
        osdQuality = findViewById(R.id.osdQuality)
        osdClock = findViewById(R.id.osdClock)
        numericTuneText = findViewById(R.id.numericTuneText)
        drawerOverlay = findViewById(R.id.drawerOverlay)
        headerClock = findViewById(R.id.headerClock)
        activeFilterBadge = findViewById(R.id.activeFilterBadge)
        emptyListText = findViewById(R.id.emptyListText)
        statusToast = findViewById(R.id.statusToast)
        categoryRecycler = findViewById(R.id.categoryRecycler)
        channelRecycler = findViewById(R.id.channelRecycler)
        btnMenu = findViewById(R.id.btnMenu)
        btnSearch = findViewById(R.id.btnSearch)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnPlaylist = findViewById(R.id.btnPlaylist)
    }

    private fun enableImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun prefs() = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadFavorites() {
        val saved = prefs().getStringSet(KEY_FAVORITES, emptySet()) ?: emptySet()
        favorites = saved.toMutableSet()
    }

    private fun saveFavorites() {
        prefs().edit().putStringSet(KEY_FAVORITES, favorites.toSet()).apply()
    }

    private fun setupLists() {
        categoryAdapter = CategoryAdapter { cat ->
            selectedCategory = cat
            searchQuery = ""
            categoryAdapter.setSelected(cat)
            applyFilter()
            hideCategories(focusChannelList = true)
        }
        categoryRecycler.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        categoryRecycler.adapter = categoryAdapter

        channelAdapter = ChannelAdapter(
            onClick = { ch ->
                playChannel(ch, showOsd = true)
                hideDrawer()
            },
            onToggleFavorite = { ch ->
                toggleFavorite(ch)
            }
        )
        channelRecycler.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.VERTICAL, false)
        channelRecycler.adapter = channelAdapter
    }

    private fun setupButtons() {
        btnMenu.setOnClickListener { toggleCategories() }
        btnSearch.setOnClickListener { showSearchDialog() }
        btnRefresh.setOnClickListener {
            val url = prefs().getString(KEY_PLAYLIST_URL, DEFAULT_ONLINE_PLAYLIST)
                ?.takeIf { it.isNotBlank() } ?: DEFAULT_ONLINE_PLAYLIST
            fetchOnlinePlaylist(url)
        }
        btnPlaylist.setOnClickListener { showPlaylistDialog() }
        btnRetry.setOnClickListener {
            currentChannel?.let {
                autoRetries = 0
                playChannel(it, showOsd = true)
            }
        }
        // Tapping video surface toggles drawer for touch devices / smart TV mice
        playerView.setOnClickListener {
            if (drawerOverlay.visibility == View.VISIBLE) hideDrawer() else showDrawer()
        }
    }

    private fun loadBundledChannels(): List<Channel> {
        val bundled = assets.open("playlist.m3u").bufferedReader().use { it.readText() }
        return M3uParser.parse(bundled)
    }

    private fun mergeChannels(primary: List<Channel>, extra: List<Channel>): List<Channel> {
        val seen = mutableSetOf<String>()
        val merged = mutableListOf<Channel>()
        for (ch in primary + extra) {
            if (seen.add(ch.url)) {
                merged.add(ch.copy(number = merged.size + 1))
            }
        }
        return merged
    }

    private fun loadInitialPlaylist() {
        val bundled = loadBundledChannels()
        val savedFile = File(filesDir, SAVED_PLAYLIST_FILE)
        val saved = if (savedFile.exists() && savedFile.length() > 32) {
            M3uParser.parse(savedFile.readText(Charsets.UTF_8))
        } else {
            emptyList()
        }

        val customUrl = prefs().getString(KEY_PLAYLIST_URL, null)
        allChannels = when {
            !customUrl.isNullOrBlank() && customUrl != DEFAULT_ONLINE_PLAYLIST && saved.isNotEmpty() -> saved
            saved.isNotEmpty() -> mergeChannels(bundled, saved)
            else -> bundled
        }

        rebuildCategories()
        applyFilter()
    }

    private fun rebuildCategories() {
        val dynamic = allChannels.map { it.category }
            .distinct()
            .sortedWith(compareBy<String> {
                when (it) {
                    "News" -> 0
                    "General" -> 1
                    "Entertainment" -> 2
                    "Sports" -> 3
                    "Kids" -> 4
                    "Music" -> 5
                    "Culture" -> 6
                    "Religious" -> 7
                    else -> 8
                }
            }.thenBy { it })

        categories = listOf(getString(R.string.category_all), getString(R.string.category_favorites)) + dynamic
        if (!categories.contains(selectedCategory)) {
            selectedCategory = getString(R.string.category_all)
        }
        categoryAdapter.submit(categories, selectedCategory)
    }

    @SuppressLint("SetTextI18n")
    private fun applyFilter() {
        val allLabel = getString(R.string.category_all)
        val favLabel = getString(R.string.category_favorites)

        visibleChannels = allChannels.filter { ch ->
            val catMatch = when (selectedCategory) {
                allLabel -> true
                favLabel -> favorites.contains(ch.url)
                else -> ch.category.equals(selectedCategory, ignoreCase = true)
            }
            val searchMatch = searchQuery.isBlank() ||
                ch.name.contains(searchQuery, ignoreCase = true) ||
                ch.category.contains(searchQuery, ignoreCase = true) ||
                ch.number.toString() == searchQuery.trim()
            catMatch && searchMatch
        }

        channelAdapter.submit(visibleChannels, favorites, currentChannel?.url.orEmpty())

        if (visibleChannels.isEmpty()) {
            emptyListText.visibility = View.VISIBLE
            emptyListText.text = if (selectedCategory == favLabel) {
                getString(R.string.empty_favorites)
            } else {
                getString(R.string.empty_search)
            }
        } else {
            emptyListText.visibility = View.GONE
        }

        activeFilterBadge.text = if (searchQuery.isNotBlank()) {
            "Filter: \"$searchQuery\" (${visibleChannels.size})"
        } else {
            "$selectedCategory • ${visibleChannels.size} Channels"
        }
    }

    private fun initPlayer() {
        val exo = ExoPlayer.Builder(this).build()
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        loadingText.text = currentChannel?.name ?: "Loading…"
                        loadingOverlay.visibility = View.VISIBLE
                        errorOverlay.visibility = View.GONE
                    }

                    Player.STATE_READY -> {
                        loadingOverlay.visibility = View.GONE
                        errorOverlay.visibility = View.GONE
                        autoRetries = 0
                    }

                    Player.STATE_ENDED -> {
                        // Live stream disconnected cleanly — attempt auto reconnect
                        tryReconnect()
                    }

                    Player.STATE_IDLE -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (autoRetries < MAX_AUTO_RETRIES && currentChannel != null) {
                    autoRetries++
                    loadingText.text = "Reconnecting ($autoRetries/$MAX_AUTO_RETRIES)…"
                    loadingOverlay.visibility = View.VISIBLE
                    handler.postDelayed({
                        currentChannel?.let { startMediaSource(it) }
                    }, 1500L)
                } else {
                    loadingOverlay.visibility = View.GONE
                    errorChannelText.text = currentChannel?.name.orEmpty()
                    errorOverlay.visibility = View.VISIBLE
                    if (drawerOverlay.visibility != View.VISIBLE) {
                        btnRetry.requestFocus()
                    }
                }
            }
        })
        player = exo
        playerView.player = exo
    }

    private fun tryReconnect() {
        val ch = currentChannel ?: return
        if (autoRetries < MAX_AUTO_RETRIES) {
            autoRetries++
            handler.postDelayed({ startMediaSource(ch) }, 1200L)
        }
    }

    private fun playChannel(channel: Channel, showOsd: Boolean) {
        currentChannel = channel
        autoRetries = 0
        prefs().edit().putString(KEY_LAST_URL, channel.url).apply()
        channelAdapter.updateMeta(favorites, channel.url)

        loadingText.text = channel.name
        loadingOverlay.visibility = View.VISIBLE
        errorOverlay.visibility = View.GONE

        startMediaSource(channel)
        if (showOsd) {
            showOsdBanner(channel)
        }
    }

    private fun startMediaSource(channel: Channel) {
        val exo = player ?: return

        val headers = mutableMapOf<String, String>()
        if (channel.referrer.isNotBlank()) {
            headers["Referer"] = channel.referrer
        }
        val ua = channel.userAgent.ifBlank { DEFAULT_USER_AGENT }

        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10_000)
            .setReadTimeoutMs(15_000)
            .setDefaultRequestProperties(headers)

        val mediaItemBuilder = MediaItem.Builder().setUri(channel.url)
        val isHls = channel.url.contains(".m3u8", ignoreCase = true) ||
            channel.url.contains("hls", ignoreCase = true) ||
            channel.url.contains("playlist", ignoreCase = true)

        val mediaSource = if (isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            HlsMediaSource.Factory(httpFactory)
                .setAllowChunklessPreparation(true)
                .createMediaSource(mediaItemBuilder.build())
        } else {
            DefaultMediaSourceFactory(httpFactory)
                .createMediaSource(mediaItemBuilder.build())
        }

        exo.videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        exo.setMediaSource(mediaSource)
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun toggleFavorite(channel: Channel) {
        if (favorites.contains(channel.url)) {
            favorites.remove(channel.url)
            showToast(getString(R.string.fav_removed, channel.name))
        } else {
            favorites.add(channel.url)
            showToast(getString(R.string.fav_added, channel.name))
        }
        saveFavorites()
        if (selectedCategory == getString(R.string.category_favorites)) {
            applyFilter()
        } else {
            channelAdapter.updateMeta(favorites, currentChannel?.url.orEmpty())
        }
    }

    private fun showDrawer(showCategoryBar: Boolean = false) {
        drawerOverlay.visibility = View.VISIBLE
        osdBanner.visibility = View.GONE
        if (showCategoryBar) {
            showCategories()
            return
        }
        categoryRecycler.visibility = View.GONE
        val idx = visibleChannels.indexOfFirst { it.url == currentChannel?.url }
        val targetPos = if (idx >= 0) idx else 0
        channelRecycler.scrollToPosition(targetPos)
        channelRecycler.post {
            val vh = channelRecycler.findViewHolderForAdapterPosition(targetPos)
            if (vh != null) {
                vh.itemView.requestFocus()
            } else if (visibleChannels.isNotEmpty()) {
                channelRecycler.requestFocus()
            } else {
                btnMenu.requestFocus()
            }
        }
    }

    private fun hideDrawer() {
        categoryRecycler.visibility = View.GONE
        drawerOverlay.visibility = View.GONE
    }

    private fun showCategories() {
        categoryRecycler.visibility = View.VISIBLE
        val catIdx = categories.indexOf(selectedCategory).coerceAtLeast(0)
        categoryRecycler.scrollToPosition(catIdx)
        categoryRecycler.post {
            val vh = categoryRecycler.findViewHolderForAdapterPosition(catIdx)
            if (vh != null) {
                vh.itemView.requestFocus()
            } else if (categories.isNotEmpty()) {
                categoryRecycler.requestFocus()
            }
        }
    }

    private fun hideCategories(focusChannelList: Boolean) {
        categoryRecycler.visibility = View.GONE
        if (focusChannelList) {
            channelRecycler.scrollToPosition(0)
            channelRecycler.post {
                val vh = channelRecycler.findViewHolderForAdapterPosition(0)
                if (vh != null) {
                    vh.itemView.requestFocus()
                } else if (visibleChannels.isNotEmpty()) {
                    channelRecycler.requestFocus()
                } else {
                    btnMenu.requestFocus()
                }
            }
        }
    }

    private fun toggleCategories() {
        if (drawerOverlay.visibility != View.VISIBLE) {
            showDrawer(showCategoryBar = true)
        } else if (categoryRecycler.visibility == View.VISIBLE) {
            hideCategories(focusChannelList = true)
        } else {
            showCategories()
        }
    }

    private fun showOsdBanner(channel: Channel) {
        osdNumber.text = String.format("%02d", channel.number)
        osdTitle.text = channel.name
        osdCategory.text = channel.category.uppercase(Locale.getDefault())
        osdQuality.text = channel.quality
        osdMonogram.text = channel.monogram
        osdClock.text = clockFormat.format(Date())
        LogoLoader.load(channel.logoUrl, osdLogo, osdMonogram)

        osdBanner.visibility = View.VISIBLE
        handler.removeCallbacks(hideOsdRunnable)
        handler.postDelayed(hideOsdRunnable, 3500L)
    }

    private fun showToast(message: String) {
        statusToast.text = message
        statusToast.visibility = View.VISIBLE
        handler.removeCallbacks(hideToastRunnable)
        handler.postDelayed(hideToastRunnable, 2600L)
    }

    private fun zap(step: Int) {
        val list = if (visibleChannels.isNotEmpty()) visibleChannels else allChannels
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.url == currentChannel?.url }
        val nextIdx = if (currentIdx < 0) 0 else (currentIdx + step + list.size) % list.size
        playChannel(list[nextIdx], showOsd = true)
    }

    private fun fetchOnlinePlaylist(url: String) {
        showToast(getString(R.string.updating_channels))
        ioExecutor.execute {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", DEFAULT_USER_AGENT)
                }
                if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IllegalStateException("HTTP ${conn.responseCode}")
                }
                val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val parsed = M3uParser.parse(text)
                if (parsed.isEmpty()) throw IllegalStateException("Empty playlist")

                File(filesDir, SAVED_PLAYLIST_FILE).writeText(text, Charsets.UTF_8)
                val finalChannels = if (url == DEFAULT_ONLINE_PLAYLIST) {
                    mergeChannels(loadBundledChannels(), parsed)
                } else {
                    parsed
                }
                runOnUiThread {
                    allChannels = finalChannels
                    searchQuery = ""
                    rebuildCategories()
                    applyFilter()
                    showToast(getString(R.string.update_success, finalChannels.size))
                }
            } catch (_: Exception) {
                runOnUiThread {
                    showToast(getString(R.string.update_failed))
                }
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun showPlaylistDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_playlist, null)
        val input = view.findViewById<EditText>(R.id.playlistUrlInput)
        val currentUrl = prefs().getString(KEY_PLAYLIST_URL, DEFAULT_ONLINE_PLAYLIST).orEmpty()
        input.setText(currentUrl)

        AlertDialog.Builder(this, R.style.TVDialog)
            .setTitle(R.string.playlist_dialog_title)
            .setView(view)
            .setPositiveButton(R.string.playlist_save_load) { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    prefs().edit().putString(KEY_PLAYLIST_URL, url).apply()
                    fetchOnlinePlaylist(url)
                } else {
                    showToast("Please enter a valid http:// or https:// URL")
                }
            }
            .setNeutralButton(R.string.playlist_reset) { _, _ ->
                prefs().edit().remove(KEY_PLAYLIST_URL).apply()
                val savedFile = File(filesDir, SAVED_PLAYLIST_FILE)
                if (savedFile.exists()) savedFile.delete()
                searchQuery = ""
                selectedCategory = getString(R.string.category_all)
                loadInitialPlaylist()
                showToast("Restored built-in Kurdish TV channels (${allChannels.size})")
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showSearchDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_search, null)
        val input = view.findViewById<EditText>(R.id.searchInput)
        input.setText(searchQuery)

        AlertDialog.Builder(this, R.style.TVDialog)
            .setTitle(R.string.search_dialog_title)
            .setView(view)
            .setPositiveButton(R.string.action_search) { _, _ ->
                searchQuery = input.text.toString().trim()
                applyFilter()
            }
            .setNeutralButton(R.string.search_clear) { _, _ ->
                searchQuery = ""
                applyFilter()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            val code = event.keyCode
            val drawerOpen = drawerOverlay.visibility == View.VISIBLE

            // Direct numeric channel tuning (0–9) when remote has number pad
            if (!drawerOpen && code in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
                val digit = code - KeyEvent.KEYCODE_0
                if (numericBuffer.length < 3) {
                    numericBuffer.append(digit)
                }
                numericTuneText.text = numericBuffer.toString()
                numericTuneText.visibility = View.VISIBLE
                handler.removeCallbacks(commitNumericTuneRunnable)
                handler.postDelayed(commitNumericTuneRunnable, 1300L)
                return true
            }

            // Dedicated Channel Up/Down keys always zap live channels
            if (code == KeyEvent.KEYCODE_CHANNEL_UP) {
                zap(+1)
                return true
            }
            if (code == KeyEvent.KEYCODE_CHANNEL_DOWN) {
                zap(-1)
                return true
            }

            if (!drawerOpen) {
                // Fullscreen live TV controls
                when (code) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (errorOverlay.visibility != View.VISIBLE) {
                            zap(-1)
                            return true
                        }
                    }

                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (errorOverlay.visibility != View.VISIBLE) {
                            zap(+1)
                            return true
                        }
                    }

                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (errorOverlay.visibility == View.VISIBLE) {
                            currentChannel?.let {
                                autoRetries = 0
                                playChannel(it, showOsd = true)
                            }
                        } else {
                            showDrawer()
                        }
                        return true
                    }

                    KeyEvent.KEYCODE_MENU -> {
                        showDrawer(showCategoryBar = true)
                        return true
                    }

                    KeyEvent.KEYCODE_DPAD_LEFT,
                    KeyEvent.KEYCODE_DPAD_RIGHT,
                    KeyEvent.KEYCODE_GUIDE,
                    KeyEvent.KEYCODE_INFO -> {
                        showDrawer(showCategoryBar = false)
                        return true
                    }

                    KeyEvent.KEYCODE_BACK -> {
                        showDrawer(showCategoryBar = false)
                        return true
                    }
                }
            } else {
                // Channel Drawer is open
                val focused = currentFocus
                val inChannelList = focused != null && isDescendantOf(focused, channelRecycler)

                when (code) {
                    KeyEvent.KEYCODE_MENU -> {
                        toggleCategories()
                        return true
                    }

                    KeyEvent.KEYCODE_BOOKMARK -> {
                        if (inChannelList && focused != null) {
                            val vh = channelRecycler.findContainingViewHolder(focused)
                            val pos = vh?.bindingAdapterPosition ?: RecyclerView.NO_POSITION
                            channelAdapter.getItem(pos)?.let { toggleFavorite(it) }
                            return true
                        }
                    }

                    KeyEvent.KEYCODE_BACK -> {
                        if (categoryRecycler.visibility == View.VISIBLE) {
                            hideCategories(focusChannelList = true)
                            return true
                        }
                        val now = System.currentTimeMillis()
                        if (now - lastBackPressMs < 2000L) {
                            finish()
                        } else {
                            lastBackPressMs = now
                            if (currentChannel != null && errorOverlay.visibility != View.VISIBLE) {
                                hideDrawer()
                                showToast("Press Back twice to exit 17")
                            } else {
                                showToast(getString(R.string.exit_confirm))
                            }
                        }
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun isDescendantOf(view: View, parent: View): Boolean {
        var cur: Any? = view
        while (cur is View) {
            if (cur === parent) return true
            cur = cur.parent
        }
        return false
    }
}
