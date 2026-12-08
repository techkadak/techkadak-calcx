package com.calcx.app.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.calcx.app.update.DownloadProgress
import com.calcx.app.update.UpdateCenterUiState
import com.calcx.app.update.UpdateCenterViewModel
import com.calcx.app.update.UpdateChannel
import com.calcx.app.update.UpdateStatus
import com.calcx.app.ui.theme.Accents
import com.calcx.app.ui.theme.CalcColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateCenterScreen(
    onBack: () -> Unit,
    onOpenReleaseNotes: (String?) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: UpdateCenterViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var subscreen by rememberSaveable { mutableStateOf("") }

    if (subscreen == "release") {
        ReleaseNotesScreen(
            manifest = state.latest,
            onBack = { subscreen = "" }
        )
        return
    }
    if (subscreen == "history") {
        UpdateHistoryScreen(
            history = state.history,
            onBack = { subscreen = "" }
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Update Center", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            VersionCard(state)
            StatusCard(state)
            when (state.status) {
                UpdateStatus.CHECKING -> CheckingSkeleton(viewModel)
                UpdateStatus.UPDATE_AVAILABLE, UpdateStatus.UPDATE_RECOMMENDED, UpdateStatus.UPDATE_CRITICAL -> {
                    AvailableActions(viewModel, state, onOpenReleaseNotes = { subscreen = "release" })
                }
                UpdateStatus.DOWNLOAD_WAITING, UpdateStatus.DOWNLOADING, UpdateStatus.DOWNLOAD_PAUSED -> {
                    DownloadCard(state, viewModel)
                }
                UpdateStatus.VERIFYING, UpdateStatus.UPDATE_READY, UpdateStatus.INSTALLATION_PENDING -> {
                    ReadyCard(viewModel, state)
                }
                UpdateStatus.FAILED -> ErrorCard(state, viewModel)
                else -> {}
            }
            SettingsCard(state, viewModel, onOpenHistory = { subscreen = "history" })
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun VersionCard(state: UpdateCenterUiState) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))),
                contentAlignment = Alignment.Center
            ) {
                Text("CX", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color.White)
            }
            Spacer(Modifier.width(16.dp))
            Column {
                Text(
                    "CALCX",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Installed ${state.installedVersion} (${state.installedVersionCode})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            ChannelBadge(state.channel)
        }
    }
}

