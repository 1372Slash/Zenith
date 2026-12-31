package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.preferences.PomodoroTimerMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.CountUpFinishResult
import com.etrisad.zenith.service.PomodoroNotificationHelper
import com.etrisad.zenith.service.PomodoroSessionCoordinator
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.ZenithNotificationListener
import com.etrisad.zenith.util.PomodoroCountUp
import com.etrisad.zenith.util.PomodoroXp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    val timerMode: PomodoroTimerMode = PomodoroTimerMode.COUNTDOWN,
    val sessionEndTimestamp: Long = 0L,
    val sessionStartTimestamp: Long = 0L,
    val pausedElapsedMillis: Long = PomodoroCountUp.PAUSED_ELAPSED_NONE,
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
    val faceDownOnly: Boolean = false,
    val presetsJson: String = "{}",
    val installedApps: List<AppInfo> = emptyList(),
    val searchQuery: String = "",
    val isLoadingApps: Boolean = false,
    val remainingBreakMillis: Long = 0L,
    val remainingSessionMillis: Long = 0L,
    val elapsedSessionMillis: Long = 0L
)

class PomodoroViewModel(
    context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val shieldRepository: com.etrisad.zenith.data.repository.ShieldRepository
) : ViewModel() {

    private val context: Context = context.applicationContext
    private var allCachedApps: List<AppInfo> = emptyList()

    private val _uiState = MutableStateFlow(PomodoroUiState())
    val uiState: StateFlow<PomodoroUiState> = _uiState.asStateFlow()

    private val _countUpFinishEvents = MutableSharedFlow<CountUpFinishResult>(extraBufferCapacity = 4)
    val countUpFinishEvents: SharedFlow<CountUpFinishResult> = _countUpFinishEvents.asSharedFlow()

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
                val isActive = prefs.isPomodoroRunning(now)
                val isCountUp = prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP
                val isBreak = isActive && prefs.pomodoroBreakEndTimestamp > now
                if (isActive && isCountUp && prefs.isPomodoroCountUpPersistedPaused() && !SharedMonitoringState.isPomodoroPaused) {
                    SharedMonitoringState.isPomodoroPaused = true
                    SharedMonitoringState.pomodoroPausedElapsedMillis = prefs.pomodoroPausedElapsedMillis
                }
                val isPaused = isActive && (SharedMonitoringState.isPomodoroPaused || (isCountUp && prefs.isPomodoroCountUpPersistedPaused()))
                val elapsedNow = if (isActive && isCountUp) {
                    prefs.computeCountUpElapsedMillis(now, isPaused, SharedMonitoringState.pomodoroPauseTimestamp)
                } else {
                    0L
                }
                _uiState.update {
                    it.copy(
                        isSessionActive = isActive,
                        isBreakActive = isBreak,
                        isPaused = isPaused,
                        timerMode = prefs.pomodoroTimerMode,
                        sessionEndTimestamp = prefs.pomodoroSessionEndTimestamp,
                        sessionStartTimestamp = prefs.pomodoroSessionStartTimestamp,
                        pausedElapsedMillis = prefs.pomodoroPausedElapsedMillis,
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
                        faceDownOnly = prefs.pomodoroFaceDownOnly,
                        presetsJson = prefs.pomodoroPresets,
                        remainingBreakMillis = if (isPaused) it.remainingBreakMillis else (prefs.pomodoroBreakEndTimestamp - now).coerceAtLeast(0L),
                        remainingSessionMillis = if (isPaused) it.remainingSessionMillis else (prefs.pomodoroSessionEndTimestamp - now).coerceAtLeast(0L),
                        elapsedSessionMillis = elapsedNow
                    )
                }
                SharedMonitoringState.isPomodoroActive = isActive
                SharedMonitoringState.isPomodoroBlockingActive = isActive && !isPaused && !prefs.pomodoroRelaxedMode
                SharedMonitoringState.isPomodoroRelaxedMode = isActive && prefs.pomodoroRelaxedMode
                SharedMonitoringState.isPomodoroStrictLockMode = isActive && prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
                SharedMonitoringState.isPomodoroCountUp = isActive && isCountUp
                SharedMonitoringState.pomodoroSessionEndTimestamp = if (isActive && !isCountUp) prefs.pomodoroSessionEndTimestamp else 0L
                SharedMonitoringState.pomodoroSessionStartTimestamp = if (isActive && isCountUp) prefs.pomodoroSessionStartTimestamp else 0L
                SharedMonitoringState.pomodoroPausedElapsedMillis = if (isActive && isCountUp) prefs.pomodoroPausedElapsedMillis else PomodoroCountUp.PAUSED_ELAPSED_NONE
                SharedMonitoringState.isPomodoroBreakActive = isBreak
                SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
                SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
                com.etrisad.zenith.service.FaceDownSessionCoordinator.sync(context, userPreferencesRepository, prefs)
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
                    SharedMonitoringState.pomodoroPauseTimestamp > 0L &&
                    System.currentTimeMillis() - SharedMonitoringState.pomodoroPauseTimestamp > 30 * 60 * 1000L
                ) {
                    if (_uiState.value.timerMode == PomodoroTimerMode.COUNT_UP) {
                        finishCountUpSession()
                    } else {
                        endSession()
                    }
                    timerJob = null
                    return@launch
                }
                val now = System.currentTimeMillis()
                val state = _uiState.value
                if (state.timerMode == PomodoroTimerMode.COUNT_UP) {
                    val isActive = state.isSessionActive && state.sessionStartTimestamp > 0L
                    val isBreak = isActive && state.breakEndTimestamp > now
                    if (isActive && state.breakEndTimestamp > 0L && state.breakEndTimestamp <= now) {
                        val pausedNow = SharedMonitoringState.isPomodoroPaused
                        viewModelScope.launch {
                            userPreferencesRepository.setPomodoroBreakEndTimestamp(0L)
                            if (!pausedNow) {
                                userPreferencesRepository.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
                                SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
                            }
                        }
                    }
                    val isPaused = isActive && (SharedMonitoringState.isPomodoroPaused || (state.pausedElapsedMillis >= 0L && state.breakEndTimestamp == 0L))
                    val rawElapsed = when {
                        !isActive -> 0L
                        isPaused -> state.pausedElapsedMillis.takeIf { it >= 0L } ?: state.elapsedSessionMillis
                        isBreak -> state.pausedElapsedMillis.takeIf { it >= 0L } ?: state.elapsedSessionMillis
                        else -> (now - state.sessionStartTimestamp).coerceAtLeast(0L)
                    }
                    if (isActive && !isPaused && !isBreak && PomodoroCountUp.isAtOrOverCap(rawElapsed)) {
                        finishCountUpSession()
                        timerJob = null
                        return@launch
                    }
                    val newElapsed = PomodoroCountUp.cappedDurationMillis(rawElapsed)
                    _uiState.update {
                        it.copy(
                            remainingBreakMillis = if (isPaused) it.remainingBreakMillis else (state.breakEndTimestamp - now).coerceAtLeast(0L),
                            elapsedSessionMillis = newElapsed,
                            isSessionActive = isActive,
                            isBreakActive = isBreak,
                            isPaused = isPaused
                        )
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
                    syncPomodoroNotification(fresh)
                    if (!fresh.isSessionActive && !fresh.isBreakActive && !SharedMonitoringState.isPomodoroActive) {
                        timerJob = null
                        return@launch
                    }
                    continue
                }

                val isActive = state.sessionEndTimestamp > now || (SharedMonitoringState.isPomodoroPaused && state.sessionEndTimestamp > 0L)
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
        val isCountUp = state.timerMode == PomodoroTimerMode.COUNT_UP
        val remaining = if (state.isBreakActive) state.remainingBreakMillis else state.remainingSessionMillis
        val key = if (isCountUp) {
            listOf<Any>(
                state.isSessionActive,
                state.timerMode,
                state.isBreakActive,
                state.isPaused,
                state.pauseable,
                if (state.isBreakActive) state.breakEndTimestamp else state.sessionStartTimestamp,
                if (state.isPaused) state.elapsedSessionMillis / 1000L else -1L
            )
        } else {
            listOf<Any>(
                state.isSessionActive,
                state.timerMode,
                state.isBreakActive,
                state.isPaused,
                state.currentSessionNumber,
                state.sessionCount,
                state.pauseable,
                if (state.isPaused) remaining / 1000L else -1L
            )
        }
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
            pauseable = state.pauseable,
            isCountUp = isCountUp,
            elapsedMillis = state.elapsedSessionMillis,
            startedAtMillis = state.sessionStartTimestamp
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
        SharedMonitoringState.isPomodoroPausedByFaceDown = false
        SharedMonitoringState.pomodoroPauseTimestamp = now
        SharedMonitoringState.isPomodoroBlockingActive = false
        if (state.timerMode == PomodoroTimerMode.COUNT_UP) {
            val elapsed = PomodoroCountUp.computeElapsedMillis(
                sessionStartTimestamp = state.sessionStartTimestamp,
                pausedElapsedMillis = state.pausedElapsedMillis,
                breakEndTimestamp = state.breakEndTimestamp,
                now = now,
                isPaused = false
            )
            SharedMonitoringState.pomodoroPausedElapsedMillis = elapsed
            _uiState.update {
                it.copy(
                    isPaused = true,
                    pausedElapsedMillis = elapsed,
                    elapsedSessionMillis = elapsed
                )
            }
            syncPomodoroNotification(_uiState.value)
            viewModelScope.launch {
                userPreferencesRepository.setPomodoroPausedElapsedMillis(elapsed)
            }
            return
        }
        _uiState.update { it.copy(isPaused = true) }
        syncPomodoroNotification(_uiState.value)
    }

    fun resumeSession() {
        val state = _uiState.value
        if (!state.isSessionActive || !state.isPaused) return
        val now = System.currentTimeMillis()
        val pausedAt = SharedMonitoringState.pomodoroPauseTimestamp
        val pauseDuration = if (pausedAt > 0L) (now - pausedAt).coerceAtLeast(0L) else 0L
        if (state.timerMode == PomodoroTimerMode.COUNT_UP) {
            val frozenElapsed = state.pausedElapsedMillis.takeIf { it >= 0L }
                ?: SharedMonitoringState.pomodoroPausedElapsedMillis.takeIf { it >= 0L }
                ?: state.elapsedSessionMillis
            val resumeDuringBreak = state.breakEndTimestamp > 0L && pausedAt > 0L && state.breakEndTimestamp > pausedAt
            val newBreakEnd = if (resumeDuringBreak) state.breakEndTimestamp + pauseDuration else 0L
            val newStartTs = if (resumeDuringBreak) {
                (newBreakEnd - frozenElapsed).coerceAtLeast(1L)
            } else {
                (now - frozenElapsed).coerceAtLeast(1L)
            }
            val nextPausedElapsed = if (resumeDuringBreak) frozenElapsed else PomodoroCountUp.PAUSED_ELAPSED_NONE
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.isPomodoroPausedByFaceDown = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroSessionStartTimestamp = newStartTs
            SharedMonitoringState.pomodoroPausedElapsedMillis = nextPausedElapsed
            SharedMonitoringState.isPomodoroBlockingActive = !state.relaxedMode
            _uiState.update {
                it.copy(
                    isPaused = false,
                    sessionStartTimestamp = newStartTs,
                    pausedElapsedMillis = nextPausedElapsed,
                    breakEndTimestamp = newBreakEnd,
                    elapsedSessionMillis = frozenElapsed,
                    remainingBreakMillis = if (newBreakEnd > 0L) (newBreakEnd - now).coerceAtLeast(0L) else 0L
                )
            }
            syncPomodoroNotification(_uiState.value)
            viewModelScope.launch {
                userPreferencesRepository.setPomodoroSessionStartTimestamp(newStartTs)
                userPreferencesRepository.setPomodoroBreakEndTimestamp(newBreakEnd)
                userPreferencesRepository.setPomodoroPausedElapsedMillis(nextPausedElapsed)
            }
            return
        }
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

    fun setTimerMode(mode: PomodoroTimerMode) {
        if (_uiState.value.isSessionActive) return
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroTimerMode(mode)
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
            val now = System.currentTimeMillis()
            val isCountUp = prefs.pomodoroTimerMode == PomodoroTimerMode.COUNT_UP
            userPreferencesRepository.setPomodoroCurrentSessionNumber(1)
            userPreferencesRepository.setPomodoroEnabled(true)
            userPreferencesRepository.setPomodoroBreakEndTimestamp(0L)
            if (isCountUp) {
                userPreferencesRepository.setPomodoroSessionStartTimestamp(now)
                userPreferencesRepository.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
                userPreferencesRepository.setPomodoroSessionEndTimestamp(0L)
                SharedMonitoringState.isPomodoroCountUp = true
                SharedMonitoringState.pomodoroSessionStartTimestamp = now
                SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
                SharedMonitoringState.pomodoroSessionEndTimestamp = 0L
            } else {
                val sessionEnd = now + (prefs.pomodoroSessionDurationMinutes * 60 * 1000L)
                userPreferencesRepository.setPomodoroSessionStartTimestamp(0L)
                userPreferencesRepository.setPomodoroPausedElapsedMillis(PomodoroCountUp.PAUSED_ELAPSED_NONE)
                userPreferencesRepository.setPomodoroSessionEndTimestamp(sessionEnd)
                SharedMonitoringState.isPomodoroCountUp = false
                SharedMonitoringState.pomodoroSessionStartTimestamp = 0L
                SharedMonitoringState.pomodoroPausedElapsedMillis = PomodoroCountUp.PAUSED_ELAPSED_NONE
                SharedMonitoringState.pomodoroSessionEndTimestamp = sessionEnd
            }
            SharedMonitoringState.isPomodoroActive = true
            SharedMonitoringState.isPomodoroBlockingActive = !prefs.pomodoroRelaxedMode
            SharedMonitoringState.isPomodoroRelaxedMode = prefs.pomodoroRelaxedMode
            SharedMonitoringState.isPomodoroStrictLockMode = prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
            SharedMonitoringState.strictLockAllowZenith = false
            SharedMonitoringState.isPomodoroBreakActive = false
            SharedMonitoringState.isPomodoroPaused = false
            SharedMonitoringState.isPomodoroPausedByFaceDown = false
            SharedMonitoringState.pomodoroPauseTimestamp = 0L
            SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
            SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
            com.etrisad.zenith.service.FaceDownSessionCoordinator.sync(
                context,
                userPreferencesRepository,
                prefs.copy(
                    pomodoro = prefs.pomodoro.copy(
                        enabled = true,
                        sessionStartTimestamp = SharedMonitoringState.pomodoroSessionStartTimestamp,
                        sessionEndTimestamp = SharedMonitoringState.pomodoroSessionEndTimestamp,
                        pausedElapsedMillis = SharedMonitoringState.pomodoroPausedElapsedMillis,
                        breakEndTimestamp = 0L,
                        currentSessionNumber = 1
                    )
                )
            )
            startTimer()
        }
    }

    fun finishCountUpSession() {
        suppressFocusRecord = true
        viewModelScope.launch {
            val result = PomodoroSessionCoordinator.finishAndResetSession(
                context = context,
                prefsRepo = userPreferencesRepository,
                shieldRepository = shieldRepository,
                recordCountUp = true
            )
            if (result != null) {
                _countUpFinishEvents.tryEmit(result)
            }
        }
    }

    fun endSession() {
        suppressFocusRecord = true
        viewModelScope.launch {
            PomodoroSessionCoordinator.finishAndResetSession(
                context = context,
                prefsRepo = userPreferencesRepository,
                shieldRepository = shieldRepository,
                recordCountUp = false
            )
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

    fun setFaceDownOnly(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setPomodoroFaceDownOnly(enabled)
            SharedMonitoringState.isPomodoroFaceDownOnly = enabled && _uiState.value.isSessionActive && !_uiState.value.isBreakActive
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
        if (allCachedApps.isEmpty()) {
            loadInstalledApps()
        } else {
            val filtered = if (query.isBlank()) {
                allCachedApps
            } else {
                allCachedApps.filter {
                    it.appName.contains(query, ignoreCase = true) ||
                        it.packageName.contains(query, ignoreCase = true)
                }
            }
            _uiState.update { it.copy(installedApps = filtered) }
        }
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
                val allApps = withContext(Dispatchers.IO) {
                    com.etrisad.zenith.util.InstalledAppsCache.getLaunchableApps(context)
                        .asSequence()
                        .filter { app ->
                            val pkg = app.packageName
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
                            !(app.isSystemApp && isCoreComponent)
                        }
                        .map { AppInfo(packageName = it.packageName, appName = it.label) }
                        .toList()
                }
                allCachedApps = allApps
                val filtered = if (query.isBlank()) {
                    allApps
                } else {
                    allApps.filter {
                        it.appName.contains(query, ignoreCase = true) ||
                            it.packageName.contains(query, ignoreCase = true)
                    }
                }
                _uiState.update { it.copy(installedApps = filtered, isLoadingApps = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingApps = false) }
            }
        }
    }
}
