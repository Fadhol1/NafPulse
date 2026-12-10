package com.naufal.nafpulse.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.naufal.nafpulse.ui.theme.AmberAccent
import com.naufal.nafpulse.ui.theme.CoralDown
import com.naufal.nafpulse.ui.theme.CoralDownSoft
import com.naufal.nafpulse.ui.theme.EmeraldUp
import com.naufal.nafpulse.ui.theme.EmeraldUpSoft
import com.naufal.nafpulse.ui.theme.NavyBackground
import com.naufal.nafpulse.ui.theme.SlateBorder
import com.naufal.nafpulse.ui.theme.SlateSurface
import com.naufal.nafpulse.ui.theme.TextPrimary
import com.naufal.nafpulse.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMonitorScreen(
    viewModel: AddMonitorViewModel,
    onNavigateBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var methodMenuExpanded by remember { mutableStateOf(false) }
    val intervalOptions = listOf(1, 3, 5, 15)

    LaunchedEffect(uiState.isSavedSuccess) {
        if (uiState.isSavedSuccess) {
            onNavigateBack()
        }
    }

    Scaffold(
        containerColor = NavyBackground,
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
                    Text(
                        text = if (uiState.isEditMode) "Edit Target Monitor" else "Tambah Target Monitor",
                        style = MaterialTheme.typography.titleLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        if (uiState.isLoadingInitial) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = EmeraldUp)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Validation Error Banner
                if (uiState.validationError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CoralDownSoft)
                            .border(1.dp, CoralDown.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = uiState.validationError!!,
                            color = CoralDown,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // SECTION 1: Identitas Project & Endpoint
                FormSectionCard(title = "1. Identitas Project & Endpoint") {
                    Text(
                        text = "Pilih project yang sudah ada atau ketik nama project baru:",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.existingProjects.forEach { proj ->
                            val selected = uiState.projectName.equals(proj, ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateProjectName(proj) },
                                label = { Text(proj, fontSize = 12.sp) },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldUpSoft,
                                    selectedLabelColor = EmeraldUp,
                                    selectedLeadingIconColor = EmeraldUp
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.projectName,
                        onValueChange = viewModel::updateProjectName,
                        label = { Text("Project Name") },
                        placeholder = { Text("Contoh: PastiASN, Kejaksaan OKU, Portfolio") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.name,
                        onValueChange = viewModel::updateName,
                        label = { Text("Nama Target / Endpoint") },
                        placeholder = { Text("Contoh: Web Utama, API Monitoring Perkara") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.url,
                        onValueChange = viewModel::updateUrl,
                        label = { Text("URL Endpoint") },
                        placeholder = { Text("https://api.domainmu.com/health") },
                        singleLine = true,
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // SECTION 2: Konfigurasi Request & Jadwal Interval
                FormSectionCard(title = "2. Metode HTTP & Interval Pengecekan") {
                    // Dropdown Method GET / POST
                    ExposedDropdownMenuBox(
                        expanded = methodMenuExpanded,
                        onExpandedChange = { methodMenuExpanded = !methodMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = uiState.method,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("HTTP Method") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = methodMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                        )

                        ExposedDropdownMenu(
                            expanded = methodMenuExpanded,
                            onDismissRequest = { methodMenuExpanded = false }
                        ) {
                            listOf("GET", "POST").forEach { methodOption ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = methodOption,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        )
                                    },
                                    onClick = {
                                        viewModel.updateMethod(methodOption)
                                        methodMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    // Interval Selector (1, 3, 5, 15 menit)
                    Text(
                        text = "Interval Pengecekan Cron:",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        intervalOptions.forEach { min ->
                            val selected = uiState.intervalMin == min
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.updateInterval(min) },
                                label = {
                                    Text(
                                        text = "$min Menit",
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = AmberAccent
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // SECTION 3: Validasi Response (Anti-Silent DB Disconnect)
                FormSectionCard(title = "3. Validasi Status & Keyword Response") {
                    OutlinedTextField(
                        value = uiState.expectedStatus,
                        onValueChange = viewModel::updateExpectedStatus,
                        label = { Text("Expected HTTP Status Code") },
                        placeholder = { Text("200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = uiState.expectedKeyword,
                        onValueChange = viewModel::updateExpectedKeyword,
                        label = { Text("Expected Keyword / JSON Key (Opsional)") },
                        placeholder = { Text("Misal: \"status\":\"ok\" atau PastiASN") },
                        supportingText = {
                            Text(
                                text = "Jika diisi, monitor dianggap DOWN apabila teks ini tidak ditemukan di response body walau HTTP 200.",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // SECTION 4: Custom Headers & JSON Payload
                FormSectionCard(title = "4. Custom Headers & Body JSON (Opsional)") {
                    OutlinedTextField(
                        value = uiState.headersJson,
                        onValueChange = viewModel::updateHeadersJson,
                        label = { Text("Custom Headers (JSON Object)") },
                        placeholder = {
                            Text(
                                "{\n  \"Authorization\": \"Bearer eyJhbGci...\"\n}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (uiState.method == "POST") {
                        OutlinedTextField(
                            value = uiState.bodyJson,
                            onValueChange = viewModel::updateBodyJson,
                            label = { Text("Request Body Payload (JSON Object)") },
                            placeholder = {
                                Text(
                                    "{\n  \"ping\": true\n}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp
                                )
                            },
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp),
                            minLines = 3,
                            maxLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Aktifkan Pemantauan Otomatis",
                                color = TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "Langsung dipantau oleh Cron Worker setiap interval",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Switch(
                            checked = uiState.isActive,
                            onCheckedChange = viewModel::updateIsActive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = NavyBackground,
                                checkedTrackColor = EmeraldUp
                            )
                        )
                    }
                }

                // Tombol Simpan
                Button(
                    onClick = { viewModel.submitForm() },
                    enabled = !uiState.isSaving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldUp,
                        contentColor = Color(0xFF042F2E)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    if (uiState.isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = Color(0xFF042F2E)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Menyimpan & Mengecek...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Default.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.isEditMode) "Simpan Perubahan" else "Tambah & Mulai Pantau",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun FormSectionCard(
    title: String,
    content: @Composable () -> Unit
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
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = AmberAccent
        )
        content()
    }
}
