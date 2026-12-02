package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CoreFrequencyInfo
import com.example.model.ThemePreference
import com.example.ui.TaskManagerUiState
import com.example.ui.components.LiveSparklineCanvas
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TabularMetricSmall
import com.example.ui.util.Formatters
import java.util.Locale
import kotlin.math.abs

@Composable
fun SystemScreen(
    uiState: TaskManagerUiState,
    onSamplingIntervalChange: (Long) -> Unit,
    onShowSystemAppsChange: (Boolean) -> Unit,
    onThemePreferenceChange: (ThemePreference) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    val telemetryColors = LocalTelemetryColors.current

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .testTag("system_info_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "system_header") {
                Text(
                    text = stringResource(R.string.system_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (snapshot != null) {
                // Network Monitor Section
                item(key = "network_monitor_card") {
                    val net = snapshot.network
                    val peakKbps = remember(net.speedHistoryKbps) {
                        (net.speedHistoryKbps.maxOrNull() ?: 64f).coerceAtLeast(64f)
                    }
                    val topNetApps = remember(snapshot.processes) {
                        snapshot.processes
                            .filter { it.totalNetworkBytes > 0L }
                            .sortedByDescending { it.totalNetworkBytes }
                            .take(5)
                    }

                    SectionCard(
                        title = stringResource(R.string.section_network_monitor),
                        icon = Icons.Rounded.NetworkCheck,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LiveSparklineCanvas(
                                values = net.speedHistoryKbps,
                                lineColor = telemetryColors.cpuAccent,
                                gridColor = telemetryColors.gridLine,
                                maxValue = peakKbps,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp),
                            )

                            SystemMetricRow(
                                label = stringResource(R.string.net_live_download),
                                value = Formatters.formatNetworkSpeed(net.rxSpeedBytesPerSec),
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.net_live_upload),
                                value = Formatters.formatNetworkSpeed(net.txSpeedBytesPerSec),
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.net_wifi_today),
                                value = "↓ ${Formatters.formatBytesSmart(net.wifiRxBytesToday)} · ↑ ${Formatters.formatBytesSmart(net.wifiTxBytesToday)}",
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.net_mobile_today),
                                value = "↓ ${Formatters.formatBytesSmart(net.mobileRxBytesToday)} · ↑ ${Formatters.formatBytesSmart(net.mobileTxBytesToday)}",
                            )

                            if (topNetApps.isNotEmpty()) {
                                HorizontalDivider(color = telemetryColors.gridLine)
                                Text(
                                    text = stringResource(R.string.net_top_apps_title),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                topNetApps.forEach { app ->
                                    SystemMetricRow(
                                        label = app.appName,
                                        value = Formatters.formatBytesSmart(app.totalNetworkBytes),
                                    )
                                }
                            } else if (!snapshot.hasUsageAccess) {
                                Text(
                                    text = stringResource(R.string.net_permission_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Battery & Power Monitor Section
                item(key = "battery_power_card") {
                    val dev = snapshot.device
                    SectionCard(
                        title = stringResource(R.string.section_battery_monitor),
                        icon = if (dev.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val batteryText = buildString {
                                if (dev.batteryPercent >= 0) append("${dev.batteryPercent}%")
                                if (dev.batteryTempCelsius != null) {
                                    if (isNotEmpty()) append(" · ")
                                    append("${dev.batteryTempCelsius}°C")
                                }
                                append(if (dev.isCharging) " (Şarj)" else " (Deşarj)")
                            }
                            SystemMetricRow(
                                label = stringResource(R.string.battery_label),
                                value = batteryText,
                            )
                            dev.batteryCurrentMa?.let { ma ->
                                SystemMetricRow(
                                    label = stringResource(R.string.battery_current_label),
                                    value = "${abs(ma)} mA",
                                )
                            }
                            dev.batteryPowerWatts?.let { watts ->
                                SystemMetricRow(
                                    label = stringResource(R.string.battery_power_watts_label),
                                    value = String.format(Locale.getDefault(), "%.2f W", watts),
                                )
                            }
                            dev.batteryVoltageMv?.let { mv ->
                                SystemMetricRow(
                                    label = stringResource(R.string.battery_voltage_label),
                                    value = String.format(Locale.getDefault(), "%.2f V", mv / 1000f),
                                )
                            }
                            dev.batteryChargeCounterMah?.let { mah ->
                                SystemMetricRow(
                                    label = stringResource(R.string.battery_charge_counter_label),
                                    value = "$mah mAh",
                                )
                            }
                            SystemMetricRow(
                                label = stringResource(R.string.thermal_label),
                                value = Formatters.thermalStatusLabel(dev.thermalStatusCode),
                            )
                        }
                    }
                }

                // CPU Core Frequencies Card
                item(key = "cpu_cores_card") {
                    SectionCard(
                        title = stringResource(R.string.section_cpu_cores),
                        icon = Icons.Rounded.DeveloperBoard,
                    ) {
                        val cores = snapshot.cpu.cores
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            cores.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    pair.forEach { core ->
                                        CoreFrequencyTile(
                                            core = core,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Memory /proc/meminfo Card
                item(key = "memory_detail_card") {
                    SectionCard(
                        title = stringResource(R.string.section_memory_proc),
                        icon = Icons.Rounded.Memory,
                    ) {
                        val mem = snapshot.memory
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemMetricRow(
                                label = stringResource(R.string.mem_total),
                                value = Formatters.formatBytesToGb(mem.totalBytes),
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.mem_available),
                                value = Formatters.formatBytesSmart(mem.availableBytes),
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.mem_free),
                                value = Formatters.formatBytesSmart(mem.freeBytes),
                            )
                            if (mem.cachedBytes > 0L) {
                                SystemMetricRow(
                                    label = stringResource(R.string.mem_cached),
                                    value = Formatters.formatBytesSmart(mem.cachedBytes),
                                )
                            }
                            if (mem.buffersBytes > 0L) {
                                SystemMetricRow(
                                    label = stringResource(R.string.mem_buffers),
                                    value = Formatters.formatBytesSmart(mem.buffersBytes),
                                )
                            }
                            if (mem.swapTotalBytes > 0L) {
                                val swapUsed = (mem.swapTotalBytes - mem.swapFreeBytes).coerceAtLeast(0L)
                                SystemMetricRow(
                                    label = stringResource(R.string.mem_swap),
                                    value = "${Formatters.formatBytesSmart(swapUsed)} / ${Formatters.formatBytesSmart(mem.swapTotalBytes)}",
                                )
                            }
                        }
                    }
                }

                // Device & Background Optimization Card
                item(key = "device_thermal_card") {
                    val dev = snapshot.device
                    SectionCard(
                        title = stringResource(R.string.section_device_thermal),
                        icon = Icons.Rounded.Devices,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SystemMetricRow(
                                label = stringResource(R.string.device_model_label),
                                value = "${dev.deviceModel} · ${dev.abi}",
                            )
                            SystemMetricRow(
                                label = "Android",
                                value = dev.androidVersion,
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.uptime_label),
                                value = Formatters.formatDurationMs(dev.uptimeMillis),
                            )
                            SystemMetricRow(
                                label = stringResource(R.string.bg_optimization_label),
                                value = stringResource(R.string.bg_optimization_value),
                            )
                        }
                    }
                }
            }

            // Sampling & Display Preferences Card
            item(key = "settings_card") {
                SectionCard(
                    title = stringResource(R.string.section_sampling_settings),
                    icon = Icons.Rounded.Tune,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.sampling_interval_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val intervals = listOf(
                            500L to stringResource(R.string.interval_fast),
                            1000L to stringResource(R.string.interval_normal),
                            2000L to stringResource(R.string.interval_balanced),
                            5000L to stringResource(R.string.interval_battery),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            intervals.forEach { (ms, label) ->
                                FilterChip(
                                    selected = uiState.preferences.samplingIntervalMs == ms,
                                    onClick = { onSamplingIntervalChange(ms) },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("interval_chip_$ms"),
                                )
                            }
                        }

                        HorizontalDivider(color = telemetryColors.gridLine)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.show_system_apps_label),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    text = stringResource(R.string.show_system_apps_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = uiState.preferences.showSystemApps,
                                onCheckedChange = onShowSystemAppsChange,
                                modifier = Modifier.testTag("show_system_apps_switch"),
                            )
                        }

                        HorizontalDivider(color = telemetryColors.gridLine)

                        Text(
                            text = stringResource(R.string.dark_theme_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val themes = listOf(
                                ThemePreference.DARK to stringResource(R.string.theme_dark),
                                ThemePreference.LIGHT to stringResource(R.string.theme_light),
                                ThemePreference.SYSTEM to stringResource(R.string.theme_system),
                            )
                            themes.forEach { (pref, label) ->
                                FilterChip(
                                    selected = uiState.preferences.themePreference == pref,
                                    onClick = { onThemePreferenceChange(pref) },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("theme_chip_${pref.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            content()
        }
    }
}

@Composable
private fun CoreFrequencyTile(
    core: CoreFrequencyInfo,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val ratio = if (core.isOnline && core.maxMhz > 0) {
        (core.currentMhz.toFloat() / core.maxMhz.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
        border = BorderStroke(1.dp, telemetryColors.gridLine),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.core_label_format, core.coreIndex),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (!core.isOnline) {
                        stringResource(R.string.freq_offline)
                    } else if (core.currentMhz > 0) {
                        stringResource(R.string.freq_mhz_format, core.currentMhz)
                    } else {
                        "—"
                    },
                    style = TabularMetricSmall,
                    color = telemetryColors.cpuAccent,
                )
            }
            LinearProgressIndicator(
                progress = { ratio },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = telemetryColors.cpuAccent,
                trackColor = telemetryColors.cpuAccent.copy(alpha = 0.14f),
                strokeCap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun SystemMetricRow(
    label: String,
    value: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        )
        Text(
            text = value,
            style = TabularMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
