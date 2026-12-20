package com.rustyneko.app.data.local.datastore

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.rustyneko.app.domain.model.Provider
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

data class OAuthTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiresAt: Long? = null,
    val scopes: List<String> = emptyList(),
)

interface TokenCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String?
}

/** AES-256-GCM key held by Android Keystore; ciphertext is prefixed with a version byte and 12-byte IV. */
@Singleton
class AndroidKeyStoreTokenCipher @Inject constructor() : TokenCipher {
    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(1 + iv.size + encrypted.size)
        combined[0] = VERSION
        System.arraycopy(iv, 0, combined, 1, iv.size)
        System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    override fun decrypt(cipherText: String): String? = runCatching {
        val combined = Base64.decode(cipherText, Base64.NO_WRAP)
        require(combined.size > 1 + IV_SIZE && combined[0] == VERSION)
        val iv = combined.copyOfRange(1, 1 + IV_SIZE)
        val encrypted = combined.copyOfRange(1 + IV_SIZE, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "rustyneko_token_vault_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val TAG_BITS = 128
        const val VERSION: Byte = 1
    }
}

interface TokenVault {
    suspend fun saveTokens(provider: Provider, tokens: OAuthTokens)
    suspend fun getAccessToken(provider: Provider): String?
    suspend fun getRefreshToken(provider: Provider): String?
    suspend fun clear(provider: Provider)
}

@Singleton
class EncryptedTokenVault @Inject constructor(
    private val store: KeyValueStore,
    private val cipher: TokenCipher,
) : TokenVault {
    override suspend fun saveTokens(provider: Provider, tokens: OAuthTokens) {
        store.put(accessKey(provider), cipher.encrypt(tokens.accessToken))
        tokens.refreshToken?.let { store.put(refreshKey(provider), cipher.encrypt(it)) }
        // Remove any legacy plaintext keys if an early debug build wrote them.
        store.removeAll(listOf("plain_access_${provider.key}", "plain_refresh_${provider.key}"))
    }

    override suspend fun getAccessToken(provider: Provider): String? =
        store.get(accessKey(provider))?.let(cipher::decrypt)

    override suspend fun getRefreshToken(provider: Provider): String? =
        store.get(refreshKey(provider))?.let(cipher::decrypt)

    override suspend fun clear(provider: Provider) {
        store.removeAll(listOf(accessKey(provider), refreshKey(provider)))
    }

    private fun accessKey(provider: Provider) = "vault_access_${provider.key}"
    private fun refreshKey(provider: Provider) = "vault_refresh_${provider.key}"
}

@Singleton
class OAuthFlowStore @Inject constructor(private val store: KeyValueStore) {
    suspend fun savePending(provider: Provider, state: String, codeVerifier: String?, now: Long) {
        store.put(KEY_PROVIDER, provider.name)
        store.put(KEY_STATE, state)
        store.put(KEY_VERIFIER, codeVerifier ?: "")
        store.put(KEY_CREATED_AT, now.toString())
    }

    suspend fun getPending(): PendingOAuth? {
        val provider = store.get(KEY_PROVIDER)?.let { runCatching { Provider.valueOf(it) }.getOrNull() } ?: return null
        return PendingOAuth(
            provider = provider,
            state = store.get(KEY_STATE) ?: return null,
            codeVerifier = store.get(KEY_VERIFIER)?.takeIf { it.isNotBlank() },
            createdAt = store.get(KEY_CREATED_AT)?.toLongOrNull() ?: 0L,
        )
    }

    suspend fun clear() {
        store.removeAll(listOf(KEY_PROVIDER, KEY_STATE, KEY_VERIFIER, KEY_CREATED_AT))
    }

    data class PendingOAuth(val provider: Provider, val state: String, val codeVerifier: String?, val createdAt: Long)

    private companion object {
        const val KEY_PROVIDER = "oauth_pending_provider"
        const val KEY_STATE = "oauth_pending_state"
        const val KEY_VERIFIER = "oauth_pending_verifier"
        const val KEY_CREATED_AT = "oauth_pending_created_at"
    }
}