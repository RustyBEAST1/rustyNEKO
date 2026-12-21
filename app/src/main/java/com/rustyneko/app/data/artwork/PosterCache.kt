package com.rustyneko.app.data.artwork

import com.rustyneko.app.data.local.dao.AnimeDao
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PosterCache @Inject constructor(
    private val animeDao: AnimeDao,
) {
    private data class Entry(val resolution: PosterResolution)

    private val byAnimeId = ConcurrentHashMap<Long, Entry>()
    private val byExternalKey = ConcurrentHashMap<String, String>()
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

    fun invalidate(animeId: Long) {
        byAnimeId.remove(animeId)
    }
}
