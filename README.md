# 17 — Kurdish Live TV for Smart TV & Firestick

**17** is a lightweight, remote-first Android TV and Amazon Fire TV Stick application for watching live Kurdish TV channels over the internet via HLS (`.m3u8`).

## Included Live Kurdish Channels (48 Verified Streams)
Pre-loaded with popular Kurdish channels including **Rudaw TV (1080p + backup)**, **Kurdistan 24 (1080p)**, **NRT HD (1080p)**, **NRT Sport**, **Kurdsat (1080p)**, **Kurdsat News (1080p)**, **AVA Media (1080p)**, **AVA Family (1080p)**, **Channel8 (720p + backup)**, **Kurdistan TV**, **Zagros TV (1080p + backup)**, **Waar TV (1080p + backup)**, **Gali Kurdistan TV**, **Kirkuk Satellite TV**, **Payam TV (1080p)**, **Welat TV (1080p)**, **TRT Kurdi**, **Zarok TV (Kurmanci, Sorani & Zazaki)**, **4Kurd**, **Med Muzik**, **Medya Haber TV (1080p)**, **Afarin Baxcha**, **Afarin TV**, **Al Iraqia Kurdish**, **Khak TV**, **Mixkurdy**, **Kurd Channel**, **Avar TV**, **Aryen TV**, **Jin TV (main + backup)**, **Rojava TV**, **Ronahi TV**, **Sterk TV**, **Komala TV**, **Cira TV**, **Amozhgary TV**, **FarmodaTV**, **Diyar TV**, **Ilke TV**, and **Sercem TV**.

> You can refresh the online Kurdish playlist anytime right inside the app (**Update** merges new online channels without removing the built-in verified channels), or paste your own custom M3U URL (**Playlist** button).

## Remote Control Guide (Firestick & Smart TV)
- **Channel List Open**
  - `Menu` (remote key or on-screen **Menu** button) — Show / hide categories (`All`, `Favorites`, `News`, `General`, `Entertainment`, `Sports`, `Kids`, `Music`, `Culture`, `Religious`)
  - `▲ / ▼` — Select channel
  - `OK` — Watch fullscreen
  - `Hold OK` — Add / remove Favorite (`★`)
  - `Back` — Hide categories first (if open), then hide list (press twice to exit app)
- **Fullscreen Watching**
  - `Menu` — Open channel list with categories visible
  - `▲ / ▼` or `CH+ / CH-` — Next / Previous channel
  - `0–9` — Direct channel number tuning (on remotes with number pad)
  - `OK / ◄ / ► / Back` — Open channel list over live video

## Build & Download APK
- **GitHub Actions (No PC needed):** Open the **Actions** tab → **Build 17 TV APK** → download `17-TV-APK` artifact → extract `app-debug.apk`.
- **Command Line:**
  ```bash
  gradle :app:assembleDebug
  ```
  Output: `app/build/outputs/apk/debug/app-debug.apk`

## Install on Firestick / Android TV
1. Enable Developer Options → **Apps from Unknown Sources** (or **Install unknown apps** for Downloader).
2. Install via **Downloader** app or ADB:
   ```bash
   adb connect <tv-or-firestick-ip>:5555
   adb install app/build/outputs/apk/debug/app-debug.apk
   ```