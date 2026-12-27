# 17 — Kurdish Live TV for Smart TV & Firestick

**17** is a lightweight, remote-first Android TV and Amazon Fire TV Stick application for watching live Kurdish TV channels over the internet via HLS (`.m3u8`).

## Included Live Kurdish Channels (33 Verified Streams)
Pre-loaded with popular Kurdish channels including **Rudaw TV (1080p)**, **Kurdistan 24 (1080p)**, **Kurdsat (1080p)**, **Kurdsat News (1080p)**, **AVA Media (1080p)**, **Channel8 (720p)**, **Kurdistan TV**, **Zagros TV (1080p)**, **Waar TV (1080p)**, **Payam TV (1080p)**, **NRT Sport**, **TRT Kurdi**, **Zarok TV (Kurmanci & Sorani)**, **4Kurd**, **Med Muzik**, **Afarin Baxcha**, **Afarin TV**, **Al Iraqia Kurdish**, **Mixkurdy**, **Kurd Channel**, **Avar TV**, **Jin TV**, **Rojava TV**, **Ronahi TV**, **Sterk TV**, **Komala TV**, **Cira TV**, **Amozhgary TV**, **FarmodaTV**, **Ilke TV**, and **Sercem TV**.

> You can refresh the online Kurdish playlist anytime right inside the app (**Update** button), or paste your own custom M3U URL (**Playlist** button).

## Remote Control Guide (Firestick & Smart TV)
- **Channel List Open**
  - `▲ / ▼` — Select channel
  - `◄ / ►` — Switch category (`All`, `Favorites`, `News`, `General`, `Entertainment`, `Sports`, `Kids`, `Music`, `Culture`, `Religious`)
  - `OK` — Watch fullscreen
  - `Hold OK` or `Menu` — Add / remove Favorite (`★`)
  - `Back` — Hide list (press twice to exit app)
- **Fullscreen Watching**
  - `▲ / ▼` or `CH+ / CH-` — Next / Previous channel
  - `0–9` — Direct channel number tuning (on remotes with number pad)
  - `OK / ◄ / ► / Menu / Back` — Open channel list over live video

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