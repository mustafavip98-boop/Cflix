package com.ciflix.app.data.repository

import com.ciflix.app.data.local.UserPreferencesDataStore
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.UserPreferences
import com.ciflix.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: UserPreferencesDataStore
) : SettingsRepository {

    override val preferences: Flow<UserPreferences> = dataStore.preferences

    override suspend fun setBandwidthMode(mode: BandwidthMode) {
        dataStore.setBandwidthMode(mode)
    }

    override suspend fun setPreferredSubtitleLang(lang: String) {
        dataStore.setPreferredSubtitleLang(lang)
    }

    override suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        dataStore.setAutoPlayNextEpisode(enabled)
    }

    override suspend fun setSkipIntro(enabled: Boolean) = dataStore.setSkipIntro(enabled)
    override suspend fun setSkipRecap(enabled: Boolean) = dataStore.setSkipRecap(enabled)
    override suspend fun setThemeAccent(value: String) = dataStore.setThemeAccent(value)
    override suspend fun setPosterSize(value: String) = dataStore.setPosterSize(value)
    override suspend fun setDownloadQuality(value: String) = dataStore.setDownloadQuality(value)
    override suspend fun setEpisodeNotifications(enabled: Boolean) = dataStore.setEpisodeNotifications(enabled)
    override suspend fun setSubtitleFontSize(value: Int) = dataStore.setSubtitleFontSize(value)
    override suspend fun setSubtitleFontFamily(value: String) = dataStore.setSubtitleFontFamily(value)
    override suspend fun setSubtitleTextColor(value: String) = dataStore.setSubtitleTextColor(value)
    override suspend fun setSubtitleBackgroundAlpha(value: Float) = dataStore.setSubtitleBackgroundAlpha(value)
    override suspend fun setSubtitleBottomPadding(value: Float) = dataStore.setSubtitleBottomPadding(value)
    override suspend fun setLibrarySyncEnabled(enabled: Boolean) = dataStore.setLibrarySyncEnabled(enabled)
}
