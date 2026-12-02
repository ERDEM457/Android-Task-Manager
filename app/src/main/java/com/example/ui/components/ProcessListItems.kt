package com.example.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.R
import com.example.model.AppProcessInfo
import com.example.model.PackageFileEntry
import com.example.model.ProcessState
import com.example.model.StandbyBucket
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TabularMetricMedium
import com.example.ui.theme.TabularMetricSmall
import com.example.ui.util.Formatters

@Composable
fun AppIconImage(
    drawable: Drawable?,
    contentDescription: String,
    size: Dp = 42.dp,
    modifier: Modifier = Modifier,
) {
    val bitmap = remember(drawable) {
        runCatching { drawable?.toBitmap(width = 96, height = 96)?.asImageBitmap() }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Android,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(size * 0.55f),
            )
        }
    }
}

@Composable
fun ProcessRowCard(
    process: AppProcessInfo,
    iconDrawable: Drawable?,
    nowMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val (stateColor, stateContainer) = stateColors(process.state)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("process_card_${process.packageName}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(contentAlignment = Alignment.BottomEnd) {
                AppIconImage(
                    drawable = iconDrawable,
                    contentDescription = process.appName,
                    size = 42.dp,
                )
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(stateColor),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = process.appName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (process.pid != null) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = stringResource(R.string.pid_format, process.pid),
                                style = TabularMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = stateContainer,
                    ) {
                        Text(
                            text = Formatters.processStateLabel(process.state),
                            style = MaterialTheme.typography.labelSmall,
                            color = stateColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }

                    val secondaryInfo = when {
                        process.foregroundTimeMs > 0L ->
                            Formatters.formatDurationMs(process.foregroundTimeMs)
                        process.lastTimeUsedMs > 0L ->
                            Formatters.formatRelativeTime(process.lastTimeUsedMs, nowMs)
                        else -> process.packageName
                    }
                    Text(
                        text = secondaryInfo,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Right telemetry column: CPU % and Memory MB
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (process.cpuPercent != null) {
                    val cpuColor = when {
                        process.cpuPercent >= 25f -> telemetryColors.criticalAccent
                        process.cpuPercent >= 10f -> telemetryColors.warningAccent
                        else -> telemetryColors.cpuAccent
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "CPU",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Formatters.formatPercent(process.cpuPercent),
                            style = TabularMetricMedium,
                            color = cpuColor,
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.size(11.dp),
                        )
                        Text(
                            text = stringResource(R.string.metric_sandbox_protected),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (process.memoryPssKb != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "RAM",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = Formatters.formatMemoryKb(process.memoryPssKb),
                            style = TabularMetricSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = telemetryColors.ramAccent,
                        )
                    }
                } else {
                    Text(
                        text = if (process.lastTimeUsedMs > 0L) {
                            Formatters.formatRelativeTime(process.lastTimeUsedMs, nowMs)
                        } else {
                            "RAM —"
                        },
                        style = TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessDetailBottomSheet(
    process: AppProcessInfo,
    iconDrawable: Drawable?,
    nowMs: Long,
    onDismiss: () -> Unit,
    onKillBackground: (AppProcessInfo) -> Unit,
    onOpenFileLocation: (AppProcessInfo) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onLaunchApp: (String) -> Unit,
    onCopyText: (String, String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val telemetryColors = LocalTelemetryColors.current
    val (stateColor, stateContainer) = stateColors(process.state)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppIconImage(
                    drawable = iconDrawable,
                    contentDescription = process.appName,
                    size = 54.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = process.appName,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCopyText(process.appName, process.packageName) }
                            .padding(vertical = 2.dp),
                    ) {
                        Text(
                            text = process.packageName,
                            style = TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.action_copy_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = stateContainer,
                        ) {
                            Text(
                                text = Formatters.processStateLabel(process.state),
                                style = MaterialTheme.typography.labelSmall,
                                color = stateColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                        if (process.pid != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = stringResource(R.string.pid_format, process.pid),
                                    style = TabularMetricSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.detail_close_desc),
                    )
                }
            }

            // Live CPU & Memory Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                DetailMetricTile(
                    label = stringResource(R.string.detail_cpu_title),
                    value = process.cpuPercent?.let { Formatters.formatPercent(it) }
                        ?: stringResource(R.string.metric_sandbox_protected),
                    accentColor = telemetryColors.cpuAccent,
                    modifier = Modifier.weight(1f),
                )
                DetailMetricTile(
                    label = stringResource(R.string.detail_ram_title),
                    value = process.memoryPssKb?.let { Formatters.formatMemoryKb(it) }
                        ?: stringResource(R.string.metric_sandbox_protected),
                    subValue = process.memorySharePercent?.let {
                        "${Formatters.formatPercent(it)} RAM"
                    },
                    accentColor = telemetryColors.ramAccent,
                    modifier = Modifier.weight(1f),
                )
            }

            // Memory Breakdown (when OS exposes process PSS)
            if (process.memoryPssKb != null && process.memoryPssKb > 0) {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    ),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.detail_memory_breakdown),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        val total = process.memoryPssKb.toFloat().coerceAtLeast(1f)
                        MemoryBreakdownRow(
                            label = stringResource(R.string.detail_native_pss),
                            kb = process.nativePssKb ?: 0,
                            fraction = (process.nativePssKb ?: 0) / total,
                            color = telemetryColors.cpuAccent,
                        )
                        MemoryBreakdownRow(
                            label = stringResource(R.string.detail_dalvik_pss),
                            kb = process.dalvikPssKb ?: 0,
                            fraction = (process.dalvikPssKb ?: 0) / total,
                            color = telemetryColors.ramAccent,
                        )
                        MemoryBreakdownRow(
                            label = stringResource(R.string.detail_other_pss),
                            kb = process.otherPssKb ?: 0,
                            fraction = (process.otherPssKb ?: 0) / total,
                            color = telemetryColors.warningAccent,
                        )
                        if (process.privateDirtyKb != null) {
                            HorizontalDivider(color = telemetryColors.gridLine)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.detail_private_dirty),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = Formatters.formatMemoryKb(process.privateDirtyKb),
                                    style = TabularMetricSmall,
                                )
                            }
                        }
                    }
                }
            } else {
                // Transparent explanation of Android 8+ SELinux sandbox
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    ),
                    border = BorderStroke(1.dp, telemetryColors.cardBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = telemetryColors.cpuAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.detail_sandbox_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Activity & Metadata table
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                ),
                border = BorderStroke(1.dp, telemetryColors.cardBorder),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeyValueRow(
                        label = stringResource(R.string.detail_fg_time),
                        value = Formatters.formatDurationMs(process.foregroundTimeMs),
                    )
                    KeyValueRow(
                        label = stringResource(R.string.detail_fgs_time),
                        value = Formatters.formatDurationMs(process.fgServiceTimeMs),
                    )
                    KeyValueRow(
                        label = stringResource(R.string.detail_last_active),
                        value = Formatters.formatRelativeTime(process.lastTimeUsedMs, nowMs),
                    )
                    if (process.standbyBucket != StandbyBucket.UNKNOWN) {
                        KeyValueRow(
                            label = stringResource(R.string.detail_standby_bucket),
                            value = Formatters.standbyBucketLabel(process.standbyBucket),
                        )
                    }
                    if (!process.versionName.isNullOrBlank()) {
                        KeyValueRow(
                            label = stringResource(R.string.detail_version),
                            value = process.versionName,
                        )
                    }
                    if (process.apkSizeBytes != null && process.apkSizeBytes > 0L) {
                        KeyValueRow(
                            label = stringResource(R.string.detail_apk_size),
                            value = Formatters.formatBytesSmart(process.apkSizeBytes),
                        )
                    }
                }
            }

            // Primary Actions Row 1: Görevi Sonlandır & Dosya Konumunu Aç
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (!process.isSelfProcess) {
                        Button(
                            onClick = { onKillBackground(process) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = telemetryColors.criticalContainer,
                                contentColor = telemetryColors.criticalAccent,
                            ),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("kill_process_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.StopCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_kill_bg),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { onOpenFileLocation(process) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("open_file_location_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_open_file_location),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Secondary Actions Row 2: Zorla Durdur / Sistem & Uygulamayı Aç
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { onOpenAppInfo(process.packageName) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("app_info_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_app_info),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (!process.isSelfProcess) {
                        OutlinedButton(
                            onClick = { onLaunchApp(process.packageName) },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("launch_app_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_open_app),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FileLocationDialog(
    process: AppProcessInfo,
    entries: List<PackageFileEntry>,
    onDismiss: () -> Unit,
    onCopyPath: (String, String) -> Unit,
    onOpenFileManager: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.file_location_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                process.sourceDir?.let { apkPath ->
                    PathCard(
                        label = stringResource(R.string.file_location_apk_path),
                        path = apkPath,
                        borderColor = telemetryColors.cardBorder,
                        onCopy = { onCopyPath(process.appName, apkPath) },
                    )
                }
                process.dataDir?.let { dataPath ->
                    PathCard(
                        label = stringResource(R.string.file_location_data_dir),
                        path = dataPath,
                        borderColor = telemetryColors.cardBorder,
                        onCopy = { onCopyPath(process.appName, dataPath) },
                    )
                }
                process.nativeLibDir?.let { libPath ->
                    PathCard(
                        label = stringResource(R.string.file_location_native_dir),
                        path = libPath,
                        borderColor = telemetryColors.cardBorder,
                        onCopy = { onCopyPath(process.appName, libPath) },
                    )
                }

                Text(
                    text = stringResource(R.string.file_location_folder_files),
                    style = MaterialTheme.typography.titleSmall,
                )

                if (entries.isEmpty()) {
                    Text(
                        text = stringResource(R.string.file_location_no_files),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Card(
                        shape = MaterialTheme.shapes.small,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        ),
                        border = BorderStroke(1.dp, telemetryColors.gridLine),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            entries.take(12).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (entry.isDirectory) {
                                            Icons.Rounded.Folder
                                        } else {
                                            Icons.Rounded.Description
                                        },
                                        contentDescription = null,
                                        tint = if (entry.isDirectory) {
                                            telemetryColors.warningAccent
                                        } else {
                                            telemetryColors.cpuAccent
                                        },
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = entry.name,
                                        style = TabularMetricSmall,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!entry.isDirectory && entry.sizeBytes > 0L) {
                                        Text(
                                            text = Formatters.formatBytesSmart(entry.sizeBytes),
                                            style = TabularMetricSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpenFileManager,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_system_file_manager_button"),
            ) {
                Text(stringResource(R.string.action_open_file_manager))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("close_file_location_button"),
            ) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun PathCard(
    label: String,
    path: String,
    borderColor: Color,
    onCopy: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = path,
                    style = TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(
                onClick = onCopy,
                modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.action_copy_desc),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
    label: String,
    value: String,
    accentColor: Color,
    subValue: String? = null,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.08f)),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = TabularMetricMedium,
                color = accentColor,
                maxLines = 1,
            )
            if (subValue != null) {
                Text(
                    text = subValue,
                    style = TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MemoryBreakdownRow(
    label: String,
    kb: Int,
    fraction: Float,
    color: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = Formatters.formatMemoryKb(kb),
                style = TabularMetricSmall,
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = color.copy(alpha = 0.16f),
            strokeCap = StrokeCap.Round,
        )
    }
}

@Composable
private fun KeyValueRow(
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
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = TabularMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun stateColors(state: ProcessState): Pair<Color, Color> {
    val telemetryColors = LocalTelemetryColors.current
    return when (state) {
        ProcessState.FOREGROUND -> telemetryColors.ramAccent to telemetryColors.ramContainer
        ProcessState.FOREGROUND_SERVICE -> telemetryColors.cpuAccent to telemetryColors.cpuContainer
        ProcessState.BACKGROUND -> telemetryColors.warningAccent to telemetryColors.warningContainer
        ProcessState.CACHED -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceVariant
        ProcessState.STANDBY -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f) to
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    }
}
