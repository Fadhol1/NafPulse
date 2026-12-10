package com.naufal.nafpulse.data.repository

import com.google.gson.JsonParser
import com.naufal.nafpulse.data.local.AppPreferences
import com.naufal.nafpulse.data.model.ClearLogsResponse
import com.naufal.nafpulse.data.model.DashboardResponse
import com.naufal.nafpulse.data.model.DeviceRegisterRequest
import com.naufal.nafpulse.data.model.IncidentsResponse
import com.naufal.nafpulse.data.model.MonitorDto
import com.naufal.nafpulse.data.model.MonitorLogsResponse
import com.naufal.nafpulse.data.model.MonitorUpsertRequest
import com.naufal.nafpulse.data.model.PingNowResponse
import com.naufal.nafpulse.data.model.ToggleActiveRequest
import com.naufal.nafpulse.data.remote.ApiClient
import retrofit2.HttpException
import java.io.IOException

class MonitorRepository(private val appPreferences: AppPreferences) {

    private val api
        get() = ApiClient.getApi(appPreferences)

    suspend fun getDashboard(): Result<DashboardResponse> = safeApiCall {
        api.getDashboard()
    }

    suspend fun getMonitorById(monitorId: Int): Result<MonitorDto> = safeApiCall {
        api.getMonitorById(monitorId).monitor
    }

    suspend fun getMonitorLogs(monitorId: Int, limit: Int = 50): Result<MonitorLogsResponse> = safeApiCall {
        api.getMonitorLogs(monitorId, limit)
    }

    suspend fun createMonitor(request: MonitorUpsertRequest): Result<MonitorDto> = safeApiCall {
        api.createMonitor(request).monitor
    }

    suspend fun updateMonitor(monitorId: Int, request: MonitorUpsertRequest): Result<MonitorDto> = safeApiCall {
        api.updateMonitor(monitorId, request).monitor
    }

    suspend fun toggleMonitorActive(monitorId: Int, isActive: Boolean): Result<MonitorDto> = safeApiCall {
        api.toggleMonitorActive(monitorId, ToggleActiveRequest(isActive)).monitor
    }

    suspend fun deleteMonitor(monitorId: Int): Result<Unit> = safeApiCall {
        api.deleteMonitor(monitorId)
        Unit
    }

    suspend fun pingMonitorNow(monitorId: Int): Result<PingNowResponse> = safeApiCall {
        api.pingMonitorNow(monitorId)
    }

    suspend fun clearMonitorLogs(monitorId: Int, olderThanDays: Int? = null): Result<ClearLogsResponse> = safeApiCall {
        api.clearMonitorLogs(monitorId, olderThanDays)
    }

    suspend fun clearAllLogs(olderThanDays: Int? = null): Result<ClearLogsResponse> = safeApiCall {
        api.clearAllLogs(olderThanDays)
    }

    suspend fun getGlobalIncidents(limit: Int = 60): Result<IncidentsResponse> = safeApiCall {
        api.getGlobalIncidents(limit)
    }

    suspend fun registerDeviceToken(fcmToken: String): Result<Unit> = safeApiCall {
        appPreferences.lastFcmToken = fcmToken
        api.registerDevice(DeviceRegisterRequest(fcmToken))
        Unit
    }

    private suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: HttpException) {
            val serverMessage = extractErrorMessage(e)
            Result.failure(Exception(serverMessage ?: "HTTP Error ${e.code()}: ${e.message()}"))
        } catch (e: IOException) {
            Result.failure(
                Exception(
                    "Tidak dapat terhubung ke server (${appPreferences.baseUrl}). Periksa koneksi atau URL Backend di Settings."
                )
            )
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "Terjadi kesalahan tidak terduga"))
        }
    }

    private fun extractErrorMessage(exception: HttpException): String? {
        return try {
            val rawBody = exception.response()?.errorBody()?.string() ?: return null
            val jsonObj = JsonParser.parseString(rawBody).asJsonObject
            if (jsonObj.has("message")) jsonObj.get("message").asString else null
        } catch (_: Exception) {
            null
        }
    }
}
