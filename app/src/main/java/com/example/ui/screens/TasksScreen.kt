package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppProcessInfo
import com.example.model.FilterOption
import com.example.model.SortOption
import com.example.ui.TaskManagerUiState
import com.example.ui.components.HeroTelemetryCluster
import com.example.ui.components.LivePulseBadge
import com.example.ui.components.ProcessRowCard
import com.example.ui.components.UsageAccessPromptCard
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.theme.TabularMetricSmall

@Composable
fun TasksScreen(
    uiState: TaskManagerUiState,
    getCachedIcon: (String) -> ImageBitmap?,
    loadIcon: suspend (String) -> ImageBitmap?,
    onTogglePaused: () -> Unit,
    onRefreshNow: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (FilterOption) -> Unit,
    onSelectSort: (SortOption) -> Unit,
    onSelectProcess: (AppProcessInfo) -> Unit,
    onOpenOwnAppDetails: () -> Unit,
    onGrantUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (uiState.isLoading && snapshot == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            return@Box
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 880.dp)
                .testTag("tasks_process_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Header Row
            item(key = "header_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        LivePulseBadge(isPaused = uiState.isPaused)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        IconButton(
                            onClick = onTogglePaused,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pause_resume_button"),
                        ) {
                            Icon(
                                imageVector = if (uiState.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = stringResource(R.string.toggle_pause_desc),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        IconButton(
                            onClick = onRefreshNow,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("refresh_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.refresh_now_desc),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Live CPU, RAM, Network & Battery Hero Cluster
            if (snapshot != null) {
                item(key = "hero_telemetry") {
                    HeroTelemetryCluster(
                        cpu = snapshot.cpu,
                        memory = snapshot.memory,
                        network = snapshot.network,
                        device = snapshot.device,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                // Usage Access Permission Prompt if not yet granted
                item(key = "usage_access_banner") {
                    AnimatedVisibility(visible = !snapshot.hasUsageAccess) {
                        UsageAccessPromptCard(
                            onOpenAppInfoClick = onOpenOwnAppDetails,
                            onGrantClick = onGrantUsageAccess,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }

            // Search Field
            item(key = "search_bar") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.search_apps_hint),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button"),
                            ) {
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
                        unfocusedBorderColor = LocalTelemetryColors.current.cardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input"),
                )
            }

            // Filter Chips + Sort Control
            item(key = "filter_sort_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterOption.entries.forEach { option ->
                            val selected = uiState.filterOption == option
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(option) },
                                label = {
                                    Text(
                                        text = filterLabel(option),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("filter_chip_${option.name.lowercase()}"),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.active_processes_count_format,
                                    uiState.activeProcessCount,
                                    uiState.filteredProcesses.size,
                                ),
                                style = TabularMetricSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }

                        SortSelectorButton(
                            selectedSort = uiState.sortOption,
                            onSelectSort = onSelectSort,
                        )
                    }
                }
            }

            // Process List or Empty State
            if (uiState.filteredProcesses.isEmpty()) {
                item(key = "empty_state") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SearchOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            text = stringResource(R.string.empty_list_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = stringResource(R.string.empty_list_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                val nowMs = snapshot?.timestampMs ?: System.currentTimeMillis()
                items(
                    items = uiState.filteredProcesses,
                    key = { it.packageName },
                ) { process ->
                    ProcessRowCard(
                        process = process,
                        getCachedIcon = getCachedIcon,
                        loadIcon = loadIcon,
                        nowMs = nowMs,
                        onClick = { onSelectProcess(process) },
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SortSelectorButton(
    selectedSort: SortOption,
    onSelectSort: (SortOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("sort_selector_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Sort,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.size(6.dp))
            Text(
                text = "${stringResource(R.string.sort_label)}: ${sortLabel(selectedSort)}",
                style = MaterialTheme.typography.labelLarge,
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            SortOption.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(sortLabel(option)) },
                    onClick = {
                        onSelectSort(option)
                        expanded = false
                    },
                    modifier = Modifier.testTag("sort_option_${option.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
private fun filterLabel(option: FilterOption): String = when (option) {
    FilterOption.ALL -> stringResource(R.string.filter_all)
    FilterOption.ACTIVE -> stringResource(R.string.filter_active)
    FilterOption.BACKGROUND -> stringResource(R.string.filter_background)
    FilterOption.SYSTEM -> stringResource(R.string.filter_system)
}

@Composable
private fun sortLabel(option: SortOption): String = when (option) {
    SortOption.ACTIVITY -> stringResource(R.string.sort_activity)
    SortOption.CPU -> stringResource(R.string.sort_cpu)
    SortOption.MEMORY -> stringResource(R.string.sort_ram)
    SortOption.NETWORK -> stringResource(R.string.sort_network)
    SortOption.BATTERY -> stringResource(R.string.sort_battery)
    SortOption.NAME -> stringResource(R.string.sort_name)
}
