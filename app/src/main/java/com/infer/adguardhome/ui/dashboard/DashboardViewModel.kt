package com.infer.adguardhome.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.infer.adguardhome.data.local.AppPreferences
import com.infer.adguardhome.data.local.ServerConfig
import com.infer.adguardhome.data.repository.AdGuardRepository
import com.infer.adguardhome.data.repository.DashboardBundle
import com.infer.adguardhome.data.repository.ServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DashboardUiState(
    val activeServer: ServerConfig? = null,
    val bundle: DashboardBundle? = null,
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val snackbarMessage: String? = null,
    val isUpdatingServer: Boolean = false,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: AdGuardRepository,
    private val serverRepository: ServerRepository,
    private val appPreferences: AppPreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var generation = 0L
    private var refreshJob: Job? = null
    private var versionJob: Job? = null
    private var versionChecked = false

    init {
        viewModelScope.launch {
            serverRepository.ensureDefaultDemoIfEmpty()
            serverRepository.activeServer.collectLatest { server ->
                generation += 1
                refreshJob?.cancel()
                versionJob?.cancel()
                versionChecked = false
                _uiState.value = DashboardUiState(activeServer = server)
                refresh()
            }
        }
        viewModelScope.launch {
            appPreferences.settings.collectLatest { settings ->
                if (settings.autoRefreshSeconds > 0) {
                    while (isActive) {
                        delay(settings.autoRefreshSeconds * 1000L)
                        refresh(silent = true)
                    }
                }
            }
        }
    }

    private fun checkVersionInBackground(recheckNow: Boolean) {
        val requestGeneration = generation
        versionJob?.cancel()
        versionJob = viewModelScope.launch {
            val ver = repository.getVersionInfo(recheckNow).getOrNull() ?: return@launch
            if (requestGeneration != generation || !isActive) return@launch
            versionChecked = true
            _uiState.update { state ->
                val b = state.bundle ?: return@update state
                state.copy(bundle = b.copy(versionInfo = ver))
            }
        }
    }

    fun refresh(silent: Boolean = false, recheckVersion: Boolean = false) {
        if (silent && refreshJob?.isActive == true) return
        val requestGeneration = generation
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        isRefreshing = it.bundle != null,
                        isLoading = it.bundle == null,
                        error = null,
                    )
                }
            }
            val result = repository.getDashboardBundle(recheckVersion = false)
            if (requestGeneration != generation || !isActive) return@launch
            _uiState.update { state ->
                if (result.isSuccess) {
                    val fresh = result.getOrNull()
                    state.copy(
                        bundle = fresh?.copy(versionInfo = state.bundle?.versionInfo ?: fresh.versionInfo),
                        isLoading = false,
                        isRefreshing = false,
                        error = null,
                    )
                } else {
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = result.exceptionOrNull()?.localizedMessage ?: "Не удалось подключиться к серверу",
                    )
                }
            }
            if (result.isSuccess && (recheckVersion || (!versionChecked && versionJob?.isActive != true))) {
                checkVersionInBackground(recheckNow = recheckVersion)
            }
        }
    }

    fun setProtection(enabled: Boolean, durationMs: Long? = null) {
        val requestGeneration = generation
        viewModelScope.launch {
            val res = repository.setProtection(enabled, durationMs)
            if (requestGeneration != generation) return@launch
            if (res.isSuccess) {
                val msg = when {
                    enabled -> "Защита включена"
                    durationMs != null && durationMs > 0 -> "Защита приостановлена"
                    else -> "Защита отключена"
                }
                _uiState.update { it.copy(snackbarMessage = msg) }
                refresh()
            } else {
                _uiState.update { it.copy(snackbarMessage = res.exceptionOrNull()?.localizedMessage ?: "Ошибка") }
            }
        }
    }

    fun toggleFiltering(enabled: Boolean) {
        val interval = _uiState.value.bundle?.filtering?.interval ?: 24
        val requestGeneration = generation
        viewModelScope.launch {
            val res = repository.setFilteringConfig(enabled, interval)
            if (requestGeneration != generation) return@launch
            res.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.localizedMessage) }
            }
            refresh()
        }
    }

    fun toggleSafeBrowsing(enabled: Boolean) {
        val requestGeneration = generation
        viewModelScope.launch {
            val res = repository.setSafeBrowsing(enabled)
            if (requestGeneration != generation) return@launch
            res.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.localizedMessage) }
            }
            refresh()
        }
    }

    fun toggleParental(enabled: Boolean) {
        val requestGeneration = generation
        viewModelScope.launch {
            val res = repository.setParental(enabled)
            if (requestGeneration != generation) return@launch
            res.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.localizedMessage) }
            }
            refresh()
        }
    }

    fun toggleSafeSearch(enabled: Boolean) {
        val current = _uiState.value.bundle?.safeSearch ?: return
        val requestGeneration = generation
        viewModelScope.launch {
            val res = repository.setSafeSearch(current.copy(enabled = enabled))
            if (requestGeneration != generation) return@launch
            res.onFailure { err ->
                _uiState.update { it.copy(snackbarMessage = err.localizedMessage) }
            }
            refresh()
        }
    }

    fun triggerServerUpdate() {
        val requestGeneration = generation
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingServer = true) }
            val res = repository.triggerUpdate()
            if (requestGeneration != generation) return@launch
            _uiState.update {
                it.copy(
                    isUpdatingServer = false,
                    snackbarMessage = if (res.isSuccess) "Обновление AdGuard Home запущено" else res.exceptionOrNull()?.localizedMessage,
                )
            }
            refresh()
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