@Composable
private fun ChannelBadge(channel: UpdateChannel) {
    val color = when (channel) {
        UpdateChannel.STABLE -> Color(0xFF2E7D32)
        UpdateChannel.BETA -> Color(0xFFE65100)
        UpdateChannel.DEVELOPER -> Color(0xFF6A1B9A)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(channel.label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun StatusCard(state: UpdateCenterUiState) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            statusColor(
                                state.status,
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.error
                            )
                        )
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    statusLabel(state.status),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(Modifier.height(12.dp))
            val latest = state.latest
            if (latest != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    InfoCell("Latest version", "${latest.versionName}")
                    InfoCell("Version code", "${latest.versionCode}")
                    InfoCell("Size", formatSize(latest.fileSizeBytes))
                }
                Spacer(Modifier.height(12.dp))
                if (latest.publishedAt.isNotBlank()) {
                    Text(
                        "Released ${formatDate(latest.publishedAt)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }
            } else {
                InfoCell("Latest available", "—")
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "Last checked: ${if (state.lastCheck > 0) formatTimestamp(state.lastCheck) else "never"}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun InfoCell(label: String, value: String) {
    Column {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CheckingSkeleton(viewModel: UpdateCenterViewModel) {
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text(
                "Checking for updates…",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "Fetching the latest release manifest",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.checkForUpdates()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Check again")
            }
        }
    }
}

@Composable
private fun AvailableActions(
    viewModel: UpdateCenterViewModel,
    state: UpdateCenterUiState,
    onOpenReleaseNotes: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    val latest = state.latest ?: return
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text(
                if (state.status == UpdateStatus.UPDATE_CRITICAL) "⚠ Critical update available" else "A new version is available",
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            if (latest.releaseNotes.isNotEmpty()) {
                Text(
                    latest.releaseNotes.take(2).joinToString(" • "),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    maxLines = 2
                )
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    viewModel.startDownload()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Download Update (${formatSize(latest.fileSizeBytes)})", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.startDownload()
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("Download Now")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "View Release Notes",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenReleaseNotes)
                    .padding(8.dp).animateContentSize()
            )
        }
    }
}

@Composable
private fun DownloadCard(state: UpdateCenterUiState, viewModel: UpdateCenterViewModel) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(state.progress)
            Spacer(Modifier.height(12.dp))
            Text(
                when (state.status) {
                    UpdateStatus.DOWNLOAD_WAITING -> "Waiting for network…"
                    UpdateStatus.DOWNLOAD_PAUSED -> "Download paused"
                    else -> "Downloading ${state.progress.percent}%"
                },
                fontWeight = FontWeight.Bold
            )
            Text(
                "${formatSize(state.progress.downloadedBytes)} / ${formatSize(state.progress.totalBytes)} · ${state.progress.speedLabel}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(12.dp))
            Row {
                FilledTonalButton(onClick = viewModel::cancelDownload) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun CircularProgressIndicator(progress: DownloadProgress) {
    val animated by animateFloatAsState(progress.fraction, label = "progress")
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progressColor = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier.size(120.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = progressColor,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text("${progress.percent}%", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
    }
}

@Composable
private fun ReadyCard(viewModel: UpdateCenterViewModel, state: UpdateCenterUiState) {
    val haptics = LocalHapticFeedback.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f))
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text(
                when (state.status) {
                    UpdateStatus.VERIFYING -> "Verifying downloaded update…"
                    UpdateStatus.UPDATE_READY -> "Update ready to install"
                    else -> "Installation pending"
                },
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(12.dp))
            if (state.status != UpdateStatus.VERIFYING) {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.installUpdate()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Install Update", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ErrorCard(state: UpdateCenterUiState, viewModel: UpdateCenterViewModel) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text("Update failed", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(friendlyError(state.lastError), color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row {
                FilledTonalButton(onClick = viewModel::checkForUpdates) {
                    Text("Retry")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = viewModel::clearError) {
                    Text("Dismiss")
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    state: UpdateCenterUiState,
    viewModel: UpdateCenterViewModel,
    onOpenHistory: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            Text("Update Settings", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            SettingRow("Stable", state.channel == UpdateChannel.STABLE) {
                viewModel.setChannel(UpdateChannel.STABLE)
            }
            SettingRow("Beta", state.channel == UpdateChannel.BETA) {
                viewModel.setChannel(UpdateChannel.BETA)
            }
            SettingRow("Developer", state.channel == UpdateChannel.DEVELOPER) {
                viewModel.setChannel(UpdateChannel.DEVELOPER)
            }
            Spacer(Modifier.height(8.dp))
            SwitchRow("Automatic update check", state.autoCheck, viewModel::setAutoCheck)
            SwitchRow("Notify me about new updates", state.notifyEnabled, viewModel::setNotifyEnabled)
            SwitchRow("Download over Wi-Fi only", state.wifiOnly, viewModel::setWifiOnly)
            SwitchRow("Allow mobile data downloads", state.mobileDataAllowed, viewModel::setMobileDataAllowed)
            Spacer(Modifier.height(8.dp))
            FrequencyRow(state.checkFrequencyMinutes, viewModel::setCheckFrequency)
            Spacer(Modifier.height(8.dp))
            ClearTempRow(viewModel)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenHistory).padding(4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Update history", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "View →",
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun FrequencyRow(currentMinutes: Int, onSelect: (Int) -> Unit) {
    val options = listOf(60 to "Hourly", 240 to "Every 4 hours", 1440 to "Daily", 10080 to "Weekly")
    val currentLabel = options.firstOrNull { it.first == currentMinutes }?.second ?: "Every 4 hours"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("Check frequency", fontSize = 14.sp)
        Text(
            currentLabel,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    val idx = options.indexOfFirst { it.first == currentMinutes }
                    val next = options[(idx + 1) % options.size].first
                    onSelect(next)
                }
                .padding(6.dp)
        )
    }
}

@Composable
private fun ClearTempRow(viewModel: UpdateCenterViewModel) {
    var cleared by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (cleared) "Temporary files cleared ✓" else "Clear temporary update files", fontSize = 14.sp)
        Text(
            "Clear",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    viewModel.clearTemporaryFiles()
                    cleared = true
                }
                .padding(6.dp)
        )
    }
}

@Composable
private fun SettingRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.1f) else Color.Transparent
        ).padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
        if (selected) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp)
        androidx.compose.material3.Switch(
            checked = checked,
            onCheckedChange = onToggle
        )
    }
}

