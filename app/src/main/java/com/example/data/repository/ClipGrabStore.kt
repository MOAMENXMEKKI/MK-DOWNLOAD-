package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ClipGrabSettings
import com.example.data.model.DownloadItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.clipGrabDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "clipgrab_prefs"
)

class ClipGrabStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val SETTINGS = stringPreferencesKey("settings_json")
        val DOWNLOADS = stringPreferencesKey("downloads_json")
        val LAST_URL = stringPreferencesKey("last_processed_url")
    }

    val settingsFlow: Flow<ClipGrabSettings> = context.clipGrabDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            prefs[Keys.SETTINGS]?.let { raw ->
                runCatching { json.decodeFromString<ClipGrabSettings>(raw) }.getOrNull()
            } ?: ClipGrabSettings()
        }

    val downloadsFlow: Flow<List<DownloadItem>> = context.clipGrabDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            prefs[Keys.DOWNLOADS]?.let { raw ->
                runCatching { json.decodeFromString<List<DownloadItem>>(raw) }.getOrNull()
            } ?: emptyList()
        }

    val lastProcessedUrlFlow: Flow<String> = context.clipGrabDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs -> prefs[Keys.LAST_URL].orEmpty() }

    suspend fun saveSettings(settings: ClipGrabSettings) {
        context.clipGrabDataStore.edit { prefs ->
            prefs[Keys.SETTINGS] = json.encodeToString(settings)
        }
    }

    suspend fun updateSettings(transform: (ClipGrabSettings) -> ClipGrabSettings) {
        context.clipGrabDataStore.edit { prefs ->
            val current = prefs[Keys.SETTINGS]?.let { raw ->
                runCatching { json.decodeFromString<ClipGrabSettings>(raw) }.getOrNull()
            } ?: ClipGrabSettings()
            prefs[Keys.SETTINGS] = json.encodeToString(transform(current))
        }
    }

    suspend fun saveDownloads(items: List<DownloadItem>) {
        context.clipGrabDataStore.edit { prefs ->
            prefs[Keys.DOWNLOADS] = json.encodeToString(items.take(120))
        }
    }

    suspend fun setLastProcessedUrl(url: String) {
        context.clipGrabDataStore.edit { prefs ->
            prefs[Keys.LAST_URL] = url
        }
    }
}
