package com.naufal.nafpulse.ui.incidents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.naufal.nafpulse.data.model.IncidentDto
import com.naufal.nafpulse.data.repository.MonitorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class IncidentsUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isClearingLogs: Boolean = false,
    val total24h: Int = 0,
    val activeDownCount: Int = 0,
    val incidents: List<IncidentDto> = emptyList(),
    val errorMessage: String? = null,
    val snackbarMessage: String? = null
)

class IncidentsViewModel(
    private val repository: MonitorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(IncidentsUiState())
    val uiState: StateFlow<IncidentsUiState> = _uiState.asStateFlow()

    init {
        loadIncidents(isRefresh = false)
    }

    fun loadIncidents(isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.incidents.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }

            repository.getGlobalIncidents(limit = 80)
                .onSuccess { response ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            total24h = response.total24h,
                            activeDownCount = response.activeDownCount,
                            incidents = response.incidents,
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = err.message ?: "Gagal memuat riwayat incident"
                        )
                    }
                }
        }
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
                            snackbarMessage = res.message ?: "${res.deletedCount} log berhasil dibersihkan"
                        )
                    }
                    loadIncidents(isRefresh = false)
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
        private val repository: MonitorRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return IncidentsViewModel(repository) as T
        }
    }
}