private fun statusColor(status: UpdateStatus, accent: Color, error: Color): Color = when (status) {
    UpdateStatus.UP_TO_DATE -> Color(0xFF2E7D32)
    UpdateStatus.UPDATE_CRITICAL -> Color(0xFFD32F2F)
    UpdateStatus.UPDATE_AVAILABLE, UpdateStatus.UPDATE_RECOMMENDED -> accent
    UpdateStatus.COMPLETED -> Color(0xFF2E7D32)
    UpdateStatus.FAILED -> error
    else -> Color(0xFF9AA0AE)
}

private fun statusLabel(status: UpdateStatus): String = when (status) {
    UpdateStatus.IDLE -> "Idle"
    UpdateStatus.CHECKING -> "Checking for updates…"
    UpdateStatus.UP_TO_DATE -> "App is up to date"
    UpdateStatus.UPDATE_AVAILABLE -> "New update available"
    UpdateStatus.UPDATE_RECOMMENDED -> "Update recommended"
    UpdateStatus.UPDATE_CRITICAL -> "Critical update available"
    UpdateStatus.DOWNLOAD_WAITING -> "Download waiting"
    UpdateStatus.DOWNLOADING -> "Downloading"
    UpdateStatus.DOWNLOAD_PAUSED -> "Download paused"
    UpdateStatus.VERIFYING -> "Verifying update"
    UpdateStatus.UPDATE_READY -> "Update ready"
    UpdateStatus.INSTALLATION_PENDING -> "Installation pending"
    UpdateStatus.COMPLETED -> "Update completed"
    UpdateStatus.FAILED -> "Update failed"
    UpdateStatus.CANCELLED -> "Update cancelled"
}

/** Maps raw internal error strings to friendly, user-facing messages. */
private fun friendlyError(raw: String?): String {
    val r = raw?.lowercase() ?: return "Something went wrong. Please try again."
    return when {
        "unable to resolve host" in r || "network" in r ->
            "No internet connection. Check your connection and try again."
        "timeout" in r || "timed out" in r ->
            "The update server took too long to respond. Try again later."
        "server error 5" in r || "server error 4" in r -> "The update server is busy. Try again later."
        "signature" in r -> "The update could not be verified. This release may be tampered with."
        "checksum" in r -> "The download was corrupted. Please retry the download."
        "certificate" in r -> "This update is not signed by CALCX. Download rejected."
        "downgrade" in r -> "This update is older than your current version."
        "storage" in r || "space" in r -> "Not enough storage space on your device."
        "package" in r -> "This update does not match CALCX."
        "manifest" in r -> "The update information is invalid. Server may be misconfigured."
        else -> r.replaceFirstChar { it.uppercase() } + " Please try again."
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb)
    else String.format(Locale.US, "%.0f KB", bytes / 1024.0)
}

private fun formatTimestamp(ts: Long): String =
    SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(Date(ts))

private fun formatDate(iso: String): String {
    return try {
        val parsed = java.time.OffsetDateTime.parse(iso)
        SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(parsed.toInstant().toEpochMilli()))
    } catch (e: Exception) {
        iso
    }
}


