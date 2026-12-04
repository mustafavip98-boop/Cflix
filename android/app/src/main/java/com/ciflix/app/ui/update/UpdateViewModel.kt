package com.ciflix.app.ui.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.update.InstalledAppInfo
import com.ciflix.app.update.UpdateManager
import com.ciflix.app.update.UpdateUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updateManager: UpdateManager
) : ViewModel() {

    val uiState: StateFlow<UpdateUiState> = updateManager.uiState
    val installedInfo: InstalledAppInfo = updateManager.installedAppInfo()

    private val _isDialogOpen = MutableStateFlow(false)
    val isDialogOpen: StateFlow<Boolean> = _isDialogOpen.asStateFlow()

    private val _dismissedOptionalVersionCode = MutableStateFlow<Int?>(null)
    val dismissedOptionalVersionCode: StateFlow<Int?> = _dismissedOptionalVersionCode.asStateFlow()

    init {
        viewModelScope.launch {
            updateManager.checkForUpdates(userInitiated = false)
        }
    }

    fun checkManually() {
        _dismissedOptionalVersionCode.value = null
        _isDialogOpen.value = true
        viewModelScope.launch {
            updateManager.checkForUpdates(userInitiated = true)
        }
    }

    fun checkManuallyOrOpenActive() {
        when (uiState.value) {
            is UpdateUiState.Available,
            is UpdateUiState.Downloading,
            is UpdateUiState.Verifying,
            is UpdateUiState.ReadyToInstall,
            is UpdateUiState.InstallerLaunched -> _isDialogOpen.value = true
            else -> checkManually()
        }
    }

    fun openUpdateDialog() {
        _isDialogOpen.value = true
    }

    fun startDownloadAndShowDialog() {
        _isDialogOpen.value = true
        when (uiState.value) {
            is UpdateUiState.ReadyToInstall -> updateManager.triggerInstallOrRequestPermission()
            is UpdateUiState.Downloading, is UpdateUiState.Verifying -> Unit
            else -> updateManager.startDownload()
        }
    }

    fun startDownload() {
        updateManager.startDownload()
    }

    fun cancelDownload() {
        updateManager.cancelDownload()
    }

    fun triggerInstallOrRequestPermission() {
        updateManager.triggerInstallOrRequestPermission()
    }

    fun refreshInstallPermission() {
        updateManager.refreshInstallPermission()
    }

    fun dismissOptionalBanner(versionCode: Int) {
        _dismissedOptionalVersionCode.value = versionCode
    }

    fun closeDialogIfAllowed() {
        val state = uiState.value
        val isMandatory = when (state) {
            is UpdateUiState.Available -> state.manifest.mandatory
            is UpdateUiState.Downloading -> state.manifest.mandatory
            is UpdateUiState.Verifying -> state.manifest.mandatory
            is UpdateUiState.ReadyToInstall -> state.manifest.mandatory
            is UpdateUiState.InstallerLaunched -> state.manifest.mandatory
            is UpdateUiState.Error -> state.manifest?.mandatory == true
            else -> false
        }
        if (isMandatory) return
        _isDialogOpen.value = false
        updateManager.acknowledgeIdleOrUpToDate()
    }
}
