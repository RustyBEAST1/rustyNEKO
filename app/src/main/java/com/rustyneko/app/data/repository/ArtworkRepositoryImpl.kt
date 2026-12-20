package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.local.dao.AnimeDao
import com.rustyneko.app.data.local.dao.CachedArtworkDao
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.data.local.mapper.toSelection
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.artwork.ArtworkResolver
import com.rustyneko.app.domain.artwork.ResolvedArtwork
import com.rustyneko.app.domain.repository.ArtworkRepository
import com.rustyneko.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ArtworkRepositoryImpl @Inject constructor(
    private val animeDao: AnimeDao,
    private val cachedArtworkDao: CachedArtworkDao,
    private val preferencesRepository: PreferencesRepository,
    private val resolver: ArtworkResolver,
) : ArtworkRepository {

    override suspend fun resolve(animeId: Long, forceRefresh: Boolean): AppResult<ResolvedArtwork> = appCall {
        if (!forceRefresh) {
            val cached = cachedArtworkDao.getForAnime(animeId)
            if (cached.isNotEmpty()) {
                val poster = cached.firstOrNull { it.kind == ArtworkKind.POSTER && it.isSelected }?.toSelection()
                val banner = cached.firstOrNull { it.kind == ArtworkKind.BANNER && it.isSelected }?.toSelection()
                val alts = cached.filter { it.kind == ArtworkKind.ALTERNATIVE }.map { it.toSelection() }
                if (poster != null || banner != null) {
                    return@appCall ResolvedArtwork(
                        animeId = animeId,
                        poster = poster,
                        banner = banner,
                        alternatives = alts,
                        resolvedAt = cached.maxOfOrNull { it.lastCheckedAt } ?: 0L,
                    )
                }
            }
        }

        val anime = animeDao.getById(animeId)?.toDomain()
            ?: throw ProviderException(AppError.NotFound(detail = "Anime $animeId not found for artwork"))
        val prefs = preferencesRepository.get()
        val now = System.currentTimeMillis()
        val resolved = resolver.resolve(
            anime = anime,
            highQualityOnly = prefs.highQualityArtworkOnly,
            providerPriority = prefs.providerPriority,
            now = now,
        )

        val entities = buildList {
            resolved.poster?.let { add(it.toEntity(animeId, selected = true, verified = false, now = now)) }
            resolved.banner?.let { add(it.toEntity(animeId, selected = true, verified = false, now = now)) }
            resolved.alternatives.forEach { add(it.toEntity(animeId, selected = false, verified = false, now = now)) }
        }
        cachedArtworkDao.deleteForAnime(animeId)
        if (entities.isNotEmpty()) {
            cachedArtworkDao.upsertAll(entities)
        }
        resolved
    }

    override fun observeArtwork(animeId: Long): Flow<ResolvedArtwork?> =
        cachedArtworkDao.observeForAnime(animeId).map { entries ->
            if (entries.isEmpty()) return@map null
            val poster = entries.firstOrNull { it.kind == ArtworkKind.POSTER && it.isSelected }?.toSelection()
            val banner = entries.firstOrNull { it.kind == ArtworkKind.BANNER && it.isSelected }?.toSelection()
            val alts = entries.filter { it.kind == ArtworkKind.ALTERNATIVE }.map { it.toSelection() }
            ResolvedArtwork(
                animeId = animeId,
                poster = poster,
                banner = banner,
                alternatives = alts,
                resolvedAt = entries.maxOfOrNull { it.lastCheckedAt } ?: 0L,
            )
        }

    override suspend fun invalidate(animeId: Long) {
        cachedArtworkDao.deleteForAnime(animeId)
    }
}
