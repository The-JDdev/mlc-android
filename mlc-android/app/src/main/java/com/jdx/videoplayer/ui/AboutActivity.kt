package com.jdx.videoplayer.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.jdx.videoplayer.R
import com.jdx.videoplayer.databinding.ActivityAboutBinding
import com.jdx.videoplayer.util.Ui

/**
 * Simple "About" screen — version, license, attribution to mpv.
 */
class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.about_title)
        }
        binding.versionText.text = "mlc-android ${Ui.appVersion(this)}"
        binding.licenseText.text = getString(R.string.about_license_body)
        binding.engineText.text = getString(R.string.about_engine_body)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
