package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CpuSource
import com.example.model.DeviceHealthMetrics
import com.example.model.SystemCpuMetrics
import com.example.model.SystemMemoryMetrics
import com.example.model.SystemNetworkMetrics
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TabularMetricLarge
import com.example.ui.theme.TabularMetricMedium
import com.example.ui.theme.TabularMetricSmall
import com.example.ui.util.Formatters
import java.util.Locale
import kotlin.math.abs

@Composable
fun HeroTelemetryCluster(
    cpu: SystemCpuMetrics,
    memory: SystemMemoryMetrics,
    network: SystemNetworkMetrics,
    device: DeviceHealthMetrics,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current

    val cpuAccent by animateColorAsState(
        targetValue = when {
            cpu.usagePercent >= 85f -> telemetryColors.criticalAccent
            cpu.usagePercent >= 65f -> telemetryColors.warningAccent
            else -> telemetryColors.cpuAccent
        },
        label = "cpuAccent",
    )

    val ramAccent by animateColorAsState(
        targetValue = when {
            memory.isLowMemory || memory.usagePercent >= 88f -> telemetryColors.criticalAccent
            memory.usagePercent >= 72f -> telemetryColors.warningAccent
            else -> telemetryColors.ramAccent
        },
        label = "ramAccent",
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val isCompactNarrow = maxWidth < 330.dp
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (isCompactNarrow) {
                CpuTelemetryCard(cpu = cpu, accentColor = cpuAccent, modifier = Modifier.fillMaxWidth())
                RamTelemetryCard(memory = memory, accentColor = ramAccent, modifier = Modifier.fillMaxWidth())
                NetworkCompactCard(network = network, modifier = Modifier.fillMaxWidth())
                BatteryCompactCard(device = device, modifier = Modifier.fillMaxWidth())
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CpuTelemetryCard(cpu = cpu, accentColor = cpuAccent, modifier = Modifier.weight(1f))
                    RamTelemetryCard(memory = memory, accentColor = ramAccent, modifier = Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NetworkCompactCard(network = network, modifier = Modifier.weight(1f))
                    BatteryCompactCard(device = device, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NetworkCompactCard(
    network: SystemNetworkMetrics,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    Card(
        modifier = modifier.testTag("network_telemetry_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.network_usage_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.NetworkCheck,
                    contentDescription = null,
                    tint = telemetryColors.cpuAccent,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        R.string.net_download_short,
                        Formatters.formatNetworkSpeed(network.rxSpeedBytesPerSec),
                    ),
                    style = TabularMetricMedium,
                    color = telemetryColors.ramAccent,
                    maxLines = 1,
                )
                Text(
                    text = stringResource(
                        R.string.net_upload_short,
                        Formatters.formatNetworkSpeed(network.txSpeedBytesPerSec),
                    ),
                    style = TabularMetricSmall,
                    color = telemetryColors.cpuAccent,
                    maxLines = 1,
                )
            }

            Text(
                text = stringResource(
                    R.string.net_today_total_format,
                    Formatters.formatBytesSmart(network.totalBytesToday),
                ),
                style = TabularMetricSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BatteryCompactCard(
    device: DeviceHealthMetrics,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val accent = when {
        device.batteryPercent in 0..15 && !device.isCharging -> telemetryColors.criticalAccent
        device.isCharging -> telemetryColors.ramAccent
        else -> telemetryColors.warningAccent
    }
    val pctText = if (device.batteryPercent >= 0) "${device.batteryPercent}%" else "—"
    val powerDetail = buildString {
        if (device.batteryCurrentMa != null) {
            append("${abs(device.batteryCurrentMa)} mA")
        }
        if (device.batteryPowerWatts != null) {
            if (isNotEmpty()) append(" · ")
            append(String.format(Locale.getDefault(), "%.1f W", device.batteryPowerWatts))
        }
        if (device.batteryTempCelsius != null) {
            if (isNotEmpty()) append(" · ")
            append("${device.batteryTempCelsius}°C")
        }
    }.ifEmpty {
        if (device.isCharging) stringResource(R.string.battery_charging_badge)
        else stringResource(R.string.battery_discharging_badge)
    }

    Card(
        modifier = modifier.testTag("battery_telemetry_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.battery_power_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = if (device.isCharging) {
                        Icons.Rounded.BatteryChargingFull
                    } else {
                        Icons.Rounded.BatteryStd
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pctText,
                    style = TabularMetricMedium,
                    color = accent,
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = if (device.isCharging) {
                            stringResource(R.string.battery_charging_badge)
                        } else {
                            stringResource(R.string.battery_discharging_badge)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Text(
                text = powerDetail,
                style = TabularMetricSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CpuTelemetryCard(
    cpu: SystemCpuMetrics,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val sourceLabel = if (cpu.source == CpuSource.PROC_STAT) {
        stringResource(R.string.source_proc_stat)
    } else {
        stringResource(R.string.source_freq_scale)
    }

    TelemetryMetricCard(
        title = stringResource(R.string.cpu_usage_label),
        primaryValue = Formatters.formatPercent(cpu.usagePercent),
        subtitle = stringResource(R.string.cpu_cores_format, cpu.coreCount),
        badgeText = sourceLabel,
        icon = Icons.Rounded.Speed,
        accentColor = accentColor,
        history = cpu.history,
        isWarning = false,
        modifier = modifier.testTag("cpu_telemetry_card"),
    )
}

@Composable
private fun RamTelemetryCard(
    memory: SystemMemoryMetrics,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val usedGb = memory.usedBytes / (1024.0 * 1024.0 * 1024.0)
    val totalGb = memory.totalBytes / (1024.0 * 1024.0 * 1024.0)
    val availGb = memory.availableBytes / (1024.0 * 1024.0 * 1024.0)

    TelemetryMetricCard(
        title = stringResource(R.string.ram_usage_label),
        primaryValue = Formatters.formatPercent(memory.usagePercent),
        subtitle = stringResource(R.string.ram_used_total_format, usedGb, totalGb),
        badgeText = if (memory.isLowMemory) {
            stringResource(R.string.low_memory_warning)
        } else {
            stringResource(R.string.ram_free_format, availGb)
        },
        icon = Icons.Rounded.Memory,
        accentColor = accentColor,
        history = memory.history,
        isWarning = memory.isLowMemory,
        modifier = modifier.testTag("ram_telemetry_card"),
    )
}

@Composable
private fun TelemetryMetricCard(
    title: String,
    primaryValue: String,
    subtitle: String,
    badgeText: String,
    icon: ImageVector,
    accentColor: Color,
    history: List<Float>,
    isWarning: Boolean,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.09f),
                            Color.Transparent,
                        ),
                    ),
                )
                .padding(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = primaryValue,
                style = TabularMetricLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = subtitle,
                style = TabularMetricSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(10.dp))

            LiveSparklineCanvas(
                values = history,
                lineColor = accentColor,
                gridColor = telemetryColors.gridLine,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (isWarning) {
                    telemetryColors.criticalContainer
                } else {
                    accentColor.copy(alpha = 0.12f)
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (isWarning) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = telemetryColors.criticalAccent,
                            modifier = Modifier.size(12.dp),
                        )
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isWarning) telemetryColors.criticalAccent else accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun LiveSparklineCanvas(
    values: List<Float>,
    lineColor: Color,
    gridColor: Color,
    maxValue: Float = 100f,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Subtle horizontal telemetry grid lines (25%, 50%, 75%)
        listOf(0.25f, 0.5f, 0.75f).forEach { ratio ->
            val y = h * ratio
            drawLine(
                color = gridColor.copy(alpha = 0.7f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        val effectiveMax = maxValue.coerceAtLeast(1f)
        val pointsData = if (values.size >= 2) values else listOf(values.firstOrNull() ?: 0f, values.firstOrNull() ?: 0f)
        val stepX = w / (pointsData.size - 1).coerceAtLeast(1)
        val topPadding = 3.dp.toPx()
        val usableHeight = (h - topPadding * 2).coerceAtLeast(1f)

        val linePath = Path()
        val fillPath = Path()

        var lastPoint = Offset.Zero
        pointsData.forEachIndexed { index, raw ->
            val clamped = (raw.coerceIn(0f, effectiveMax) / effectiveMax)
            val x = index * stepX
            val y = topPadding + usableHeight * (1f - clamped)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (index - 1) * stepX
                val prevClamped = (pointsData[index - 1].coerceIn(0f, effectiveMax) / effectiveMax)
                val prevY = topPadding + usableHeight * (1f - prevClamped)
                val midX = (prevX + x) / 2f
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
            lastPoint = Offset(x, y)
        }

        fillPath.lineTo(lastPoint.x, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.28f),
                    lineColor.copy(alpha = 0.01f),
                ),
            ),
        )

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )

        // Glowing endpoint beacon
        drawCircle(
            color = lineColor.copy(alpha = 0.30f),
            radius = 5.dp.toPx(),
            center = lastPoint,
        )
        drawCircle(
            color = lineColor,
            radius = 2.5.dp.toPx(),
            center = lastPoint,
        )
    }
}

@Composable
fun LivePulseBadge(
    isPaused: Boolean,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulseAlpha",
    )

    val dotColor = if (isPaused) telemetryColors.warningAccent else telemetryColors.activePulse
    val containerColor = if (isPaused) telemetryColors.warningContainer else telemetryColors.ramContainer

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
        border = BorderStroke(1.dp, dotColor.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer { alpha = if (isPaused) 1f else pulseAlpha }
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = if (isPaused) {
                    stringResource(R.string.paused_monitoring)
                } else {
                    stringResource(R.string.live_monitoring)
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = dotColor,
            )
        }
    }
}

@Composable
fun UsageAccessPromptCard(
    onOpenAppInfoClick: () -> Unit,
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = telemetryColors.warningContainer.copy(alpha = 0.55f),
        ),
        border = BorderStroke(1.dp, telemetryColors.warningAccent.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(telemetryColors.warningAccent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = telemetryColors.warningAccent,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.usage_access_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.usage_access_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, telemetryColors.warningAccent.copy(alpha = 0.3f)),
            ) {
                Text(
                    text = stringResource(R.string.usage_access_restricted_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenAppInfoClick,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, telemetryColors.warningAccent.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("unlock_restricted_settings_button"),
                ) {
                    Text(
                        text = stringResource(R.string.usage_access_step1_button),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Button(
                    onClick = onGrantClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = telemetryColors.warningAccent,
                        contentColor = Color.Black,
                    ),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("grant_usage_access_button"),
                ) {
                    Text(
                        text = stringResource(R.string.usage_access_button),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
