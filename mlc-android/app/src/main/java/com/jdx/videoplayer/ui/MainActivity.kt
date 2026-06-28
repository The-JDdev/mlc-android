package com.jdx.videoplayer.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.jdx.videoplayer.R
import com.jdx.videoplayer.core.RecentItems
import com.jdx.videoplayer.databinding.ActivityMainBinding
import com.jdx.videoplayer.music.MusicPlayerActivity
import com.jdx.videoplayer.privatefolder.PrivateFolderActivity
import com.jdx.videoplayer.smb.SmbBrowserActivity
import com.jdx.videoplayer.transfer.TransferActivity
import com.jdx.videoplayer.tv.TVMainActivity
import com.jdx.videoplayer.util.L
import com.jdx.videoplayer.whatsapp.WhatsAppActivity
import kotlinx.coroutines.launch

/**
 * Launcher activity. Shows:
 *   - Big "Open video" FAB → SAF file picker
 *   - Recent items list (last-played URIs)
 *   - Bottom navigation / menu items to all feature screens:
 *       • Library / File browser
 *       • Music
 *       • SMB browser
 *       • WhatsApp status saver
 *       • Private folder
 *       • MX Transfer
 *       • Cast (in-player only)
 *       • Settings / About in the toolbar
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val recentAdapter = RecentAdapter { item -> openUri(Uri.parse(item.uri)) }

    private val openVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        openUri(uris.first())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(com.jdx.videoplayer.util.ThemeManager.themeResId())
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.app_name)

        binding.recentsRecycler.layoutManager = LinearLayoutManager(this)
        binding.recentsRecycler.adapter = recentAdapter

        binding.openFab.setOnClickListener {
            openVideoLauncher.launch(arrayOf("video/*"))
        }

        // Feature quick-launch buttons
        binding.libraryBtn.setOnClickListener {
            startActivity(Intent(this, FileBrowserActivity::class.java))
        }
        binding.musicBtn.setOnClickListener {
            startActivity(Intent(this, MusicPlayerActivity::class.java))
        }
        binding.smbBtn.setOnClickListener {
            startActivity(Intent(this, SmbBrowserActivity::class.java))
        }
        binding.whatsappBtn.setOnClickListener {
            startActivity(Intent(this, WhatsAppActivity::class.java))
        }
        binding.privateBtn.setOnClickListener {
            startActivity(Intent(this, PrivateFolderActivity::class.java))
        }
        binding.transferBtn.setOnClickListener {
            startActivity(Intent(this, TransferActivity::class.java))
        }
        binding.usbBtn.setOnClickListener {
            startActivity(Intent(this, com.jdx.videoplayer.usb.UsbBrowserActivity::class.java))
        }

        // Initialise Cast (no-op if Play services unavailable)
        com.jdx.videoplayer.cast.CastManager.get().init(this)

        loadRecents()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.action_settings -> {
            startActivity(Intent(this, SettingsActivity::class.java)); true
        }
        R.id.action_about -> {
            startActivity(Intent(this, AboutActivity::class.java)); true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun openUri(uri: Uri) {
        L.d(TAG, "openUri: $uri")
        startActivity(PlayerActivity.launchIntent(this, uri))
    }

    private fun loadRecents() {
        lifecycleScope.launch {
            val items = RecentItems.load()
            recentAdapter.submit(items)
            binding.emptyState.visibility =
                if (items.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        loadRecents()
    }

    companion object { private const val TAG = "MainActivity" }
}
