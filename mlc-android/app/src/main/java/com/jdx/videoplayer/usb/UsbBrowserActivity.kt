package com.jdx.videoplayer.usb

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.jdx.videoplayer.databinding.ActivityUsbBrowserBinding
import com.jdx.videoplayer.ui.PlayerActivity
import com.jdx.videoplayer.util.L
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * USB OTG file browser.
 *
 * Android exposes USB mass storage devices through the SAF (Storage
 * Access Framework) on most devices — the user picks the USB root once
 * via ACTION_OPEN_DOCUMENT_TREE and we persist permission to traverse
 * it. Each video found is launched into PlayerActivity; the path is
 * resolved via [com.jdx.videoplayer.core.Storage.resolvePlayablePath]
 * which streams it through [com.jdx.videoplayer.player.LocalHttpProxy].
 */
class UsbBrowserActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUsbBrowserBinding
    private val adapter = UsbFileAdapter { file -> play(file.uri) }

    private val treePicker = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (e: SecurityException) {
                L.w("UsbBrowser", "Couldn't persist URI permission", e)
            }
            listTree(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUsbBrowserBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "USB Storage"

        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.pickBtn.setOnClickListener { treePicker.launch(null) }
        listConnectedDevices()
    }

    private fun listConnectedDevices() {
        val usbManager = getSystemService(Context.USB_SERVICE) as UsbManager
        val devices = usbManager.deviceList
        binding.devicesText.text = if (devices.isEmpty()) {
            "No USB devices connected.\nPlug in a USB drive and tap 'Pick USB root'."
        } else {
            buildString {
                append("Connected USB devices:\n")
                devices.values.forEach { d ->
                    append("• ${d.deviceName}  (VID=${d.vendorId}, PID=${d.productId})\n")
                }
            }
        }
    }

    private fun listTree(rootUri: Uri) {
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val files = withContext(Dispatchers.IO) {
                val root = DocumentFile.fromTreeUri(this@UsbBrowserActivity, rootUri)
                    ?: return@withContext emptyList<UsbFileEntry>()
                val out = ArrayList<UsbFileEntry>()
                fun walk(dir: DocumentFile, depth: Int) {
                    if (depth > 5) return
                    dir.listFiles().forEach { f ->
                        if (f.isDirectory) walk(f, depth + 1)
                        else if (f.name?.let { isVideoFile(it) } == true && f.length() > 0) {
                            out += UsbFileEntry(f.uri, f.name ?: "Unknown", f.length())
                        }
                    }
                }
                walk(root, 0)
                out.sortedBy { it.name }
            }
            adapter.submit(files)
            binding.loading.visibility = View.GONE
            binding.emptyState.visibility = if (files.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun isVideoFile(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase() in VIDEO_EXTS

    private fun play(uri: Uri) {
        startActivity(PlayerActivity.launchIntent(this, uri))
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed(); return true
    }

    data class UsbFileEntry(val uri: Uri, val name: String, val size: Long)

    companion object {
        private val VIDEO_EXTS = setOf(
            "mp4", "mkv", "avi", "mov", "flv", "wmv", "webm", "3gp", "3g2",
            "m4v", "mpg", "mpeg", "ts", "m2ts", "mts", "vob", "ogv", "rm",
            "rmvb", "asf", "f4v", "divx", "xvid"
        )
    }
}
