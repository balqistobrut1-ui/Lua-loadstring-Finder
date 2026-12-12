package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "luapulse_prefs")

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
        val YOUTUBE_API_KEY = stringPreferencesKey("youtube_api_key")
        val AUTO_FETCH_RAW = booleanPreferencesKey("auto_fetch_raw")
    }

    val hasSeenIntro: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_INTRO] ?: false
    }

    val youtubeApiKey: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.YOUTUBE_API_KEY] ?: ""
    }

    val autoFetchRaw: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTO_FETCH_RAW] ?: true
    }

    suspend fun setIntroSeen(seen: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_INTRO] = seen
        }
    }

    suspend fun setYoutubeApiKey(key: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.YOUTUBE_API_KEY] = key.trim()
        }
    }

    suspend fun setAutoFetchRaw(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_FETCH_RAW] = enabled
        }
    }
}
