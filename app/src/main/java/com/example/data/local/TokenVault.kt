package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface TokenVault {
    val hasTokenFlow: Flow<Boolean>
    suspend fun readToken(): String?
    suspend fun saveToken(token: String)
    suspend fun clearToken()
}

/**
 * Stores the user's TMDB API Read Access Token encrypted at rest using Android Keystore
 * AES-256-GCM/NoPadding into a private internal file excluded from Android Backup and
 * device transfers. Never logs the token.
 */
class AndroidKeystoreTokenVault(
    private val context: Context
) : TokenVault {

    private val vaultFile: File
        get() = File(context.filesDir, VAULT_FILE_NAME)

    private val _hasToken = MutableStateFlow(vaultFile.exists() && vaultFile.length() > GCM_IV_LENGTH)
    override val hasTokenFlow: Flow<Boolean> = _hasToken.asStateFlow()

    @Volatile
    private var cachedToken: String? = null

    override suspend fun readToken(): String? = withContext(Dispatchers.IO) {
        cachedToken?.let { return@withContext it }
        val file = vaultFile
        if (!file.exists()) {
            _hasToken.value = false
            return@withContext null
        }
        return@withContext try {
            val payload = file.readBytes()
            if (payload.size <= GCM_IV_LENGTH) {
                clearTokenInternal()
                null
            } else {
                val iv = payload.copyOfRange(0, GCM_IV_LENGTH)
                val ciphertext = payload.copyOfRange(GCM_IV_LENGTH, payload.size)
                val cipher = Cipher.getInstance(TRANSFORMATION)
                val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
                cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), spec)
                val plainBytes = cipher.doFinal(ciphertext)
                val token = String(plainBytes, StandardCharsets.UTF_8)
                cachedToken = token
                _hasToken.value = token.isNotBlank()
                token
            }
        } catch (_: Exception) {
            // If keystore key was invalidated (e.g., lockscreen reset or corrupted vault), clear safely.
            clearTokenInternal()
            null
        }
    }

    override suspend fun saveToken(token: String) = withContext(Dispatchers.IO) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(token.toByteArray(StandardCharsets.UTF_8))
        val output = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, output, 0, iv.size)
        System.arraycopy(ciphertext, 0, output, iv.size, ciphertext.size)
        vaultFile.writeBytes(output)
        cachedToken = token
        _hasToken.value = true
    }

    override suspend fun clearToken() = withContext(Dispatchers.IO) {
        clearTokenInternal()
    }

    private fun clearTokenInternal() {
        cachedToken = null
        if (vaultFile.exists()) {
            vaultFile.delete()
        }
        _hasToken.value = false
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) {
            return existing.secretKey
        }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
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

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "kairo_tmdb_token_aes_gcm_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        const val VAULT_FILE_NAME = "kairo_token_vault.dat"
    }
}

class InMemoryTokenVault(initialToken: String? = null) : TokenVault {
    private var token: String? = initialToken
    private val _hasToken = MutableStateFlow(!initialToken.isNullOrBlank())
    override val hasTokenFlow: Flow<Boolean> = _hasToken.asStateFlow()

    override suspend fun readToken(): String? = token

    override suspend fun saveToken(token: String) {
        this.token = token
        _hasToken.value = token.isNotBlank()
    }

    override suspend fun clearToken() {
        this.token = null
        _hasToken.value = false
    }
}
