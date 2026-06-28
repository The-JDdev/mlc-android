#!/usr/bin/env bash
# Push mlc-android to GitHub: The-JDdev/mlc-android
#
# Usage:
#   ./push-to-github.sh   # from project root after `unzip mlc-android.zip`
#
# Requires:
#   - git installed
#   - GitHub auth configured (HTTPS PAT in git credential helper, OR SSH key)
#   - Repo "mlc-android" already created on GitHub (empty)

set -euo pipefail

REPO_URL="https://github.com/The-JDdev/mlc-android.git"
BRANCH="main"

echo "=== mlc-android → GitHub push script ==="
echo "Repo:  $REPO_URL"
echo "Branch: $BRANCH"
echo ""

if [ ! -d ".git" ]; then
    echo "[1/5] Initialising git repo…"
    git init -b "$BRANCH"
else
    echo "[1/5] Git repo already present."
fi

echo "[2/5] Staging files…"
git add -A

echo "[3/5] Committing…"
git commit -m "feat: initial MPV-based video player (jdx namespace)

- Kotlin + Gradle KTS project, namespace com.jdx.videoplayer
- Native C++ JNI bridge to libmpv (mpv_jni.cpp, mpv_event.cpp, mpv_property.cpp)
- CMakeLists.txt wired to link prebuilt libmpv.so per ABI
- PlayerActivity with full controls: play/pause, seek, gestures (brightness/volume/seek),
  audio/subtitle track cycling, aspect-ratio cycling, PiP
- MainActivity with SAF file picker + recents list (SharedPreferences)
- PlaybackService (foreground notification with media controls)
- MediaButtonReceiver for headset/Bluetooth buttons
- SettingsActivity with AndroidX preferences
- AboutActivity with license + engine attribution
- Adaptive launcher icons (vector drawable, all densities)
- Material Components themes (light + dark)
- README with build instructions and libmpv.so placement guide
- MIT license (source); libmpv remains GPL-2.0-or-later (not bundled)
- CI workflow: .github/workflows/android.yml"

if ! git remote get-url origin >/dev/null 2>&1; then
    echo "[4/5] Adding remote origin…"
    git remote add origin "$REPO_URL"
else
    echo "[4/5] Remote origin already present."
fi

echo "[5/5] Pushing to $BRANCH…"
git push -u origin "$BRANCH"

echo ""
echo "✓ Done. Your project is now at: $REPO_URL"
echo ""
echo "Next steps:"
echo "  1. Drop libmpv.so into app/src/main/jniLibs/<ABI>/  (see README.md)"
echo "  2. Open in Android Studio → Run"
echo "  3. Or: ./gradlew assembleDebug"
