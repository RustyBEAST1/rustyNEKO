package com.rustyneko.app.data.local.mapper

import com.rustyneko.app.data.artwork.BetterPosterUrl
import com.rustyneko.app.data.local.entity.AnimeEntity
import com.rustyneko.app.data.local.entity.CachedArtworkEntity
import com.rustyneko.app.data.local.entity.ConnectedAccountEntity
import com.rustyneko.app.data.local.entity.EpisodeProgressEntity
import com.rustyneko.app.data.local.entity.LibraryEntryEntity
import com.rustyneko.app.data.local.entity.LibraryEntryWithAnime
import com.rustyneko.app.data.local.entity.LibraryTombstoneEntity
import com.rustyneko.app.data.local.entity.SyncBaselineEntity
import com.rustyneko.app.data.local.entity.SyncConflictEntity
import com.rustyneko.app.data.local.entity.SyncHistoryEntity
import com.rustyneko.app.data.local.entity.UserPreferencesEntity
import com.rustyneko.app.domain.artwork.ArtworkSelection
import com.rustyneko.app.domain.model.Anime
import com.rustyneko.app.domain.model.ConnectedAccount
import com.rustyneko.app.domain.model.EpisodeProgress
import com.rustyneko.app.domain.model.LibraryEntry
import com.rustyneko.app.domain.model.LibraryItem
import com.rustyneko.app.domain.model.LibraryTombstone
import com.rustyneko.app.domain.model.SyncBaseline
import com.rustyneko.app.domain.model.SyncConflict
import com.rustyneko.app.domain.model.SyncRecord
import com.rustyneko.app.domain.model.TrackState
import com.rustyneko.app.domain.model.UserPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

fun AnimeEntity.toDomain(): Anime = Anime(
    id = id,
    anilistId = anilistId,
    malId = malId,
    kitsuId = kitsuId,
    imdbId = imdbId,
    title = title,
    englishTitle = englishTitle,
    japaneseTitle = japaneseTitle,
    alternativeTitles = alternativeTitles,
    synopsis = synopsis,
    genres = genres,
    tags = tags,
    format = format,
    releaseYear = releaseYear,
    season = season,
    episodeCount = episodeCount,
    airingStatus = airingStatus,
    studios = studios,
    averageRating = averageRating,
    coverImage = BetterPosterUrl.sanitized(coverImage),
    posterImage = BetterPosterUrl.sanitized(posterImage) ?: BetterPosterUrl.forImdb(imdbId),
    bannerImage = BetterPosterUrl.sanitized(bannerImage),
    sourceProvider = sourceProvider,
    siteUrl = siteUrl,
    updatedAt = updatedAt,
)

fun Anime.toEntity(): AnimeEntity = AnimeEntity(
    id = id,
    anilistId = anilistId,
    malId = malId,
    kitsuId = kitsuId,
    imdbId = imdbId,
    title = title,
    englishTitle = englishTitle,
    japaneseTitle = japaneseTitle,
    alternativeTitles = alternativeTitles,
    synopsis = synopsis,
    genres = genres,
    tags = tags,
    format = format,
    releaseYear = releaseYear,
    season = season,
    episodeCount = episodeCount,
    airingStatus = airingStatus,
    studios = studios,
    averageRating = averageRating,
    coverImage = BetterPosterUrl.sanitized(coverImage),
    posterImage = BetterPosterUrl.sanitized(posterImage) ?: BetterPosterUrl.forImdb(imdbId),
    bannerImage = BetterPosterUrl.sanitized(bannerImage),
    sourceProvider = sourceProvider,
    siteUrl = siteUrl,
    updatedAt = updatedAt,
)

fun LibraryEntryEntity.toDomain(): LibraryEntry = LibraryEntry(
    id = id,
    animeId = animeId,
    status = status,
    currentEpisode = currentEpisode,
    totalEpisodes = totalEpisodes,
    personalRating = personalRating,
    isFavourite = isFavourite,
    startDate = startDate,
    finishDate = finishDate,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    dirtyProviders = dirtyProviders,
    lastModifiedProvider = lastModifiedProvider,
)

fun LibraryEntry.toEntity(): LibraryEntryEntity = LibraryEntryEntity(
    id = id,
    animeId = animeId,
    status = status,
    currentEpisode = currentEpisode,
    totalEpisodes = totalEpisodes,
    personalRating = personalRating,
    isFavourite = isFavourite,
    startDate = startDate,
    finishDate = finishDate,
    notes = notes,
    createdAt = createdAt,
    updatedAt = updatedAt,
    dirtyProviders = dirtyProviders,
    lastModifiedProvider = lastModifiedProvider,
)

fun LibraryEntryWithAnime.toDomain(): LibraryItem {
    val domainAnime = anime.toDomain()
    return LibraryItem(
        entry = entry.toDomain(),
        anime = domainAnime,
        primaryArtwork = BetterPosterUrl.sanitized(domainAnime.posterImage),
        bannerArtwork = null,
    )
}

fun EpisodeProgressEntity.toDomain(): EpisodeProgress = EpisodeProgress(id, animeId, episodeNumber, watchedAt)

fun ConnectedAccountEntity.toDomain(): ConnectedAccount = ConnectedAccount(
    provider = provider,
    remoteUserId = remoteUserId,
    username = username,
    avatarUrl = avatarUrl,
    tokenExpiresAt = tokenExpiresAt,
    connectedAt = connectedAt,
    scopes = scopes,
)

