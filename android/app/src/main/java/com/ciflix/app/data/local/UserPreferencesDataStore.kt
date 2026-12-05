package com.ciflix.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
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
        val SEARCH_HISTORY = stringPreferencesKey("search_history_json")
        val SKIP_INTRO = booleanPreferencesKey("skip_intro_automatically")
        val SKIP_RECAP = booleanPreferencesKey("skip_recap_automatically")
        val THEME_ACCENT = stringPreferencesKey("theme_accent")
        val POSTER_SIZE = stringPreferencesKey("poster_size")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val EPISODE_NOTIFICATIONS = booleanPreferencesKey("episode_notifications")
        val SUBTITLE_FONT_SIZE = intPreferencesKey("subtitle_font_size_sp")
        val SUBTITLE_FONT_FAMILY = stringPreferencesKey("subtitle_font_family")
        val SUBTITLE_TEXT_COLOR = stringPreferencesKey("subtitle_text_color")
        val SUBTITLE_BACKGROUND_ALPHA = floatPreferencesKey("subtitle_background_alpha")
        val SUBTITLE_BOTTOM_PADDING = floatPreferencesKey("subtitle_bottom_padding")
        val LIBRARY_SYNC_ENABLED = booleanPreferencesKey("library_sync_enabled")
    }

    val preferences: Flow<UserPreferences> = context.ciflixDataStore.data.map { prefs ->
        val rawMode = prefs[Keys.BANDWIDTH_MODE]
        val mode = BandwidthMode.entries.firstOrNull { it.name == rawMode } ?: BandwidthMode.AUTO
        UserPreferences(
            bandwidthMode = mode,
            preferredSubtitleLang = prefs[Keys.SUBTITLE_LANG] ?: "ar",
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            skipIntroAutomatically = prefs[Keys.SKIP_INTRO] ?: false,
            skipRecapAutomatically = prefs[Keys.SKIP_RECAP] ?: false,
            themeAccent = prefs[Keys.THEME_ACCENT] ?: "gold",
            posterSize = prefs[Keys.POSTER_SIZE] ?: "medium",
            downloadQuality = prefs[Keys.DOWNLOAD_QUALITY] ?: "720p",
            episodeNotifications = prefs[Keys.EPISODE_NOTIFICATIONS] ?: true,
            subtitleFontSizeSp = prefs[Keys.SUBTITLE_FONT_SIZE] ?: 20,
            subtitleFontFamily = prefs[Keys.SUBTITLE_FONT_FAMILY] ?: "default",
            subtitleTextColor = prefs[Keys.SUBTITLE_TEXT_COLOR] ?: "white",
            subtitleBackgroundAlpha = prefs[Keys.SUBTITLE_BACKGROUND_ALPHA] ?: 0f,
            subtitleBottomPadding = prefs[Keys.SUBTITLE_BOTTOM_PADDING] ?: 0.12f,
            librarySyncEnabled = prefs[Keys.LIBRARY_SYNC_ENABLED] ?: false
        )
    }

    val searchHistoryFlow: Flow<List<String>> = context.ciflixDataStore.data.map { prefs ->
        parseHistory(prefs[Keys.SEARCH_HISTORY])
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

    suspend fun setSkipIntro(enabled: Boolean) { context.ciflixDataStore.edit { it[Keys.SKIP_INTRO] = enabled } }
    suspend fun setSkipRecap(enabled: Boolean) { context.ciflixDataStore.edit { it[Keys.SKIP_RECAP] = enabled } }
    suspend fun setThemeAccent(value: String) { context.ciflixDataStore.edit { it[Keys.THEME_ACCENT] = value } }
    suspend fun setPosterSize(value: String) { context.ciflixDataStore.edit { it[Keys.POSTER_SIZE] = value } }
    suspend fun setDownloadQuality(value: String) { context.ciflixDataStore.edit { it[Keys.DOWNLOAD_QUALITY] = value } }
    suspend fun setEpisodeNotifications(enabled: Boolean) { context.ciflixDataStore.edit { it[Keys.EPISODE_NOTIFICATIONS] = enabled } }
    suspend fun setSubtitleFontSize(value: Int) { context.ciflixDataStore.edit { it[Keys.SUBTITLE_FONT_SIZE] = value.coerceIn(14, 34) } }
    suspend fun setSubtitleFontFamily(value: String) { context.ciflixDataStore.edit { it[Keys.SUBTITLE_FONT_FAMILY] = value } }
    suspend fun setSubtitleTextColor(value: String) { context.ciflixDataStore.edit { it[Keys.SUBTITLE_TEXT_COLOR] = value } }
    suspend fun setSubtitleBackgroundAlpha(value: Float) { context.ciflixDataStore.edit { it[Keys.SUBTITLE_BACKGROUND_ALPHA] = value.coerceIn(0f, 0.85f) } }
    suspend fun setSubtitleBottomPadding(value: Float) { context.ciflixDataStore.edit { it[Keys.SUBTITLE_BOTTOM_PADDING] = value.coerceIn(0.02f, 0.42f) } }
    suspend fun setLibrarySyncEnabled(enabled: Boolean) { context.ciflixDataStore.edit { it[Keys.LIBRARY_SYNC_ENABLED] = enabled } }

    suspend fun addSearchHistory(query: String) {
        val clean = query.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return
        context.ciflixDataStore.edit { prefs ->
            val current = parseHistory(prefs[Keys.SEARCH_HISTORY])
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) })
                .take(MAX_SEARCH_HISTORY)
            prefs[Keys.SEARCH_HISTORY] = encodeHistory(updated)
        }
    }

    suspend fun removeSearchHistory(query: String) {
        context.ciflixDataStore.edit { prefs ->
            val current = parseHistory(prefs[Keys.SEARCH_HISTORY])
            val updated = current.filterNot { it.equals(query, ignoreCase = true) }
            prefs[Keys.SEARCH_HISTORY] = encodeHistory(updated)
        }
    }

    suspend fun clearSearchHistory() {
        context.ciflixDataStore.edit { prefs ->
            prefs.remove(Keys.SEARCH_HISTORY)
        }
    }

    private fun parseHistory(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeHistory(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }

    private companion object {
        const val MAX_SEARCH_HISTORY = 12
    }
}
