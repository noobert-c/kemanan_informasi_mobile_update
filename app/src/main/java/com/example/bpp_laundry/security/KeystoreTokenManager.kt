package com.example.bpp_laundry.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pengelola sesi autentikasi berbasis Android Keystore (AES-256-GCM).
 * Token disimpan terenkripsi menggunakan kunci hardware/sistem di AndroidKeyStore
 * dan dihapus bersih dari penyimpanan maupun memori saat logout.
 */
object KeystoreTokenManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "keamanan_informasi_auth_token_key_v1"
    private const val PREFS_NAME = "keamanan_informasi_secure_auth"
    private const val KEY_CIPHERTEXT = "enc_token_ct"
    private const val KEY_IV = "enc_token_iv"
    private const val KEY_USER_ID = "enc_user_id_ct"
    private const val KEY_USER_ID_IV = "enc_user_id_iv"
    private const val KEY_USER_NAME = "user_full_name"
    private const val GCM_TAG_BITS = 128

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedUserId: Int? = null

    private val _isAuthenticated = MutableStateFlow(false)
    val isAuthenticated: StateFlow<Boolean> = _isAuthenticated.asStateFlow()

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val token = readDecrypted(ctx, KEY_CIPHERTEXT, KEY_IV)
        val userIdStr = readDecrypted(ctx, KEY_USER_ID, KEY_USER_ID_IV)
        cachedToken = token
        cachedUserId = userIdStr?.toIntOrNull()
        _isAuthenticated.value = !token.isNullOrBlank() && cachedUserId != null
    }

    fun getToken(): String? {
        cachedToken?.let { return it }
        val ctx = appContext ?: return null
        val token = readDecrypted(ctx, KEY_CIPHERTEXT, KEY_IV)
        cachedToken = token
        return token
    }

    fun getCurrentUserId(fallback: Int = 0): Int {
        cachedUserId?.let { return it }
        val ctx = appContext ?: return fallback
        val uid = readDecrypted(ctx, KEY_USER_ID, KEY_USER_ID_IV)?.toIntOrNull()
        cachedUserId = uid
        return uid ?: fallback
    }

    fun getCurrentUserName(): String {
        val ctx = appContext ?: return "Admin Laundry"
        return prefs(ctx).getString(KEY_USER_NAME, null)?.takeIf { it.isNotBlank() } ?: "Admin Laundry"
    }

    @Synchronized
    fun saveSession(token: String, userId: Int, fullName: String?) {
        val ctx = appContext ?: return
        val secretKey = getOrCreateSecretKey()

        val tokenEnc = encryptValue(secretKey, token)
        val uidEnc = encryptValue(secretKey, userId.toString())

        prefs(ctx).edit()
            .putString(KEY_CIPHERTEXT, tokenEnc.first)
            .putString(KEY_IV, tokenEnc.second)
            .putString(KEY_USER_ID, uidEnc.first)
            .putString(KEY_USER_ID_IV, uidEnc.second)
            .putString(KEY_USER_NAME, fullName ?: "")
            .commit()

        cachedToken = token
        cachedUserId = userId
        _isAuthenticated.value = true
    }

    /**
     * Menghapus seluruh token terenkripsi dan menghancurkan kunci sesi di Android Keystore saat logout.
     */
    @Synchronized
    fun clearSession() {
        cachedToken = null
        cachedUserId = null
        _isAuthenticated.value = false

        appContext?.let { ctx ->
            prefs(ctx).edit().clear().commit()
        }

        runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) {
            return existing.secretKey
        }

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encryptValue(secretKey: SecretKey, plaintext: String): Pair<String, String> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(StandardCharsets.UTF_8))
        return Pair(
            Base64.encodeToString(ciphertext, Base64.NO_WRAP),
            Base64.encodeToString(iv, Base64.NO_WRAP)
        )
    }

    private fun readDecrypted(context: Context, ctKey: String, ivKey: String): String? {
        val p = prefs(context)
        val ctB64 = p.getString(ctKey, null) ?: return null
        val ivB64 = p.getString(ivKey, null) ?: return null

        return runCatching {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val entry = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val ct = Base64.decode(ctB64, Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, entry.secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), StandardCharsets.UTF_8)
        }.getOrElse {
            // Jika kunci Keystore tidak valid/rusak, bersihkan data lama
            p.edit().remove(ctKey).remove(ivKey).apply()
            null
        }
    }
}
