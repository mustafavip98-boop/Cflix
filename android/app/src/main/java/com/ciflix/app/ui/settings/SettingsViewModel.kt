package com.ciflix.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.domain.model.BandwidthMode
import com.ciflix.app.domain.model.UserPreferences
import com.ciflix.app.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> = settingsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = UserPreferences()
    )

    fun setBandwidthMode(mode: BandwidthMode) {
        viewModelScope.launch { settingsRepository.setBandwidthMode(mode) }
    }

    fun setSubtitleLang(lang: String) {
        viewModelScope.launch { settingsRepository.setPreferredSubtitleLang(lang) }
    }

    fun setAutoPlayNext(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setAutoPlayNextEpisode(enabled) }
    }

    fun setSkipIntro(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSkipIntro(enabled) }
    fun setSkipRecap(enabled: Boolean) = viewModelScope.launch { settingsRepository.setSkipRecap(enabled) }
    fun setThemeAccent(value: String) = viewModelScope.launch { settingsRepository.setThemeAccent(value) }
    fun setPosterSize(value: String) = viewModelScope.launch { settingsRepository.setPosterSize(value) }
    fun setDownloadQuality(value: String) = viewModelScope.launch { settingsRepository.setDownloadQuality(value) }
    fun setEpisodeNotifications(enabled: Boolean) = viewModelScope.launch { settingsRepository.setEpisodeNotifications(enabled) }
    fun setSubtitleFontSize(value: Int) = viewModelScope.launch { settingsRepository.setSubtitleFontSize(value) }
    fun setSubtitleFontFamily(value: String) = viewModelScope.launch { settingsRepository.setSubtitleFontFamily(value) }
    fun setSubtitleTextColor(value: String) = viewModelScope.launch { settingsRepository.setSubtitleTextColor(value) }
    fun setSubtitleBackgroundAlpha(value: Float) = viewModelScope.launch { settingsRepository.setSubtitleBackgroundAlpha(value) }
    fun setSubtitleBottomPadding(value: Float) = viewModelScope.launch { settingsRepository.setSubtitleBottomPadding(value) }
    fun setLibrarySyncEnabled(enabled: Boolean) = viewModelScope.launch { settingsRepository.setLibrarySyncEnabled(enabled) }
}
