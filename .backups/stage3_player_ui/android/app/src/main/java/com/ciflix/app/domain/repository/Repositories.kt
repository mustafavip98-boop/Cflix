package com.ciflix.app.domain.repository

import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.LibraryBookmarkItem
import com.ciflix.app.domain.model.MediaType
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.model.UserPreferences
import com.ciflix.app.domain.model.WatchHistoryItem
import kotlinx.coroutines.flow.Flow

interface PluginRepository {
    fun observePlugins(): Flow<List<PluginSource>>
    suspend fun savePlugin(plugin: PluginSource)
    suspend fun setPluginEnabled(pluginId: String, enabled: Boolean)
    suspend fun deletePlugin(pluginId: String)
}

interface LibraryRepository {
    fun observeHistory(): Flow<List<WatchHistoryItem>>
    fun observeFavorites(): Flow<List<LibraryBookmarkItem>>
    fun observeWatchLater(): Flow<List<LibraryBookmarkItem>>
    suspend fun upsertWatchProgress(entry: WatchHistoryItem)
    suspend fun removeHistoryEntry(mediaKey: String)
    suspend fun toggleFavorite(mediaId: String, title: String, posterUrl: String?, type: MediaType)
    suspend fun toggleWatchLater(mediaId: String, title: String, posterUrl: String?, type: MediaType)
}

interface SettingsRepository {
    val preferences: Flow<UserPreferences>
    suspend fun setBandwidthMode(mode: BandwidthMode)
    suspend fun setPreferredSubtitleLang(lang: String)
    suspend fun setAutoPlayNextEpisode(enabled: Boolean)
}

interface CloudStreamRepository {
    fun observeRepositories(): Flow<List<CsRepositoryRecord>>
    fun observePlugins(): Flow<List<CsPluginRecord>>
    suspend fun addOrRefreshRepository(repoUrl: String): Result<CsRepositoryRecord>
    suspend fun deleteRepository(repoId: String)
    suspend fun installOrUpdatePlugin(pluginKey: String, userConsentAccepted: Boolean): Result<CsPluginRecord>
    suspend fun setPluginEnabled(pluginKey: String, enabled: Boolean): Result<Unit>
    suspend fun deletePlugin(pluginKey: String)
    suspend fun ensureEnabledPluginsLoaded()
}
