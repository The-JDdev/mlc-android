# mlc-android

An Android video player built on [libmpv](https://mpv.io), implemented in Kotlin + Compose (UI soon) with a C++ JNI bridge. Package namespace is `com.jdx.videoplayer`.

> **Status:** Source-complete project skeleton — builds an APK once `libmpv.so` is dropped into `app/src/main/jniLibs/<ABI>/`. The MPV JNI bridge, playback surface, controls, gestures, recents list, foreground service and settings screen are all wired up.

---

## Features

### Core player
- **MPV engine** via JNI/NDK with a dedicated event-loop thread, property observation, and SurfaceView rendering.
- **Gestures:** horizontal swipe = seek, left-half vertical swipe = brightness, right-half vertical swipe = volume, double-tap-to-seek (YouTube-style), pinch-to-zoom.
- **Controls:** play/pause, seek bar, ±10 s / ±30 s jumps, audio/subtitle track picker dialog, aspect-ratio cycling, PiP, lock controls, sleep timer, playback speed (0.25x–4x), bookmarks.
- **Audio effects:** Equalizer + BassBoost + Virtualizer + PresetReverb via Android AudioEffect API.
- **Subtitle manager:** load external subs, set delay, font size, color, position; pure-Kotlin SRT↔VTT↔ASS converter.
- **Recents list** + per-file bookmark resume persisted in SharedPreferences.
- **5 themes:** System / Light / Dark / AMOLED / Midnight Blue.
- **Hardware decoding:** auto / MediaCodec HW / HW+ (copy) / Software FFmpeg — user-selectable.
- **Foreground service** with MediaSession + MediaStyle notification → Android Auto / Wear / Bluetooth parity.
- **Media-button** support (headset, Bluetooth, notification).

### Library & discovery
- **File browser:** grid view of all videos discovered via MediaStore, grouped by folder.
- **MediaScanner:** walks MediaStore for videos + filesystem walker for SAF/USB roots.

### Network & sharing
- **SMB browser:** connect to Samba servers (smbj), browse shares, play files (cached locally first).
- **MX Transfer:** built-in HTTP server (NanoHTTPD) — exposes a shared folder on the LAN so other devices can download via browser.
- **WhatsApp status saver:** lists WhatsApp's `.Statuses` folder contents, play or save permanently.

### TV & music
- **Android TV support:** `TVMainActivity` (Leanback `BrowseSupportFragment`) + `TVPlayerActivity` with full D-pad / remote-key navigation.
- **Music player:** lists MediaStore.Audio tracks, plays via libmpv (no surface), background playback via `MusicService`.

### Privacy
- **Private folder:** PIN-protected (SHA-256 salted hash) encrypted video storage using Jetpack Security's `EncryptedFile` (AES-256-GCM, Android Keystore-backed).

---

## Requirements

- **Android Studio** Hedgehog (2023.1.1) or newer
- **JDK 17**
- **Android SDK** with platform-tools & CMake 3.22.1
- **Android NDK** r26b or newer
- **No extra steps needed** — prebuilt `libmpv.so` + FFmpeg deps are bundled under `app/src/main/jniLibs/<ABI>/` for `arm64-v8a`, `armeabi-v7a`, `x86_64`. See [Obtaining libmpv.so](#obtaining-libmpvso) if you want to swap them.

---

## Obtaining `libmpv.so`

This project ships **prebuilt `libmpv.so` + FFmpeg dependencies** for `arm64-v8a`, `armeabi-v7a`, and `x86_64` ABIs under `app/src/main/jniLibs/<ABI>/`. These were extracted from the official [mpv-android release APK](https://github.com/mpv-android/mpv-android/releases) (tag `2026-04-25`) — see `NOTICE_THIRDPARTY.md` for the full attribution.

The libraries are licensed under **GPL-2.0-or-later** (libmpv + FFmpeg) and **Apache-2.0 with LLVM exception** (libc++_shared). Distributing compiled APKs that include these libs requires complying with those licenses — most importantly:

- Provide corresponding source for the GPL'd components on request.
- Include the GPL license text and copyright notice in your app / about page.

### Replacing the prebuilt libs

If you want to ship your own build of mpv (e.g. with different codecs enabled), replace the contents of `app/src/main/jniLibs/<ABI>/` with your own `.so` files. The CMake build will pick them up automatically — no other config change needed.

### Building your own libmpv.so (optional — only if you want to replace the prebuilt ones)

```bash
git clone https://github.com/mpv-player/mpv-android
cd mpv-android
# Follow ./docs/build.md — it will produce .so files under:
#   app/src/main/jniLibs/<ABI>/libmpv.so (and FFmpeg deps)
```

Then copy the resulting `.so` files into this project's `app/src/main/jniLibs/<ABI>/`, replacing the prebuilt ones. The CMake build will pick them up automatically — no other config change needed.

The expected file set per ABI is:

```
app/src/main/jniLibs/<ABI>/
├── libmpv.so          (the engine — required)
├── libavcodec.so      (FFmpeg codecs — required)
├── libavfilter.so     (FFmpeg filters — required)
├── libavformat.so     (FFmpeg demuxers — required)
├── libavutil.so       (FFmpeg utilities — required)
├── libswresample.so   (FFmpeg audio resampling — required)
├── libswscale.so      (FFmpeg video scaling — required)
├── libavdevice.so     (FFmpeg device capture — optional)
└── libc++_shared.so   (C++ runtime — required)
```

---

## Build

```bash
# Prebuilt libmpv.so is already bundled — just build:
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk

# Or open the project in Android Studio and hit Run.
```

### Build flags

| Flag | Default | Purpose |
|---|---|---|
| `hwdec=auto-safe` | on | Hardware-accelerated decoding |
| `vo=gpu` | yes | GPU video output via Android Surface |
| `ao=audiotrack` | yes | Native Android audio output |
| `cache=yes` | yes | Network stream cache (50 MiB) |

All of these are set in `app/src/main/cpp/mpv_jni.cpp → nativeCreate()`.

---

## Project structure

```
mlc-android/
├── app/
│   ├── build.gradle.kts              # App module config (NDK, CMake, deps)
│   ├── proguard-rules.pro
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── cpp/                      # C++ JNI bridge
│       │   ├── CMakeLists.txt
│       │   ├── mpv_jni.cpp           # Top-level JNI entry — all exported symbols
│       │   ├── mpv_event.cpp         # Event-forwarding helpers
│       │   ├── mpv_property.cpp      # Reserved for future node-format access
│       │   ├── mpv_internal.hpp      # Shared internal header
│       │   └── include/mpv/client.h  # Minimal mpv API declarations
│       ├── java/com/jdx/videoplayer/
│       │   ├── core/                 # App, Storage, RecentItems
│       │   ├── player/               # MPVLib, MPVView, PlayerCommands, MediaButtonReceiver
│       │   ├── service/              # PlaybackService (foreground notification)
│       │   ├── ui/                   # MainActivity, PlayerActivity, SettingsActivity, AboutActivity, RecentAdapter
│       │   └── util/                 # Ui, L
│       ├── jniLibs/<ABI>/            # Put libmpv.so here
│       └── res/                      # layouts, strings, themes, drawables, menu, xml/preferences
├── gradle/libs.versions.toml         # Version catalog
├── settings.gradle.kts
├── build.gradle.kts
└── README.md
```

---

## Pushing to GitHub

After building locally, initialise git and push:

```bash
cd mlc-android
git init -b main
git add .
git commit -m "feat: initial MPV-based video player (jdx namespace)"
git remote add origin https://github.com/The-JDdev/mlc-android.git
git push -u origin main
```

> The `.gitignore` excludes the prebuilt `libmpv*.so` binaries — they must be re-added by each developer or via a CI job that fetches them. See [CONTRIBUTING.md](CONTRIBUTING.md) for the contributor flow.

---

## License

This project's source code is licensed under the **MIT License** — see [LICENSE](LICENSE).

The **libmpv** native library is licensed under **GPL-2.0-or-later** and is not bundled in this repository. Distributors of compiled APKs that include `libmpv.so` must comply with the terms of the GPL-2.0-or-later license, including providing corresponding source for the GPL'd components. See [mpv's copyright file](https://github.com/mpv-player/mpv/blob/master/Copyright) for details.

---

## Credits

- [mpv](https://mpv.io) — the underlying media player engine.
- [mpv-android](https://github.com/mpv-player/mpv-android) — reference implementation consulted for JNI patterns and build flags.
- AndroidX, Material Components, Kotlin Coroutines.
