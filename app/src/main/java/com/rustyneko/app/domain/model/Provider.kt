package com.rustyneko.app.domain.model

enum class Provider(val displayName: String, val key: String) {
    ANILIST("AniList", "anilist"),
    MYANIMELIST("MyAnimeList", "myanimelist"),
    KITSU("Kitsu", "kitsu");

    companion object {
        fun fromKey(key: String): Provider? = entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

/** Authentication mechanisms the live provider actually supports. */
enum class AuthSupport {
    OAUTH_IMPLICIT,
    OAUTH_PKCE,
    OAUTH_PASSWORD,
    NONE,
}

data class ProviderCapabilities(
    val provider: Provider,
    val authSupport: AuthSupport,
    val supportsAnimeCatalog: Boolean = true,
    val supportsTrending: Boolean = true,
    val supportsPopular: Boolean = true,
    val supportsSeasonal: Boolean = true,
    val supportsFavouritesSync: Boolean,
    val supportsNotesSync: Boolean = true,
    val supportsStartDateSync: Boolean = true,
    val supportsFinishDateSync: Boolean = true,
    val supportsRatingSync: Boolean = true,
    val supportsDelete: Boolean = true,
    val ratingStep: Double = 0.1,
) {
    val supportsListSync: Boolean get() = authSupport != AuthSupport.NONE
    val supportsFavouritesWrite: Boolean get() = supportsFavouritesSync
}

object ProviderCapabilitiesRegistry {
    private val map = mapOf(
        Provider.ANILIST to ProviderCapabilities(
            provider = Provider.ANILIST,
            authSupport = AuthSupport.OAUTH_IMPLICIT,
            supportsFavouritesSync = true,
            ratingStep = 0.1,
        ),
        Provider.MYANIMELIST to ProviderCapabilities(
            provider = Provider.MYANIMELIST,
            authSupport = AuthSupport.OAUTH_PKCE,
            // MAL has no favourites endpoint and its list score is an integer 1..10.
            supportsFavouritesSync = false,
            ratingStep = 1.0,
        ),
        Provider.KITSU to ProviderCapabilities(
            provider = Provider.KITSU,
            authSupport = AuthSupport.OAUTH_PASSWORD,
            // Kitsu library entries expose ratings, dates and notes, but no favourites flag.
            supportsFavouritesSync = false,
            ratingStep = 0.5,
        ),
    )

    fun of(provider: Provider): ProviderCapabilities = map.getValue(provider)
}

data class ConnectedAccount(
    val provider: Provider,
    val remoteUserId: String,
    val username: String,
    val avatarUrl: String? = null,
    val tokenExpiresAt: Long? = null,
    val connectedAt: Long,
    val scopes: List<String> = emptyList(),
)

data class RemoteAccount(
    val userId: String,
    val username: String,
    val avatarUrl: String? = null,
)

enum class AuthFlowType {
    /** Open [AuthLaunch.authorizationUrl] in a Custom Tab and forward the redirect URI to the app. */
    BROWSER_REDIRECT,
    /** Kitsu has no public authorization-code flow; the UI collects credentials once and passes them to the ViewModel. */
    CREDENTIAL_EXCHANGE,
}

data class AuthLaunch(
    val provider: Provider,
    val flowType: AuthFlowType,
    val authorizationUrl: String? = null,
    val message: String? = null,
)