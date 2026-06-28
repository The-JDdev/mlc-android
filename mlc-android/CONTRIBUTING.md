# Contributing to mlc-android

Thanks for your interest! A few ground rules:

## Code style

- **Kotlin:** follow [official Android Kotlin style](https://developer.android.com/kotlin/style-guide).
- **C++:** 4-space indent, `snake_case` for files/functions, `CamelCase` for classes. Keep JNI signatures in sync with `MPVLib.kt`.
- **XML:** 4-space indent, attribute order: `id` → layout → behavior → styling.

## Building locally

1. Clone.
2. Drop `libmpv.so` (and FFmpeg deps) into `app/src/main/jniLibs/<ABI>/`. See [README → Obtaining libmpv.so](README.md#obtaining-libmpvso).
3. `./gradlew assembleDebug` — should produce `app/build/outputs/apk/debug/app-debug.apk`.

If you can't build libmpv locally, the project will still compile (with a CMake warning) — playback will fail at runtime.

## Pull request flow

1. Open an issue first describing what you want to change (bug fix, feature, refactor).
2. Branch off `main`: `git checkout -b feat/my-feature`.
3. Keep PRs focused — one feature per PR.
4. Make sure `./gradlew check` passes.
5. In the PR description, mention the issue it closes.

## Areas that need help

- **Compose migration** — current UI is XML/view-binding. Migrating PlayerActivity to Compose would be a nice PR.
- **MediaSessionService** — switch from the bespoke `PlaybackService` to `androidx.media3.session.MediaSessionService` for proper Android Auto / Wear OS support.
- **Track-list UI** — currently we only `cycle` audio/subtitle tracks. A proper picker dialog reading `track-list/count` would be a good first issue.
- **Sub-subscription streaming** — `Storage.resolvePlayablePath()` currently copies SAF content:// URIs to cache, which is wasteful for large files. Investigate `--stream-open-android-content-uri` (mpv-android has this).

## Releasing

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Tag: `git tag v1.0.0 && git push --tags`.
3. CI (`.github/workflows/android.yml`) builds the release APK.

## License

By contributing you agree that your contributions are licensed under the MIT license (see [LICENSE](LICENSE)).

Code that links against or wraps libmpv remains bound by libmpv's GPL-2.0-or-later terms when redistributed in binary form.
