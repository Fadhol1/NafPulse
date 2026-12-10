package com.naufal.nafpulse

import android.app.Application
import com.naufal.nafpulse.data.local.AppPreferences
import com.naufal.nafpulse.data.repository.MonitorRepository
import com.naufal.nafpulse.fcm.NafPulseMessagingService
import com.naufal.nafpulse.fcm.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NafPulseApplication : Application() {

    lateinit var appPreferences: AppPreferences
        private set

    lateinit var monitorRepository: MonitorRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        appPreferences = AppPreferences(this)
        monitorRepository = MonitorRepository(appPreferences)

        // Siapkan High-Priority Notification Channel sejak aplikasi pertama kali berjalan
        NotificationHelper.createCriticalAlertChannel(this)

        // Otomatis daftarkan / refresh FCM token ke backend POST /api/devices/register
        appScope.launch {
            NafPulseMessagingService.syncCurrentDeviceToken(this@NafPulseApplication)
        }
    }
}
