package com.example.ui

import android.app.Application
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.FileExplorerRepository
import com.example.data.PreferencesRepository
import com.example.data.SystemMonitorRepository
import com.example.data.UserPreferences
import com.example.model.AppProcessInfo
import com.example.model.FilterOption
import com.example.model.PackageFileEntry
import com.example.model.ProcessState
import com.example.model.SortOption
import com.example.model.SystemSnapshot
import com.example.model.ThemePreference
import com.example.ui.screens.FileExplorerMode
import com.example.ui.screens.FileExplorerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class TaskManagerUiState(
    val isLoading: Boolean = true,
    val snapshot: SystemSnapshot? = null,
    val filteredProcesses: List<AppProcessInfo> = emptyList(),
    val activeProcessCount: Int = 0,
    val searchQuery: String = "",
    val filterOption: FilterOption = FilterOption.ALL,
    val sortOption: SortOption = SortOption.ACTIVITY,
    val isPaused: Boolean = false,
    val selectedPackageName: String? = null,
    val selectedProcess: AppProcessInfo? = null,
    val fileExplorer: FileExplorerUiState = FileExplorerUiState(),
    val preferences: UserPreferences = UserPreferences(),
    val selfAppDataPath: String = "/",
    val externalStoragePath: String = "/sdcard",
    val snackbarMessage: String? = null,
)

class TaskManagerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SystemMonitorRepository(application)
    private val fileExplorerRepository = FileExplorerRepository(application)
    private val preferencesRepository = PreferencesRepository(application)

    private val _uiState = MutableStateFlow(TaskManagerUiState())
    val uiState: StateFlow<TaskManagerUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var isForegroundActive = false
    private var lastRefreshElapsedMs = 0L

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val selfPath = fileExplorerRepository.selfAppDataPath()
            val storagePath = fileExplorerRepository.externalStoragePath()
            _uiState.update {
                it.copy(
                    selfAppDataPath = selfPath,
                    externalStoragePath = storagePath,
                )
            }
        }
        observePreferences()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                val current = _uiState.value
                val computed = withContext(Dispatchers.Default) {
                    recomputeProcesses(current.copy(preferences = prefs))
                }
                _uiState.update { latest ->
                    recomputeProcesses(latest.copy(preferences = prefs))
                        .takeIf { latest.snapshot !== computed.snapshot || latest.filterOption != computed.filterOption || latest.sortOption != computed.sortOption || latest.searchQuery != computed.searchQuery }
                        ?: computed
                }
            }
        }
    }

    fun setForegroundActive(active: Boolean) {
        if (isForegroundActive == active) return
        isForegroundActive = active
        if (active) {
            startForegroundPolling()
        } else {
            pollingJob?.cancel()
            pollingJob = null
            repository.trimCachesForBackground()
        }
    }

    fun onResumed() {
        val elapsed = SystemClock.elapsedRealtime() - lastRefreshElapsedMs
        if (elapsed > 600L) {
            refreshNow()
        }
    }

    private fun startForegroundPolling() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive && isForegroundActive) {
                if (!_uiState.value.isPaused) {
                    refreshOnce()
                }
                val interval = _uiState.value.preferences.samplingIntervalMs.coerceIn(500L, 5000L)
                delay(interval)
            }
        }
    }

    override fun onCleared() {
        pollingJob?.cancel()
        pollingJob = null
        repository.trimCachesForBackground()
        super.onCleared()
    }

    fun refreshNow() {
        viewModelScope.launch {
            refreshOnce()
        }
    }

    private suspend fun refreshOnce() {
        lastRefreshElapsedMs = SystemClock.elapsedRealtime()
        val snapshot = runCatching { repository.collectSnapshot() }.getOrNull() ?: return
        val baseState = _uiState.value
        val updatedSelected = baseState.selectedPackageName?.let { pkg ->
            snapshot.processes.firstOrNull { it.packageName == pkg }
        }
        val next = baseState.copy(
            isLoading = false,
            snapshot = snapshot,
            selectedProcess = updatedSelected ?: baseState.selectedProcess,
        )
        val computed = withContext(Dispatchers.Default) {
            recomputeProcesses(next)
        }
        _uiState.update { latest ->
            // Preserve any user input (search/filter/sort/selection) that occurred while collecting
            if (latest.searchQuery == computed.searchQuery &&
                latest.filterOption == computed.filterOption &&
                latest.sortOption == computed.sortOption &&
                latest.preferences == computed.preferences
            ) {
                computed.copy(
                    selectedPackageName = latest.selectedPackageName,
                    selectedProcess = latest.selectedPackageName?.let { pkg ->
                        snapshot.processes.firstOrNull { it.packageName == pkg }
                    } ?: latest.selectedProcess,
                    fileExplorer = latest.fileExplorer,
                    isPaused = latest.isPaused,
                    snackbarMessage = latest.snackbarMessage,
                )
            } else {
                recomputeProcesses(
                    latest.copy(
                        isLoading = false,
                        snapshot = snapshot,
                        selectedProcess = latest.selectedPackageName?.let { pkg ->
                            snapshot.processes.firstOrNull { it.packageName == pkg }
                        } ?: latest.selectedProcess,
                    ),
                )
            }
        }
    }

    fun togglePaused() {
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { state ->
            recomputeProcesses(state.copy(searchQuery = query))
        }
    }

    fun selectFilter(filter: FilterOption) {
        _uiState.update { state ->
            recomputeProcesses(state.copy(filterOption = filter))
        }
    }

    fun selectSort(sort: SortOption) {
        _uiState.update { state ->
            recomputeProcesses(state.copy(sortOption = sort))
        }
    }

    fun selectProcess(process: AppProcessInfo?) {
        _uiState.update { state ->
            state.copy(
                selectedPackageName = process?.packageName,
                selectedProcess = process,
            )
        }
    }

    fun killBackgroundProcess(process: AppProcessInfo) {
        val app = getApplication<Application>()
        if (process.isSelfProcess) {
            _uiState.update {
                it.copy(snackbarMessage = app.getString(R.string.msg_cannot_kill_self))
            }
            return
        }
        val killed = repository.killBackgroundProcess(process.packageName)
        if (killed) {
            _uiState.update {
                it.copy(
                    snackbarMessage = app.getString(R.string.msg_kill_requested, process.appName),
                    selectedPackageName = null,
                    selectedProcess = null,
                )
            }
            refreshNow()
        }
    }

    fun openUsageAccessSettings() {
        repository.openUsageAccessSettings()
    }

    fun openOwnAppDetailsSettings() {
        repository.openOwnAppDetailsSettings()
    }

    fun openAppDetails(packageName: String) {
        repository.openAppDetailsSettings(packageName)
    }

    // In-App File Explorer Actions
    fun selectAppLocationsMode() {
        _uiState.update { state ->
            state.copy(
                fileExplorer = state.fileExplorer.copy(
                    mode = FileExplorerMode.APP_LOCATIONS,
                    focusedAppName = null,
                    searchQuery = "",
                ),
            )
        }
    }

    fun navigateToDirectory(path: String, focusedAppName: String? = null) {
        viewModelScope.launch {
            val knownApps = _uiState.value.snapshot?.processes.orEmpty()
            val entries = fileExplorerRepository.listDirectory(path, knownApps)
            _uiState.update { state ->
                state.copy(
                    fileExplorer = state.fileExplorer.copy(
                        mode = FileExplorerMode.DIRECTORY,
                        currentPath = path,
                        focusedAppName = focusedAppName,
                        entries = entries,
                        searchQuery = "",
                        previewFile = null,
                    ),
                )
            }
        }
    }

    fun navigateUpDirectory() {
        val current = _uiState.value.fileExplorer.currentPath
        if (current == "/") return
        val parent = File(current).parentFile?.absolutePath ?: "/"
        navigateToDirectory(parent, null)
    }

    fun updateFileSearchQuery(query: String) {
        _uiState.update { state ->
            state.copy(fileExplorer = state.fileExplorer.copy(searchQuery = query))
        }
    }

    fun onFileEntryClicked(entry: PackageFileEntry) {
        if (entry.isDirectory) {
            navigateToDirectory(entry.path, _uiState.value.fileExplorer.focusedAppName)
        } else {
            viewModelScope.launch {
                val preview = fileExplorerRepository.previewFile(entry.path)
                _uiState.update { state ->
                    state.copy(fileExplorer = state.fileExplorer.copy(previewFile = preview))
                }
            }
        }
    }

    fun dismissFilePreview() {
        _uiState.update { state ->
            state.copy(fileExplorer = state.fileExplorer.copy(previewFile = null))
        }
    }

    fun resolveAppTargetDirectory(process: AppProcessInfo): String {
        val apkParent = process.sourceDir?.let { File(it).parentFile?.absolutePath }
        return apkParent ?: process.dataDir ?: "/"
    }

    fun copyToClipboard(label: String, text: String) {
        repository.copyToClipboard(label, text)
        val app = getApplication<Application>()
        _uiState.update { it.copy(snackbarMessage = app.getString(R.string.msg_copied_to_clipboard)) }
    }

    fun launchApp(packageName: String) {
        val launched = repository.launchApp(packageName)
        if (!launched) {
            val app = getApplication<Application>()
            _uiState.update { it.copy(snackbarMessage = app.getString(R.string.msg_open_failed)) }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun setSamplingInterval(intervalMs: Long) {
        viewModelScope.launch {
            preferencesRepository.setSamplingIntervalMs(intervalMs)
        }
    }

    fun setShowSystemApps(show: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setShowSystemApps(show)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            preferencesRepository.setThemePreference(theme)
        }
    }

    fun getCachedAppIcon(packageName: String): ImageBitmap? =
        repository.getCachedAppIcon(packageName)

    suspend fun loadAppIcon(packageName: String): ImageBitmap? =
        repository.loadAppIcon(packageName)

    private fun recomputeProcesses(state: TaskManagerUiState): TaskManagerUiState {
        val raw = state.snapshot?.processes.orEmpty()
        val query = state.searchQuery.trim().lowercase()
        val showSystemSetting = state.preferences.showSystemApps

        val activeCount = raw.count {
            it.state == ProcessState.FOREGROUND ||
                it.state == ProcessState.FOREGROUND_SERVICE ||
                it.state == ProcessState.BACKGROUND ||
                it.pid != null
        }

        val filtered = raw.filter { proc ->
            val matchesSystem = when (state.filterOption) {
                FilterOption.SYSTEM -> proc.isSystemApp
                else -> showSystemSetting || !proc.isSystemApp || proc.pid != null
            }

            val matchesFilter = when (state.filterOption) {
                FilterOption.ALL -> true
                FilterOption.ACTIVE -> proc.state == ProcessState.FOREGROUND ||
                    proc.state == ProcessState.FOREGROUND_SERVICE ||
                    proc.pid != null
                FilterOption.BACKGROUND -> proc.state == ProcessState.BACKGROUND ||
                    proc.state == ProcessState.FOREGROUND_SERVICE ||
                    proc.state == ProcessState.CACHED
                FilterOption.SYSTEM -> proc.isSystemApp
            }

            val matchesQuery = if (query.isEmpty()) {
                true
            } else {
                proc.appName.lowercase().contains(query) ||
                    proc.packageName.lowercase().contains(query) ||
                    (proc.pid?.toString()?.contains(query) == true)
            }

            matchesSystem && matchesFilter && matchesQuery
        }

        val sorted = when (state.sortOption) {
            SortOption.CPU -> filtered.sortedWith(
                compareByDescending<AppProcessInfo> { it.cpuPercent ?: -1f }
                    .thenBy { stateRank(it.state) }
                    .thenByDescending { it.lastTimeUsedMs }
                    .thenBy { it.appName.lowercase() },
            )
            SortOption.MEMORY -> filtered.sortedWith(
                compareByDescending<AppProcessInfo> { it.memoryPssKb ?: -1 }
                    .thenBy { stateRank(it.state) }
                    .thenByDescending { it.lastTimeUsedMs }
                    .thenBy { it.appName.lowercase() },
            )
            SortOption.NETWORK -> filtered.sortedWith(
                compareByDescending<AppProcessInfo> { it.totalNetworkBytes }
                    .thenByDescending { it.networkSpeedBytesPerSec }
                    .thenBy { stateRank(it.state) }
                    .thenBy { it.appName.lowercase() },
            )
            SortOption.BATTERY -> filtered.sortedWith(
                compareByDescending<AppProcessInfo> { it.batteryImpactScore }
                    .thenByDescending { it.foregroundTimeMs + it.fgServiceTimeMs }
                    .thenBy { stateRank(it.state) }
                    .thenBy { it.appName.lowercase() },
            )
            SortOption.ACTIVITY -> filtered.sortedWith(
                compareBy<AppProcessInfo> { stateRank(it.state) }
                    .thenByDescending { it.pid != null }
                    .thenByDescending { it.lastTimeUsedMs }
                    .thenByDescending { it.foregroundTimeMs }
                    .thenBy { it.appName.lowercase() },
            )
            SortOption.NAME -> filtered.sortedBy { it.appName.lowercase() }
        }

        return state.copy(
            filteredProcesses = sorted,
            activeProcessCount = activeCount,
        )
    }

    private fun stateRank(state: ProcessState): Int = when (state) {
        ProcessState.FOREGROUND -> 0
        ProcessState.FOREGROUND_SERVICE -> 1
        ProcessState.BACKGROUND -> 2
        ProcessState.CACHED -> 3
        ProcessState.STANDBY -> 4
    }
}
