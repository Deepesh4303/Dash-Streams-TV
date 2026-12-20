# Dash Streamer TV (Android TV — Mi TV 5X)

A remote-friendly **Android TV** video stream player built on **AndroidX Media3 (ExoPlayer)** — the standard Android playback engine for **HLS (`.m3u8`)**, **MPEG-DASH (`.mpd`)**, and direct **MP4** streams.

Targeted at **Mi TV 5X** (Android TV 10 / API 29), compatible with Android API 24–35.

---

## Features

- **Native HLS & MPEG-DASH playback** via `androidx.media3:media3-exoplayer` (`1.9.0`), with automatic format detection even when URLs contain query parameters.
- **TV-remote-first UI** with clear D-pad focus borders, overscan-safe margins, and leanback launcher banner.
- **Built-in LAN URL Sender (`http://<TV-IP>:8080`)**: While the home screen is open, visit the IP address shown in the top-right corner from your phone or PC on the same Wi-Fi to paste a long stream URL and launch it straight on the TV.
- **Recent Streams history** saved locally on the TV for one-click replay.
- **Quick public demo streams** (Mux Big Buck Bunny HLS & DASH-IF Big Buck Bunny DASH) to verify playback immediately.
- **Intent / Deep-link support**: Launch a stream directly via `dashstreamer://play?url=<encoded_url>`.
- **Clear error reporting** for network failures, expired/403 URLs, or DRM-protected streams.

> **Note:** Like browser extension players (`Native MPEG-Dash + HLS Playback`), this app plays accessible, authorized **unencrypted HLS/DASH/MP4** streams. It does **not** decrypt DRM-protected streams (e.g., `cenc` / Widevine) or bypass/renew expiring tokens on third-party websites.

---

## Remote Controls (Mi TV 5X)

| Remote Button | Behavior (Home) | Behavior (Player) |
| :--- | :--- | :--- |
| **D-Pad Arrows** | Move focus between URL input, buttons, demos, and recent list | Left/Right seek **-10s / +10s** when controls are hidden; Up/Down show controls |
| **OK / Enter** | Select / open stream | Play / Pause + show controls (when hidden) |
| **Play / Pause** | — | Toggle Play / Pause |
| **Rewind / FF** | — | Seek -10s / +10s |
| **Back** | Exit app | Hide controls first; press again to return Home |

---

## Project Structure

- `app/src/main/java/com/dashstreamer/tv/MainActivity.kt` — TV home screen, URL input, clipboard paste, demo streams, recents, LAN receiver lifecycle.
- `app/src/main/java/com/dashstreamer/tv/PlayerActivity.kt` — Fullscreen Media3 ExoPlayer with D-pad/remote handling, immersive mode, and error overlay.
- `app/src/main/java/com/dashstreamer/tv/StreamClassifier.kt` — Classifies `.m3u8` (HLS), `.mpd` (DASH), and MP4 URLs safely (ignoring query parameters).
- `app/src/main/java/com/dashstreamer/tv/LanPushServer.kt` — Foreground-only local HTTP server so you don't have to type long URLs with a TV remote.
- `app/src/main/java/com/dashstreamer/tv/StreamHistory.kt` — Persists recent stream URLs in `SharedPreferences`.
- `app/src/main/java/com/dashstreamer/tv/RecentStreamsAdapter.kt` — Focus-friendly recent list adapter.

---

## How to Build the APK

Your machine currently has **JDK 19** but no Android SDK / Android Studio installed yet. The easiest way to build:

1. Install **Android Studio** (includes JDK 17/21, Android SDK, and `adb`).
2. Open this folder: `D:\dash STREAMER`.
3. Let Android Studio sync Gradle (it will download Gradle 8.9, AGP 8.7.3, and AndroidX Media3 `1.9.0`, and generate `gradlew.bat`).
   - Make sure **Android SDK Platform 35** is installed under *Settings → Languages & Frameworks → Android SDK*.
4. Build the debug APK:
   - Menu: **Build → Build Bundle(s) / APK(s) → Build APK(s)**
   - Output: `app/build/outputs/apk/debug/app-debug.apk`

---

## How to Sideload onto Mi TV 5X

1. On your **Mi TV 5X**:
   - Go to **Settings → Device Preferences → About**.
   - Click **Build** 7 times to enable Developer Options.
   - Go back to **Settings → Device Preferences → Developer Options** and enable **USB debugging**.
   - Find your TV's IP address under **Settings → Network & Internet → (your Wi-Fi)**.
2. On your Windows PC (using `adb` from Android SDK `platform-tools`):
   ```powershell
   adb connect <TV_IP>:5555
   adb install -r "D:\dash STREAMER\app\build\outputs\apk\debug\app-debug.apk"
   ```
   *(Accept the debugging authorization popup on the TV screen if prompted.)*
3. Launch **Dash Streamer** from your TV's Apps row!

### Optional: Play a URL straight from your PC via ADB

```powershell
adb shell am start -a android.intent.action.VIEW -d "dashstreamer://play?url=https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
```
