package com.jdx.videoplayer.privatefolder

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import com.jdx.videoplayer.core.App
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * PIN authentication for the private folder. The PIN is stored as a
 * salted SHA-256 hash in SharedPreferences — never in plaintext.
 *
 * The "salt" is generated once on first use and stored alongside the
 * hash; even if SharedPreferences is exfiltrated, the PIN can't be
 * recovered without brute-forcing.
 */
object PinManager {

    private const val PREFS = "pin_prefs"
    private const val KEY_HASH = "pin_hash"
    private const val KEY_SALT = "pin_salt"

    val isPinSet: Boolean
        get() = prefs.getString(KEY_HASH, null) != null

    private val prefs
        get() = App.instance.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Set or change the PIN. Empty string clears it. */
    fun setPin(pin: String) {
        if (pin.isBlank()) {
            prefs.edit { remove(KEY_HASH); remove(KEY_SALT) }
            return
        }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = sha256(pin.toByteArray() + salt)
        prefs.edit {
            putString(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            putString(KEY_HASH, Base64.encodeToString(hash, Base64.NO_WRAP))
        }
    }

    fun verify(pin: String): Boolean {
        val storedHash = prefs.getString(KEY_HASH, null) ?: return false
        val saltB64   = prefs.getString(KEY_SALT, null) ?: return false
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val hash = sha256(pin.toByteArray() + salt)
        return Base64.encodeToString(hash, Base64.NO_WRAP) == storedHash
    }

    private fun sha256(b: ByteArray): ByteArray =
        java.security.MessageDigest.getInstance("SHA-256").digest(b)
}
