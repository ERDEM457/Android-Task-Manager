package com.example.ui

import android.app.Application
import android.graphics.drawable.Drawable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.PreferencesRepository
import com.example.data.SystemMonitorRepository
import com.example.data.UserPreferences
import com.example.model.AppProcessInfo
import com.example.model.FilterOption
import com.example.model.ProcessState
import com.example.model.SortOption
import com.example.model.SystemSnapshot
import com.example.model.ThemePreference
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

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
    val preferences: UserPreferences = UserPreferences(),
    val snackbarMessage: String? = null,
)

class TaskManagerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SystemMonitorRepository(application)
    private val preferencesRepository = PreferencesRepository(application)

    private val _uiState = MutableStateFlow(TaskManagerUiState())
    val uiState: StateFlow<TaskManagerUiState> = _uiState.asStateFlow()

    init {
        observePreferences()
        startPollingLoop()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collectLatest { prefs ->
                _uiState.update { state ->
                    val updated = state.copy(preferences = prefs)
                    recomputeProcesses(updated)
                }
            }
        }
    }

    private fun startPollingLoop() {
        viewModelScope.launch {
            while (isActive) {
                if (!_uiState.value.isPaused) {
                    refreshOnce()
                }
                val interval = _uiState.value.preferences.samplingIntervalMs.coerceIn(500L, 5000L)
                delay(interval)
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            refreshOnce()
        }
    }

    private suspend fun refreshOnce() {
        val snapshot = runCatching { repository.collectSnapshot() }.getOrNull() ?: return
        _uiState.update { state ->
            val updatedSelected = state.selectedPackageName?.let { pkg ->
                snapshot.processes.firstOrNull { it.packageName == pkg }
            }
            val next = state.copy(
                isLoading = false,
                snapshot = snapshot,
                selectedProcess = updatedSelected ?: state.selectedProcess,
            )
            recomputeProcesses(next)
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

    fun getAppIcon(packageName: String): Drawable? = repository.getAppIcon(packageName)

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
