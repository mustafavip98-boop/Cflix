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
}
