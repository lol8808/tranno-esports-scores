package com.example.data.source

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * The Riot Open Access key, kept on the device and nowhere else.
 *
 * Why not a build field: `BuildConfig` lands in the APK. A key compiled in is a key in an
 * artifact that gets installed, copied and eventually decompiled, which is not
 * confidential by any reading. So the app asks for the key once, in Settings, and keeps
 * it here:
 *
 *  - **encrypted at rest** with an AES-GCM key that lives in the Android Keystore and is
 *    generated on this device. The Keystore key is not exportable and is not part of a
 *    backup, so a copy of the stored ciphertext is useless on another phone;
 *  - **out of backups** by exclusion in the app's backup rules, on top of the encryption;
 *  - **never displayed again** once saved: the settings screen can say a key is present
 *    and when it was added, and that is all it can say;
 *  - **never logged**. Nothing in this file prints the key, and the only place it goes is
 *    an `x-api-key` header on a request to Riot.
 *
 * A key that will not decrypt is treated as no key at all: the app asks for it again
 * instead of failing every request with a stack trace about a bad cipher.
 */
object RiotKeyStore {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "nexus.riot.key.v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    private const val PREFS = "nexus_private"
    private const val FIELD_CIPHERTEXT = "riot_key_ciphertext"
    private const val FIELD_IV = "riot_key_iv"
    private const val FIELD_ADDED_AT = "riot_key_added_at"

    /** What the settings screen is allowed to know: that a key exists, and since when. */
    data class Status(val present: Boolean, val addedAtMillis: Long?)

    private class Loaded(val key: String?, val status: Status)

    @Volatile
    private var installed: Context? = null

    @Volatile
    private var cached: Loaded? = null

    /**
     * Binds the store to the application. Called once from the app's entry point; until
     * then there is no key, which is the same state as a phone that has never had one.
     */
    fun install(context: Context) {
        installed = context.applicationContext
        cached = null
    }

    fun isInstalled(): Boolean = installed != null

    fun status(): Status = load().status

    /** The key, for the adapter. Never for display. */
    fun key(): String? = load().key

    @Synchronized
    fun save(rawKey: String) {
        val context = installed ?: return
        val trimmed = rawKey.trim()
        if (trimmed.isEmpty()) return

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val encrypted = cipher.doFinal(trimmed.toByteArray(Charsets.UTF_8))
        val addedAt = System.currentTimeMillis()

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(FIELD_CIPHERTEXT, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString(FIELD_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putLong(FIELD_ADDED_AT, addedAt)
            .apply()

        cached = Loaded(trimmed, Status(present = true, addedAtMillis = addedAt))
    }

    @Synchronized
    fun clear() {
        val context = installed ?: return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        cached = Loaded(null, Status(present = false, addedAtMillis = null))
    }

    @Synchronized
    private fun load(): Loaded {
        cached?.let { return it }
        val context = installed ?: return Loaded(null, Status(false, null))

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val ciphertext = prefs.getString(FIELD_CIPHERTEXT, null)
        val iv = prefs.getString(FIELD_IV, null)
        if (ciphertext.isNullOrEmpty() || iv.isNullOrEmpty()) {
            return Loaded(null, Status(false, null)).also { cached = it }
        }

        val plain = runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                GCMParameterSpec(TAG_BITS, Base64.decode(iv, Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(ciphertext, Base64.NO_WRAP)), Charsets.UTF_8)
        }.getOrNull()

        if (plain.isNullOrBlank()) {
            // The ciphertext no longer opens: the Keystore key is gone, or the data came
            // from another phone. Ask for the key again rather than fail every call.
            prefs.edit().clear().apply()
            return Loaded(null, Status(false, null)).also { cached = it }
        }

        val addedAt = prefs.getLong(FIELD_ADDED_AT, 0L).takeIf { it > 0L }
        return Loaded(plain, Status(present = true, addedAtMillis = addedAt)).also { cached = it }
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
