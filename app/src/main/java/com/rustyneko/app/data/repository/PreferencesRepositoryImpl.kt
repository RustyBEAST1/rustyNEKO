package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.datastore.KeyValueStore
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.domain.model.AppearanceSettings
import com.rustyneko.app.domain.model.ExtendedThemeMode
import com.rustyneko.app.domain.model.ThemeMode
import com.rustyneko.app.domain.model.UserPreferences
import com.rustyneko.app.domain.repository.PreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PreferencesRepositoryImpl @Inject constructor(
    private val dao: UserPreferencesDao,
    private val keyValueStore: KeyValueStore,
) : PreferencesRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val appearanceFlow = MutableStateFlow(AppearanceSettings())
    private val previousAppearanceFlow = MutableStateFlow<AppearanceSettings?>(null)
    private val searchHistoryFlow = MutableStateFlow<List<String>>(emptyList())
    private val showTrailersFlow = MutableStateFlow(true)
    private val autoBackupEnabledFlow = MutableStateFlow(false)
    private val userProfileFlow = MutableStateFlow(UserProfile())
    private val dismissedRecommendationsFlow = MutableStateFlow<Set<Long>>(emptySet())
    private val extrasMutex = Mutex()
    @Volatile
    private var extrasLoaded = false

    override val preferences: Flow<UserPreferences> =
        dao.observe().map { it?.toDomain() ?: UserPreferences() }

    fun observeAppearance(): StateFlow<AppearanceSettings> = appearanceFlow.asStateFlow()

    fun observePreviousAppearance(): StateFlow<AppearanceSettings?> = previousAppearanceFlow.asStateFlow()

    fun observeSearchHistory(): Flow<List<String>> = searchHistoryFlow.asStateFlow()

    fun observeShowTrailers(): StateFlow<Boolean> = showTrailersFlow.asStateFlow()

    fun observeAutoBackupEnabled(): StateFlow<Boolean> = autoBackupEnabledFlow.asStateFlow()

    fun observeUserProfile(): StateFlow<UserProfile> = userProfileFlow.asStateFlow()

    fun observeDismissedRecommendations(): StateFlow<Set<Long>> = dismissedRecommendationsFlow.asStateFlow()

    suspend fun loadExtras() {
        if (extrasLoaded) return
        extrasMutex.withLock {
            if (extrasLoaded) return@withLock
            try {
                val rawAppearance = keyValueStore.get(KEY_APPEARANCE_SETTINGS)
                if (!rawAppearance.isNullOrBlank()) {
                    runCatching { json.decodeFromString<AppearanceSettings>(rawAppearance) }
                        .getOrNull()
                        ?.let { appearanceFlow.value = it }
                }
                val rawPrev = keyValueStore.get(KEY_PREVIOUS_APPEARANCE)
                if (!rawPrev.isNullOrBlank()) {
                    previousAppearanceFlow.value = runCatching {
                        json.decodeFromString<AppearanceSettings>(rawPrev)
                    }.getOrNull()
                }
                val rawHistory = keyValueStore.get(KEY_SEARCH_HISTORY)
                if (!rawHistory.isNullOrBlank()) {
                    searchHistoryFlow.value = runCatching {
                        json.decodeFromString<List<String>>(rawHistory)
                    }.getOrDefault(emptyList())
                }
                val rawTrailers = keyValueStore.get(KEY_SHOW_TRAILERS)
                if (!rawTrailers.isNullOrBlank()) {
                    showTrailersFlow.value = rawTrailers.toBooleanStrictOrNull() ?: true
                }
                val rawAutoBackup = keyValueStore.get(KEY_AUTO_BACKUP_ENABLED)
                if (!rawAutoBackup.isNullOrBlank()) {
                    autoBackupEnabledFlow.value = rawAutoBackup.toBooleanStrictOrNull() ?: false
                }
                val rawProfile = keyValueStore.get(KEY_USER_PROFILE)
                if (!rawProfile.isNullOrBlank()) {
                    runCatching { json.decodeFromString<UserProfile>(rawProfile) }
                        .getOrNull()
                        ?.let { userProfileFlow.value = it }
                }
                val rawDismissed = keyValueStore.get(KEY_DISMISSED_RECS)
                if (!rawDismissed.isNullOrBlank()) {
                    dismissedRecommendationsFlow.value = runCatching {
                        json.decodeFromString<Set<Long>>(rawDismissed)
                    }.getOrDefault(emptySet())
                }
            } finally {
                extrasLoaded = true
            }
        }
    }

    suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        loadExtras()
        val current = appearanceFlow.value
        val updated = transform(current)
        if (updated == current) return
        previousAppearanceFlow.value = current
        appearanceFlow.value = updated
        keyValueStore.put(KEY_PREVIOUS_APPEARANCE, json.encodeToString(current))
        keyValueStore.put(KEY_APPEARANCE_SETTINGS, json.encodeToString(updated))

        // Keep legacy UserPreferences.themeMode in sync
        syncLegacyThemeMode(updated.themeMode)
    }

    suspend fun restorePreviousAppearance() {
        loadExtras()
        val prev = previousAppearanceFlow.value ?: return
        val current = appearanceFlow.value
        previousAppearanceFlow.value = current
        appearanceFlow.value = prev
        keyValueStore.put(KEY_PREVIOUS_APPEARANCE, json.encodeToString(current))
        keyValueStore.put(KEY_APPEARANCE_SETTINGS, json.encodeToString(prev))
        syncLegacyThemeMode(prev.themeMode)
    }

    private suspend fun syncLegacyThemeMode(mode: ExtendedThemeMode) {
        val legacyMode = when (mode) {
            ExtendedThemeMode.SYSTEM -> ThemeMode.SYSTEM
            ExtendedThemeMode.LIGHT -> ThemeMode.LIGHT
            ExtendedThemeMode.DARK, ExtendedThemeMode.AMOLED -> ThemeMode.DARK
        }
        update { it.copy(themeMode = legacyMode) }
    }

    suspend fun resetAppearanceToDefaults() {
        updateAppearance { AppearanceSettings() }
    }

    suspend fun dismissRecommendation(animeId: Long) {
        loadExtras()
        if (animeId <= 0L) return
        val updated = dismissedRecommendationsFlow.value + animeId
        dismissedRecommendationsFlow.value = updated
        keyValueStore.put(KEY_DISMISSED_RECS, json.encodeToString(updated))
    }

    suspend fun clearDismissedRecommendations() {
        loadExtras()
        dismissedRecommendationsFlow.value = emptySet()
        keyValueStore.remove(KEY_DISMISSED_RECS)
    }

    suspend fun setShowTrailers(enabled: Boolean) {
        loadExtras()
        showTrailersFlow.value = enabled
        keyValueStore.put(KEY_SHOW_TRAILERS, enabled.toString())
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        loadExtras()
        autoBackupEnabledFlow.value = enabled
        keyValueStore.put(KEY_AUTO_BACKUP_ENABLED, enabled.toString())
    }

    suspend fun updateUserProfile(transform: (UserProfile) -> UserProfile) {
        loadExtras()
        val updated = transform(userProfileFlow.value)
        userProfileFlow.value = updated
        keyValueStore.put(KEY_USER_PROFILE, json.encodeToString(updated))
    }

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val updated = (listOf(trimmed) + searchHistoryFlow.value.filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(12)
        searchHistoryFlow.value = updated
        keyValueStore.put(KEY_SEARCH_HISTORY, json.encodeToString(updated))
    }

    suspend fun clearSearchHistory() {
        searchHistoryFlow.value = emptyList()
        keyValueStore.remove(KEY_SEARCH_HISTORY)
    }

    override suspend fun get(): UserPreferences =
        dao.get()?.toDomain() ?: UserPreferences()

    override suspend fun update(transform: (UserPreferences) -> UserPreferences): AppResult<UserPreferences> = appCall {
        val current = get()
        val updated = transform(current).copy(updatedAt = System.currentTimeMillis())
        dao.upsert(updated.toEntity())
        updated
    }

    companion object {
        private const val KEY_APPEARANCE_SETTINGS = "ui.appearance_settings_v1"
        private const val KEY_PREVIOUS_APPEARANCE = "ui.previous_appearance_v1"
        private const val KEY_SEARCH_HISTORY = "ui.search_history"
        private const val KEY_SHOW_TRAILERS = "ui.show_anime_trailers_v1"
        private const val KEY_AUTO_BACKUP_ENABLED = "backup.auto_enabled_v1"
        private const val KEY_USER_PROFILE = "user.profile_v1"
        private const val KEY_DISMISSED_RECS = "ui.dismissed_recommendations_v1"
    }
}

@Serializable
data class UserProfile(
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarUri: String? = null,
    val bannerUri: String? = null,
)
