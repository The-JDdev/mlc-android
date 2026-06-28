package com.jdx.videoplayer.privatefolder

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.jdx.videoplayer.databinding.ActivityPrivateFolderBinding
import com.jdx.videoplayer.ui.PlayerActivity
import com.jdx.videoplayer.util.L
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Private folder UI. On first launch the user sets a PIN. Subsequent
 * launches ask for the PIN. Once unlocked, the user can:
 *   - Import a video (via SAF picker → encrypted store)
 *   - Play an encrypted video (decrypt to cache → play → delete cache)
 *   - Delete an encrypted video
 *   - Change the PIN
 */
class PrivateFolderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPrivateFolderBinding
    private lateinit var store: EncryptedFileStore
    private val adapter = PrivateFileAdapter(
        onClick = { f -> playEncrypted(f) },
        onLongClick = { f -> confirmDelete(f) }
    )

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        importUri(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPrivateFolderBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Private Folder"
        store = EncryptedFileStore(this)

        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        if (!PinManager.isPinSet) {
            promptSetPin()
        } else {
            promptForPin()
        }

        binding.importBtn.setOnClickListener { importLauncher.launch(arrayOf("video/*")) }
        binding.changePinBtn.setOnClickListener { promptSetPin() }
    }

    private fun promptSetPin() {
        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                        android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Enter new PIN (4–8 digits)"
        }
        AlertDialog.Builder(this)
            .setTitle("Set PIN")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val pin = input.text.toString()
                if (pin.length in 4..8) {
                    PinManager.setPin(pin)
                    android.widget.Toast.makeText(this, "PIN set", android.widget.Toast.LENGTH_SHORT).show()
                    refreshList()
                } else {
                    android.widget.Toast.makeText(this, "PIN must be 4–8 digits", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun promptForPin() {
        val input = android.widget.EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or
                        android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Enter PIN"
        }
        AlertDialog.Builder(this)
            .setTitle("Unlock Private Folder")
            .setView(input)
            .setCancelable(false)
            .setPositiveButton("Unlock") { _, _ ->
                if (PinManager.verify(input.text.toString())) {
                    refreshList()
                } else {
                    android.widget.Toast.makeText(this, "Wrong PIN", android.widget.Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .show()
    }

    private fun importUri(uri: Uri) {
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    val tmp = File.createTempFile("import", ".tmp", cacheDir)
                    contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { out -> input.copyTo(out) }
                    }
                    val stored = store.import(tmp, tmp.name)
                    tmp.delete()
                    stored != null
                } catch (e: Exception) {
                    L.e("PrivateFolder", "import failed", e); false
                }
            }
            binding.loading.visibility = View.GONE
            if (ok) {
                android.widget.Toast.makeText(this@PrivateFolderActivity,
                    "Imported", android.widget.Toast.LENGTH_SHORT).show()
                refreshList()
            }
        }
    }

    private fun playEncrypted(f: File) {
        binding.loading.visibility = View.VISIBLE
        lifecycleScope.launch {
            val cacheFile = File(cacheDir, "play_${f.name}")
            val ok = withContext(Dispatchers.IO) { store.decrypt(f.name, cacheFile) }
            binding.loading.visibility = View.GONE
            if (ok) {
                startActivity(PlayerActivity.launchIntent(
                    this@PrivateFolderActivity, Uri.fromFile(cacheFile)
                ))
            }
        }
    }

    private fun confirmDelete(f: File) {
        AlertDialog.Builder(this)
            .setTitle("Delete ${f.name}?")
            .setMessage("This cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                store.delete(f); refreshList()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshList() {
        adapter.submit(store.list())
        binding.emptyState.visibility =
            if (store.list().isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onResume() {
        super.onResume()
        if (PinManager.isPinSet) refreshList()
        // Clean up decrypted cache files from previous play
        cacheDir.list()?.forEach { name ->
            if (name.startsWith("play_")) java.io.File(cacheDir, name).delete()
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed(); return true
    }
}
