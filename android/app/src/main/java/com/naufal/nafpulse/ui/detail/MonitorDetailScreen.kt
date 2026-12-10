package com.naufal.nafpulse.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naufal.nafpulse.data.model.MonitorDto
import com.naufal.nafpulse.data.model.PingLogDto
import com.naufal.nafpulse.data.model.PingNowResult
import com.naufal.nafpulse.ui.components.LatencyLineChart
import com.naufal.nafpulse.ui.components.MethodBadge
import com.naufal.nafpulse.ui.components.StatusBadge
import com.naufal.nafpulse.ui.components.formatTimestampShort
import com.naufal.nafpulse.ui.components.latencyColor
import com.naufal.nafpulse.ui.theme.AmberAccent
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
fun MonitorDetailScreen(
    viewModel: MonitorDetailViewModel,
    onNavigateBack: () -> Unit,
    onEditMonitor: (Int) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showClearLogsDialog by remember { mutableStateOf(false) }
    var showErrorsOnly by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) {
            onNavigateBack()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        uiState.snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearSnackbar()
        }
    }

    val errorLogs = remember(uiState.logs) {
        uiState.logs.filter { !it.isUp }
    }
    val displayedLogs = if (showErrorsOnly) errorLogs else uiState.logs

    Scaffold(
        containerColor = NavyBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NavyBackground,
                    titleContentColor = TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimary
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = uiState.monitor?.name ?: "Detail Monitor",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.monitor != null) {
                            Text(
                                text = uiState.monitor!!.projectName,
                                color = AmberAccent,
                                fontSize = 11.sp
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.loadDetail() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = TextSecondary)
                    }
                    if (uiState.monitor != null) {
                        IconButton(onClick = { onEditMonitor(uiState.monitor!!.id) }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = TextSecondary)
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = CoralDown)
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading && uiState.monitor == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = EmeraldUp)
                }
            }

            uiState.monitor == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = uiState.errorMessage ?: "Monitor tidak ditemukan",
                        color = CoralDown
                    )
                }
            }

            else -> {
                val monitor = uiState.monitor!!

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 1. Kartu Konfigurasi Target & Status Utama
                    item {
                        TargetOverviewCard(
                            monitor = monitor,
                            isToggling = uiState.isTogglingActive,
                            onToggleActive = { viewModel.toggleMonitorActive(it) }
                        )
                    }

                    // 2. Tombol "Test Ping Sekarang" + Hasil Status Code & Raw Response Preview
                    item {
                        ManualPingTestCard(
                            isTesting = uiState.isTestingPing,
                            pingResult = uiState.manualPingResult,
                            onTestPingClick = { viewModel.testPingNow() }
                        )
                    }

                    // 3. Grafik Garis Custom Canvas (30-50 pengecekan terakhir)
                    item {
                        LatencyLineChart(logs = uiState.logs)
                    }

                    // 4. Header & Filter Riwayat Error / Log Pengecekan
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Riwayat Log & Downtime",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "${errorLogs.size} error dari ${uiState.logs.size} log terbaru",
                                        color = TextSecondary,
                                        fontSize = 12.sp
                                    )
                                }

                                if (uiState.logs.isNotEmpty()) {
                                    TextButton(
                                        onClick = { showClearLogsDialog = true },
                                        enabled = !uiState.isClearingLogs
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteSweep,
                                            contentDescription = "Bersihkan Log",
                                            tint = CoralDown,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (uiState.isClearingLogs) "Menghapus..." else "Bersihkan",
                                            color = CoralDown,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showErrorsOnly,
                                    onClick = { showErrorsOnly = false },
                                    label = { Text("Semua (${uiState.logs.size})", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldUpSoft,
                                        selectedLabelColor = EmeraldUp
                                    )
                                )
                                FilterChip(
                                    selected = showErrorsOnly,
                                    onClick = { showErrorsOnly = true },
                                    label = { Text("Error (${errorLogs.size})", fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CoralDownSoft,
                                        selectedLabelColor = CoralDown
                                    )
                                )
                            }
                        }
                    }

                    if (displayedLogs.isEmpty()) {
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
                                    text = if (showErrorsOnly) {
                                        "Tidak ada error/downtime pada 50 pengecekan terakhir 🎉"
                                    } else {
                                        "Belum ada riwayat pengecekan."
                                    },
                                    color = TextSecondary,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    } else {
                        items(
                            items = displayedLogs,
                            key = { log -> log.id }
                        ) { log ->
                            PingLogHistoryItem(log = log)
                        }
                    }
                }
            }
        }
    }

    if (showClearLogsDialog) {
        AlertDialog(
            onDismissRequest = { showClearLogsDialog = false },
            containerColor = SlateSurface,
            title = { Text("Bersihkan Histori Log?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Hapus riwayat pengecekan untuk \"${uiState.monitor?.name}\" agar database tetap ringan.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    OutlinedButton(
                        onClick = {
                            showClearLogsDialog = false
                            viewModel.clearLogs(olderThanDays = 7)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Hapus Log > 7 Hari", color = AmberAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearLogsDialog = false
                        viewModel.clearLogs(olderThanDays = null)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDown)
                ) {
                    Text("Hapus Semua Log", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearLogsDialog = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = SlateSurface,
            title = { Text("Hapus Target Monitor?") },
            text = {
                Text(
                    "Semua data konfigurasi dan riwayat grafik latensi untuk \"${uiState.monitor?.name}\" akan dihapus permanen.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteMonitor()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralDown)
                ) {
                    Text("Hapus", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TargetOverviewCard(
    monitor: MonitorDto,
    isToggling: Boolean,
    onToggleActive: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MethodBadge(method = monitor.method)
                StatusBadge(status = monitor.lastStatus, isActive = monitor.isActive)
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (monitor.isActive) "Aktif" else "Paused",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Switch(
                    checked = monitor.isActive,
                    enabled = !isToggling,
                    onCheckedChange = onToggleActive,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = NavyBackground,
                        checkedTrackColor = EmeraldUp
                    )
                )
            }
        }

        // URL Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(NavyBackground.copy(alpha = 0.7f))
                .padding(10.dp)
        ) {
            Text(
                text = monitor.url,
                color = TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp
            )
        }

        // Metadata Specs Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            DetailSpecItem(label = "EXPECTED HTTP", value = "${monitor.expectedStatus}")
            DetailSpecItem(label = "INTERVAL", value = "${monitor.intervalMin} menit")
            DetailSpecItem(
                label = "24H UPTIME",
                value = String.format(Locale.US, "%.2f%%", monitor.uptime24h),
                valueColor = if (monitor.uptime24h >= 99.0) EmeraldUp else AmberAccent
            )
            DetailSpecItem(
                label = "FAIL STREAK",
                value = "${monitor.consecutiveFailures}x",
                valueColor = if (monitor.consecutiveFailures > 0) CoralDown else TextPrimary
            )
        }

        if (monitor.sslDaysRemaining != null) {
            val sslColor = when {
                monitor.sslDaysRemaining <= 0 -> CoralDown
                monitor.sslDaysRemaining <= 14 -> AmberAccent
                else -> EmeraldUp
            }
            val sslBg = when {
                monitor.sslDaysRemaining <= 0 -> CoralDownSoft
                monitor.sslDaysRemaining <= 14 -> AmberAccent.copy(alpha = 0.14f)
                else -> EmeraldUpSoft
            }
            val sslLabel = if (monitor.sslDaysRemaining <= 0) {
                "SSL Kedaluwarsa (${monitor.sslDaysRemaining} hari)"
            } else {
                "SSL Aktif • Sisa ${monitor.sslDaysRemaining} hari"
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(sslBg)
                    .border(1.dp, sslColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (monitor.sslDaysRemaining <= 14) Icons.Default.Warning else Icons.Default.Lock,
                        contentDescription = null,
                        tint = sslColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = sslLabel,
                        color = sslColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (!monitor.sslExpiresAt.isNullOrBlank()) {
                    Text(
                        text = formatTimestampShort(monitor.sslExpiresAt),
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        if (!monitor.expectedKeyword.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SlateElevated)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Keyword Wajib:",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Text(
                    text = monitor.expectedKeyword,
                    color = AmberAccent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun DetailSpecItem(
    label: String,
    value: String,
    valueColor: Color = TextPrimary
) {
    Column {
        Text(
            text = label,
            color = TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun ManualPingTestCard(
    isTesting: Boolean,
    pingResult: PingNowResult?,
    onTestPingClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SlateSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Endpoint Diagnostics",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "Trigger HTTP check detik ini juga & lihat raw response",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }

            Button(
                onClick = onTestPingClick,
                enabled = !isTesting,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberAccent,
                    contentColor = Color(0xFF1E1B18)
                )
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color(0xFF1E1B18)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Testing...", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                } else {
                    Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Test Ping Sekarang", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        // Hasil Live Ping + Raw Response Preview
        if (pingResult != null) {
            val statusColor = if (pingResult.isUp) EmeraldUp else CoralDown
            val bgColor = if (pingResult.isUp) EmeraldUpSoft else CoralDownSoft

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(bgColor)
                    .border(1.dp, statusColor.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (pingResult.isUp) "✓ RESPONSE VALID (UP)" else "✕ CHECK FAILED",
                        color = statusColor,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                    Text(
                        text = "HTTP ${pingResult.statusCode ?: "ERR"} • ${pingResult.responseTimeMs} ms",
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                }

                if (!pingResult.errorMessage.isNullOrBlank()) {
                    Text(
                        text = pingResult.errorMessage,
                        color = CoralDown,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "Raw Response Body Preview:",
                    color = TextSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )

                val previewText = if (pingResult.responsePreview.isNullOrBlank()) {
                    "<Empty Response Body>"
                } else {
                    pingResult.responsePreview
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 60.dp, max = 180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(NavyBackground)
                        .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = previewText,
                        color = TextPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun PingLogHistoryItem(log: PingLogDto) {
    val accent = if (log.isUp) EmeraldUp else CoralDown

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SlateSurface)
            .border(
                width = 1.dp,
                color = if (log.isUp) SlateBorder else CoralDown.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (log.isUp) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = accent,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (log.statusCode != null) "HTTP ${log.statusCode}" else "CONNECTION ERR",
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
                Text(
                    text = "${log.responseTimeMs} ms",
                    color = latencyColor(log.responseTimeMs),
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }

            if (!log.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = log.errorMessage,
                    color = CoralDown,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatTimestampShort(log.checkedAt),
                color = TextMuted,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
