package com.naufal.nafpulse

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.naufal.nafpulse.fcm.NafPulseMessagingService
import com.naufal.nafpulse.fcm.NotificationHelper
import com.naufal.nafpulse.ui.navigation.NafPulseNavGraph
import com.naufal.nafpulse.ui.theme.NafPulseTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var deepLinkMonitorId by mutableStateOf<Int?>(null)

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            lifecycleScope.launch {
                NafPulseMessagingService.syncCurrentDeviceToken(applicationContext)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        requestNotificationPermissionIfNeeded()
        extractNotificationDeepLink(intent)

        // Pastikan FCM token perangkat terdaftar di POST /api/devices/register setiap aplikasi dibuka
        lifecycleScope.launch {
            NafPulseMessagingService.syncCurrentDeviceToken(applicationContext)
        }

        setContent {
            NafPulseTheme {
                val navController = rememberNavController()
                NafPulseNavGraph(
                    navController = navController,
                    initialMonitorIdFromNotification = deepLinkMonitorId,
                    onInitialNotificationHandled = { deepLinkMonitorId = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractNotificationDeepLink(intent)
    }

    private fun extractNotificationDeepLink(intent: Intent?) {
        val monitorId = intent?.getIntExtra(NotificationHelper.EXTRA_MONITOR_ID, -1) ?: -1
        if (monitorId > 0) {
            deepLinkMonitorId = monitorId
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

            if (!hasPermission) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
