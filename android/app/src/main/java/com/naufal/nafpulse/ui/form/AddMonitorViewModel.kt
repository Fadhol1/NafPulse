package com.naufal.nafpulse.ui.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.JsonParser
import com.naufal.nafpulse.data.model.MonitorUpsertRequest
import com.naufal.nafpulse.data.repository.MonitorRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AddMonitorUiState(
    val isEditMode: Boolean = false,
    val isLoadingInitial: Boolean = false,
    val isSaving: Boolean = false,
    val isSavedSuccess: Boolean = false,
    val existingProjects: List<String> = listOf("PastiASN", "Kejaksaan OKU", "Portfolio"),
    val projectName: String = "",
    val name: String = "",
    val url: String = "https://",
    val method: String = "GET",
    val intervalMin: Int = 5,
    val expectedStatus: String = "200",
    val expectedKeyword: String = "",
    val headersJson: String = "",
    val bodyJson: String = "",
    val isActive: Boolean = true,
    val validationError: String? = null
)

class AddMonitorViewModel(
    private val editMonitorId: Int?,
    private val repository: MonitorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AddMonitorUiState(
            isEditMode = editMonitorId != null,
            isLoadingInitial = editMonitorId != null
        )
    )
    val uiState: StateFlow<AddMonitorUiState> = _uiState.asStateFlow()

    init {
        loadProjectSuggestionsAndExistingData()
    }

    private fun loadProjectSuggestionsAndExistingData() {
        viewModelScope.launch {
            // Ambil daftar project_name yang sudah ada di dashboard agar user bisa pilih langsung
            repository.getDashboard().onSuccess { dashboard ->
                val dbProjects = dashboard.projects.map { it.projectName }
                val merged = (dbProjects + listOf("PastiASN", "Kejaksaan OKU", "Portfolio"))
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                _uiState.update { it.copy(existingProjects = merged) }
            }

            if (editMonitorId != null) {
                repository.getMonitorById(editMonitorId)
                    .onSuccess { monitor ->
                        _uiState.update {
                            it.copy(
                                isLoadingInitial = false,
                                projectName = monitor.projectName,
                                name = monitor.name,
                                url = monitor.url,
                                method = monitor.method,
                                intervalMin = monitor.intervalMin,
                                expectedStatus = monitor.expectedStatus.toString(),
                                expectedKeyword = monitor.expectedKeyword ?: "",
                                headersJson = monitor.headersJson ?: "",
                                bodyJson = monitor.bodyJson ?: "",
                                isActive = monitor.isActive
                            )
                        }
                    }
                    .onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoadingInitial = false,
                                validationError = err.message ?: "Gagal memuat data monitor"
                            )
                        }
                    }
            }
        }
    }

    fun updateProjectName(value: String) = _uiState.update { it.copy(projectName = value, validationError = null) }
    fun updateName(value: String) = _uiState.update { it.copy(name = value, validationError = null) }
    fun updateUrl(value: String) = _uiState.update { it.copy(url = value, validationError = null) }
    fun updateMethod(value: String) = _uiState.update { it.copy(method = value, validationError = null) }
    fun updateInterval(value: Int) = _uiState.update { it.copy(intervalMin = value, validationError = null) }
    fun updateExpectedStatus(value: String) = _uiState.update { it.copy(expectedStatus = value, validationError = null) }
    fun updateExpectedKeyword(value: String) = _uiState.update { it.copy(expectedKeyword = value, validationError = null) }
    fun updateHeadersJson(value: String) = _uiState.update { it.copy(headersJson = value, validationError = null) }
    fun updateBodyJson(value: String) = _uiState.update { it.copy(bodyJson = value, validationError = null) }
    fun updateIsActive(value: Boolean) = _uiState.update { it.copy(isActive = value) }

    fun submitForm() {
        val state = _uiState.value
        if (state.isSaving) return

        val cleanedProject = state.projectName.trim()
        val cleanedName = state.name.trim()
        val cleanedUrl = state.url.trim()
        val parsedStatus = state.expectedStatus.trim().toIntOrNull()

        if (cleanedProject.isEmpty()) {
            _uiState.update { it.copy(validationError = "Project Name wajib diisi atau dipilih") }
            return
        }
        if (cleanedName.isEmpty()) {
            _uiState.update { it.copy(validationError = "Nama Target wajib diisi") }
            return
        }
        if (!cleanedUrl.startsWith("http://", ignoreCase = true) &&
            !cleanedUrl.startsWith("https://", ignoreCase = true) ||
            cleanedUrl.length < 10
        ) {
            _uiState.update { it.copy(validationError = "URL harus valid dan diawali http:// atau https://") }
            return
        }
        if (parsedStatus == null || parsedStatus !in 100..599) {
            _uiState.update { it.copy(validationError = "Expected Status Code harus antara 100 - 599 (default 200)") }
            return
        }

        val cleanedHeaders = state.headersJson.trim().ifEmpty { null }
        if (cleanedHeaders != null && !isValidJsonObject(cleanedHeaders)) {
            _uiState.update {
                it.copy(validationError = "Headers JSON tidak valid. Gunakan format object seperti {\"Authorization\": \"Bearer token\"}")
            }
            return
        }

        val cleanedBody = if (state.method == "POST") {
            state.bodyJson.trim().ifEmpty { null }
        } else {
            null
        }
        if (cleanedBody != null && !isValidJsonObject(cleanedBody)) {
            _uiState.update {
                it.copy(validationError = "Body JSON tidak valid. Gunakan format JSON object seperti {\"key\": \"value\"}")
            }
            return
        }

        val payload = MonitorUpsertRequest(
            projectName = cleanedProject,
            name = cleanedName,
            url = cleanedUrl,
            method = state.method,
            headersJson = cleanedHeaders,
            bodyJson = cleanedBody,
            expectedStatus = parsedStatus,
            expectedKeyword = state.expectedKeyword.trim().ifEmpty { null },
            intervalMin = state.intervalMin,
            isActive = state.isActive
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }

            val apiResult = if (editMonitorId != null) {
                repository.updateMonitor(editMonitorId, payload)
            } else {
                repository.createMonitor(payload)
            }

            apiResult
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, isSavedSuccess = true) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            validationError = err.message ?: "Gagal menyimpan monitor"
                        )
                    }
                }
        }
    }

    private fun isValidJsonObject(raw: String): Boolean {
        return try {
            val element = JsonParser.parseString(raw)
            element.isJsonObject
        } catch (_: Exception) {
            false
        }
    }

    class Factory(
        private val editMonitorId: Int?,
        private val repository: MonitorRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AddMonitorViewModel(editMonitorId, repository) as T
        }
    }
}
