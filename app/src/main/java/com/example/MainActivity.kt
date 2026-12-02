package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.ThemePreference
import com.example.ui.TaskManagerViewModel
import com.example.ui.components.FileLocationDialog
import com.example.ui.components.ProcessDetailBottomSheet
import com.example.ui.screens.SystemScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.TaskManagerTheme

const val ROUTE_TASKS = "tasks"
const val ROUTE_SYSTEM = "system"

private data class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TaskManagerViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val darkTheme = when (uiState.preferences.themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
            }

            TaskManagerTheme(darkTheme = darkTheme) {
                TaskManagerApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun TaskManagerApp(viewModel: TaskManagerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_TASKS
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    // Foreground-only telemetry: start on ON_START, completely stop polling and trim caches on ON_STOP
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setForegroundActive(true)
                Lifecycle.Event.ON_RESUME -> viewModel.refreshNow()
                Lifecycle.Event.ON_STOP -> viewModel.setForegroundActive(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.setForegroundActive(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    val destinations = remember {
        listOf(
            NavDestinationItem(
                route = ROUTE_TASKS,
                labelRes = R.string.nav_tasks,
                selectedIcon = Icons.Rounded.Dns,
                unselectedIcon = Icons.Outlined.Dns,
                testTag = "nav_tab_tasks",
            ),
            NavDestinationItem(
                route = ROUTE_SYSTEM,
                labelRes = R.string.nav_system,
                selectedIcon = Icons.Rounded.DeveloperBoard,
                unselectedIcon = Icons.Outlined.DeveloperBoard,
                testTag = "nav_tab_system",
            ),
        )
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes),
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_TASKS,
                    ) {
                        composable(ROUTE_TASKS) {
                            TasksScreen(
                                uiState = uiState,
                                getAppIcon = viewModel::getAppIcon,
                                onTogglePaused = viewModel::togglePaused,
                                onRefreshNow = viewModel::refreshNow,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::selectFilter,
                                onSelectSort = viewModel::selectSort,
                                onSelectProcess = viewModel::selectProcess,
                                onOpenOwnAppDetails = viewModel::openOwnAppDetailsSettings,
                                onGrantUsageAccess = viewModel::openUsageAccessSettings,
                            )
                        }
                        composable(ROUTE_SYSTEM) {
                            SystemScreen(
                                uiState = uiState,
                                onSamplingIntervalChange = viewModel::setSamplingInterval,
                                onShowSystemAppsChange = viewModel::setShowSystemApps,
                                onThemePreferenceChange = viewModel::setThemePreference,
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedProcess = uiState.selectedProcess
    if (selectedProcess != null) {
        ProcessDetailBottomSheet(
            process = selectedProcess,
            iconDrawable = viewModel.getAppIcon(selectedProcess.packageName),
            nowMs = uiState.snapshot?.timestampMs ?: System.currentTimeMillis(),
            onDismiss = { viewModel.selectProcess(null) },
            onKillBackground = viewModel::killBackgroundProcess,
            onOpenFileLocation = viewModel::openFileLocationInspector,
            onOpenAppInfo = viewModel::openAppDetails,
            onLaunchApp = viewModel::launchApp,
            onCopyText = viewModel::copyToClipboard,
        )
    }

    val fileLocationProcess = uiState.fileLocationProcess
    if (fileLocationProcess != null) {
        FileLocationDialog(
            process = fileLocationProcess,
            entries = uiState.fileLocationEntries,
            onDismiss = viewModel::closeFileLocationInspector,
            onCopyPath = viewModel::copyToClipboard,
            onOpenFileManager = viewModel::openSystemFileManager,
        )
    }
}
