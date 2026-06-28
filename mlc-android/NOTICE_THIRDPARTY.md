# Third-Party Notices

This project bundles binary libraries under `app/src/main/jniLibs/<ABI>/`. Their licenses are reproduced or referenced below.

## libmpv.so

- **Source:** https://github.com/mpv-player/mpv
- **License:** GPL-2.0-or-later
- **Copyright:** see https://github.com/mpv-player/mpv/blob/master/Copyright
- **Obtained from:** official [mpv-android](https://github.com/mpv-android/mpv-android) release APK (tag `2026-04-25`)

## FFmpeg libraries

Bundled as separate `libav*.so` / `libsw*.so` files:

| Library | Purpose |
|---|---|
| `libavcodec.so`    | codecs |
| `libavformat.so`   | demuxers / muxers |
| `libavfilter.so`   | filters |
| `libavutil.so`     | shared utilities |
| `libswresample.so` | audio resampling |
| `libswscale.so`    | video scaling |
| `libavdevice.so`   | device capture (optional) |

- **Source:** https://ffmpeg.org/
- **License:** GPL-2.0-or-later (compiled with `--enable-gpl` per mpv-android build config)
- **Copyright:** see https://ffmpeg.org/legal.html

## libc++_shared.so

- **Source:** https://github.com/llvm/llvm-project (libcxx)
- **License:** Apache-2.0 WITH LLVM-exception
- **Copyright:** LLVM Foundation

---

## Compliance note

Distributing a compiled APK that contains any of the GPL'd libraries above requires you to:

1. Include the GPL-2.0 license text in your app distribution (e.g. in an "About" → "Open source licenses" page).
2. Provide corresponding source code for the GPL'd components on request — typically by linking to:
   - https://github.com/mpv-player/mpv (for libmpv)
   - https://ffmpeg.org/download.html (for FFmpeg)
3. Include the copyright notices from the upstream projects.

This repository's own source code is MIT-licensed (see [LICENSE](LICENSE)) but the binary APK you build from it remains bound by the GPL-2.0-or-later terms of the bundled native libraries.