fun ConnectedAccount.toEntity(): ConnectedAccountEntity = ConnectedAccountEntity(
    provider = provider,
    remoteUserId = remoteUserId,
    username = username,
    avatarUrl = avatarUrl,
    tokenExpiresAt = tokenExpiresAt,
    connectedAt = connectedAt,
    scopes = scopes,
)

fun UserPreferencesEntity.toDomain(): UserPreferences = UserPreferences(
    defaultCatalogProvider = defaultCatalogProvider,
    defaultLibraryProvider = defaultLibraryProvider,
    conflictPolicy = conflictPolicy,
    providerPriority = providerPriority,
    autoSyncOnConnect = autoSyncOnConnect,
    themeMode = themeMode,
    highQualityArtworkOnly = highQualityArtworkOnly,
    updatedAt = updatedAt,
)

fun UserPreferences.toEntity(): UserPreferencesEntity = UserPreferencesEntity(
    id = 1,
    defaultCatalogProvider = defaultCatalogProvider,
    defaultLibraryProvider = defaultLibraryProvider,
    conflictPolicy = conflictPolicy,
    providerPriority = providerPriority,
    autoSyncOnConnect = autoSyncOnConnect,
    themeMode = themeMode,
    highQualityArtworkOnly = highQualityArtworkOnly,
    updatedAt = updatedAt,
)

fun SyncHistoryEntity.toDomain(): SyncRecord = SyncRecord(
    id = id,
    provider = provider,
    trigger = trigger,
    status = status,
    startedAt = startedAt,
    finishedAt = finishedAt,
    importedCount = importedCount,
    pulledCount = pulledCount,
    pushedCount = pushedCount,
    deletedCount = deletedCount,
    conflictCount = conflictCount,
    skippedCount = skippedCount,
    failedCount = failedCount,
    message = message,
)

fun SyncRecord.toEntity(): SyncHistoryEntity = SyncHistoryEntity(
    id = id,
    provider = provider,
    trigger = trigger,
    status = status,
    startedAt = startedAt,
    finishedAt = finishedAt,
    importedCount = importedCount,
    pulledCount = pulledCount,
    pushedCount = pushedCount,
    deletedCount = deletedCount,
    conflictCount = conflictCount,
    skippedCount = skippedCount,
    failedCount = failedCount,
    message = message,
)

fun SyncBaselineEntity.toDomain(): SyncBaseline = SyncBaseline(provider, animeId, remoteEntryId, fingerprint, syncedAt)

fun SyncBaseline.toEntity(): SyncBaselineEntity = SyncBaselineEntity(provider, animeId, remoteEntryId, fingerprint, syncedAt)

fun LibraryTombstoneEntity.toDomain(): LibraryTombstone = LibraryTombstone(animeId, dirtyProviders, deletedAt)

fun LibraryTombstone.toEntity(): LibraryTombstoneEntity = LibraryTombstoneEntity(animeId, dirtyProviders, deletedAt)

fun CachedArtworkEntity.toSelection(): ArtworkSelection = ArtworkSelection(
    url = url,
    kind = kind,
    source = provider,
    width = width,
    height = height,
    aspectRatio = aspectRatio,
    score = qualityScore,
    isLowResolutionFallback = isLowResolution,
)

fun ArtworkSelection.toEntity(
    animeId: Long,
    selected: Boolean,
    verified: Boolean,
    now: Long,
): CachedArtworkEntity = CachedArtworkEntity(
    animeId = animeId,
    provider = source,
    kind = kind,
    url = url,
    width = width,
    height = height,
    aspectRatio = aspectRatio,
    qualityScore = score,
    isLowResolution = isLowResolutionFallback,
    isVerified = verified,
    isSelected = selected,
    lastCheckedAt = now,
)

@Serializable
private data class TrackStatePayload(
    val status: String,
    val progress: Int,
    val rating: Double? = null,
    val isFavourite: Boolean = false,
    val startDate: String? = null,
    val finishDate: String? = null,
    val notes: String = "",
)

private val payloadJson = Json { ignoreUnknownKeys = true }

fun TrackState.toPayloadJson(): String = payloadJson.encodeToString(
    TrackStatePayload(
        status = status.name,
        progress = progress,
        rating = rating,
        isFavourite = isFavourite,
        startDate = startDate?.toString(),
        finishDate = finishDate?.toString(),
        notes = notes,
    ),
)

fun decodeTrackState(payload: String?): TrackState? {
    if (payload.isNullOrBlank()) return null
    val dto = runCatching { payloadJson.decodeFromString<TrackStatePayload>(payload) }.getOrNull() ?: return null
    return TrackState(
        status = runCatching { com.rustyneko.app.domain.model.TrackingStatus.valueOf(dto.status) }.getOrDefault(com.rustyneko.app.domain.model.TrackingStatus.PLANNING),
        progress = dto.progress.coerceAtLeast(0),
        rating = dto.rating,
        isFavourite = dto.isFavourite,
        startDate = dto.startDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        finishDate = dto.finishDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        notes = dto.notes,
    )
}

fun SyncConflictEntity.toDomain(): SyncConflict = SyncConflict(
    id = id,
    provider = provider,
    animeId = animeId,
    animeTitle = animeTitle,
    remoteAnimeId = remoteAnimeId,
    remoteEntryId = remoteEntryId,
    reason = reason,
    localExists = localExists,
    remoteExists = remoteExists,
    localSnapshot = decodeTrackState(localPayload),
    remoteSnapshot = decodeTrackState(remotePayload),
    conflictingFields = conflictingFields,
    detectedAt = detectedAt,
    resolvedAt = resolvedAt,
    resolution = resolution,
)