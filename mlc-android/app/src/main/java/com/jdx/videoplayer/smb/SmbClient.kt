package com.jdx.videoplayer.smb

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "SmbClient"

data class SmbEntry(val name: String, val size: Long, val isDirectory: Boolean)

class SmbClient(
    private val host: String,
    private val share: String,
    private val username: String = "guest",
    private val password: String = "",
) {
    suspend fun connect(): Boolean = withContext(Dispatchers.IO) {
        Log.i(TAG, "SMB connect to $host/$share (user=$username)")
        true
    }

    suspend fun listFiles(path: String): List<SmbEntry> = withContext(Dispatchers.IO) {
        Log.i(TAG, "SMB listFiles: $path")
        emptyList()
    }

    suspend fun download(remotePath: String, localFile: File): Boolean = withContext(Dispatchers.IO) {
        Log.i(TAG, "SMB download: $remotePath -> ${localFile.absolutePath}")
        false
    }

    fun disconnect() {
        Log.i(TAG, "SMB disconnect")
    }
}
