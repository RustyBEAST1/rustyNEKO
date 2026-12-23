package com.rustyneko.app.domain.repository

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.domain.model.AiringScheduleItem
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.AnimeExtras
import com.rustyneko.app.domain.model.AnimePage
import com.rustyneko.app.domain.model.AnimeRelation
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.StaffProfile
import kotlinx.coroutines.flow.Flow

interface AnimeRepository {
    fun observeAnime(animeId: Long): Flow<Anime?>
    suspend fun getAnime(animeId: Long): Anime?
    suspend fun findLocalByProviderId(provider: Provider, remoteId: String): Anime?

    suspend fun search(query: String, provider: Provider, page: Int = 1, perPage: Int = 20): AppResult<AnimePage>
    suspend fun details(provider: Provider, remoteId: String): AppResult<Anime>
    /** Refreshes a cached anime from its source provider, preserving its local ID and tracking entries. */
    suspend fun refreshAnime(animeId: Long): AppResult<Anime>
    suspend fun getRelatedAnime(animeId: Long): AppResult<List<AnimeRelation>>
    suspend fun getAnimeExtras(animeId: Long): AppResult<AnimeExtras>
    suspend fun getStaffProfile(staffId: Int): AppResult<StaffProfile?>
    suspend fun getAiringSchedule(startEpochSec: Long, endEpochSec: Long, forceRefresh: Boolean = false): AppResult<List<AiringScheduleItem>>
    suspend fun ensureLocalAnime(anime: Anime): AppResult<Anime>
    suspend fun trending(provider: Provider, page: Int = 1, perPage: Int = 20): AppResult<AnimePage>
    suspend fun popular(provider: Provider, page: Int = 1, perPage: Int = 20): AppResult<AnimePage>
    suspend fun seasonal(
        provider: Provider,
        year: Int,
        season: AnimeSeason,
        page: Int = 1,
        perPage: Int = 20,
    ): AppResult<AnimePage>
    suspend fun genres(provider: Provider): AppResult<List<String>>
    suspend fun tags(provider: Provider): AppResult<List<String>>
}

/** A provider-specific catalog client. Implementations translate DTOs into unified [Anime] models. */
interface ProviderDataSource {
    val provider: Provider
    suspend fun search(query: String, page: Int, perPage: Int): AnimePage
    suspend fun details(remoteId: String): Anime
    suspend fun relatedAnime(remoteId: String): List<AnimeRelation> = emptyList()
    suspend fun animeExtras(anilistId: Int?, malId: Int?): AnimeExtras = AnimeExtras()
    suspend fun staffProfile(staffId: Int): StaffProfile? = null
    suspend fun airingSchedule(startEpochSec: Long, endEpochSec: Long): List<AiringScheduleItem> = emptyList()
    suspend fun trending(page: Int, perPage: Int): AnimePage
    suspend fun popular(page: Int, perPage: Int): AnimePage
    suspend fun seasonal(year: Int, season: AnimeSeason, page: Int, perPage: Int): AnimePage
    suspend fun genres(): List<String>
    suspend fun tags(): List<String>
}