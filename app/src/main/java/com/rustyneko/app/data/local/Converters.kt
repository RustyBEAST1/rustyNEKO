package com.rustyneko.app.data.local

import androidx.room.TypeConverter
import com.rustyneko.app.domain.artwork.ArtworkKind
import com.rustyneko.app.domain.model.AiringStatus
import com.rustyneko.app.domain.model.AnimeFormat
import com.rustyneko.app.domain.model.AnimeSeason
import com.rustyneko.app.domain.model.ConflictPolicy
import com.rustyneko.app.domain.model.ConflictResolution
import com.rustyneko.app.domain.model.Provider
import com.rustyneko.app.domain.model.SyncConflictReason
import com.rustyneko.app.domain.model.SyncRunStatus
import com.rustyneko.app.domain.model.SyncTrigger
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.TrackingStatus
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** Room stores enums and lists as predictable text so migrations can inspect and transform them. */
class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun providerToString(value: Provider?): String? = value?.name
    @TypeConverter fun stringToProvider(value: String?): Provider? = value?.let { runCatching { Provider.valueOf(it) }.getOrNull() }

    @TypeConverter fun providersToString(value: Set<Provider>): String = value.joinToString(",") { it.name }
    @TypeConverter fun stringToProviders(value: String?): Set<Provider> =
        value?.split(',')?.mapNotNull { runCatching { Provider.valueOf(it.trim()) }.getOrNull() }?.toSet() ?: emptySet()

    @TypeConverter fun providerListToString(value: List<Provider>): String = value.joinToString(",") { it.name }
    @TypeConverter fun stringToProviderList(value: String?): List<Provider> =
        value?.split(',')?.mapNotNull { runCatching { Provider.valueOf(it.trim()) }.getOrNull() } ?: emptyList()

    @TypeConverter fun providerMapToString(value: Map<Provider, String>): String =
        json.encodeToString(MapSerializer(String.serializer(), String.serializer()), value.mapKeys { it.key.name })
    @TypeConverter fun stringToProviderMap(value: String?): Map<Provider, String> {
        if (value.isNullOrBlank()) return emptyMap()
        val decoded = runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), value)
        }.getOrDefault(emptyMap())
        return decoded.mapNotNull { (key, id) -> runCatching { Provider.valueOf(key) }.getOrNull()?.let { it to id } }.toMap()
    }

    @TypeConverter fun stringListToString(value: List<String>): String =
        json.encodeToString(ListSerializer(String.serializer()), value)
    @TypeConverter fun stringToStringList(value: String?): List<String> =
        if (value.isNullOrBlank()) emptyList() else runCatching {
            json.decodeFromString(ListSerializer(String.serializer()), value)
        }.getOrDefault(emptyList())

    @TypeConverter fun localDateToLong(value: LocalDate?): Long? = value?.toEpochDay()
    @TypeConverter fun longToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter fun trackingStatusToString(value: TrackingStatus?): String? = value?.name
    @TypeConverter fun stringToTrackingStatus(value: String?): TrackingStatus? =
        value?.let { runCatching { TrackingStatus.valueOf(it) }.getOrNull() }

    @TypeConverter fun formatToString(value: AnimeFormat?): String? = value?.name
    @TypeConverter fun stringToFormat(value: String?): AnimeFormat? = value?.let { runCatching { AnimeFormat.valueOf(it) }.getOrNull() }

    @TypeConverter fun seasonToString(value: AnimeSeason?): String? = value?.name
    @TypeConverter fun stringToSeason(value: String?): AnimeSeason? = value?.let { runCatching { AnimeSeason.valueOf(it) }.getOrNull() }

    @TypeConverter fun airingToString(value: AiringStatus?): String? = value?.name
    @TypeConverter fun stringToAiring(value: String?): AiringStatus? = value?.let { runCatching { AiringStatus.valueOf(it) }.getOrNull() }

    @TypeConverter fun syncTriggerToString(value: SyncTrigger?): String? = value?.name
    @TypeConverter fun stringToSyncTrigger(value: String?): SyncTrigger? = value?.let { runCatching { SyncTrigger.valueOf(it) }.getOrNull() }

    @TypeConverter fun syncStatusToString(value: SyncRunStatus?): String? = value?.name
    @TypeConverter fun stringToSyncStatus(value: String?): SyncRunStatus? = value?.let { runCatching { SyncRunStatus.valueOf(it) }.getOrNull() }

    @TypeConverter fun conflictReasonToString(value: SyncConflictReason?): String? = value?.name
    @TypeConverter fun stringToConflictReason(value: String?): SyncConflictReason? = value?.let { runCatching { SyncConflictReason.valueOf(it) }.getOrNull() }

    @TypeConverter fun resolutionToString(value: ConflictResolution?): String? = value?.name
    @TypeConverter fun stringToResolution(value: String?): ConflictResolution? = value?.let { runCatching { ConflictResolution.valueOf(it) }.getOrNull() }

    @TypeConverter fun artworkKindToString(value: ArtworkKind?): String? = value?.name
    @TypeConverter fun stringToArtworkKind(value: String?): ArtworkKind? = value?.let { runCatching { ArtworkKind.valueOf(it) }.getOrNull() }

    @TypeConverter fun conflictPolicyToString(value: ConflictPolicy?): String? = value?.name
    @TypeConverter fun stringToConflictPolicy(value: String?): ConflictPolicy? = value?.let { runCatching { ConflictPolicy.valueOf(it) }.getOrNull() }

    @TypeConverter fun themeModeToString(value: ThemeMode?): String? = value?.name
    @TypeConverter fun stringToThemeMode(value: String?): ThemeMode? = value?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
}