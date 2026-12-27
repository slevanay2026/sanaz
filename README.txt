17 - Firestick / Android TV Kurdish Live TV App

APK build:
  gradle :app:assembleDebug
  Output: app/build/outputs/apk/debug/app-debug.apk

GitHub Actions (no PC needed):
  1) Push to GitHub.
  2) Open Actions > "Build 17 TV APK".
  3) Download the "17-TV-APK" artifact and extract app-debug.apk.

Install on Firestick / Smart TV:
  1) Settings > My Fire TV > Developer Options > Unknown Sources / ADB Debugging: ON
  2) Install via Downloader or ADB:
     adb connect <firestick-ip>:5555
     adb install app-debug.apk

Remote Controls:
  Channel List Open: Up/Down = channel, Left/Right = category, OK = watch, Hold OK/Menu = favorite
  Fullscreen TV:     Up/Down (or CH+/CH-) = zap channel, 0-9 = tune by number, OK/Left/Right/Back = open list
  Exit:              Double-press Back

Channels:
  Pre-loaded with 33 live Kurdish TV streams in app/src/main/assets/playlist.m3u.
  Use the in-app "Update" button to refresh online, or "Playlist" to load a custom M3U URL.
