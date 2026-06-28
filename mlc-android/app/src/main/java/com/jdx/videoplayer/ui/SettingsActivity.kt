package com.jdx.videoplayer.ui

import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.preference.PreferenceFragmentCompat
import com.jdx.videoplayer.R
import com.jdx.videoplayer.core.App
import com.jdx.videoplayer.databinding.ActivitySettingsBinding
import com.jdx.videoplayer.util.L
import com.jdx.videoplayer.util.ThemeManager

/**
 * Host for [SettingsFragment]. Uses the standard AndroidX preference
 * library so we get theme-aware switches, dialogs, etc. for free.
 *
 * Listens for the "theme" preference to change and re-applies the new
 * theme via ThemeManager (which forces an Activity recreation).
 */
class SettingsActivity : AppCompatActivity(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(ThemeManager.themeResId())
        super.onCreate(savedInstanceState)
        val binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            title = getString(R.string.settings_title)
        }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settings_container, SettingsFragment())
                .commit()
        }
    }

    override fun onResume() {
        super.onResume()
        App.prefs.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onPause() {
        App.prefs.unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences?, key: String?) {
        when (key) {
            "theme" -> {
                L.d("Settings", "Theme changed → recreating")
                ThemeManager.apply()
                recreate()
            }
            "clear_recents" -> {
                com.jdx.videoplayer.core.RecentItems.clear()
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    class SettingsFragment : PreferenceFragmentCompat() {
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)

            // Wire the "clear_recents" preference to actually clear.
            findPreference<androidx.preference.Preference>("clear_recents")
                ?.setOnPreferenceClickListener {
                    com.jdx.videoplayer.core.RecentItems.clear()
                    android.widget.Toast.makeText(
                        requireContext(), "Recent list cleared",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    true
                }

            // Wire the "clear_bookmarks" preference.
            findPreference<androidx.preference.Preference>("clear_bookmarks")
                ?.setOnPreferenceClickListener {
                    com.jdx.videoplayer.data.BookmarkManager.clear()
                    android.widget.Toast.makeText(
                        requireContext(), "Bookmarks cleared",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                    true
                }
        }
    }
}
