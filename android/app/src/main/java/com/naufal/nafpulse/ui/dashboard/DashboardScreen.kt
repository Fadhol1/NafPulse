package com.naufal.nafpulse.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naufal.nafpulse.data.model.DashboardSummary
import com.naufal.nafpulse.data.model.MonitorDto
import com.naufal.nafpulse.data.model.ProjectGroup
import com.naufal.nafpulse.ui.components.MethodBadge
import com.naufal.nafpulse.ui.components.SslBadge
import com.naufal.nafpulse.ui.components.StatusBadge
import com.naufal.nafpulse.ui.components.latencyColor
import com.naufal.nafpulse.ui.theme.AmberAccent
import com.naufal.nafpulse.ui.theme.AmberAccentSoft
import com.naufal.nafpulse.ui.theme.CoralDown
import com.naufal.nafpulse.ui.theme.CoralDownSoft
import com.naufal.nafpulse.ui.theme.EmeraldUp
import com.naufal.nafpulse.ui.theme.EmeraldUpSoft
import com.naufal.nafpulse.ui.theme.NavyBackground
import com.naufal.nafpulse.ui.theme.SlateBorder
import com.naufal.nafpulse.ui.theme.SlateElevated
import com.naufal.nafpulse.ui.theme.SlateSurface
import com.naufal.nafpulse.ui.theme.TextMuted
import com.naufal.nafpulse.ui.theme.TextPrimary
import com.naufal.nafpulse.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddMonitorClick: (List<String>) -> Unit,
    onMonitorClick: (Int) -> Unit,
    onIncidentsClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showServerDialog by remember { mutableStateOf(false) }
    var pendingClearDays by remember { mutableStateOf<Int?>(null) }
    var showClearLogsConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val existingProjectNames = remember(uiState.projects) {
        uiState.projects.map { it.projectName }.distinct()
    }

    val allMonitors = remember(uiState.projects) {
        uiState.projects.flatMap { it.monitors }
    }
    val pausedCount = remember(allMonitors) {
        allMonitors.count { !it.isActive }
    }

    val filteredProjects = remember(uiState.projects, uiState.searchQuery, uiState.statusFilter) {
        val query = uiState.searchQuery.trim()
        uiState.projects.mapNotNull { group ->
            val matched = group.monitors.filter { monitor ->
                val matchesStatus = when (uiState.statusFilter) {
                    MonitorStatusFilter.ALL -> true
                    MonitorStatusFilter.DOWN -> monitor.isActive && monitor.lastStatus.equals("DOWN", ignoreCase = true)
                    MonitorStatusFilter.UP -> monitor.isActive && monitor.lastStatus.equals("UP", ignoreCase = true)
                    MonitorStatusFilter.PAUSED -> !monitor.isActive
                }
                val matchesQuery = query.isEmpty() ||
                    monitor.name.contains(query, ignoreCase = true) ||
                    monitor.projectName.contains(query, ignoreCase = true) ||
                    monitor.url.contains(query, ignoreCase = true)
                matchesStatus && matchesQuery
            }
            if (matched.isEmpty()) null else group.copy(monitors = matched)
        }
    }

    Scaffold(
        containerColor = NavyBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyBackground,
                    titleContentColor = TextPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(EmeraldUpSoft)
                                .border(1.dp, EmeraldUp.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.MonitorHeart,
                                contentDescription = null,
                                tint = EmeraldUp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "NafPulse",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Real-time Uptime & API Monitor",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onIncidentsClick) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Riwayat Incident",
                                tint = if (uiState.summary.downCount > 0) CoralDown else TextSecondary
                            )
                            if (uiState.summary.downCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(CoralDown)
                                )
                            }
                        }
                    }
                    IconButton(onClick = { viewModel.loadDashboard(isRefresh = true) }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = { showServerDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Server Settings",
                            tint = TextSecondary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { onAddMonitorClick(existingProjectNames) },
                containerColor = EmeraldUp,
                contentColor = Color(0xFF042F2E),
                icon = { Icon(Icons.Default.Add, contentDescription = "Tambah Monitor") },
                text = {
                    Text(
                        text = "Target Baru",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.loadDashboard(isRefresh = true) },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading && uiState.projects.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EmeraldUp)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. Header Global Status Banner + Metric Cards
                    item {
                        GlobalStatusHeader(summary = uiState.summary)
                    }

                    // 1B. Peringatan SSL Expiry jika ada sertifikat <= 14 hari
                    if (uiState.summary.sslWarningCount > 0) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AmberAccentSoft)
                                    .border(1.dp, AmberAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = AmberAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${uiState.summary.sslWarningCount} sertifikat SSL akan kedaluwarsa (≤14 hari). Cek badge SSL pada target.",
                                    color = TextPrimary,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }

                    // 1C. Pencarian & Filter Status (jika sudah ada target)
                    if (uiState.projects.isNotEmpty()) {
                        item {
                            DashboardSearchAndFilterBar(
                                searchQuery = uiState.searchQuery,
                                onSearchChange = { viewModel.updateSearchQuery(it) },
                                selectedFilter = uiState.statusFilter,
                                onFilterSelected = { viewModel.updateStatusFilter(it) },
                                totalCount = uiState.summary.totalMonitors,
                                downCount = uiState.summary.downCount,
                                upCount = uiState.summary.upCount,
                                pausedCount = pausedCount
                            )
                        }
                    }

                    // 2. Error Banner jika gagal konek ke Backend
                    if (uiState.errorMessage != null) {
                        item {
                            ErrorConnectionCard(
                                errorMessage = uiState.errorMessage!!,
                                onRetry = { viewModel.loadDashboard(isRefresh = true) },
                                onOpenSettings = { showServerDialog = true }
                            )
                        }
                    }

                    // 3. Empty State jika belum ada target monitor
                    if (uiState.projects.isEmpty() && uiState.errorMessage == null) {
                        item {
                            EmptyMonitorsCard(
                                onAddClick = { onAddMonitorClick(emptyList()) }
                            )
                        }
                    } else if (filteredProjects.isEmpty() && uiState.projects.isNotEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(SlateSurface)
                                    .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                                    .padding(20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Tidak ada target yang cocok dengan filter atau pencarian.",
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    // 4. Daftar Monitor dikelompokkan berdasarkan project_name
                    filteredProjects.forEach { projectGroup ->
                        item(key = "header_${projectGroup.projectName}") {
                            ProjectGroupHeader(projectGroup = projectGroup)
                        }

                        items(
                            items = projectGroup.monitors,
                            key = { monitor -> monitor.id }
                        ) { monitor ->
                            MonitorItemCard(
                                monitor = monitor,
                                isPinging = uiState.pingingMonitorIds.contains(monitor.id),
                                onCardClick = { onMonitorClick(monitor.id) },
                                onPingNowClick = { viewModel.pingNow(monitor.id, monitor.name) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showServerDialog) {
        ServerSettingsDialog(
            currentBaseUrl = uiState.baseUrl,
            currentApiKey = uiState.apiKey,
            isClearingLogs = uiState.isClearingLogs,
            onDismiss = { showServerDialog = false },
            onSave = { url, key ->
                viewModel.saveServerSettings(url, key)
                showServerDialog = false
            },
            onRequestClearLogs = { olderThanDays ->
                pendingClearDays = olderThanDays
                showServerDialog = false
                showClearLogsConfirm = true
            }
        )
    }

    if (showClearLogsConfirm) {
        val days = pendingClearDays
        AlertDialog(
            onDismissRequest = { showClearLogsConfirm = false },
            containerColor = SlateSurface,
            title = { Text("Bersihkan Histori Log?") },
            text = {
                Text(
                    text = if (days != null) {
                        "Semua histori ping yang lebih tua dari $days hari akan dihapus permanen dari database."
                    } else {
                        "SELURUH histori ping semua monitor akan dihapus permanen dari database."
                    },
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearLogsConfirm = false
                        viewModel.clearAllLogs(olderThanDays = days)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDown)
                ) {
                    Text("Ya, Bersihkan", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsConfirm = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun DashboardSearchAndFilterBar(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedFilter: MonitorStatusFilter,
    onFilterSelected: (MonitorStatusFilter) -> Unit,
    totalCount: Int,
    downCount: Int,
    upCount: Int,
    pausedCount: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari nama, project, atau URL...", fontSize = 13.sp, color = TextMuted) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hapus pencarian",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MonitorStatusFilter.entries.forEach { filter ->
                val count = when (filter) {
                    MonitorStatusFilter.ALL -> totalCount
                    MonitorStatusFilter.DOWN -> downCount
                    MonitorStatusFilter.UP -> upCount
                    MonitorStatusFilter.PAUSED -> pausedCount
                }
                val selectedBg = when (filter) {
                    MonitorStatusFilter.DOWN -> CoralDownSoft
                    MonitorStatusFilter.UP -> EmeraldUpSoft
                    MonitorStatusFilter.PAUSED -> AmberAccentSoft
                    MonitorStatusFilter.ALL -> EmeraldUpSoft
                }
                val selectedFg = when (filter) {
                    MonitorStatusFilter.DOWN -> CoralDown
                    MonitorStatusFilter.UP -> EmeraldUp
                    MonitorStatusFilter.PAUSED -> AmberAccent
                    MonitorStatusFilter.ALL -> EmeraldUp
                }

                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = {
                        Text(
                            text = "${filter.label} ($count)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = selectedBg,
                        selectedLabelColor = selectedFg
                    )
                )
            }
        }
    }
}

@Composable
private fun GlobalStatusHeader(summary: DashboardSummary) {
    val hasDown = summary.downCount > 0
    val bannerColor = when {
        hasDown -> CoralDown
        summary.totalMonitors == 0 -> AmberAccent
        else -> EmeraldUp
    }
    val bannerBg = when {
        hasDown -> CoralDownSoft
        summary.totalMonitors == 0 -> AmberAccent.copy(alpha = 0.12f)
        else -> EmeraldUpSoft
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Global Status Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(bannerBg)
                .border(1.dp, bannerColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(bannerColor.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (hasDown) Icons.Default.Error else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = bannerColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.globalMessage,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${summary.activeMonitors} monitor aktif dari total ${summary.totalMonitors} target",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
        }

        // 3 Metric Cards: Total UP, Total DOWN, Avg Latency
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryMetricCard(
                title = "TOTAL UP",
                value = summary.upCount.toString(),
                accentColor = EmeraldUp,
                icon = Icons.Default.CheckCircle,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricCard(
                title = "TOTAL DOWN",
                value = summary.downCount.toString(),
                accentColor = if (summary.downCount > 0) CoralDown else TextMuted,
                icon = Icons.Default.Error,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricCard(
                title = "AVG LATENCY",
                value = "${summary.avgResponseTimeMs}ms",
                accentColor = AmberAccent,
                icon = Icons.Default.Speed,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryMetricCard(
    title: String,
    value: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title,
                color = TextSecondary,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            color = accentColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun ProjectGroupHeader(projectGroup: ProjectGroup) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Folder,
                contentDescription = null,
                tint = AmberAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = projectGroup.projectName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }

        val badgeColor = if (projectGroup.downCount > 0) CoralDown else EmeraldUp
        Text(
            text = "${projectGroup.upCount}/${projectGroup.totalCount} UP",
            color = badgeColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(badgeColor.copy(alpha = 0.12f))
                .padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MonitorItemCard(
    monitor: MonitorDto,
    isPinging: Boolean,
    onCardClick: () -> Unit,
    onPingNowClick: () -> Unit
) {
    val borderColor = when {
        !monitor.isActive -> SlateBorder
        monitor.lastStatus == "DOWN" -> CoralDown.copy(alpha = 0.55f)
        else -> SlateBorder
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable { onCardClick() }
            .padding(15.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MethodBadge(method = monitor.method)
                Text(
                    text = monitor.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusBadge(status = monitor.lastStatus, isActive = monitor.isActive)
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = monitor.url,
                color = TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (monitor.sslDaysRemaining != null) {
                Spacer(modifier = Modifier.width(8.dp))
                SslBadge(sslDaysRemaining = monitor.sslDaysRemaining)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Metrics: Latency + 24h Uptime + Interval
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Column {
                    Text(
                        text = "LATENCY",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = if (monitor.lastLatencyMs != null) "${monitor.lastLatencyMs} ms" else "-- ms",
                        color = latencyColor(monitor.lastLatencyMs),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column {
                    Text(
                        text = "24H UPTIME",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    val uptimeColor = when {
                        monitor.uptime24h >= 99.0 -> EmeraldUp
                        monitor.uptime24h >= 95.0 -> AmberAccent
                        else -> CoralDown
                    }
                    Text(
                        text = String.format(Locale.US, "%.1f%%", monitor.uptime24h),
                        color = uptimeColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column {
                    Text(
                        text = "INTERVAL",
                        color = TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "${monitor.intervalMin}m",
                        color = TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Quick "Ping Now" Button
            OutlinedButton(
                onClick = onPingNowClick,
                enabled = !isPinging,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = SlateElevated,
                    contentColor = AmberAccent
                )
            ) {
                if (isPinging) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = AmberAccent
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pinging...", fontSize = 12.sp)
                } else {
                    Icon(
                        imageVector = Icons.Default.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = AmberAccent
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Ping Now",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorConnectionCard(
    errorMessage: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CoralDownSoft)
            .border(1.dp, CoralDown.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Koneksi Backend Bermasalah",
            color = CoralDown,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Text(
            text = errorMessage,
            color = TextPrimary,
            fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = CoralDown)
            ) {
                Text("Coba Lagi", color = Color.White, fontSize = 12.sp)
            }
            OutlinedButton(onClick = onOpenSettings) {
                Text("Atur URL Backend", color = TextPrimary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun EmptyMonitorsCard(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.MonitorHeart,
            contentDescription = null,
            tint = EmeraldUp,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = "Belum Ada Endpoint Dipantau",
            style = MaterialTheme.typography.titleMedium
        )
        Text(
            text = "Tambahkan web atau REST API pertamamu (misal PastiASN, Kejaksaan OKU, atau Portfolio) untuk mulai memantau uptime real-time.",
            color = TextSecondary,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = EmeraldUp,
                contentColor = Color(0xFF042F2E)
            )
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Tambah Target Sekarang", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ServerSettingsDialog(
    currentBaseUrl: String,
    currentApiKey: String,
    isClearingLogs: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
    onRequestClearLogs: (Int?) -> Unit
) {
    var baseUrl by remember { mutableStateOf(currentBaseUrl) }
    var apiKey by remember { mutableStateOf(currentApiKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text("Konfigurasi Backend Worker", style = MaterialTheme.typography.titleMedium)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Masukkan URL server Node.js NafPulse (contoh: http://10.0.2.2:3000/ untuk emulator atau https://pulse.domainmu.com/).",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Backend Base URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Secret Key (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = SlateBorder)

                Text(
                    text = "Manajemen Histori Log",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onRequestClearLogs(7) },
                        enabled = !isClearingLogs,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus > 7 Hari", color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onRequestClearLogs(null) },
                        enabled = !isClearingLogs,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = null,
                            tint = CoralDown,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Hapus Semua", color = CoralDown, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(baseUrl, apiKey) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldUp,
                    contentColor = Color(0xFF042F2E)
                )
            ) {
                Text("Simpan & Sinkronkan", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = TextSecondary)
            }
        }
    )
}
