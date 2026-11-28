package com.starnook.app.core

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

@Serializable
data class CloudSessionTokens(
    val userId: String,
    val accessToken: String,
    val refreshToken: String,
    val expiresAtEpochMs: Long,
)

interface SessionTokenStorage {
    fun saveSession(tokens: CloudSessionTokens)
    fun readSession(): CloudSessionTokens?
    fun clearSession()
}

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted session storage.
 * Ensures cloud access/refresh tokens are never written in plaintext to DataStore or SharedPreferences.
 */
class AndroidKeystoreTokenStorage(
    private val context: Context,
) : SessionTokenStorage {

    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()

    private val sessionFile: File
        get() = File(context.noBackupFilesDir, "starnook_session.enc")

    override fun saveSession(tokens: CloudSessionTokens) = synchronized(lock) {
        runCatching {
            val plaintext = json.encodeToString(tokens).toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plaintext)
            val encoded = "${Base64.encodeToString(iv, Base64.NO_WRAP)}:${Base64.encodeToString(ciphertext, Base64.NO_WRAP)}"
            sessionFile.writeText(encoded)
        }
        Unit
    }

    override fun readSession(): CloudSessionTokens? = synchronized(lock) {
        runCatching {
            if (!sessionFile.exists()) return@runCatching null
            val parts = sessionFile.readText().split(":")
            if (parts.size != 2) return@runCatching null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            val plaintext = cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
            json.decodeFromString<CloudSessionTokens>(plaintext)
        }.getOrNull()
    }

    override fun clearSession() = synchronized(lock) {
        runCatching { if (sessionFile.exists()) sessionFile.delete() }
        Unit
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        keyGenerator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "starnook_cloud_session_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
