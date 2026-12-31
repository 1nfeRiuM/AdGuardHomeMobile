package com.infer.adguardhome.ui.updater

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.infer.adguardhome.core.updater.AppUpdateInfo
import com.infer.adguardhome.core.updater.AppUpdater
import com.infer.adguardhome.core.updater.UpdateDownloadState
import com.infer.adguardhome.data.local.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppUpdateUiState(
    val isChecking: Boolean = false,
    val availableUpdate: AppUpdateInfo? = null,
    val statusText: String? = null,
    val showSheet: Boolean = false,
    val downloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val needsInstallPermission: Boolean = false,
)

@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val updater: AppUpdater,
    private val appPreferences: AppPreferences,
) : ViewModel() {
    private val _state = MutableStateFlow(AppUpdateUiState())
    val state: StateFlow<AppUpdateUiState> = _state.asStateFlow()
    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    @Volatile private var channelGeneration = 0
    private var checkGeneration = 0
    val repoWebUrl: String get() = updater.repoWebUrl()

    init {
        viewModelScope.launch {
            var previous: Boolean? = null
            appPreferences.settings.map { it.betaUpdates }.distinctUntilChanged().collect { beta ->
                // The dashboard and settings have separate view models. Both must drop a
                // stale beta offer/download the instant the shared preference changes.
                if (previous != null && previous != beta) {
                    channelGeneration++
                    checkGeneration++
                    checkJob?.cancel()
                    downloadJob?.cancel()
                    _state.value = AppUpdateUiState()
                    checkForUpdates(force = false, openSheetOnAvailable = false)
                }
                previous = beta
            }
        }
    }

    fun autoCheckIfEnabled() {
        viewModelScope.launch {
            if (appPreferences.settings.first().autoCheckUpdates) {
                checkForUpdates(force = false, openSheetOnAvailable = false)
            }
        }
    }

    fun checkForUpdates(force: Boolean = true, openSheetOnAvailable: Boolean = true) {
        if (checkJob?.isActive == true && !force) return
        checkJob?.cancel()
        val request = ++checkGeneration
        val epoch = channelGeneration
        checkJob = viewModelScope.launch {
            val beta = appPreferences.settings.first().betaUpdates
            _state.update { it.copy(isChecking = true, statusText = if (force) "Проверка обновлений..." else it.statusText) }
            val result = updater.checkForUpdate(force = force, includeBeta = beta)
            if (request != checkGeneration || epoch != channelGeneration || appPreferences.settings.first().betaUpdates != beta) return@launch
            if (result.isSuccess && result.getOrNull() != _state.value.availableUpdate) downloadJob?.cancel()
            _state.update { cur ->
                if (result.isSuccess) {
                    val info = result.getOrNull()
                    val keepDownload = info != null && info == cur.availableUpdate
                    if (info != null) {
                        cur.copy(isChecking = false, availableUpdate = info,
                            statusText = "Доступна ${if (info.prerelease) "бета " else "версия "}v${info.versionName}",
                            showSheet = cur.showSheet || openSheetOnAvailable,
                            downloadState = if (keepDownload) cur.downloadState else UpdateDownloadState.Idle,
                            needsInstallPermission = keepDownload && cur.needsInstallPermission)
                    } else {
                        cur.copy(isChecking = false, availableUpdate = null, showSheet = false, downloadState = UpdateDownloadState.Idle,
                            needsInstallPermission = false,
                            statusText = if (force) "Нет более новой версии в выбранном канале" else null)
                    }
                } else {
                    cur.copy(isChecking = false, statusText = if (force) {
                        "Ошибка проверки: ${result.exceptionOrNull()?.localizedMessage ?: "нет сети"}"
                    } else cur.statusText)
                }
            }
        }
    }

    fun openSheet() {
        viewModelScope.launch {
            val info = _state.value.availableUpdate ?: return@launch
            if (info.prerelease && !appPreferences.settings.first().betaUpdates) {
                return@launch
            }
            _state.update { if (it.availableUpdate == info) it.copy(showSheet = true) else it }
        }
    }

    fun dismissSheet() { _state.update { it.copy(showSheet = false, needsInstallPermission = false) } }

    fun startDownloadAndInstall(context: Context) {
        val info = _state.value.availableUpdate ?: return
        if (downloadJob?.isActive == true) return
        val epoch = channelGeneration
        fun isCurrent() = epoch == channelGeneration && _state.value.availableUpdate == info
        downloadJob = viewModelScope.launch {
            if (!isCurrent() || (info.prerelease && !appPreferences.settings.first().betaUpdates)) return@launch
            val ready = _state.value.downloadState as? UpdateDownloadState.ReadyToInstall
            if (ready != null && ready.tagName == info.tagName && ready.apkFile.exists()) {
                if (isCurrent()) triggerInstall(context, ready.apkFile)
                return@launch
            }
            _state.update { it.copy(downloadState = UpdateDownloadState.Downloading(0f, 0L, info.apkSizeBytes), needsInstallPermission = false) }
            val res = updater.downloadApk(context, info) { progress, downloaded, total ->
                if (isCurrent()) _state.update { cur ->
                    if (epoch == channelGeneration && cur.availableUpdate == info) cur.copy(downloadState = UpdateDownloadState.Downloading(progress, downloaded, total)) else cur
                }
            }
            if (!isCurrent() || (info.prerelease && !appPreferences.settings.first().betaUpdates)) {
                res.getOrNull()?.delete()
                return@launch
            }
            if (res.isSuccess) {
                val apkFile = res.getOrThrow()
                _state.update { it.copy(downloadState = UpdateDownloadState.ReadyToInstall(apkFile, info.tagName)) }
                if (isCurrent()) triggerInstall(context, apkFile)
            } else {
                _state.update { it.copy(downloadState = UpdateDownloadState.Error(res.exceptionOrNull()?.localizedMessage ?: "Не удалось скачать APK")) }
            }
        }
    }

    private fun triggerInstall(context: Context, apkFile: java.io.File) {
        if (!updater.canInstallPackages(context)) {
            _state.update { it.copy(needsInstallPermission = true) }
            updater.openInstallPermissionSettings(context)
        } else {
            _state.update { it.copy(needsInstallPermission = false) }
            updater.launchApkInstaller(context, apkFile)
        }
    }
}
