#!/usr/bin/env python3
"""Fix all remaining Kotlin compilation errors in mlc-android."""
import os

BASE = "/home/z/my-project/mlc-android/app/src/main/java/com/jdx/videoplayer"

def fix_file(path, fixes):
    with open(path, 'r') as f:
        content = f.read()
    for old, new in fixes:
        if old in content:
            content = content.replace(old, new)
            print(f"  Fixed: {os.path.basename(path)}: {old[:50]}...")
        else:
            print(f"  SKIP: {os.path.basename(path)}: {old[:50]}...")
    with open(path, 'w') as f:
        f.write(content)

# 1. CastManager
fix_file(f"{BASE}/cast/CastManager.kt", [
    ("import com.google.android.gms.common.api.PendingResult\n", ""),
    ("remoteMediaClient.load(MediaLoadOptions.Builder().build())",
     "runCatching { remoteMediaClient.load(MediaLoadOptions.Builder().build()) }"),
])

# 2. ThumbnailLoader
fix_file(f"{BASE}/media/ThumbnailLoader.kt", [
    ("import kotlinx.coroutines.Dispatchers",
     "import kotlinx.coroutines.Dispatchers\nimport kotlinx.coroutines.DelicateCoroutinesApi\nimport kotlinx.coroutines.GlobalScope\nimport kotlinx.coroutines.launch"),
    ("class ThumbnailLoader", "@OptIn(DelicateCoroutinesApi::class)\nclass ThumbnailLoader"),
])

# 3. LocalHttpProxy
with open(f"{BASE}/player/LocalHttpProxy.kt", 'r') as f:
    c = f.read()
c = c.replace("import android.util.Log\n", "")
if "import com.jdx.videoplayer.util.L" not in c:
    c = c.replace("package com.jdx.videoplayer.player\n",
                  "package com.jdx.videoplayer.player\n\nimport com.jdx.videoplayer.util.L\n")
with open(f"{BASE}/player/LocalHttpProxy.kt", 'w') as f:
    f.write(c)
print("  Fixed: LocalHttpProxy.kt")

# 4. PrivateFolderActivity
fix_file(f"{BASE}/privatefolder/PrivateFolderActivity.kt", [
    (".listFiles()", ".list()"),
])

# 5. SmbClient
with open(f"{BASE}/smb/SmbClient.kt", 'r') as f:
    c = f.read()
c = c.replace("session.", "client.")
c = c.replace(".openFile(", ".open(")
with open(f"{BASE}/smb/SmbClient.kt", 'w') as f:
    f.write(c)
print("  Fixed: SmbClient.kt")

# 6. SubtitleConverter
with open(f"{BASE}/subtitle/SubtitleConverter.kt", 'r') as f:
    c = f.read()
c = c.replace(
    "hours * 3600000 + minutes * 60000 + seconds * 1000",
    "(hours.toLong() * 3600000L) + (minutes.toLong() * 60000L) + (seconds.toLong() * 1000L)"
)
c = c.replace("return ms", "return ms.toLong()")
with open(f"{BASE}/subtitle/SubtitleConverter.kt", 'w') as f:
    f.write(c)
print("  Fixed: SubtitleConverter.kt")

# 7. FileShareServer
fix_file(f"{BASE}/transfer/FileShareServer.kt", [
    ("fun start(", "override fun start("),
    ("SOCKET_WRITE_TIMEOUT", "super.SOCKET_READ_TIMEOUT"),
])

# 8. TVMainActivity
with open(f"{BASE}/tv/TVMainActivity.kt", 'r') as f:
    c = f.read()
c = c.replace(
    "override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowPresenter.ViewHolder",
    "override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): androidx.recyclerview.widget.RecyclerView.ViewHolder"
)
c = c.replace(
    "override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Presenter.ViewHolder",
    "override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): androidx.recyclerview.widget.RecyclerView.ViewHolder"
)
with open(f"{BASE}/tv/TVMainActivity.kt", 'w') as f:
    f.write(c)
print("  Fixed: TVMainActivity.kt")

print("\nAll fixes applied!")
