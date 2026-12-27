package com.ambra.orb.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class BackendConfig(val url: String, val token: String)

/** The backend address, and the access token encrypted with an Android Keystore key. */
@Singleton
class BackendSettings @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("backend", Context.MODE_PRIVATE)

    fun load(): BackendConfig? {
        val url = prefs.getString("url", null) ?: return null
        val stored = prefs.getString("token", null) ?: return null
        val token = runCatching { decrypt(stored) }.getOrNull() ?: return null
        return BackendConfig(url, token)
    }

    fun savedUrl(): String = prefs.getString("url", "").orEmpty()

    /** Returns an error message, or null when saved. */
    fun save(url: String, token: String): String? {
        val cleanUrl = url.trim().trimEnd('/')
        val cleanToken = token.trim()
        if (!cleanUrl.startsWith("https://") || cleanUrl.length < 12) return "The address must start with https://"
        if (cleanToken.length < 20) return "The token needs at least 20 characters."
        if (cleanToken.any { it.code !in 33..126 }) return "Use only letters, numbers and symbols in the token."
        return runCatching {
            prefs.edit().putString("url", cleanUrl).putString("token", encrypt(cleanToken)).apply()
        }.fold({ null }, { "Could not save the token securely." })
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val data = cipher.doFinal(value.toByteArray())
        return Base64.encodeToString(cipher.iv + data, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val bytes = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        return String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }

    private companion object {
        const val ALIAS = "ambra_orb_token"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
