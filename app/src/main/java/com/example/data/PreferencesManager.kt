package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "koora_live_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEFAULT_USER_AGENT = stringPreferencesKey("default_user_agent")
        val AUTO_HIDE_SEC = intPreferencesKey("auto_hide_sec")
        val DEFAULT_ASPECT_MODE = intPreferencesKey("default_aspect_mode")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.dataStore.data.map { prefs ->
        PlayerPreferences(
            defaultUserAgent = prefs[Keys.DEFAULT_USER_AGENT]
                ?: "KooraLive/1.0 (Android; HLS)",
            autoHideControlsSec = prefs[Keys.AUTO_HIDE_SEC] ?: 4,
            defaultAspectMode = prefs[Keys.DEFAULT_ASPECT_MODE] ?: 0,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true
        )
    }

    suspend fun updateDefaultUserAgent(value: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_USER_AGENT] = value.trim().take(300)
                .ifBlank { "KooraLive/1.0 (Android; HLS)" }
        }
    }

    suspend fun updateAutoHideSeconds(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_HIDE_SEC] = seconds.coerceIn(2, 10)
        }
    }

    suspend fun updateDefaultAspectMode(mode: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_ASPECT_MODE] = mode.coerceIn(0, 2)
        }
    }

    suspend fun updateKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.KEEP_SCREEN_ON] = enabled
        }
    }
}
