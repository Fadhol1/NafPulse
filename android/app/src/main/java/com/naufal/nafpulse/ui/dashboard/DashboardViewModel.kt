package com.naufal.nafpulse.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.naufal.nafpulse.data.local.AppPreferences
import com.naufal.nafpulse.data.model.DashboardSummary
import com.naufal.nafpulse.data.model.ProjectGroup
import com.naufal.nafpulse.data.remote.ApiClient
import com.naufal.nafpulse.data.repository.MonitorRepository
import com.naufal.nafpulse.fcm.NafPulseMessagingService
import com.naufal.nafpulse.widget.NafPulseWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MonitorStatusFilter(val label: String) {
    ALL("Semua"),
    DOWN("DOWN"),
    UP("UP"),
    PAUSED("Dijeda")
}

data class DashboardUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isClearingLogs: Boolean = false,
    val summary: DashboardSummary = DashboardSummary(),
    val projects: List<ProjectGroup> = emptyList(),
    val searchQuery: String = "",
    val statusFilter: MonitorStatusFilter = MonitorStatusFilter.ALL,
    val pingingMonitorIds: Set<Int> = emptySet(),
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val baseUrl: String = "",
    val apiKey: String = ""
)

class DashboardViewModel(
    private val repository: MonitorRepository,
    private val appPreferences: AppPreferences,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        DashboardUiState(
            baseUrl = appPreferences.baseUrl,
            apiKey = appPreferences.apiKey
        )
    )
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        loadDashboard(isRefresh = false)
    }

    fun loadDashboard(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.projects.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }

            repository.getDashboard()
                .onSuccess { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            summary = response.summary,
                            projects = response.projects,
                            errorMessage = null
                        )
                    }
                    NafPulseWidgetProvider.requestUpdate(appContext)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.message ?: "Gagal memuat dashboard"
                        )
                    }
                }
        }
    }

    fun pingNow(monitorId: Int, monitorName: String) {
        if (_uiState.value.pingingMonitorIds.contains(monitorId)) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(pingingMonitorIds = it.pingingMonitorIds + monitorId)
            }

            repository.pingMonitorNow(monitorId)
                .onSuccess { response ->
                    val res = response.result
                    val statusLabel = if (res.isUp) "UP (${res.responseTimeMs}ms)" else "GAGAL (${res.errorMessage ?: "HTTP ${res.statusCode}"})"
                    _uiState.update {
                        it.copy(
                            pingingMonitorIds = it.pingingMonitorIds - monitorId,
                            snackbarMessage = "$monitorName: $statusLabel"
                        )
                    }
                    // Refresh dashboard metrics & card state
                    loadDashboard(isRefresh = false)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            pingingMonitorIds = it.pingingMonitorIds - monitorId,
                            snackbarMessage = "Ping gagal: ${err.message}"
                        )
                    }
                }
        }
    }

    fun saveServerSettings(newBaseUrl: String, newApiKey: String) {
        appPreferences.baseUrl = newBaseUrl
        appPreferences.apiKey = newApiKey
        ApiClient.invalidate()

        _uiState.update {
            it.copy(
                baseUrl = appPreferences.baseUrl,
                apiKey = appPreferences.apiKey,
                snackbarMessage = "Konfigurasi server disimpan"
            )
        }

        viewModelScope.launch {
            NafPulseMessagingService.syncCurrentDeviceToken(appContext)
            loadDashboard(isRefresh = true)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun updateStatusFilter(filter: MonitorStatusFilter) {
        _uiState.update { it.copy(statusFilter = filter) }
    }

    fun clearAllLogs(olderThanDays: Int? = null) {
        if (_uiState.value.isClearingLogs) return

        viewModelScope.launch {
            _uiState.update { it.copy(isClearingLogs = true) }
            repository.clearAllLogs(olderThanDays)
                .onSuccess { res ->
                    _uiState.update {
                        it.copy(
                            isClearingLogs = false,
                            snackbarMessage = res.message ?: "${res.deletedCount} histori log berhasil dihapus"
                        )
                    }
                    loadDashboard(isRefresh = false)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isClearingLogs = false,
                            snackbarMessage = "Gagal membersihkan log: ${err.message}"
                        )
                    }
                }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    class Factory(
        private val repository: MonitorRepository,
        private val appPreferences: AppPreferences,
        private val appContext: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DashboardViewModel(repository, appPreferences, appContext) as T
        }
    }
}
