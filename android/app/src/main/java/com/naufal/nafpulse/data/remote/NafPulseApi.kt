package com.naufal.nafpulse.data.remote

import com.naufal.nafpulse.data.model.ClearLogsResponse
import com.naufal.nafpulse.data.model.DashboardResponse
import com.naufal.nafpulse.data.model.DeviceRegisterRequest
import com.naufal.nafpulse.data.model.GenericApiResponse
import com.naufal.nafpulse.data.model.IncidentsResponse
import com.naufal.nafpulse.data.model.MonitorLogsResponse
import com.naufal.nafpulse.data.model.MonitorUpsertRequest
import com.naufal.nafpulse.data.model.PingNowResponse
import com.naufal.nafpulse.data.model.SingleMonitorResponse
import com.naufal.nafpulse.data.model.ToggleActiveRequest
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface NafPulseApi {

    @GET("api/dashboard")
    suspend fun getDashboard(): DashboardResponse

    @GET("api/monitors/{id}")
    suspend fun getMonitorById(
        @Path("id") monitorId: Int
    ): SingleMonitorResponse

    @POST("api/monitors")
    suspend fun createMonitor(
        @Body request: MonitorUpsertRequest
    ): SingleMonitorResponse

    @PUT("api/monitors/{id}")
    suspend fun updateMonitor(
        @Path("id") monitorId: Int,
        @Body request: MonitorUpsertRequest
    ): SingleMonitorResponse

    @PUT("api/monitors/{id}")
    suspend fun toggleMonitorActive(
        @Path("id") monitorId: Int,
        @Body request: ToggleActiveRequest
    ): SingleMonitorResponse

    @DELETE("api/monitors/{id}")
    suspend fun deleteMonitor(
        @Path("id") monitorId: Int
    ): GenericApiResponse

    @POST("api/monitors/{id}/ping-now")
    suspend fun pingMonitorNow(
        @Path("id") monitorId: Int
    ): PingNowResponse

    @GET("api/monitors/{id}/logs")
    suspend fun getMonitorLogs(
        @Path("id") monitorId: Int,
        @Query("limit") limit: Int = 50
    ): MonitorLogsResponse

    @DELETE("api/monitors/{id}/logs")
    suspend fun clearMonitorLogs(
        @Path("id") monitorId: Int,
        @Query("older_than_days") olderThanDays: Int? = null
    ): ClearLogsResponse

    @DELETE("api/logs")
    suspend fun clearAllLogs(
        @Query("older_than_days") olderThanDays: Int? = null
    ): ClearLogsResponse

    @GET("api/incidents")
    suspend fun getGlobalIncidents(
        @Query("limit") limit: Int = 60
    ): IncidentsResponse

    @POST("api/devices/register")
    suspend fun registerDevice(
        @Body request: DeviceRegisterRequest
    ): GenericApiResponse
}
