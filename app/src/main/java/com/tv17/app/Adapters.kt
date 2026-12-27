package com.tv17.app

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CategoryAdapter(
    private val onSelect: (String) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.VH>() {

    private var categories: List<String> = emptyList()
    private var selectedCategory: String = "All"

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<String>, selected: String) {
        categories = list
        selectedCategory = selected
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun setSelected(selected: String) {
        if (selectedCategory != selected) {
            selectedCategory = selected
            notifyDataSetChanged()
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_category, parent, false)
        return VH(view as TextView)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val category = categories[position]
        holder.pill.text = category
        holder.pill.isSelected = (category == selectedCategory)
        holder.pill.setOnClickListener {
            onSelect(category)
        }
        holder.pill.setOnFocusChangeListener { v, hasFocus ->
            v.animate()
                .scaleX(if (hasFocus) 1.06f else 1.0f)
                .scaleY(if (hasFocus) 1.06f else 1.0f)
                .setDuration(120)
                .start()
        }
    }

    override fun getItemCount(): Int = categories.size

    class VH(val pill: TextView) : RecyclerView.ViewHolder(pill)
}

class ChannelAdapter(
    private val onClick: (Channel) -> Unit,
    private val onToggleFavorite: (Channel) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.VH>() {

    private var channels: List<Channel> = emptyList()
    private var favorites: Set<String> = emptySet()
    private var playingUrl: String = ""

    @SuppressLint("NotifyDataSetChanged")
    fun submit(list: List<Channel>, favs: Set<String>, currentUrl: String) {
        channels = list
        favorites = favs
        playingUrl = currentUrl
        notifyDataSetChanged()
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateMeta(favs: Set<String>, currentUrl: String) {
        favorites = favs
        playingUrl = currentUrl
        notifyDataSetChanged()
    }

    fun getItem(position: Int): Channel? = channels.getOrNull(position)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return VH(view)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val ch = channels[position]
        val isPlaying = ch.url == playingUrl
        val isFav = favorites.contains(ch.url)

        holder.root.isSelected = isPlaying
        holder.number.text = String.format("%02d", ch.number)
        holder.name.text = ch.name
        holder.category.text = ch.category
        holder.quality.text = ch.quality
        holder.monogram.text = ch.monogram
        holder.playingDot.visibility = if (isPlaying) View.VISIBLE else View.GONE
        holder.favIcon.setImageResource(
            if (isFav) R.drawable.ic_star_filled else R.drawable.ic_star_outline
        )

        LogoLoader.load(ch.logoUrl, holder.logo, holder.monogram)

        holder.root.setOnClickListener { onClick(ch) }
        holder.root.setOnLongClickListener {
            onToggleFavorite(ch)
            true
        }
        holder.favIcon.setOnClickListener { onToggleFavorite(ch) }

        holder.root.setOnFocusChangeListener { v, hasFocus ->
            v.animate()
                .scaleX(if (hasFocus) 1.025f else 1.0f)
                .scaleY(if (hasFocus) 1.025f else 1.0f)
                .setDuration(110)
                .start()
        }
    }

    override fun getItemCount(): Int = channels.size

    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val root: View = itemView.findViewById(R.id.channelRowRoot)
        val number: TextView = itemView.findViewById(R.id.channelNumber)
        val monogram: TextView = itemView.findViewById(R.id.channelMonogram)
        val logo: ImageView = itemView.findViewById(R.id.channelLogo)
        val name: TextView = itemView.findViewById(R.id.channelName)
        val category: TextView = itemView.findViewById(R.id.channelCategory)
        val quality: TextView = itemView.findViewById(R.id.channelQuality)
        val playingDot: View = itemView.findViewById(R.id.playingDot)
        val favIcon: ImageView = itemView.findViewById(R.id.favIcon)
    }
}
