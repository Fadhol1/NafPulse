package com.naufal.nafpulse.data.model

import com.google.gson.annotations.SerializedName

// ==========================================
// 1. DASHBOARD MODELS
// ==========================================
data class DashboardResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("summary") val summary: DashboardSummary,
    @SerializedName("projects") val projects: List<ProjectGroup>
)

data class DashboardSummary(
    @SerializedName("total_monitors") val totalMonitors: Int = 0,
    @SerializedName("active_monitors") val activeMonitors: Int = 0,
    @SerializedName("up_count") val upCount: Int = 0,
    @SerializedName("down_count") val downCount: Int = 0,
    @SerializedName("pending_count") val pendingCount: Int = 0,
    @SerializedName("ssl_warning_count") val sslWarningCount: Int = 0,
    @SerializedName("avg_response_time_ms") val avgResponseTimeMs: Int = 0,
    @SerializedName("global_status") val globalStatus: String = "HEALTHY",
    @SerializedName("global_message") val globalMessage: String = "Semua Sistem Normal"
)

data class ProjectGroup(
    @SerializedName("project_name") val projectName: String,
    @SerializedName("up_count") val upCount: Int = 0,
    @SerializedName("down_count") val downCount: Int = 0,
    @SerializedName("total_count") val totalCount: Int = 0,
    @SerializedName("monitors") val monitors: List<MonitorDto> = emptyList()
)

// ==========================================
// 2. MONITOR & PING LOG MODELS
// ==========================================
data class MonitorDto(
    @SerializedName("id") val id: Int,
    @SerializedName("project_name") val projectName: String,
    @SerializedName("name") val name: String,
    @SerializedName("url") val url: String,
    @SerializedName("method") val method: String = "GET",
    @SerializedName("headers_json") val headersJson: String? = null,
    @SerializedName("body_json") val bodyJson: String? = null,
    @SerializedName("expected_status") val expectedStatus: Int = 200,
    @SerializedName("expected_keyword") val expectedKeyword: String? = null,
    @SerializedName("interval_min") val intervalMin: Int = 5,
    @SerializedName("consecutive_failures") val consecutiveFailures: Int = 0,
    @SerializedName("last_status") val lastStatus: String = "PENDING",
    @SerializedName("is_active") val isActive: Boolean = true,
    @SerializedName("ssl_expires_at") val sslExpiresAt: String? = null,
    @SerializedName("ssl_days_remaining") val sslDaysRemaining: Int? = null,
    @SerializedName("created_at") val createdAt: String? = null,
    @SerializedName("last_latency_ms") val lastLatencyMs: Int? = null,
    @SerializedName("last_status_code") val lastStatusCode: Int? = null,
    @SerializedName("last_checked_at") val lastCheckedAt: String? = null,
    @SerializedName("uptime_24h") val uptime24h: Double = 100.0
)

data class PingLogDto(
    @SerializedName("id") val id: Long,
    @SerializedName("monitor_id") val monitorId: Int,
    @SerializedName("status_code") val statusCode: Int? = null,
    @SerializedName("response_time_ms") val responseTimeMs: Int = 0,
    @SerializedName("is_up") val isUp: Boolean,
    @SerializedName("error_message") val errorMessage: String? = null,
    @SerializedName("checked_at") val checkedAt: String
)

// ==========================================
// 3. REQUEST & RESPONSE PAYLOADS
// ==========================================
data class MonitorUpsertRequest(
    @SerializedName("project_name") val projectName: String,
    @SerializedName("name") val name: String,
    @SerializedName("url") val url: String,
    @SerializedName("method") val method: String,
    @SerializedName("headers_json") val headersJson: String? = null,
    @SerializedName("body_json") val bodyJson: String? = null,
    @SerializedName("expected_status") val expectedStatus: Int = 200,
    @SerializedName("expected_keyword") val expectedKeyword: String? = null,
    @SerializedName("interval_min") val intervalMin: Int = 5,
    @SerializedName("is_active") val isActive: Boolean = true
)

data class ToggleActiveRequest(
    @SerializedName("is_active") val isActive: Boolean
)

data class SingleMonitorResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null,
    @SerializedName("monitor") val monitor: MonitorDto
)

data class MonitorLogsResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("monitor") val monitor: MonitorDto,
    @SerializedName("logs") val logs: List<PingLogDto>
)

data class PingNowResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("result") val result: PingNowResult,
    @SerializedName("monitor") val monitor: MonitorDto? = null
)

data class PingNowResult(
    @SerializedName("log_id") val logId: Long,
    @SerializedName("monitor_id") val monitorId: Int,
    @SerializedName("status_code") val statusCode: Int? = null,
    @SerializedName("response_time_ms") val responseTimeMs: Int = 0,
    @SerializedName("is_up") val isUp: Boolean,
    @SerializedName("error_message") val errorMessage: String? = null,
    @SerializedName("consecutive_failures") val consecutiveFailures: Int = 0,
    @SerializedName("last_status") val lastStatus: String = "PENDING",
    @SerializedName("checked_at") val checkedAt: String,
    @SerializedName("response_preview") val responsePreview: String? = null
)

data class DeviceRegisterRequest(
    @SerializedName("fcm_token") val fcmToken: String
)

data class GenericApiResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String? = null
)

data class ClearLogsResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("deleted_count") val deletedCount: Int = 0,
    @SerializedName("message") val message: String? = null
)

data class IncidentDto(
    @SerializedName("id") val id: Long,
    @SerializedName("monitor_id") val monitorId: Int,
    @SerializedName("project_name") val projectName: String,
    @SerializedName("monitor_name") val monitorName: String,
    @SerializedName("url") val url: String,
    @SerializedName("method") val method: String = "GET",
    @SerializedName("monitor_last_status") val monitorLastStatus: String = "PENDING",
    @SerializedName("status_code") val statusCode: Int? = null,
    @SerializedName("response_time_ms") val responseTimeMs: Int = 0,
    @SerializedName("error_message") val errorMessage: String = "",
    @SerializedName("checked_at") val checkedAt: String
)

data class IncidentsResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("total_24h") val total24h: Int = 0,
    @SerializedName("active_down_count") val activeDownCount: Int = 0,
    @SerializedName("incidents") val incidents: List<IncidentDto> = emptyList()
)
