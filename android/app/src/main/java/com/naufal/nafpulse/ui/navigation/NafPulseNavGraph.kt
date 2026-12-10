package com.naufal.nafpulse.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.naufal.nafpulse.NafPulseApplication
import com.naufal.nafpulse.ui.dashboard.DashboardScreen
import com.naufal.nafpulse.ui.dashboard.DashboardViewModel
import com.naufal.nafpulse.ui.detail.MonitorDetailScreen
import com.naufal.nafpulse.ui.detail.MonitorDetailViewModel
import com.naufal.nafpulse.ui.form.AddMonitorScreen
import com.naufal.nafpulse.ui.form.AddMonitorViewModel
import com.naufal.nafpulse.ui.incidents.IncidentsScreen
import com.naufal.nafpulse.ui.incidents.IncidentsViewModel

object NafPulseDestinations {
    const val DASHBOARD = "dashboard"
    const val DETAIL = "monitor_detail/{monitorId}"
    const val ADD_MONITOR = "add_monitor"
    const val EDIT_MONITOR = "edit_monitor/{monitorId}"
    const val INCIDENTS = "incidents"

    fun detailRoute(monitorId: Int) = "monitor_detail/$monitorId"
    fun editRoute(monitorId: Int) = "edit_monitor/$monitorId"
}

@Composable
fun NafPulseNavGraph(
    navController: NavHostController,
    initialMonitorIdFromNotification: Int? = null,
    onInitialNotificationHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as NafPulseApplication

    LaunchedEffect(initialMonitorIdFromNotification) {
        if (initialMonitorIdFromNotification != null && initialMonitorIdFromNotification > 0) {
            navController.navigate(NafPulseDestinations.detailRoute(initialMonitorIdFromNotification))
            onInitialNotificationHandled()
        }
    }

    NavHost(
        navController = navController,
        startDestination = NafPulseDestinations.DASHBOARD
    ) {
        // Layar 1: Dashboard Utama
        composable(route = NafPulseDestinations.DASHBOARD) {
            val dashboardViewModel: DashboardViewModel = viewModel(
                factory = DashboardViewModel.Factory(
                    repository = app.monitorRepository,
                    appPreferences = app.appPreferences,
                    appContext = app.applicationContext
                )
            )

            // Otomatis refresh saat kembali dari layar Tambah / Edit / Detail
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                dashboardViewModel.loadDashboard(isRefresh = false)
            }

            DashboardScreen(
                viewModel = dashboardViewModel,
                onAddMonitorClick = {
                    navController.navigate(NafPulseDestinations.ADD_MONITOR)
                },
                onMonitorClick = { monitorId ->
                    navController.navigate(NafPulseDestinations.detailRoute(monitorId))
                },
                onIncidentsClick = {
                    navController.navigate(NafPulseDestinations.INCIDENTS)
                }
            )
        }

        // Layar 4: Riwayat Incident Global
        composable(route = NafPulseDestinations.INCIDENTS) {
            val incidentsViewModel: IncidentsViewModel = viewModel(
                factory = IncidentsViewModel.Factory(
                    repository = app.monitorRepository
                )
            )

            IncidentsScreen(
                viewModel = incidentsViewModel,
                onNavigateBack = { navController.popBackStack() },
                onIncidentClick = { monitorId ->
                    navController.navigate(NafPulseDestinations.detailRoute(monitorId))
                }
            )
        }

        // Layar 2: Detail & Grafik Latensi
        composable(
            route = NafPulseDestinations.DETAIL,
            arguments = listOf(navArgument("monitorId") { type = NavType.IntType })
        ) { backStackEntry ->
            val monitorId = backStackEntry.arguments?.getInt("monitorId") ?: return@composable
            val detailViewModel: MonitorDetailViewModel = viewModel(
                factory = MonitorDetailViewModel.Factory(
                    monitorId = monitorId,
                    repository = app.monitorRepository
                )
            )

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                detailViewModel.loadDetail()
            }

            MonitorDetailScreen(
                viewModel = detailViewModel,
                onNavigateBack = { navController.popBackStack() },
                onEditMonitor = { id ->
                    navController.navigate(NafPulseDestinations.editRoute(id))
                }
            )
        }

        // Layar 3A: Form Tambah Monitor Baru
        composable(route = NafPulseDestinations.ADD_MONITOR) {
            val addViewModel: AddMonitorViewModel = viewModel(
                factory = AddMonitorViewModel.Factory(
                    editMonitorId = null,
                    repository = app.monitorRepository
                )
            )

            AddMonitorScreen(
                viewModel = addViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // Layar 3B: Form Edit Monitor
        composable(
            route = NafPulseDestinations.EDIT_MONITOR,
            arguments = listOf(navArgument("monitorId") { type = NavType.IntType })
        ) { backStackEntry ->
            val monitorId = backStackEntry.arguments?.getInt("monitorId") ?: return@composable
            val editViewModel: AddMonitorViewModel = viewModel(
                factory = AddMonitorViewModel.Factory(
                    editMonitorId = monitorId,
                    repository = app.monitorRepository
                )
            )

            AddMonitorScreen(
                viewModel = editViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
