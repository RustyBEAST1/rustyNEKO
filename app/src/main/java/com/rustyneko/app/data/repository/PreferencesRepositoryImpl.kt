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

    override val preferences: Flow<UserPreferences> =
        dao.observe().map { it?.toDomain() ?: UserPreferences() }

    fun observeAppearance(): StateFlow<AppearanceSettings> = appearanceFlow.asStateFlow()

    fun observePreviousAppearance(): StateFlow<AppearanceSettings?> = previousAppearanceFlow.asStateFlow()

    fun observeSearchHistory(): Flow<List<String>> = searchHistoryFlow.asStateFlow()

    suspend fun loadExtras() {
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
    }

    suspend fun updateAppearance(transform: (AppearanceSettings) -> AppearanceSettings) {
        val current = appearanceFlow.value
        val updated = transform(current)
        if (updated == current) return
        previousAppearanceFlow.value = current
        appearanceFlow.value = updated
        keyValueStore.put(KEY_PREVIOUS_APPEARANCE, json.encodeToString(current))
        keyValueStore.put(KEY_APPEARANCE_SETTINGS, json.encodeToString(updated))

        // Keep legacy UserPreferences.themeMode in sync
        val legacyMode = when (updated.themeMode) {
            ExtendedThemeMode.SYSTEM -> ThemeMode.SYSTEM
            ExtendedThemeMode.LIGHT -> ThemeMode.LIGHT
            ExtendedThemeMode.DARK, ExtendedThemeMode.AMOLED -> ThemeMode.DARK
        }
        update { it.copy(themeMode = legacyMode) }
    }

    suspend fun restorePreviousAppearance() {
        val prev = previousAppearanceFlow.value ?: return
        val current = appearanceFlow.value
        previousAppearanceFlow.value = current
        appearanceFlow.value = prev
        keyValueStore.put(KEY_PREVIOUS_APPEARANCE, json.encodeToString(current))
        keyValueStore.put(KEY_APPEARANCE_SETTINGS, json.encodeToString(prev))
    }

    suspend fun resetAppearanceToDefaults() {
        updateAppearance { AppearanceSettings() }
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
    }
}
