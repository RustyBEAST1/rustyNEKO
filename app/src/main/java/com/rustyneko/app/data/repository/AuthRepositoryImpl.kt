package com.rustyneko.app.data.repository

import android.net.Uri
import android.util.Base64
import android.util.Log
import com.rustyneko.app.core.ApiConfig
import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.local.dao.ConnectedAccountDao
import com.rustyneko.app.data.local.datastore.OAuthFlowStore
import com.rustyneko.app.data.local.datastore.OAuthTokens
import com.rustyneko.app.data.local.datastore.TokenVault
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.data.remote.OAuthTokenApi
import com.rustyneko.app.data.remote.apiCall
import com.rustyneko.app.data.remote.formBody
import com.rustyneko.app.data.remote.long
import com.rustyneko.app.data.remote.str
import com.rustyneko.app.domain.model.AuthFlowType
import com.rustyneko.app.domain.model.AuthLaunch
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.RemoteLibraryDataSource
import com.rustyneko.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject internal constructor(
    private val connectedAccountDao: ConnectedAccountDao,
    private val tokenVault: TokenVault,
    private val oauthFlowStore: OAuthFlowStore,
    private val oauthTokenApi: OAuthTokenApi,
    private val remoteSources: Map<Provider, @JvmSuppressWildcards RemoteLibraryDataSource>,
) : AuthRepository {

    private val secureRandom = SecureRandom()
    private val refreshMutex = Mutex()

    override fun observeAccounts(): Flow<List<ConnectedAccount>> =
        connectedAccountDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAccount(provider: Provider): ConnectedAccount? =
        connectedAccountDao.get(provider)?.toDomain()

    override suspend fun getConnectedProviders(): Set<Provider> =
        connectedAccountDao.getProviders().toSet()

    override suspend fun beginAuth(provider: Provider): AppResult<AuthLaunch> = appCall {
        when (provider) {
            Provider.ANILIST -> {
                val clientId = ApiConfig.anilistClientId
                if (clientId.isEmpty()) {
                    Log.w(TAG, "AniList Client ID missing: set ANILIST_CLIENT_ID in secrets.properties / local.properties / env.")
                    throw ProviderException(
                        AppError.Configuration(
                            provider = Provider.ANILIST,
                            detail = "AniList sign-in requires a local Client ID configuration.",
                        ),
                    )
                }
                val state = randomToken(24)
                oauthFlowStore.savePending(Provider.ANILIST, state, null, System.currentTimeMillis())
                val hasSecret = ApiConfig.anilistClientSecret.isNotEmpty()
                val authUrl = Uri.parse(ApiConfig.ANILIST_AUTH_URL)
                    .buildUpon()
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("state", state)
                    .apply {
                        if (hasSecret) {
                            appendQueryParameter("redirect_uri", ApiConfig.anilistRedirectUri)
                            appendQueryParameter("response_type", "code")
                        } else {
                            appendQueryParameter("response_type", "token")
                        }
                    }
                    .build()
                    .toString()
                AuthLaunch(
                    provider = Provider.ANILIST,
                    flowType = AuthFlowType.BROWSER_REDIRECT,
                    authorizationUrl = authUrl,
                )
            }

            Provider.MYANIMELIST -> {
                val clientId = ApiConfig.malClientId
                if (clientId.isEmpty()) {
                    Log.w(TAG, "MAL Client ID missing: set MAL_CLIENT_ID / RUSTYNEKO_MAL_CLIENT_ID in secrets.properties / local.properties / env.")
                    throw ProviderException(
                        AppError.Configuration(
                            provider = Provider.MYANIMELIST,
                            detail = "MyAnimeList sign-in requires a local Client ID configuration.",
                        ),
                    )
                }
                val state = randomToken(24)
                // MAL supports PKCE "plain" code_challenge (43..128 chars)
                val codeVerifier = randomToken(64)
                oauthFlowStore.savePending(Provider.MYANIMELIST, state, codeVerifier, System.currentTimeMillis())
                val authUrl = Uri.parse(ApiConfig.MAL_AUTH_URL)
                    .buildUpon()
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("client_id", clientId)
                    .appendQueryParameter("state", state)
                    .appendQueryParameter("redirect_uri", ApiConfig.malRedirectUri)
                    .appendQueryParameter("code_challenge", codeVerifier)
                    .appendQueryParameter("code_challenge_method", "plain")
                    .build()
                    .toString()
                AuthLaunch(
                    provider = Provider.MYANIMELIST,
                    flowType = AuthFlowType.BROWSER_REDIRECT,
                    authorizationUrl = authUrl,
                )
            }

            Provider.KITSU -> {
                AuthLaunch(
                    provider = Provider.KITSU,
                    flowType = AuthFlowType.CREDENTIAL_EXCHANGE,
                    message = "Sign in with your Kitsu email or username and password.",
                )
            }
        }
    }

    override suspend fun handleRedirect(uri: String): AppResult<ConnectedAccount> = appCall {
        val parsedUri = Uri.parse(uri)
        val host = parsedUri.host.orEmpty().lowercase()
        val provider = when {
            host.contains("anilist") -> Provider.ANILIST
            host.contains("mal") -> Provider.MYANIMELIST
            else -> oauthFlowStore.getPending()?.provider
                ?: throw ProviderException(AppError.Validation("redirect", "Unknown OAuth callback target: $uri"))
        }

        val errorParam = parsedUri.getQueryParameter("error")
        if (!errorParam.isNullOrBlank()) {
            oauthFlowStore.clear()
            throw ProviderException(AppError.Unauthorized(provider))
        }

        when (provider) {
            Provider.ANILIST -> {
                val pending = oauthFlowStore.getPending()
                val fragmentParams = parseFragment(parsedUri.fragment)
                val stateParam = parsedUri.getQueryParameter("state") ?: fragmentParams["state"]
                if (pending != null && pending.provider == Provider.ANILIST && stateParam != null && stateParam != pending.state) {
                    oauthFlowStore.clear()
                    throw ProviderException(AppError.Unauthorized(Provider.ANILIST))
                }
                val code = parsedUri.getQueryParameter("code")
                if (!code.isNullOrBlank() && ApiConfig.anilistClientSecret.isNotEmpty()) {
                    oauthFlowStore.clear()
                    val tokenResp = apiCall(Provider.ANILIST) {
                        oauthTokenApi.token(
                            url = ApiConfig.ANILIST_TOKEN_URL,
                            fields = formBody(
                                mapOf(
                                    "grant_type" to "authorization_code",
                                    "client_id" to ApiConfig.anilistClientId,
                                    "client_secret" to ApiConfig.anilistClientSecret,
                                    "redirect_uri" to ApiConfig.anilistRedirectUri,
                                    "code" to code,
                                ),
                            ),
                            headers = emptyMap(),
                        )
                    }
                    val accessToken = tokenResp.str("access_token")
                        ?: throw ProviderException(AppError.Parse(Provider.ANILIST, "Missing access_token"))
                    val expiresAt = tokenResp.long("expires_in")?.let { System.currentTimeMillis() + it * 1000L }
                    completeSignIn(
                        provider = Provider.ANILIST,
                        tokens = OAuthTokens(accessToken = accessToken, expiresAt = expiresAt),
                    )
                } else {
                    // AniList implicit grant returns token in URL fragment (#access_token=...&expires_in=...)
                    val accessToken = fragmentParams["access_token"]
                        ?: parsedUri.getQueryParameter("access_token")
                        ?: throw ProviderException(AppError.Unauthorized(Provider.ANILIST))
                    val expiresIn = (fragmentParams["expires_in"] ?: parsedUri.getQueryParameter("expires_in"))?.toLongOrNull()
                    val expiresAt = expiresIn?.let { System.currentTimeMillis() + it * 1000L }
                    oauthFlowStore.clear()
                    completeSignIn(
                        provider = Provider.ANILIST,
                        tokens = OAuthTokens(accessToken = accessToken, expiresAt = expiresAt),
                    )
                }
            }

            Provider.MYANIMELIST -> {
                val pending = oauthFlowStore.getPending()
                val state = parsedUri.getQueryParameter("state")
                if (pending == null || pending.provider != Provider.MYANIMELIST || pending.state != state) {
                    oauthFlowStore.clear()
                    throw ProviderException(AppError.Unauthorized(Provider.MYANIMELIST))
                }
                val code = parsedUri.getQueryParameter("code")
                    ?: throw ProviderException(AppError.Unauthorized(Provider.MYANIMELIST))
                val verifier = pending.codeVerifier
                    ?: throw ProviderException(AppError.Unauthorized(Provider.MYANIMELIST))
                oauthFlowStore.clear()

                val tokenResp = apiCall(Provider.MYANIMELIST) {
                    oauthTokenApi.token(
                        url = ApiConfig.MAL_TOKEN_URL,
                        fields = formBody(
                            mapOf(
                                "client_id" to ApiConfig.malClientId,
                                "grant_type" to "authorization_code",
                                "code" to code,
                                "redirect_uri" to ApiConfig.malRedirectUri,
                                "code_verifier" to verifier,
                            ),
                        ),
                        headers = emptyMap(),
                    )
                }
                val accessToken = tokenResp.str("access_token")
                    ?: throw ProviderException(AppError.Parse(Provider.MYANIMELIST, "Missing access_token"))
                val refreshToken = tokenResp.str("refresh_token")
                val expiresIn = tokenResp.long("expires_in")
                val expiresAt = expiresIn?.let { System.currentTimeMillis() + it * 1000L }
                completeSignIn(
                    provider = Provider.MYANIMELIST,
                    tokens = OAuthTokens(
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAt = expiresAt,
                    ),
                )
            }

            Provider.KITSU -> throw ProviderException(AppError.Validation("provider", "Kitsu does not use browser redirect"))
        }
    }

    override suspend fun signInWithPassword(
        provider: Provider,
        username: String,
        password: String,
    ): AppResult<ConnectedAccount> = appCall {
        if (provider != Provider.KITSU) {
            throw ProviderException(AppError.Validation("provider", "$provider does not support password login"))
        }
        if (username.isBlank() || password.isBlank()) {
            throw ProviderException(AppError.Validation("credentials", "Email/username and password are required."))
        }
        val fields = buildMap<String, String?> {
            put("grant_type", "password")
            put("username", username.trim())
            put("password", password)
            ApiConfig.kitsuClientId.takeIf { it.isNotEmpty() }?.let { put("client_id", it) }
            ApiConfig.kitsuClientSecret.takeIf { it.isNotEmpty() }?.let { put("client_secret", it) }
        }
        val tokenResp = apiCall(Provider.KITSU) {
            oauthTokenApi.token(
                url = ApiConfig.KITSU_TOKEN_URL,
                fields = formBody(fields),
                headers = emptyMap(),
            )
        }
        val accessToken = tokenResp.str("access_token")
            ?: throw ProviderException(AppError.Unauthorized(Provider.KITSU))
        val refreshToken = tokenResp.str("refresh_token")
        val expiresIn = tokenResp.long("expires_in")
        val expiresAt = expiresIn?.let { System.currentTimeMillis() + it * 1000L }
        completeSignIn(
            provider = Provider.KITSU,
            tokens = OAuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt,
            ),
        )
    }

    override suspend fun refreshAccount(provider: Provider): AppResult<ConnectedAccount> = appCall {
        val currentToken = getValidAccessToken(provider)
            ?: throw ProviderException(AppError.Unauthorized(provider))
        val source = remoteSources[provider]
            ?: throw ProviderException(AppError.Configuration(provider, "Missing remote source"))
        val remoteAccount = source.fetchCurrentAccount(currentToken)
        val existing = connectedAccountDao.get(provider)?.toDomain()
        val updated = ConnectedAccount(
            provider = provider,
            remoteUserId = remoteAccount.userId,
            username = remoteAccount.username,
            avatarUrl = remoteAccount.avatarUrl,
            tokenExpiresAt = existing?.tokenExpiresAt,
            connectedAt = existing?.connectedAt ?: System.currentTimeMillis(),
            scopes = existing?.scopes.orEmpty(),
        )
        connectedAccountDao.upsert(updated.toEntity())
        updated
    }

    override suspend fun disconnect(provider: Provider) {
        tokenVault.clear(provider)
        connectedAccountDao.delete(provider)
    }

    override suspend fun getAccessToken(provider: Provider): AppResult<String> = appCall {
        getValidAccessToken(provider)
            ?: throw ProviderException(AppError.Unauthorized(provider))
    }

    private suspend fun getValidAccessToken(provider: Provider): String? {
        val access = tokenVault.getAccessToken(provider)
        val account = connectedAccountDao.get(provider)
        if (access == null) {
            // Keystore decryption failed or token missing: clean up orphaned account row so UI reflects reality.
            if (account != null) {
                tokenVault.clear(provider)
                connectedAccountDao.delete(provider)
            }
            return null
        }
        val expiresAt = account?.tokenExpiresAt
        if (expiresAt != null && expiresAt - System.currentTimeMillis() < 60_000L) {
            return refreshMutex.withLock {
                val latestAccess = tokenVault.getAccessToken(provider)
                val latestExpiry = connectedAccountDao.get(provider)?.tokenExpiresAt
                if (latestAccess != null && latestExpiry != null && latestExpiry - System.currentTimeMillis() >= 60_000L) {
                    return@withLock latestAccess
                }
                val refresh = tokenVault.getRefreshToken(provider)
                if (!refresh.isNullOrBlank()) {
                    try {
                        refreshOAuthToken(provider, refresh)
                    } catch (e: ProviderException) {
                        if (e.error is AppError.Unauthorized) {
                            tokenVault.clear(provider)
                            connectedAccountDao.delete(provider)
                        }
                        throw e
                    }
                } else if (latestExpiry != null && latestExpiry <= System.currentTimeMillis()) {
                    null
                } else {
                    latestAccess
                }
            }
        }
        return access
    }

    private suspend fun refreshOAuthToken(provider: Provider, refreshToken: String): String {
        val url = when (provider) {
            Provider.MYANIMELIST -> ApiConfig.MAL_TOKEN_URL
            Provider.KITSU -> ApiConfig.KITSU_TOKEN_URL
            Provider.ANILIST -> throw ProviderException(AppError.Unauthorized(Provider.ANILIST))
        }
        val fields = buildMap<String, String?> {
            put("grant_type", "refresh_token")
            put("refresh_token", refreshToken)
            if (provider == Provider.MYANIMELIST) {
                put("client_id", ApiConfig.malClientId)
            } else if (provider == Provider.KITSU) {
                ApiConfig.kitsuClientId.takeIf { it.isNotEmpty() }?.let { put("client_id", it) }
                ApiConfig.kitsuClientSecret.takeIf { it.isNotEmpty() }?.let { put("client_secret", it) }
            }
        }
        val tokenResp = apiCall(provider) {
            oauthTokenApi.token(url = url, fields = formBody(fields), headers = emptyMap())
        }
        val newAccess = tokenResp.str("access_token")
            ?: throw ProviderException(AppError.Unauthorized(provider))
        val newRefresh = tokenResp.str("refresh_token") ?: refreshToken
        val expiresAt = tokenResp.long("expires_in")?.let { System.currentTimeMillis() + it * 1000L }
        tokenVault.saveTokens(
            provider,
            OAuthTokens(accessToken = newAccess, refreshToken = newRefresh, expiresAt = expiresAt),
        )
        connectedAccountDao.get(provider)?.let { existing ->
            connectedAccountDao.upsert(existing.copy(tokenExpiresAt = expiresAt))
        }
        return newAccess
    }

    private suspend fun completeSignIn(provider: Provider, tokens: OAuthTokens): ConnectedAccount {
        tokenVault.saveTokens(provider, tokens)
        val source = remoteSources[provider]
            ?: throw ProviderException(AppError.Configuration(provider, "Missing remote source"))
        val remote = source.fetchCurrentAccount(tokens.accessToken)
        val account = ConnectedAccount(
            provider = provider,
            remoteUserId = remote.userId,
            username = remote.username,
            avatarUrl = remote.avatarUrl,
            tokenExpiresAt = tokens.expiresAt,
            connectedAt = System.currentTimeMillis(),
            scopes = tokens.scopes,
        )
        connectedAccountDao.upsert(account.toEntity())
        return account
    }

    private fun parseFragment(fragment: String?): Map<String, String> {
        if (fragment.isNullOrBlank()) return emptyMap()
        return fragment.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else Uri.decode(pair.substring(0, idx)) to Uri.decode(pair.substring(idx + 1))
        }.toMap()
    }

    private fun randomToken(byteLength: Int): String {
        val bytes = ByteArray(byteLength)
        secureRandom.nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            .take(byteLength.coerceAtLeast(43))
    }

    companion object {
        private const val TAG = "AuthRepository"
    }
}
