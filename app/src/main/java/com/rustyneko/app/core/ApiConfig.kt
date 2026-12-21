package com.rustyneko.app.core

import com.rustyneko.app.BuildConfig

/**
 * Single source of truth for API base URLs and local credential configuration.
 * Credentials are injected via BuildConfig from local.properties, secrets.properties,
 * gradle.properties, or environment variables (never hardcoded or logged).
 */
object ApiConfig {
    const val ANILIST_GRAPHQL_BASE_URL = "https://graphql.anilist.co/"
    const val ANILIST_AUTH_URL = "https://anilist.co/api/v2/oauth/authorize"
    const val ANILIST_TOKEN_URL = "https://anilist.co/api/v2/oauth/token"

    const val MAL_API_BASE_URL = "https://api.myanimelist.net/"
    const val MAL_AUTH_URL = "https://myanimelist.net/v1/oauth2/authorize"
    const val MAL_TOKEN_URL = "https://myanimelist.net/v1/oauth2/token"

    const val KITSU_BASE_URL = "https://kitsu.io/"
    const val KITSU_TOKEN_URL = "https://kitsu.io/api/oauth/token"

    const val BETTERPOSTER_BASE_URL =
        "https://btttr.cc/RYxBCoAgFETvMmu7gFeJFh8VCTRFf4sQ7x5q5u7NzGMKFDG5YDPkDkdsMm8eYmKGAAdNTy8HrY4goII_L9vnD_PCJnAyl57KH5oUQ7wdpT5MHucRh4A3TJCl1hc/"
    const val BETTERPOSTER_POSTER_PREFIX = "https://btttr.cc/poster-qa/imdb/poster-default/"
    const val CINEMETA_BASE_URL = "https://v3-cinemeta.strem.io/"

    val anilistClientId: String get() = BuildConfig.ANILIST_CLIENT_ID.trim()
    val anilistClientSecret: String get() = BuildConfig.ANILIST_CLIENT_SECRET.trim()
    val anilistRedirectUri: String get() = BuildConfig.ANILIST_REDIRECT_URI.trim()

    val malClientId: String get() = BuildConfig.MAL_CLIENT_ID.trim()
    val malRedirectUri: String get() = BuildConfig.MAL_REDIRECT_URI.trim()

    val kitsuClientId: String get() = BuildConfig.KITSU_CLIENT_ID.trim()
    val kitsuClientSecret: String get() = BuildConfig.KITSU_CLIENT_SECRET.trim()

    val isAniListConfigured: Boolean get() = anilistClientId.isNotEmpty()
    val isMalConfigured: Boolean get() = malClientId.isNotEmpty()
}
