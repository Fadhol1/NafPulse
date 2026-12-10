package com.naufal.nafpulse.fcm

import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.naufal.nafpulse.data.local.AppPreferences
import com.naufal.nafpulse.data.repository.MonitorRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class NafPulseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "Refreshed FCM Token received, syncing with backend...")
        val prefs = AppPreferences(applicationContext)
        val repository = MonitorRepository(prefs)
        serviceScope.launch {
            repository.registerDeviceToken(token)
                .onSuccess { Log.i(TAG, "FCM Token registered to NafPulse backend.") }
                .onFailure { err -> Log.w(TAG, "Failed to sync FCM token: ${err.message}") }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val data = remoteMessage.data
        val alertType = data["alert_type"] ?: "DOWN"
        val monitorId = data["monitor_id"]?.toIntOrNull()

        val title = remoteMessage.notification?.title
            ?: data["title"]
            ?: if (alertType == "DOWN") "🚨 Layanan DOWN!" else "✅ Layanan Kembali ONLINE"

        val body = remoteMessage.notification?.body
            ?: data["body"]
            ?: "Status monitor diperbarui. Ketuk untuk melihat detail."

        NotificationHelper.showMonitorAlertNotification(
            context = applicationContext,
            title = title,
            body = body,
            alertType = alertType,
            monitorId = monitorId
        )
    }

    companion object {
        private const val TAG = "NafPulseFCM"

        /**
         * Dipanggil saat aplikasi dibuka atau setelah URL Backend diperbarui
         * agar token FCM perangkat selalu tersinkronisasi dengan POST /api/devices/register.
         */
        suspend fun syncCurrentDeviceToken(context: android.content.Context) {
            try {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    Log.w(TAG, "Firebase belum dikonfigurasi (google-services.json belum ada). Skip FCM sync.")
                    return
                }
                val token = FirebaseMessaging.getInstance().token.await()
                if (token.isNotBlank()) {
                    val prefs = AppPreferences(context)
                    val repository = MonitorRepository(prefs)
                    repository.registerDeviceToken(token)
                        .onSuccess { Log.i(TAG, "Device FCM token synced with backend.") }
                        .onFailure { e -> Log.w(TAG, "Could not sync FCM token yet: ${e.message}") }
                }
            } catch (e: Exception) {
                Log.w(TAG, "FCM token retrieval skipped/failed: ${e.message}")
            }
        }
    }
}
