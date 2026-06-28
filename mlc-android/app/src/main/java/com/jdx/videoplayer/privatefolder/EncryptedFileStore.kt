package com.jdx.videoplayer.privatefolder

import android.content.Context
import android.util.Log
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "EncryptedFileStore"

/**
 * AES-256-GCM encrypted file store for the Private Folder.
 * Uses javax.crypto directly (no Jetpack Security dependency required).
 */
class EncryptedFileStore(private val context: Context) {

    private val baseDir = File(context.filesDir, "private_storage").apply { mkdirs() }
    private val keyFile = File(context.filesDir, "private_key.bin")

    private val secretKey: SecretKeySpec by lazy {
        if (!keyFile.exists()) {
            val kg = KeyGenerator.getInstance("AES")
            kg.init(256)
            val key = kg.generateKey()
            keyFile.writeBytes(key.encoded)
        }
        SecretKeySpec(keyFile.readBytes(), "AES")
    }

    fun import(source: File, name: String): File? {
        val dest = File(baseDir, name)
        if (dest.exists()) return dest
        return try {
            val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            dest.outputStream().use { out ->
                out.write(iv)
                source.inputStream().use { input ->
                    val cipherOut = javax.crypto.CipherOutputStream(out, cipher)
                    input.copyTo(cipherOut)
                    cipherOut.close()
                }
            }
            dest
        } catch (e: Exception) {
            Log.e(TAG, "import failed", e); null
        }
    }

    fun decrypt(name: String, output: File): Boolean {
        val src = File(baseDir, name)
        if (!src.exists()) return false
        return try {
            val data = src.readBytes()
            val iv = data.copyOfRange(0, 12)
            val encrypted = data.copyOfRange(12, data.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            output.outputStream().use { out ->
                out.write(cipher.doFinal(encrypted))
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "decrypt failed", e); false
        }
    }

    fun delete(file: java.io.File): Boolean {
        if (file.exists()) {
            // Secure-erase: overwrite with zeros
            try {
                val len = file.length()
                if (len in 1..(100L * 1024 * 1024)) {
                    file.outputStream().use { out ->
                        val buf = ByteArray(8192) { 0 }
                        var written = 0L
                        while (written < len) {
                            val toWrite = minOf(buf.size.toLong(), len - written).toInt()
                            out.write(buf, 0, toWrite)
                            written += toWrite
                        }
                    }
                }
            } catch (_: Exception) {}
            return file.delete()
        }
        return false
    }

    fun list(): List<java.io.File> = baseDir.listFiles()?.toList() ?: emptyList()
}
