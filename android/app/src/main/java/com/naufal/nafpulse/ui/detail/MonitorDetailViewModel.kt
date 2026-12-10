package com.naufal.nafpulse.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.naufal.nafpulse.data.model.MonitorDto
import com.naufal.nafpulse.data.model.PingLogDto
import com.naufal.nafpulse.data.model.PingNowResult
import com.naufal.nafpulse.data.repository.MonitorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MonitorDetailUiState(
    val isLoading: Boolean = true,
    val monitor: MonitorDto? = null,
    val logs: List<PingLogDto> = emptyList(),
    val isTestingPing: Boolean = false,
    val manualPingResult: PingNowResult? = null,
    val isTogglingActive: Boolean = false,
    val isClearingLogs: Boolean = false,
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
)

class MonitorDetailViewModel(
    private val monitorId: Int,
    private val repository: MonitorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MonitorDetailUiState())
    val uiState: StateFlow<MonitorDetailUiState> = _uiState.asStateFlow()

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.monitor == null, errorMessage = null) }

            repository.getMonitorLogs(monitorId, limit = 50)
                .onSuccess { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            monitor = response.monitor,
                            logs = response.logs,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal memuat detail monitor"
                        )
                    }
                }
        }
    }

    fun testPingNow() {
        if (_uiState.value.isTestingPing) return

        viewModelScope.launch {
            _uiState.update { it.copy(isTestingPing = true) }

            repository.pingMonitorNow(monitorId)
                .onSuccess { response ->
                    _uiState.update {
                        it.copy(
                            isTestingPing = false,
                            manualPingResult = response.result,
                            monitor = response.monitor ?: it.monitor,
                            snackbarMessage = if (response.result.isUp) {
                                "Ping sukses: HTTP ${response.result.statusCode} (${response.result.responseTimeMs}ms)"
                            } else {
                                "Ping gagal: ${response.result.errorMessage ?: "Error"}"
                            }
                        )
                    }
                    // Refresh 50 logs untuk memperbarui grafik latensi
                    loadDetail()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTestingPing = false,
                            snackbarMessage = "Test ping gagal: ${err.message}"
                        )
                    }
                }
        }
    }

    fun toggleMonitorActive(isActive: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTogglingActive = true) }
            repository.toggleMonitorActive(monitorId, isActive)
                .onSuccess { updated ->
                    _uiState.update {
                        it.copy(
                            isTogglingActive = false,
                            monitor = updated,
                            snackbarMessage = if (updated.isActive) "Monitor diaktifkan" else "Monitor dijeda (Paused)"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isTogglingActive = false,
                            snackbarMessage = "Gagal mengubah status: ${err.message}"
                        )
                    }
                }
        }
    }

    fun clearLogs(olderThanDays: Int? = null) {
        if (_uiState.value.isClearingLogs) return

        viewModelScope.launch {
            _uiState.update { it.copy(isClearingLogs = true) }
            repository.clearMonitorLogs(monitorId, olderThanDays)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isClearingLogs = false,
                            manualPingResult = null,
                            snackbarMessage = res.message ?: "${res.deletedCount} log berhasil dihapus"
                        )
                    }
                    loadDetail()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isClearingLogs = false,
                            snackbarMessage = "Gagal menghapus log: ${err.message}"
                        )
                    }
                }
        }
    }

    fun deleteMonitor() {
        viewModelScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            repository.deleteMonitor(monitorId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isDeleting = false, isDeleted = true)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isDeleting = false,
                            snackbarMessage = "Gagal menghapus monitor: ${err.message}"
                        )
                    }
                }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val monitorId: Int,
        private val repository: MonitorRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MonitorDetailViewModel(monitorId, repository) as T
        }
    }
}
