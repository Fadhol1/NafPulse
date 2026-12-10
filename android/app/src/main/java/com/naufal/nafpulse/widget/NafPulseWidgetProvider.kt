package com.naufal.nafpulse.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.naufal.nafpulse.MainActivity
import com.naufal.nafpulse.R
import com.naufal.nafpulse.data.local.AppPreferences
import com.naufal.nafpulse.data.model.DashboardResponse
import com.naufal.nafpulse.data.model.MonitorDto
import com.naufal.nafpulse.data.remote.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class NafPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        refreshWidgetsAsync(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH_WIDGET) {
            val manager = AppWidgetManager.getInstance(context)
            val componentName = ComponentName(context, NafPulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(componentName)
            if (ids.isNotEmpty()) {
                refreshWidgetsAsync(context, manager, ids)
            }
        }
    }

    private fun refreshWidgetsAsync(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = AppPreferences(appContext)
                val response = ApiClient.getApi(prefs).getDashboard()
                val views = buildSuccessViews(appContext, response)
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } catch (_: Exception) {
                val views = buildErrorViews(appContext)
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildBaseViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_nafpulse)

        // Tap body widget -> buka aplikasi
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)

        // Tap tombol refresh -> refresh data widget
        val refreshIntent = Intent(context, NafPulseWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGET
        }
        val refreshPendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            refreshIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_btn_refresh, refreshPendingIntent)

        val nowLabel = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        views.setTextViewText(R.id.widget_updated_at, nowLabel)

        return views
    }

    private fun buildSuccessViews(context: Context, response: DashboardResponse): RemoteViews {
        val views = buildBaseViews(context)
        val summary = response.summary

        val statusColor = when {
            summary.downCount > 0 -> Color.parseColor("#EF4444")
            summary.totalMonitors == 0 -> Color.parseColor("#F59E0B")
            else -> Color.parseColor("#10B981")
        }

        views.setTextViewText(R.id.widget_global_status, summary.globalMessage)
        views.setTextColor(R.id.widget_global_status, statusColor)
        views.setTextViewText(R.id.widget_up_count, summary.upCount.toString())
        views.setTextViewText(R.id.widget_down_count, summary.downCount.toString())
        views.setTextColor(
            R.id.widget_down_count,
            if (summary.downCount > 0) Color.parseColor("#EF4444") else Color.parseColor("#64748B")
        )
        views.setTextViewText(R.id.widget_avg_latency, "${summary.avgResponseTimeMs}ms")

        // Prioritaskan monitor yang DOWN di urutan paling atas, lalu monitor aktif lainnya
        val prioritizedMonitors: List<MonitorDto> = response.projects
            .flatMap { it.monitors }
            .sortedWith(
                compareBy<MonitorDto>(
                    { !(it.isActive && it.lastStatus.equals("DOWN", ignoreCase = true)) },
                    { !it.isActive },
                    { it.name.lowercase() }
                )
            )
            .take(3)

        val rowConfigs = listOf(
            Triple(R.id.widget_row_1, R.id.widget_row_1_name, R.id.widget_row_1_status),
            Triple(R.id.widget_row_2, R.id.widget_row_2_name, R.id.widget_row_2_status),
            Triple(R.id.widget_row_3, R.id.widget_row_3_name, R.id.widget_row_3_status)
        )

        rowConfigs.forEachIndexed { index, (rowId, nameId, statusId) ->
            val monitor = prioritizedMonitors.getOrNull(index)
            if (monitor == null) {
                views.setViewVisibility(rowId, View.GONE)
            } else {
                views.setViewVisibility(rowId, View.VISIBLE)
                views.setTextViewText(nameId, "${monitor.projectName} • ${monitor.name}")

                val (statusText, colorHex) = when {
                    !monitor.isActive -> "PAUSED" to "#64748B"
                    monitor.lastStatus.equals("DOWN", ignoreCase = true) -> "DOWN" to "#EF4444"
                    monitor.lastStatus.equals("UP", ignoreCase = true) -> {
                        val ms = monitor.lastLatencyMs?.let { " ${it}ms" } ?: ""
                        "UP$ms" to "#10B981"
                    }
                    else -> "PENDING" to "#F59E0B"
                }
                views.setTextViewText(statusId, statusText)
                views.setTextColor(statusId, Color.parseColor(colorHex))
            }
        }

        return views
    }

    private fun buildErrorViews(context: Context): RemoteViews {
        val views = buildBaseViews(context)
        views.setTextViewText(R.id.widget_global_status, "Tidak dapat terhubung ke server")
        views.setTextColor(R.id.widget_global_status, Color.parseColor("#EF4444"))
        views.setViewVisibility(R.id.widget_row_1, View.GONE)
        views.setViewVisibility(R.id.widget_row_2, View.GONE)
        views.setViewVisibility(R.id.widget_row_3, View.GONE)
        return views
    }

    companion object {
        const val ACTION_REFRESH_WIDGET = "com.naufal.nafpulse.widget.ACTION_REFRESH_WIDGET"

        fun requestUpdate(context: Context) {
            val intent = Intent(context, NafPulseWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGET
            }
            context.sendBroadcast(intent)
        }
    }
}
