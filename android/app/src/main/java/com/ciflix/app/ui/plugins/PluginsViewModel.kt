package com.ciflix.app.ui.plugins

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ciflix.app.cloudstream.CsPluginRecord
import com.ciflix.app.cloudstream.CsRepositoryRecord
import com.ciflix.app.domain.model.PluginSource
import com.ciflix.app.domain.repository.CloudStreamRepository
import com.ciflix.app.domain.repository.PluginRepository
import com.ciflix.app.engine.NuvioAndJsonEngines
import com.ciflix.app.engine.UnifiedMediaEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PluginsUiState(
    val csRepositories: List<CsRepositoryRecord> = emptyList(),
    val csPlugins: List<CsPluginRecord> = emptyList(),
    val nuvioJsonPlugins: List<PluginSource> = emptyList(),
    val csRepoUrlInput: String = "",
    val nuvioUrlInput: String = "",
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pendingConsentPlugin: CsPluginRecord? = null
)

@HiltViewModel
class PluginsViewModel @Inject constructor(
    private val cloudStreamRepository: CloudStreamRepository,
    private val pluginRepository: PluginRepository,
    private val nuvioAndJsonEngines: NuvioAndJsonEngines,
    private val unifiedMediaEngine: UnifiedMediaEngine
) : ViewModel() {

    private val csInputFlow = MutableStateFlow("")
    private val nuvioInputFlow = MutableStateFlow("")
    private val busyFlow = MutableStateFlow(false)
    private val statusFlow = MutableStateFlow<String?>(null)
    private val errorFlow = MutableStateFlow<String?>(null)
    private val consentFlow = MutableStateFlow<CsPluginRecord?>(null)

    val uiState: StateFlow<PluginsUiState> = combine(
        combine(
            cloudStreamRepository.observeRepositories(),
            cloudStreamRepository.observePlugins(),
            pluginRepository.observePlugins()
        ) { repos, csPlugins, njPlugins ->
            Triple(repos, csPlugins, njPlugins)
        },
        combine(csInputFlow, nuvioInputFlow, busyFlow) { csIn, njIn, busy ->
            Triple(csIn, njIn, busy)
        },
        combine(statusFlow, errorFlow, consentFlow) { status, err, consent ->
            Triple(status, err, consent)
        }
    ) { sources, inputs, feedback ->
        PluginsUiState(
            csRepositories = sources.first,
            csPlugins = sources.second,
            nuvioJsonPlugins = sources.third,
            csRepoUrlInput = inputs.first,
            nuvioUrlInput = inputs.second,
            isBusy = inputs.third,
            statusMessage = feedback.first,
            errorMessage = feedback.second,
            pendingConsentPlugin = feedback.third
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PluginsUiState()
    )

    fun refreshAllSources() {
        viewModelScope.launch {
            busyFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            unifiedMediaEngine.invalidateHomeCache()
            runCatching { unifiedMediaEngine.loadHome(forceRefresh = true) }
                .onSuccess { res ->
                    statusFlow.value = if (res.activeSourceCount > 0) {
                        "تم تحديث المصادر والمكتبة (${res.activeSourceCount} مصادر نشطة • ${res.sections.size} أقسام)."
                    } else {
                        "لا توجد مصادر مفعّلة حالياً للتحديث."
                    }
                }
                .onFailure { err ->
                    errorFlow.value = err.message ?: "تعذر تحديث المصادر حالياً."
                }
            busyFlow.value = false
        }
    }

    fun onCsRepoUrlChange(url: String) {
        csInputFlow.value = url
    }

    fun onNuvioUrlChange(url: String) {
        nuvioInputFlow.value = url
    }

    fun addCsRepository(customUrl: String? = null) {
        val url = (customUrl ?: csInputFlow.value).trim()
        if (url.isEmpty()) return
        viewModelScope.launch {
            busyFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            cloudStreamRepository.addOrRefreshRepository(url)
                .onSuccess { repo ->
                    csInputFlow.value = ""
                    unifiedMediaEngine.invalidateHomeCache()
                    statusFlow.value = "تمت إضافة وتحديث مستودع ${repo.name}."
                }
                .onFailure { err ->
                    errorFlow.value = err.message ?: "تعذر قراءة مستودع CloudStream."
                }
            busyFlow.value = false
        }
    }

    fun deleteCsRepository(repoId: String) {
        viewModelScope.launch {
            cloudStreamRepository.deleteRepository(repoId)
            unifiedMediaEngine.invalidateHomeCache()
            statusFlow.value = "تم حذف المستودع وإضافاته."
        }
    }

    fun requestInstallOrUpdateCsPlugin(plugin: CsPluginRecord) {
        if (!plugin.userConsentAccepted) {
            consentFlow.value = plugin
        } else {
            performInstallOrUpdate(plugin.pluginKey, consentAccepted = true)
        }
    }

    fun confirmThirdPartyConsentAndInstall() {
        val target = consentFlow.value ?: return
        consentFlow.value = null
        performInstallOrUpdate(target.pluginKey, consentAccepted = true)
    }

    fun dismissConsentDialog() {
        consentFlow.value = null
    }

    private fun performInstallOrUpdate(pluginKey: String, consentAccepted: Boolean) {
        viewModelScope.launch {
            busyFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            cloudStreamRepository.installOrUpdatePlugin(pluginKey, consentAccepted)
                .onSuccess { installed ->
                    unifiedMediaEngine.invalidateHomeCache()
                    statusFlow.value = "تم تثبيت وتشغيل ${installed.name} (v${installed.version}) بنجاح."
                }
                .onFailure { err ->
                    errorFlow.value = err.message ?: "فشل تثبيت حزمة CS3."
                }
            busyFlow.value = false
        }
    }

    fun toggleCsPluginEnabled(pluginKey: String, enabled: Boolean) {
        viewModelScope.launch {
            errorFlow.value = null
            cloudStreamRepository.setPluginEnabled(pluginKey, enabled)
                .onSuccess { unifiedMediaEngine.invalidateHomeCache() }
                .onFailure { err ->
                    errorFlow.value = err.message ?: "تعذر تغيير حالة الإضافة."
                }
        }
    }

    fun deleteCsPlugin(pluginKey: String) {
        viewModelScope.launch {
            cloudStreamRepository.deletePlugin(pluginKey)
            unifiedMediaEngine.invalidateHomeCache()
            statusFlow.value = "تم حذف إضافة CS3."
        }
    }

    fun addNuvioOrJsonSource() {
        val url = nuvioInputFlow.value.trim()
        if (url.isEmpty()) return
        viewModelScope.launch {
            busyFlow.value = true
            errorFlow.value = null
            statusFlow.value = null
            runCatching {
                val built = nuvioAndJsonEngines.inspectAndBuildPlugin(url)
                pluginRepository.savePlugin(built)
                built
            }.onSuccess { saved ->
                nuvioInputFlow.value = ""
                unifiedMediaEngine.invalidateHomeCache()
                statusFlow.value = "تمت إضافة ${saved.name}."
            }.onFailure { err ->
                errorFlow.value = err.message ?: "فشل إضافة المصدر."
            }
            busyFlow.value = false
        }
    }

    fun toggleNuvioPlugin(pluginId: String, enabled: Boolean) {
        viewModelScope.launch {
            pluginRepository.setPluginEnabled(pluginId, enabled)
            unifiedMediaEngine.invalidateHomeCache()
        }
    }

    fun deleteNuvioPlugin(pluginId: String) {
        viewModelScope.launch {
            pluginRepository.deletePlugin(pluginId)
            unifiedMediaEngine.invalidateHomeCache()
        }
    }
}
