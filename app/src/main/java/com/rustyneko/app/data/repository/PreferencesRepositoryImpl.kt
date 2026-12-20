package com.rustyneko.app.data.repository

import com.rustyneko.app.core.AppResult
import com.rustyneko.app.core.appCall
import com.rustyneko.app.data.local.dao.UserPreferencesDao
import com.rustyneko.app.data.local.datastore.KeyValueStore
import com.rustyneko.app.data.local.mapper.toDomain
import com.rustyneko.app.data.local.mapper.toEntity
import com.rustyneko.app.domain.model.UserPreferences
import com.rustyneko.app.domain.repository.PreferencesRepository
import com.rustyneko.app.ui.theme.AccentPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

    private val accentFlow = MutableStateFlow(AccentPreset.CRIMSON)
    private val searchHistoryFlow = MutableStateFlow<List<String>>(emptyList())

    override val preferences: Flow<UserPreferences> =
        dao.observe().map { it?.toDomain() ?: UserPreferences() }

    fun observeAccentPreset(): Flow<AccentPreset> = accentFlow.asStateFlow()

    fun observeSearchHistory(): Flow<List<String>> = searchHistoryFlow.asStateFlow()

    suspend fun loadExtras() {
        val accentKey = keyValueStore.get(KEY_ACCENT_PRESET)
        accentFlow.value = AccentPreset.fromKey(accentKey)
        val rawHistory = keyValueStore.get(KEY_SEARCH_HISTORY)
        if (!rawHistory.isNullOrBlank()) {
            searchHistoryFlow.value = runCatching {
                Json.decodeFromString<List<String>>(rawHistory)
            }.getOrDefault(emptyList())
        }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        accentFlow.value = preset
        keyValueStore.put(KEY_ACCENT_PRESET, preset.key)
    }

    suspend fun addSearchQuery(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        val updated = (listOf(trimmed) + searchHistoryFlow.value.filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(12)
        searchHistoryFlow.value = updated
        keyValueStore.put(KEY_SEARCH_HISTORY, Json.encodeToString(updated))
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
        private const val KEY_ACCENT_PRESET = "ui.accent_preset"
        private const val KEY_SEARCH_HISTORY = "ui.search_history"
    }
}
