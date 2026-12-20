package com.rustyneko.app.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "rustyneko_session")

/** Small key/value abstraction so token encryption and OAuth state can be unit-tested without Android. */
interface KeyValueStore {
    suspend fun get(key: String): String?
    suspend fun put(key: String, value: String)
    suspend fun remove(key: String)
    suspend fun removeAll(keys: Collection<String>)
}

@Singleton
class DataStoreSessionStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : KeyValueStore {
    override suspend fun get(key: String): String? =
        context.sessionDataStore.data.map { it[stringPreferencesKey(key)] }.first()

    override suspend fun put(key: String, value: String) {
        context.sessionDataStore.edit { it[stringPreferencesKey(key)] = value }
    }

    override suspend fun remove(key: String) {
        context.sessionDataStore.edit { it.remove(stringPreferencesKey(key)) }
    }

    override suspend fun removeAll(keys: Collection<String>) {
        context.sessionDataStore.edit { prefs -> keys.forEach { prefs.remove(stringPreferencesKey(it)) } }
    }
}