package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.PomodoroNotificationHelper
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.ZenithNotificationListener
import com.etrisad.zenith.util.PomodoroXp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class PomodoroUiState(
    val isSessionActive: Boolean = false,
    val isBreakActive: Boolean = false,
    val isPaused: Boolean = false,
    val sessionEndTimestamp: Long = 0L,
    val breakEndTimestamp: Long = 0L,
    val allowedPackages: Set<String> = emptySet(),
    val blockAllowedApps: Boolean = true,
    val sessionDurationMinutes: Int = 25,
    val breakDurationMinutes: Int = 5,
    val longBreakDurationMinutes: Int = 15,
    val sessionCount: Int = 4,
    val sessionsBeforeLongBreak: Int = 4,
    val currentSessionNumber: Int = 1,
    val maxSelection: Int = 7,
    val pauseable: Boolean = true,
    val relaxedMode: Boolean = false,
    val strictLockMode: Boolean = false,
    val presetsJson: String = "{}",
    val installedApps: List<AppInfo> = emptyList(),
    val searchQuery: String = "",
    val isLoadingApps: Boolean = false,
    val remainingBreakMillis: Long = 0L,
    val remainingSessionMillis: Long = 0L
)

class PomodoroViewModel(
    private val context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val shieldRepository: com.etrisad.zenith.data.repository.ShieldRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val listStringType = Types.newParameterizedType(List::class.java, String::class.java)
    private val presetsType = Types.newParameterizedType(Map::class.java, String::class.java, listStringType)
    private val presetsAdapter = moshi.adapter<Map<String, List<String>>>(presetsType)

    init {
        viewModelScope.launch {
            userPreferencesRepository.userPreferencesFlow.collect { prefs ->
                val now = System.currentTimeMillis()
                val isActive = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > now
                val isBreak = isActive && prefs.pomodoroBreakEndTimestamp > now
                val isPaused = isActive && SharedMonitoringState.isPomodoroPaused
                _uiState.update {
                    it.copy(
                        isSessionActive = isActive,
                        isBreakActive = isBreak,
                        isPaused = isPaused,
                        sessionEndTimestamp = prefs.pomodoroSessionEndTimestamp,
                        breakEndTimestamp = prefs.pomodoroBreakEndTimestamp,
                        allowedPackages = prefs.pomodoroAllowedPackages,
                        blockAllowedApps = prefs.pomodoroBlockAllowedApps,
                        sessionDurationMinutes = prefs.pomodoroSessionDurationMinutes,
                        breakDurationMinutes = prefs.pomodoroBreakDurationMinutes,
                        longBreakDurationMinutes = prefs.pomodoroLongBreakDurationMinutes,
                        sessionCount = prefs.pomodoroSessionCount,
                        sessionsBeforeLongBreak = prefs.pomodoroSessionsBeforeLongBreak,
                        currentSessionNumber = prefs.pomodoroCurrentSessionNumber,
                        maxSelection = prefs.pomodoroMaxAllowedApps,
                        pauseable = prefs.pomodoroPauseable,
                        relaxedMode = prefs.pomodoroRelaxedMode,
                        strictLockMode = prefs.pomodoroStrictLockMode,
                        presetsJson = prefs.pomodoroPresets,
                        remainingBreakMillis = if (isPaused) it.remainingBreakMillis else (prefs.pomodoroBreakEndTimestamp - now).coerceAtLeast(0L),
                        remainingSessionMillis = if (isPaused) it.remainingSessionMillis else (prefs.pomodoroSessionEndTimestamp - now).coerceAtLeast(0L)
                    )
                }
                SharedMonitoringState.isPomodoroActive = isActive
                SharedMonitoringState.isPomodoroBlockingActive = isActive && !isPaused && !prefs.pomodoroRelaxedMode
                SharedMonitoringState.isPomodoroRelaxedMode = isActive && prefs.pomodoroRelaxedMode
                SharedMonitoringState.isPomodoroStrictLockMode = isActive && prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
                SharedMonitoringState.pomodoroSessionEndTimestamp = if (isActive) prefs.pomodoroSessionEndTimestamp else 0L
                SharedMonitoringState.isPomodoroBreakActive = isBreak
                SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
                SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
                if (!installedAppsLoaded) {
                    installedAppsLoaded = true
                    loadInstalledApps()
                }
                if (isActive) startTimer()
            }
        }
        startTimer()
    }

    private var timerJob: Job? = null
    private var suppressFocusRecord = false
    private var lastNotificationKey: List<Any>? = null
    private var installedAppsLoaded = false

    override fun onCleared() {
        timerJob?.cancel()
        timerJob = null
        super.onCleared()
    }

    private fun startTimer() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (SharedMonitoringState.isPomodoroPaused &&
                    System.currentTimeMillis() - SharedMonitoringState.pomodoroPauseTimestamp > 30 * 60 * 1000L
                ) {
                    endSession()
                    timerJob = null
                    return@launch
                }
                val now = System.currentTimeMillis()
                val state = _uiState.value
                val isActive = state.sessionEndTimestamp > now
                val isBreak = isActive && state.breakEndTimestamp > now
                val isPaused = isActive && SharedMonitoringState.isPomodoroPaused
                val wasActive = state.isSessionActive
                val prevFocusRemaining = state.remainingSessionMillis
                val newFocusRemaining = if (isPaused) prevFocusRemaining else (state.sessionEndTimestamp - now).coerceAtLeast(0L)
                _uiState.update {
                    it.copy(
                        remainingBreakMillis = if (isPaused) it.remainingBreakMillis else (state.breakEndTimestamp - now).coerceAtLeast(0L),
                        remainingSessionMillis = newFocusRemaining,
                        isSessionActive = isActive,
                        isBreakActive = isBreak,
                        isPaused = isPaused
                    )
                }
                if (!isPaused && prevFocusRemaining > 0L && newFocusRemaining == 0L &&
                    state.sessionEndTimestamp > 0L
                ) {
                    if (suppressFocusRecord) suppressFocusRecord = false
                    else recordFocusCompletion(state.currentSessionNumber)
                }
                if (wasActive && !isActive && !isBreak) {
                    onSessionCompleted()
                    continue
                }
                val newBlockingActive = isActive && !isPaused && !state.relaxedMode
                val relaxedNow = isActive && state.relaxedMode
                if (isActive != SharedMonitoringState.isPomodoroActive ||
                    newBlockingActive != SharedMonitoringState.isPomodoroBlockingActive ||
                    relaxedNow != SharedMonitoringState.isPomodoroRelaxedMode ||
                    isBreak != SharedMonitoringState.isPomodoroBreakActive
                ) {
                    SharedMonitoringState.isPomodoroActive = isActive
                    SharedMonitoringState.isPomodoroBlockingActive = newBlockingActive
                    SharedMonitoringState.isPomodoroRelaxedMode = relaxedNow
                    SharedMonitoringState.isPomodoroBreakActive = isBreak
                }
                val fresh = _uiState.value
                val idleNow = System.currentTimeMillis()
                syncPomodoroNotification(fresh)
                if (!fresh.isSessionActive && !fresh.isBreakActive &&
                    !SharedMonitoringState.isPomodoroActive &&
                    fresh.sessionEndTimestamp <= idleNow && fresh.breakEndTimestamp <= idleNow
                ) {
                    timerJob = null
                    return@launch
                }
            }
        }
    }

    private fun syncPomodoroNotification(state: PomodoroUiState) {
        val remaining = if (state.isBreakActive) state.remainingBreakMillis else state.remainingSessionMillis
        val key = listOf<Any>(
            state.isSessionActive,
            state.isBreakActive,
            state.isPaused,
            state.currentSessionNumber,
            state.sessionCount,
            state.pauseable,
            if (state.isPaused) remaining / 1000L else -1L
        )
        if (key == lastNotificationKey) return
        lastNotificationKey = key

        if (!state.isSessionActive) {
            PomodoroNotificationHelper.cancelNotification(context)
            return
        }

        PomodoroNotificationHelper.updateNotification(
            context = context,
            isSessionActive = true,
            isBreakActive = state.isBreakActive,
            isPaused = state.isPaused,
            remainingMillis = remaining,
            currentSession = state.currentSessionNumber,
            totalSessions = state.sessionCount,
            pauseable = state.pauseable
        )
    }

    private fun onSessionCompleted() {
        viewModelScope.launch {
            val state = _uiState.value
            val nextSession = state.currentSessionNumber + 1
            if (nextSession > state.sessionCount) {
                endSession()
                return@launch
            }
            userPreferencesRepository.setPomodoroCurrentSessionNumber(nextSession)
            val isLongBreak = nextSession % state.sessionsBeforeLongBreak == 0
            val breakDuration = if (isLongBreak) state.longBreakDurationMinutes else state.breakDurationMinutes
            val breakEnd = System.currentTimeMillis() + (breakDuration * 60 * 1000L)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(breakEnd)
            userPreferencesRepository.setPomodoroSessionEndTimestamp(breakEnd + (state.sessionDurationMinutes * 60 * 1000L))
            SharedMonitoringState.isPomodoroActive = true
            SharedMonitoringState.isPomodoroBlockingActive = !state.relaxedMode
            SharedMonitoringState.isPomodoroRelaxedMode = state.relaxedMode
            SharedMonitoringState.isPomodoroBreakActive = true
        }
    }

    fun pauseSession() {
        val state = _uiState.value
        if (!state.isSessionActive || !state.pauseable || state.isPaused) return
        val now = System.currentTimeMillis()
        SharedMonitoringState.isPomodoroPaused = true
        SharedMonitoringState.pomodoroPauseTimestamp = now
        SharedMonitoringState.isPomodoroBlockingActive = false
        _uiState.update { it.copy(isPaused = true) }
        syncPomodoroNotification(_uiState.value)
    }

    fun resumeSession() {
        val state = _uiState.value
        if (!state.isSessionActive || !state.isPaused) return
        val now = System.currentTimeMillis()
        val pausedAt = SharedMonitoringState.pomodoroPauseTimestamp
        val pauseDuration = if (pausedAt > 0L) (now - pausedAt).coerceAtLeast(0L) else 0L
        val newSessionEnd = state.sessionEndTimestamp + pauseDuration
        val newBreakEnd = if (state.breakEndTimestamp > 0L) {
            state.breakEndTimestamp + pauseDuration
        } else {
            0L
        }
        SharedMonitoringState.isPomodoroPaused = false
        SharedMonitoringState.pomodoroPauseTimestamp = 0L
        SharedMonitoringState.isPomodoroBlockingActive = !state.relaxedMode
        _uiState.update {
            it.copy(
                isPaused = false,
                sessionEndTimestamp = newSessionEnd,
                breakEndTimestamp = newBreakEnd,
                remainingSessionMillis = (newSessionEnd - now).coerceAtLeast(0L),
                remainingBreakMillis = if (newBreakEnd > 0L) {
                    (newBreakEnd - now).coerceAtLeast(0L)
                } else {
                    0L
                }
            )
        }
        syncPomodoroNotification(_uiState.value)
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroSessionEndTimestamp(newSessionEnd)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(newBreakEnd)
        }
    }

    fun setPauseable(pauseable: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroPauseable(pauseable)
        }
    }

    fun savePreset(name: String) {
        viewModelScope.launch {
            val currentPresets = parsePresets(_uiState.value.presetsJson).toMutableMap()
            currentPresets[name] = _uiState.value.allowedPackages.toList()
            val json = presetsAdapter.toJson(currentPresets) ?: "{}"
            userPreferencesRepository.setPomodoroPresets(json)
        }
    }

    fun deletePreset(name: String) {
        viewModelScope.launch {
            val currentPresets = parsePresets(_uiState.value.presetsJson).toMutableMap()
            currentPresets.remove(name)
            val json = presetsAdapter.toJson(currentPresets) ?: "{}"
            userPreferencesRepository.setPomodoroPresets(json)
        }
    }

    fun applyPreset(packages: List<String>) {
        viewModelScope.launch {
            val targetSize = _uiState.value.maxSelection
            val clamped = packages.take(targetSize).toSet()
            userPreferencesRepository.setPomodoroAllowedPackages(clamped)
        }
    }

    private fun parsePresets(json: String): Map<String, List<String>> {
        return try {
            presetsAdapter.fromJson(json) ?: emptyMap()
        } catch (e: Exception) {
            emptyMap()
        }
    }

    fun getPresets(): Map<String, List<String>> = parsePresets(_uiState.value.presetsJson)

    fun startSession() {
        suppressFocusRecord = false
        viewModelScope.launch {
            val prefs = userPreferencesRepository.userPreferencesFlow.first()
            userPreferencesRepository.setPomodoroCurrentSessionNumber(1)
            val sessionEnd = System.currentTimeMillis() + (prefs.pomodoroSessionDurationMinutes * 60 * 1000L)
            userPreferencesRepository.setPomodoroEnabled(true)
            userPreferencesRepository.setPomodoroSessionEndTimestamp(sessionEnd)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(0L)
            SharedMonitoringState.isPomodoroActive = true
            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
            SharedMonitoringState.isPomodoroRelaxedMode = prefs.pomodoroRelaxedMode
            SharedMonitoringState.isPomodoroStrictLockMode = prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
            SharedMonitoringState.strictLockAllowZenith = false
            SharedMonitoringState.pomodoroSessionEndTimestamp = sessionEnd
            SharedMonitoringState.isPomodoroBreakActive = false
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
            SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
            startTimer()
        }
    }

    fun endSession() {
        suppressFocusRecord = true
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroEnabled(false)
            userPreferencesRepository.setPomodoroSessionEndTimestamp(0L)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(0L)
            userPreferencesRepository.setPomodoroCurrentSessionNumber(1)
            SharedMonitoringState.isPomodoroActive = false
            SharedMonitoringState.isPomodoroBlockingActive = false
            SharedMonitoringState.isPomodoroRelaxedMode = false
            SharedMonitoringState.isPomodoroStrictLockMode = false
            SharedMonitoringState.pomodoroSessionEndTimestamp = 0L
            SharedMonitoringState.isPomodoroBreakActive = false
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            com.etrisad.zenith.service.PomodoroNotificationHelper.cancelNotification(context)
            ZenithNotificationListener.restorePomodoroNotifications(context)
        }
    }

    fun skipToNextSession() {
        suppressFocusRecord = true
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            userPreferencesRepository.setPomodoroSessionEndTimestamp(now)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(now)
        }
    }
    private fun recordFocusCompletion(sessionNumber: Int) {
        viewModelScope.launch {
            try {
                val prefs = userPreferencesRepository.userPreferencesFlow.first()
                val dateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                    System.currentTimeMillis(), prefs.dayStartHour, prefs.dayStartMinute
                )
                val focusMillis = prefs.pomodoroSessionDurationMinutes * 60000L
                shieldRepository.recordPomodoroSession(
                    date = dateStr,
                    focusMillis = focusMillis,
                    sessionNumber = sessionNumber
                )
                val streakDays = userPreferencesRepository.recordPomodoroStreak(dateStr)
                userPreferencesRepository.awardPomodoroXp(
                    todayDate = dateStr,
                    xp = PomodoroXp.xpForSession(
                        focusMinutes = prefs.pomodoroSessionDurationMinutes,
                        relaxedMode = prefs.pomodoroRelaxedMode,
                        streakDays = streakDays
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    fun setAllowedPackages(packages: Set<String>) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroAllowedPackages(packages)
        }
    }

    fun setBlockAllowedApps(block: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroBlockAllowedApps(block)
            SharedMonitoringState.pomodoroBlockAllowedApps = block
        }
    }

    fun setRelaxedMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroRelaxedMode(enabled)
            if (_uiState.value.isSessionActive) {
                SharedMonitoringState.isPomodoroRelaxedMode = enabled
                SharedMonitoringState.isPomodoroStrictLockMode = !enabled && _uiState.value.strictLockMode
                SharedMonitoringState.isPomodoroBlockingActive =
                    !enabled && !_uiState.value.isPaused
            }
        }
    }

    fun setStrictLockMode(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroStrictLockMode(enabled)
            if (_uiState.value.isSessionActive) {
                SharedMonitoringState.isPomodoroStrictLockMode = enabled && !_uiState.value.relaxedMode
            }
        }
    }

    fun setSessionDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroSessionDurationMinutes(minutes.coerceIn(1, 180))
        }
    }

    fun setBreakDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroBreakDurationMinutes(minutes.coerceIn(1, 60))
        }
    }

    fun setLongBreakDurationMinutes(minutes: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroLongBreakDurationMinutes(minutes.coerceIn(1, 90))
        }
    }

    fun setSessionCount(count: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroSessionCount(count.coerceIn(1, 12))
        }
    }

    fun setSessionsBeforeLongBreak(count: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroSessionsBeforeLongBreak(count.coerceIn(1, 12))
        }
    }

    fun setMaxSelection(max: Int) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroMaxAllowedApps(max)
        }
    }

    fun toggleAppSelection(packageName: String) {
        val current = _uiState.value.allowedPackages
        val max = _uiState.value.maxSelection
        val newSelection = if (packageName in current) {
            current - packageName
        } else {
            if (current.size >= max) return
            current + packageName
        }
        setAllowedPackages(newSelection)
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        loadInstalledApps()
    }

    data class PomodoroDayStat(
        val dateMillis: Long,
        val sessions: Int,
        val focusMillis: Long
    )

    private val _pomodoroStatsRange = MutableStateFlow(StatsRange.MONTHLY)
    val pomodoroStatsRange: kotlinx.coroutines.flow.StateFlow<StatsRange> = _pomodoroStatsRange.asStateFlow()
    private val _pomodoroPeriodOffset = MutableStateFlow(0)
    val pomodoroPeriodOffset: kotlinx.coroutines.flow.StateFlow<Int> = _pomodoroPeriodOffset.asStateFlow()

    fun selectPomodoroStatsRange(range: StatsRange) {
        _pomodoroStatsRange.value = range
        _pomodoroPeriodOffset.value = 0
    }

    fun prevPomodoroPeriod() { _pomodoroPeriodOffset.value = _pomodoroPeriodOffset.value + 1 }
    fun nextPomodoroPeriod() {
        if (_pomodoroPeriodOffset.value > 0) _pomodoroPeriodOffset.value = _pomodoroPeriodOffset.value - 1
    }

    private fun getPomodoroDateRange(range: StatsRange, offset: Int): Pair<String, String> {
        val cal = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        return when (range) {
            StatsRange.MONTHLY -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.MONTH, -offset)
                val start = fmt.format(cal.time)
                cal.set(java.util.Calendar.DAY_OF_MONTH, cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                val end = fmt.format(cal.time)
                start to end
            }
            else -> {
                cal.set(java.util.Calendar.DAY_OF_YEAR, 1)
                cal.add(java.util.Calendar.YEAR, -offset)
                val start = fmt.format(cal.time)
                cal.set(java.util.Calendar.MONTH, 11)
                cal.set(java.util.Calendar.DAY_OF_MONTH, 31)
                val end = fmt.format(cal.time)
                start to end
            }
        }
    }

    fun getPomodoroPeriodLabel(range: StatsRange, offset: Int): String {
        val cal = java.util.Calendar.getInstance()
        return when (range) {
            StatsRange.MONTHLY -> {
                cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
                cal.add(java.util.Calendar.MONTH, -offset)
                val fmt = java.text.SimpleDateFormat("MMMM yyyy", java.util.Locale.getDefault())
                if (offset == 0) "This month" else fmt.format(cal.time)
            }
            else -> {
                cal.set(java.util.Calendar.DAY_OF_YEAR, 1)
                cal.add(java.util.Calendar.YEAR, -offset)
                val fmt = java.text.SimpleDateFormat("yyyy", java.util.Locale.getDefault())
                fmt.format(cal.time)
            }
        }
    }

    fun getPomodoroPeriodRangeLabel(range: StatsRange, offset: Int): String {
        val (startStr, endStr) = getPomodoroDateRange(range, offset)
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val start = try { parser.parse(startStr)?.time ?: 0L } catch (_: Exception) { 0L }
        val end = try { parser.parse(endStr)?.time ?: 0L } catch (_: Exception) { 0L }
        if (start == 0L || end == 0L) return getPomodoroPeriodLabel(range, offset)
        return com.etrisad.zenith.util.DateTimeUtils.formatDateRange(start, end)
    }

    fun getPomodoroPeriodDayMillis(range: StatsRange, offset: Int): List<Long> {
        val (startStr, endStr) = getPomodoroDateRange(range, offset)
        val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
        val startDate = try { parser.parse(startStr) } catch (_: Exception) { null } ?: return emptyList()
        val endDate = try { parser.parse(endStr) } catch (_: Exception) { null } ?: return emptyList()
        if (endDate.before(startDate)) return emptyList()
        val cal = java.util.Calendar.getInstance().apply {
            time = startDate
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val endCal = java.util.Calendar.getInstance().apply {
            time = endDate
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        return buildList {
            while (!cal.time.after(endCal.time)) {
                add(cal.timeInMillis)
                cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    fun getPomodoroDailyStats(range: StatsRange, offset: Int): kotlinx.coroutines.flow.Flow<List<PomodoroDayStat>> {
        val (startStr, endStr) = getPomodoroDateRange(range, offset)
        val keyFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ENGLISH)
        val dayKeys = getPomodoroPeriodDayMillis(range, offset).associateBy { keyFmt.format(java.util.Date(it)) }
        return shieldRepository.getPomodoroSessionsBetween(startStr, endStr).map { sessions ->
            val grouped = sessions.groupBy { it.date }
            dayKeys.mapNotNull { (key, millis) ->
                val daySessions = grouped[key] ?: return@mapNotNull null
                PomodoroDayStat(
                    dateMillis = millis,
                    sessions = daySessions.size,
                    focusMillis = daySessions.sumOf { it.focusMillis }
                )
            }
        }
    }

    fun getPomodoroPeriodTotal(range: StatsRange, offset: Int): kotlinx.coroutines.flow.Flow<Long> {
        val (startStr, endStr) = getPomodoroDateRange(range, offset)
        return shieldRepository.getPomodoroSessionsBetween(startStr, endStr).map { sessions ->
            sessions.sumOf { it.focusMillis }
        }
    }

    private fun loadInstalledApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingApps = true) }
            try {
                val query = _uiState.value.searchQuery
                val apps = withContext(Dispatchers.IO) {
                    val pm = context.packageManager
                    val installedApps = try {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
                        } else {
                            @Suppress("DEPRECATION")
                            pm.getInstalledApplications(0)
                        }
                    } catch (e: Exception) {
                        emptyList()
                    }

                    installedApps
                        .filter { app ->
                            val pkg = app.packageName
                            val hasLauncher = pm.getLaunchIntentForPackage(pkg) != null
                            if (!hasLauncher) return@filter false
                            val isSystemFlag = (app.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                            val isCoreComponent = pkg == "android" ||
                                    pkg.startsWith("com.android.settings") ||
                                    pkg.startsWith("com.android.systemui") ||
                                    pkg.startsWith("com.android.shell") ||
                                    pkg.startsWith("com.android.phone") ||
                                    pkg.startsWith("com.android.angle") ||
                                    pkg.startsWith("com.android.providers") ||
                                    pkg.startsWith("com.google.android.angle") ||
                                    pkg.startsWith("com.google.android.setupwizard") ||
                                    pkg.contains("restore") ||
                                    pkg.contains("overlay") ||
                                    pkg.contains("documentsui")
                            !(isSystemFlag && isCoreComponent)
                        }
                        .filter { it.packageName != context.packageName }
                        .map {
                            AppInfo(
                                packageName = it.packageName,
                                appName = pm.getApplicationLabel(it).toString()
                            )
                        }
                        .sortedBy { it.appName.lowercase() }
                        .filter {
                            query.isBlank() || it.appName.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                        }
                }
                _uiState.update { it.copy(installedApps = apps, isLoadingApps = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingApps = false) }
            }
        }
    }
}
