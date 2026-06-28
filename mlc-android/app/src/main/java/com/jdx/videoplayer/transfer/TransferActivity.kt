package com.jdx.videoplayer.transfer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.jdx.videoplayer.databinding.ActivityTransferBinding
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * MX Transfer UI. Shows the device's LAN URL that other devices can
 * browse to. Lets the user pick files via SAF to share.
 *
 * Tapping "Pick & Share" opens SAF; selected files are copied to the
 * server's share dir. The URL is updated live and can be shared via
 * Android's share sheet.
 */
class TransferActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTransferBinding
    private val server = FileShareServer(this)

    private val picker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        binding.status.text = "Copying ${uris.size} file(s)…"
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                uris.forEach { uri ->
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "file_${System.currentTimeMillis()}"
                    val outFile = java.io.File(getExternalFilesDir(null), "shared/$name")
                    outFile.parentFile?.mkdirs()
                    contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { out -> input.copyTo(out) }
                    }
                }
            }
            binding.status.text = "Ready — server running on port ${8765}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTransferBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "MX Transfer"

        binding.pickBtn.setOnClickListener { picker.launch(arrayOf("*/*")) }
        binding.shareUrlBtn.setOnClickListener { shareUrl() }

        startServer()
    }

    private fun startServer() {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) { server.start() }
            val ip = FileShareServer.localIpAddress() ?: "<unknown>"
            val url = "http://$ip:8765/"
            binding.urlText.text = url
            binding.status.text = "Server running. Share the URL with devices on your Wi-Fi."
        }
    }

    private fun shareUrl() {
        val url = binding.urlText.text.toString()
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Download files from my device: $url")
        }
        startActivity(Intent.createChooser(shareIntent, "Share URL"))
    }

    override fun onDestroy() {
        server.stop()
        super.onDestroy()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed(); return true
    }
}
