package com.jdx.videoplayer.whatsapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import com.jdx.videoplayer.databinding.ActivityWhatsappBinding
import com.jdx.videoplayer.ui.PlayerActivity
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * WhatsApp Status Saver.
 *
 * WhatsApp stores 24-hour status media in:
 *   /storage/emulated/0/WhatsApp/Media/.Statuses/
 *   /storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/.Statuses/  (newer)
 *
 * These files are hidden from regular gallery apps. We list them here
 * and offer two actions per file:
 *   - Tap → play (if video) / view (if image)
 *   - Long-press → copy to /MLC/WhatsApp/ for permanent saving
 *
 * On Android 11+ we need SAF access; on older versions we read the
 * filesystem directly.
 */
class WhatsAppActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWhatsappBinding
    private val adapter = StatusAdapter(
        onClick = { f -> playFile(f) },
        onLongClick = { f -> saveFile(f) }
    )

    private val statusDirs = listOf(
        "/storage/emulated/0/WhatsApp/Media/.Statuses",
        "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
        "/storage/emulated/0/Android/media/com.whatsapp.w4b/WhatsApp/Media/.Statuses"  // Business
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWhatsappBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "WhatsApp Statuses"

        binding.recycler.layoutManager = GridLayoutManager(this, 3)
        binding.recycler.adapter = adapter

        loadStatuses()
    }

    private fun loadStatuses() {
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val files = withContext(Dispatchers.IO) {
                statusDirs.flatMap { dir ->
                    File(dir).listFiles()?.toList() ?: emptyList()
                }.filter { it.isFile && !it.name.startsWith(".") }.sortedByDescending { it.lastModified() }
            }
            adapter.submit(files)
            binding.loading.visibility = View.GONE
            binding.emptyState.visibility = if (files.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun playFile(f: File) {
        startActivity(PlayerActivity.launchIntent(this, Uri.fromFile(f)))
    }

    private fun saveFile(f: File) {
        val outDir = File(getExternalFilesDir(null), "WhatsApp").apply { mkdirs() }
        val outFile = File(outDir, f.name)
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                FileInputStream(f).use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
            }
            android.widget.Toast.makeText(
                this@WhatsAppActivity,
                "Saved to ${outFile.absolutePath}",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed(); return true
    }
}
