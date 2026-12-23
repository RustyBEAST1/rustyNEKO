package com.rustyneko.app.data.artwork

import com.rustyneko.app.data.local.dao.AnimeDao
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosterCache @Inject constructor(
    private val animeDao: AnimeDao,
) {
    private data class Entry(val resolution: PosterResolution)

    private val byAnimeId = Collections.synchronizedMap(
        object : LinkedHashMap<Long, Entry>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry>?): Boolean =
                size > MAX_POSTER_CACHE_ENTRIES
        },
    )
    private val byExternalKey = Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > MAX_KEY_CACHE_ENTRIES
        },
    )
    private val negativeKeys = Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(256, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
                size > MAX_KEY_CACHE_ENTRIES
        },
    )
    private val failedBetterPosterUrls = ConcurrentHashMap.newKeySet<String>()

    fun getCached(animeId: Long): PosterResolution? =
        if (animeId > 0L) byAnimeId[animeId]?.resolution else null

    fun putCached(resolution: PosterResolution) {
        if (resolution.animeId > 0L) {
            byAnimeId[resolution.animeId] = Entry(resolution)
        }
    }

    fun isUrlMarkedFailed(url: String?): Boolean =
        url != null && failedBetterPosterUrls.contains(url)

    fun markUrlFailed(url: String?) {
        if (url != null) {
            failedBetterPosterUrls.add(url)
        }
    }

    fun getImdbByKey(key: String): String? = byExternalKey[key]

    fun putImdbByKey(key: String, imdbId: String) {
        if (BetterPosterUrl.isValidImdbId(imdbId)) {
            byExternalKey[key] = imdbId
        }
    }

    suspend fun getPersistedImdbId(animeId: Long): String? {
        if (animeId <= 0L) return null
        return animeDao.getById(animeId)?.imdbId?.takeIf(BetterPosterUrl::isValidImdbId)
    }

    suspend fun persistImdbId(animeId: Long, imdbId: String) {
        if (animeId <= 0L || !BetterPosterUrl.isValidImdbId(imdbId)) return
        animeDao.updateImdbId(animeId, imdbId)
    }

    fun isNegativelyCached(key: String): Boolean {
        val ts = negativeKeys[key] ?: return false
        if (System.currentTimeMillis() - ts > NEGATIVE_TTL_MS) {
            negativeKeys.remove(key)
            return false
        }
        return true
    }

    fun markUnresolved(key: String) {
        negativeKeys[key] = System.currentTimeMillis()
    }

    fun invalidate(animeId: Long) {
        byAnimeId.remove(animeId)
    }

    companion object {
        private const val MAX_POSTER_CACHE_ENTRIES = 500
        private const val MAX_KEY_CACHE_ENTRIES = 1000
        private const val NEGATIVE_TTL_MS = 15L * 60L * 1000L
    }
}
