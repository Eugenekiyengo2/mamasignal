package org.mamasignal.app.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Mothers' photos, each an AES-GCM encrypted JPEG in the app's private folder, with a key that never leaves the
 * Android Keystore. Photos are never synced or shared; deleting the record or the photo deletes the file.
 */
class PhotoStore(context: Context) {
    private val dir = File(context.filesDir, "photos").apply { mkdirs() }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    /** Crops to a centred square, shrinks to 480 px, encrypts and saves. Returns the file name to keep on the record. */
    fun save(bitmap: Bitmap): String {
        val side = minOf(bitmap.width, bitmap.height)
        val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, 480.coerceAtMost(side), 480.coerceAtMost(side), true)
        val jpeg = ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key())
        val name = UUID.randomUUID().toString() + ".enc"
        File(dir, name).writeBytes(c.iv + c.doFinal(jpeg))
        return name
    }

    fun load(name: String?): Bitmap? {
        if (name.isNullOrBlank() || name.contains('/') || name.contains("..")) return null
        val f = File(dir, name)
        if (!f.exists()) return null
        return runCatching {
            val all = f.readBytes()
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, all, 0, 12))
            val jpeg = c.doFinal(all, 12, all.size - 12)
            BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size)
        }.getOrNull()
    }

    fun delete(name: String?) {
        if (name.isNullOrBlank() || name.contains('/') || name.contains("..")) return
        File(dir, name).delete()
    }

    companion object { private const val ALIAS = "mamasignal_photos" }
}
