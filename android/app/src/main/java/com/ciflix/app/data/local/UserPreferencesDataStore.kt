package com.ciflix.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.ciflixDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ciflix_user_preferences"
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val BANDWIDTH_MODE = stringPreferencesKey("bandwidth_mode")
        val SUBTITLE_LANG = stringPreferencesKey("preferred_subtitle_lang")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
    }

    val preferences: Flow<UserPreferences> = context.ciflixDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.BANDWIDTH_MODE]
        val mode = BandwidthMode.entries.firstOrNull { it.name == rawMode } ?: BandwidthMode.AUTO
        UserPreferences(
            bandwidthMode = mode,
            preferredSubtitleLang = prefs[Keys.SUBTITLE_LANG] ?: "ar",
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true
        )
    }

    suspend fun setBandwidthMode(mode: BandwidthMode) {
        context.ciflixDataStore.edit { it[Keys.BANDWIDTH_MODE] = mode.name }
    }

    suspend fun setPreferredSubtitleLang(lang: String) {
        context.ciflixDataStore.edit { it[Keys.SUBTITLE_LANG] = lang.trim().ifEmpty { "ar" } }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.ciflixDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }
}
