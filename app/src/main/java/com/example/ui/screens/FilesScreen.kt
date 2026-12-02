package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppProcessInfo
import com.example.model.FilePreviewResult
import com.example.model.PackageFileEntry
import com.example.ui.components.AppIconImage
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TabularMetricSmall
import com.example.ui.util.Formatters

enum class FileExplorerMode {
    APP_LOCATIONS,
    DIRECTORY,
}

data class FileExplorerUiState(
    val mode: FileExplorerMode = FileExplorerMode.APP_LOCATIONS,
    val currentPath: String = "/",
    val focusedAppName: String? = null,
    val entries: List<PackageFileEntry> = emptyList(),
    val searchQuery: String = "",
    val previewFile: FilePreviewResult? = null,
)

@Composable
fun FilesScreen(
    explorerState: FileExplorerUiState,
    apps: List<AppProcessInfo>,
    selfAppPath: String,
    storagePath: String,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (String) -> ImageBitmap?,
    onSelectAppLocationsMode: () -> Unit,
    onNavigateToPath: (String, String?) -> Unit,
    onNavigateUp: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onEntryClick: (PackageFileEntry) -> Unit,
    onDismissPreview: () -> Unit,
    onCopyPath: (String, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val telemetryColors = LocalTelemetryColors.current
    val query = explorerState.searchQuery.trim().lowercase()

    val filteredEntries = remember(explorerState.entries, query) {
        if (query.isEmpty()) explorerState.entries
        else explorerState.entries.filter { it.name.lowercase().contains(query) }
    }

    val filteredApps = remember(apps, query) {
        val sorted = apps.filter { !it.sourceDir.isNullOrBlank() || !it.dataDir.isNullOrBlank() }
            .sortedBy { it.appName.lowercase() }
        if (query.isEmpty()) sorted
        else sorted.filter {
            it.appName.lowercase().contains(query) ||
                it.packageName.lowercase().contains(query) ||
                (it.sourceDir?.lowercase()?.contains(query) == true)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .testTag("files_explorer_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "files_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.files_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.focusedAppName != null) {
                        Text(
                            text = explorerState.focusedAppName,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Quick-Jump Mode & Root Chips
            item(key = "quick_jump_chips") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = explorerState.mode == FileExplorerMode.APP_LOCATIONS,
                        onClick = onSelectAppLocationsMode,
                        leadingIcon = {
                            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(stringResource(R.string.files_mode_apps)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("files_chip_apps"),
                    )
                    QuickPathChip(
                        label = stringResource(R.string.files_mode_root),
                        icon = Icons.Rounded.Storage,
                        selected = explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.currentPath == "/",
                        onClick = { onNavigateToPath("/", null) },
                        testTag = "files_chip_root",
                    )
                    QuickPathChip(
                        label = stringResource(R.string.files_mode_system),
                        icon = Icons.Rounded.PhoneAndroid,
                        selected = explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.currentPath.startsWith("/system"),
                        onClick = { onNavigateToPath("/system", null) },
                        testTag = "files_chip_system",
                    )
                    QuickPathChip(
                        label = stringResource(R.string.files_mode_proc),
                        icon = Icons.Rounded.Memory,
                        selected = explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.currentPath.startsWith("/proc"),
                        onClick = { onNavigateToPath("/proc", null) },
                        testTag = "files_chip_proc",
                    )
                    QuickPathChip(
                        label = stringResource(R.string.files_mode_storage),
                        icon = Icons.Rounded.SdStorage,
                        selected = explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.currentPath.startsWith(storagePath),
                        onClick = { onNavigateToPath(storagePath, null) },
                        testTag = "files_chip_storage",
                    )
                    QuickPathChip(
                        label = stringResource(R.string.files_mode_self),
                        icon = Icons.Rounded.Folder,
                        selected = explorerState.mode == FileExplorerMode.DIRECTORY && explorerState.currentPath.startsWith(selfAppPath),
                        onClick = { onNavigateToPath(selfAppPath, null) },
                        testTag = "files_chip_self",
                    )
                }
            }

            // Search bar
            item(key = "files_search") {
                OutlinedTextField(
                    value = explorerState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.files_search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (explorerState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = stringResource(R.string.clear_search_desc),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = telemetryColors.cardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_search_input"),
                )
            }

            if (explorerState.mode == FileExplorerMode.APP_LOCATIONS) {
                items(
                    items = filteredApps,
                    key = { "loc_${it.packageName}" },
                ) { app ->
                    AppLocationCard(
                        app = app,
                        getCachedIcon = getCachedIcon,
                        loadIcon = loadIcon,
                        onOpenDirectory = { path -> onNavigateToPath(path, app.appName) },
                        onCopyPath = { path -> onCopyPath(app.appName, path) },
                    )
                }
            } else {
                // Path Breadcrumb + Up Bar
                item(key = "breadcrumb_bar") {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetryColors.cardBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconButton(
                                onClick = onNavigateUp,
                                enabled = explorerState.currentPath != "/",
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("files_up_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.files_up_desc),
                                )
                            }

                            val segments = remember(explorerState.currentPath) {
                                val parts = explorerState.currentPath.split('/').filter { it.isNotEmpty() }
                                buildList {
                                    add("/" to "/")
                                    var acc = ""
                                    parts.forEach { part ->
                                        acc = "$acc/$part"
                                        add(part to acc)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                segments.forEachIndexed { idx, (label, targetPath) ->
                                    if (idx > 0) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = label,
                                        style = TabularMetricSmall,
                                        color = if (idx == segments.lastIndex) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onNavigateToPath(targetPath, null) }
                                            .padding(horizontal = 6.dp, vertical = 4.dp),
                                    )
                                }
                            }

                            IconButton(
                                onClick = { onCopyPath("Yol", explorerState.currentPath) },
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

                if (filteredEntries.isEmpty()) {
                    item(key = "files_empty") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 36.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(44.dp),
                            )
                            Text(
                                text = stringResource(R.string.files_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = stringResource(R.string.files_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                } else {
                    items(
                        items = filteredEntries,
                        key = { it.path },
                    ) { entry ->
                        FileEntryRow(
                            entry = entry,
                            onClick = { onEntryClick(entry) },
                        )
                    }
                }
            }

            item(key = "files_bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    val preview = explorerState.previewFile
    if (preview != null) {
        FilePreviewDialog(
            preview = preview,
            onDismiss = onDismissPreview,
            onCopyContent = {
                val textToCopy = if (preview.isBinary) preview.fullPath else preview.content
                onCopyPath(preview.fileName, textToCopy)
            },
        )
    }
}

@Composable
private fun QuickPathChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
        },
        label = { Text(label, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
    )
}

@Composable
private fun AppLocationCard(
    app: AppProcessInfo,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (String) -> ImageBitmap?,
    onOpenDirectory: (String) -> Unit,
    onCopyPath: (String) -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val apkParentDir = remember(app.sourceDir) {
        app.sourceDir?.substringBeforeLast('/')?.takeIf { it.isNotBlank() }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_location_card_${app.packageName}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconImage(
                    packageName = app.packageName,
                    getCachedIcon = getCachedIcon,
                    loadIcon = loadIcon,
                    contentDescription = app.appName,
                    size = 38.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = app.packageName,
                        style = TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (app.apkSizeBytes != null && app.apkSizeBytes > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = telemetryColors.cpuContainer,
                    ) {
                        Text(
                            text = Formatters.formatBytesSmart(app.apkSizeBytes),
                            style = TabularMetricSmall,
                            color = telemetryColors.cpuAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (!app.sourceDir.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onCopyPath(app.sourceDir) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = app.sourceDir,
                        style = TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.action_copy_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (apkParentDir != null) {
                    OutlinedButton(
                        onClick = { onOpenDirectory(apkParentDir) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = stringResource(R.string.files_open_apk_dir),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!app.dataDir.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenDirectory(app.dataDir) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = stringResource(R.string.files_open_data_dir),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (!app.nativeLibDir.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { onOpenDirectory(app.nativeLibDir) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .minimumInteractiveComponentSize(),
                    ) {
                        Text(
                            text = stringResource(R.string.files_open_lib_dir),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileEntryRow(
    entry: PackageFileEntry,
    onClick: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current
    val perms = buildString {
        append(if (entry.canRead) 'r' else '-')
        append(if (entry.canWrite) 'w' else '-')
        append(if (entry.canExecute) 'x' else '-')
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetryColors.cardBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                contentDescription = null,
                tint = if (entry.isDirectory) telemetryColors.warningAccent else telemetryColors.cpuAccent,
                modifier = Modifier.size(26.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = perms,
                        style = TabularMetricSmall,
                        color = telemetryColors.ramAccent,
                    )
                    if (entry.lastModifiedMs > 0L) {
                        Text(
                            text = Formatters.formatDateTime(entry.lastModifiedMs),
                            style = TabularMetricSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!entry.isDirectory) {
                Text(
                    text = Formatters.formatBytesSmart(entry.sizeBytes),
                    style = TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FilePreviewDialog(
    preview: FilePreviewResult,
    onDismiss: () -> Unit,
    onCopyContent: () -> Unit,
) {
    val telemetryColors = LocalTelemetryColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Column {
                Text(
                    text = preview.fileName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${preview.fullPath} · ${Formatters.formatBytesSmart(preview.sizeBytes)}",
                    style = TabularMetricSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, telemetryColors.gridLine),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 340.dp),
            ) {
                Box(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = if (preview.isBinary) {
                            stringResource(R.string.files_binary_notice)
                        } else {
                            preview.content.ifBlank { "(Boş dosya)" }
                        },
                        style = TabularMetricSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCopyContent) {
                Text(stringResource(R.string.action_copy_desc))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}
