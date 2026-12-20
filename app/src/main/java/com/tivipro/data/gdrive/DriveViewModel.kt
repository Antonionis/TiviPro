package com.tivipro.data.gdrive

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tivipro.data.repository.DataRepositoryImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class DriveUiState(
    val isLoggedIn: Boolean = false,
    val isLoading: Boolean = false,
    val deviceCodeInfo: GoogleDeviceCodeResponse? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val lastModifiedTime: String? = null,
    val isAutoBackupEnabled: Boolean = false
)

class DriveViewModel(application: Application) : AndroidViewModel(application) {

    private val authManager = DriveAuthManager(application)
    private val repository = DriveRepository(application)
    private val dataRepository = DataRepositoryImpl.getInstance(application)
    private val prefs = application.getSharedPreferences("tivipro_gdrive_settings", Context.MODE_PRIVATE)

    private val _uiState = MutableStateFlow(
        DriveUiState(
            isLoggedIn = authManager.isLoggedIn(),
            isAutoBackupEnabled = prefs.getBoolean("auto_backup_enabled", false)
        )
    )
    val uiState: StateFlow<DriveUiState> = _uiState.asStateFlow()

    init {
        if (authManager.isLoggedIn()) {
            loadMetadata()
        }
    }

    fun loadMetadata() {
        viewModelScope.launch {
            when (val res = repository.getBackupMetadata()) {
                is DriveResult.Success -> {
                    val fileItem = res.data
                    _uiState.value = _uiState.value.copy(lastModifiedTime = fileItem?.modifiedTime)
                }
                is DriveResult.Error -> {}
            }
        }
    }

    fun setAutoBackup(enabled: Boolean, context: Context) {
        prefs.edit().putBoolean("auto_backup_enabled", enabled).apply()
        _uiState.value = _uiState.value.copy(isAutoBackupEnabled = enabled)

        val workManager = WorkManager.getInstance(context)
        if (enabled && authManager.isLoggedIn()) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val periodicRequest = PeriodicWorkRequestBuilder<DriveBackupWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniquePeriodicWork("tivipro_drive_backup", androidx.work.ExistingPeriodicWorkPolicy.UPDATE, periodicRequest)
        } else {
            workManager.cancelUniqueWork("tivipro_drive_backup")
        }
    }

    fun startDeviceCodeFlow() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            when (val result = authManager.requestDeviceCode()) {
                is DriveResult.Success -> {
                    val codeInfo = result.data
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        deviceCodeInfo = codeInfo,
                        statusMessage = "Introduce el código ${codeInfo.userCode} en ${codeInfo.verificationUrl}"
                    )
                    pollDeviceCode(codeInfo)
                }
                is DriveResult.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = result.message)
                }
            }
        }
    }

    private fun pollDeviceCode(codeInfo: GoogleDeviceCodeResponse) {
        viewModelScope.launch {
            val result = authManager.pollDeviceToken(codeInfo) { status ->
                _uiState.value = _uiState.value.copy(statusMessage = status)
            }

            when (result) {
                is DriveResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoggedIn = true,
                        deviceCodeInfo = null,
                        statusMessage = null,
                        successMessage = "¡Google Drive vinculado con éxito!"
                    )
                    loadMetadata()
                }
                is DriveResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        deviceCodeInfo = null,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun uploadBackup() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            val jsonStr = dataRepository.exportBackupToJson()
            when (val result = repository.uploadBackup(jsonStr)) {
                is DriveResult.Success -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "Copia de seguridad subida a Google Drive con éxito."
                    )
                    loadMetadata()
                }
                is DriveResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    fun downloadBackup(onRestored: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            when (val result = repository.downloadBackup()) {
                is DriveResult.Success -> {
                    val jsonStr = result.data
                    val success = dataRepository.importBackupFromJson(jsonStr)
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = if (success) "Ajustes y favoritos restaurados desde Google Drive." else "Error al importar datos del backup."
                    )
                    onRestored(success)
                    loadMetadata()
                }
                is DriveResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = null,
                        errorMessage = result.message
                    )
                    onRestored(false)
                }
            }
        }
    }

    fun logout() {
        authManager.clearTokens()
        _uiState.value = DriveUiState(isLoggedIn = false)
    }
}
