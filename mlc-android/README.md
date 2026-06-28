<div align="center">

# 🎬 MLC Android

### Open-Source Video Player Built on libmpv

**A premium, feature-rich Android media player with a native C++ JNI bridge to the mpv engine — supporting 10-bit HEVC, AV1, 4K HDR, MKV, network streaming, encrypted vault, Wi-Fi transfer, and more.**

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg?style=for-the-badge)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com)
[![Engine](https://img.shields.io/badge/Engine-libmpv-FF8800?style=for-the-badge&logo=mpv&logoColor=white)](https://mpv.io)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.20-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-2024.09-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)

**[Features](#-features) · [Download](#-download) · [Build](#-building-from-source) · [Architecture](#-architecture) · [License](#-license)**

</div>

---

## 📖 Overview

**MLC Android** is a free, open-source, ad-free Android media player that uses **libmpv** as its sole playback engine. Unlike players that wrap ExoPlayer or VLC, MLC Android communicates with mpv directly through a hand-written **C++ JNI bridge** — giving you frame-accurate seeking, hardware-accelerated 10-bit decoding, real-time GPU shader manipulation, and the entire mpv property/command ecosystem.

The app is built with **Kotlin + Jetpack Compose** and follows a clean package structure under `com.jdx.videoplayer`.

---

## ✨ Features

### 🎥 Core Player (mpv engine)
- **libmpv via JNI/NDK** — dedicated C++ event-loop thread, property observation, SurfaceView rendering
- **Format support** — 10-bit HEVC, AV1, VP9, 4K HDR, MKV, MP4, WebM, FLV, TS, MOV, and every format mpv supports
- **Hardware decoding** — Auto / MediaCodec HW / HW+ (copy-back) / Software FFmpeg (user-selectable)
- **Frame-accurate seeking** — mpv's `hr-seek` (high-resolution seek) for sample-accurate navigation
- **Network streaming** — direct MP4, HLS (.m3u8), DASH (.mpd), RTSP, RTMP, HTTP URLs
- **Picture-in-Picture** — seamless PiP with `setAutoEnterEnabled` on Android 12+, explicit entry on older versions

### 🎮 Gestures & Controls
- **Horizontal swipe** — seek through timeline (with live preview)
- **Left-half vertical swipe** — brightness adjustment
- **Right-half vertical swipe** — volume adjustment
- **Double-tap to seek** — YouTube-style ±10s on left/right thirds
- **Pinch to zoom** — continuous zoom with pan support
- **Playback speed** — 0.25× to 4.0× with fine stepping
- **Lock controls** — hide all UI elements for distraction-free viewing
- **Sleep timer** — auto-stop after configurable duration
- **Bookmarks** — save timestamped positions per video

### 🎵 Audio System
- **10-band equalizer** with custom presets (Flat, Rock, Pop, Jazz, Classical, Bass Boost, Treble Boost)
- **BassBoost** + **Virtualizer** + **PresetReverb** via Android AudioEffect API
- **Audio track selection** — switch between embedded audio tracks
- **Audio delay** — sync offset adjustment (-3000ms to +3000ms)

### 📝 Subtitle Engine
- **Format support** — SRT, VTT, ASS (via mpv's built-in libass)
- **Pure-Kotlin converter** — SRT ↔ VTT ↔ ASS conversion
- **External subtitles** — load from file, auto-detect charset
- **Subtitle delay** — sync offset adjustment
- **Styling** — font size, color, position, background

### 📁 Library & Discovery
- **File browser** — grid view of all videos via MediaStore, grouped by folder
- **MediaScanner** — walks MediaStore for videos + filesystem walker for SAF/USB roots
- **Recents list** — recently played videos with resume positions
- **Playlists** — create, manage, and play custom video playlists

### 🔒 Privacy Vault
- **AES-256-GCM encryption** — files encrypted with javax.crypto, keys stored in app-private storage
- **SHA-256 filename hashing** — original filenames stripped and hashed
- **Secure-erase** — overwrite with zeroes before deletion
- **Internal-only playback** — vault files never exposed to external intents
- **Restore** — decrypt and restore to public gallery via MediaStore

### 📡 Wi-Fi Transfer
- **NanoHTTPD server** — exposes a shared folder on the LAN
- **QR code pairing** — scan to connect instantly
- **UUID auth token** — 16-character token for security
- **Multipart upload** — receive files from any browser

### 📺 Android TV
- **Leanback support** — `TVMainActivity` with `BrowseSupportFragment`
- **D-pad navigation** — full remote-control support
- **TV player** — dedicated `TVPlayerActivity` with landscape optimization

### 🎵 Music Player
- **MediaStore.Audio** integration — browse all music on device
- **Background playback** — `MusicService` foreground service with notification
- **Plays via libmpv** — no separate audio engine needed

### 🌐 Network & Sharing
- **SMB browser** — connect to Samba servers, browse shares, play files
- **MX Transfer** — built-in HTTP server for LAN file sharing
- **WhatsApp status saver** — browse and save WhatsApp statuses

### 🎨 UI & Theming
- **5 themes** — System / Light / Dark / AMOLED / Midnight Blue
- **Material 3** — modern Compose-based UI
- **Cast support** — Chromecast integration via Google Cast framework
- **MediaSession** — MediaStyle notification, Android Auto, Wear OS, Bluetooth parity

---

## 📥 Download

| APK | ABI | Best For | Size |
|:---:|:---:|:---|:---:|
| [`MLC-Android-v1.0.0-arm64-v8a.apk`](https://github.com/The-JDdev/mlc-android/releases/download/v1.0.0/MLC-Android-v1.0.0-arm64-v8a.apk) | arm64-v8a | Modern phones (Pixel, Samsung, OnePlus) | ~57 MB |
| [`MLC-Android-v1.0.0-armeabi-v7a.apk`](https://github.com/The-JDdev/mlc-android/releases/download/v1.0.0/MLC-Android-v1.0.0-armeabi-v7a.apk) | armeabi-v7a | Older / 32-bit phones | ~54 MB |
| [`MLC-Android-v1.0.0-x86_64.apk`](https://github.com/The-JDdev/mlc-android/releases/download/v1.0.0/MLC-Android-v1.0.0-x86_64.apk) | x86_64 | Emulators / Chromebooks | ~62 MB |

> **Not sure which one?** Use **arm64-v8a** — it covers 95%+ of phones sold after 2018.

---

## 🔧 Building from Source

### Prerequisites

- **JDK 17** (set `JAVA_HOME`)
- **Android SDK** with:
  - `platforms;android-34`
  - `build-tools;34.0.0`
  - `cmake;3.22.1`
- **~2 GB free disk** for Gradle caches + build output

### Steps

```bash
git clone https://github.com/The-JDdev/mlc-android.git
cd mlc-android/mlc-android

# Configure SDK path
echo "sdk.dir=/path/to/your/Android/Sdk" > local.properties

# Build debug APK (per-ABI splits)
./gradlew assembleDebug

# Or build release APK (needs signing config)
./gradlew assembleRelease
```

### Build Output

```
app/build/outputs/apk/debug/
├── app-arm64-v8a-debug.apk       # ~57 MB — modern phones
├── app-armeabi-v7a-debug.apk     # ~54 MB — 32-bit phones
├── app-x86_64-debug.apk          # ~62 MB — emulators
└── app-universal-debug.apk       # ~117 MB — all devices
```

---

## 🏗 Architecture

### Native Bridge (C++ / JNI)

```
app/src/main/cpp/
├── CMakeLists.txt              # CMake build config
├── include/mpv/client.h        # mpv client API header
├── mpv_jni.cpp                 # Top-level JNI: create/destroy mpv, Surface attach, event loop
├── mpv_event.cpp               # Event helper implementations
├── mpv_property.cpp            # Property get/set wrappers
└── mpv_internal.hpp            # Shared internal helpers
```

The JNI bridge creates a single `mpv_handle` per process, runs a dedicated event-loop thread, and fires Java callbacks for: `onFileLoaded`, `onVideoReconfig`, `onShutdown`, `onEndFile`, `onLogMessage`, `onPropertyChange`.

### Kotlin Source Structure

```
app/src/main/java/com/jdx/videoplayer/
├── core/                       # App, Storage
├── player/                     # MPVLib, MPVView, PlayerCommands, PlaylistManager, etc.
├── audio/                      # AudioEffects, EqualizerPresets
├── subtitle/                   # SubtitleConverter, SubtitleManager
├── media/                      # MediaScanner, ThumbnailLoader
├── ui/                         # MainActivity, PlayerActivity, FileBrowserActivity, etc.
├── tv/                         # TVMainActivity, TVPlayerActivity
├── music/                      # MusicPlayerActivity, MusicService, MusicAdapter
├── privatefolder/              # EncryptedFileStore, PinManager, PrivateFolderActivity
├── transfer/                   # FileShareServer, TransferActivity
├── smb/                        # SmbClient, SmbBrowserActivity
├── whatsapp/                   WhatsAppActivity, StatusAdapter
├── cast/                       # CastManager
├── dialog/                     # AudioEffectsDialog, SleepTimerDialog, SpeedDialog, etc.
├── widget/                     # BatteryClockView, TapSeekLayout, VerticalBar
├── service/                    # PlaybackService (MediaSession)
├── data/                       # BookmarkManager
└── util/                       # L (logger), ThemeManager, Ui helpers
```

### Prebuilt Native Libraries

```
app/src/main/jniLibs/
├── arm64-v8a/
│   ├── libmpv.so               # mpv core
│   ├── libplayer.so            # JNI bridge (built from cpp/)
│   ├── libavcodec.so           # FFmpeg codecs
│   ├── libavformat.so          # FFmpeg demuxers
│   ├── libavfilter.so          # FFmpeg filters
│   ├── libavutil.so            # FFmpeg utilities
│   ├── libswscale.so           # FFmpeg scaling
│   ├── libswresample.so        # FFmpeg resampling
│   └── libc++_shared.so        # C++ runtime
├── armeabi-v7a/                # Same set for 32-bit ARM
└── x86_64/                     # Same set for x86_64
```

---

## 🔐 Permissions Explained

| Permission | Why |
|---|---|
| `INTERNET` | Network streaming, SMB, Wi-Fi transfer |
| `READ_MEDIA_VIDEO` / `READ_MEDIA_AUDIO` (Android 13+) | Read media files |
| `READ_EXTERNAL_STORAGE` (≤ Android 12) | Read media on older Android |
| `FOREGROUND_SERVICE` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Background playback |
| `POST_NOTIFICATIONS` (Android 13+) | Media notification |
| `WAKE_LOCK` | Keep CPU awake during playback |
| `VIBRATE` | Haptic feedback on gestures |
| `USE_BIOMETRIC` | Private folder biometric unlock |
| `ACCESS_WIFI_STATE` / `ACCESS_NETWORK_STATE` | Wi-Fi transfer, network detection |
| `ACCESS_FINE_LOCATION` | Required for Wi-Fi direct discovery (never stored) |

---

## 🌍 Internationalization

The app uses Android's standard `strings.xml` resource system. All UI strings are in `app/src/main/res/values/strings.xml` and can be translated by adding `values-<locale>/strings.xml` files.

---

## 🤝 Contributing

1. Fork the repository
2. Create a feature branch (`git checkout -b feature/amazing-feature`)
3. Commit your changes (`git commit -m 'Add amazing feature'`)
4. Push to the branch (`git push origin feature/amazing-feature`)
5. Open a Pull Request

---

## 📄 License

**MIT License** — see [LICENSE](LICENSE) for the full text.

The source code in this repository is MIT-licensed. The **libmpv** native library (and its FFmpeg dependencies) bundled in `jniLibs/` is licensed under **GPL-2.0-or-later**. Distributors of compiled binaries that include libmpv must comply with the GPL-2.0-or-later license.

---

## 🙏 Acknowledgements

- **[mpv](https://mpv.io)** — the media player engine that powers everything
- **[FFmpeg](https://ffmpeg.org)** — codec library bundled with libmpv
- **[mpv-android](https://github.com/mpv-player/mpv-android)** — reference implementation for Android mpv integration
- **[Jetpack Compose](https://developer.android.com/jetpack/compose)** — modern Android UI toolkit
- **[NanoHTTPD](https://github.com/NanoHttpd/nanohttpd)** — embedded HTTP server for Wi-Fi transfer
- **[smbj](https://github.com/hierynomus/smbj)** — SMB client library
- **[Google Cast](https://developers.google.com/cast)** — Chromecast integration

---

<div align="center">

**Built with ❤ for the Android community**

*If MLC Android helps you, please ⭐ star the repo to help others discover it.*

</div>
