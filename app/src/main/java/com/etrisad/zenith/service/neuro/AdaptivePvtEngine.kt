package com.etrisad.zenith.service.neuro

import com.etrisad.zenith.data.model.NeuroWakeConfig
import com.etrisad.zenith.data.model.NeuroWakeSessionResult
import kotlin.random.Random

enum class PvtStimulusType {
    GO,
    NO_GO
}

enum class PvtFeedbackKind {
    SHARP,
    MODERATE,
    LAPSE,
    FALSE_START,
    NO_GO_PASSED,
    NO_GO_ERROR
}

data class PvtTrialPlan(
    val trialNumber: Int,
    val foreperiodMs: Long,
    val stimulusType: PvtStimulusType
)

data class PvtUpdateResult(
    val state: AdaptivePvtState,
    val feedbackKind: PvtFeedbackKind,
    val feedbackMessage: String,
    val reactionMs: Int? = null,
    val inertiaSpike: Boolean = false
)

data class AdaptivePvtState(
    val baseTrials: Int = 5,
    val targetTrials: Int = 5,
    val completedTrials: Int = 0,
    val readinessScore: Int = 0,
    val consecutiveAlertResponses: Int = 0,
    val reactionTimesMs: List<Int> = emptyList(),
    val lapseCount: Int = 0,
    val noGoErrors: Int = 0,
    val falseStarts: Int = 0,
    val roomLightBonusApplied: Boolean = false,
    val latestAmbientLux: Float = 0f,
    val isUpright: Boolean = true,
    val isCompleted: Boolean = false
) {
    val medianReactionMs: Int
        get() {
            if (reactionTimesMs.isEmpty()) return 0
            val sorted = reactionTimesMs.sorted()
            val mid = sorted.size / 2
            return if (sorted.size % 2 == 1) sorted[mid]
            else (sorted[mid - 1] + sorted[mid]) / 2
        }

    fun toSessionResult(relapseGuardScheduled: Boolean): NeuroWakeSessionResult =
        NeuroWakeSessionResult(
            medianReactionMs = medianReactionMs,
            lapseCount = lapseCount,
            noGoErrors = noGoErrors,
            falseStarts = falseStarts,
            readinessScore = readinessScore.coerceIn(0, 100),
            ambientLux = latestAmbientLux,
            roomLightBonusApplied = roomLightBonusApplied,
            relapseGuardScheduled = relapseGuardScheduled
        )
}

/**
 * Pure Kotlin closed-loop Psychomotor Vigilance Task (Micro-PVT) + Go/No-Go Prefrontal Readiness Gate.
 * Measures objective Sleep Inertia markers (reaction latency, lapses > 650 ms, and DLPFC inhibition errors)
 * and dynamically adapts trial length and arousal feedback until cortical readiness crosses threshold.
 */
class AdaptivePvtEngine(
    private val config: NeuroWakeConfig = NeuroWakeConfig(enabled = true),
    private val random: Random = Random.Default
) {
    companion object {
        const val MIN_FOREPERIOD_MS = 1_200L
        const val MAX_FOREPERIOD_MS = 3_100L
        const val SHARP_RT_THRESHOLD_MS = 500
        const val LAPSE_RT_THRESHOLD_MS = 650
        const val GO_TIMEOUT_MS = 2_000L
        const val NO_GO_HOLD_MS = 1_400L
        const val READINESS_PASS_THRESHOLD = 80
        const val MAX_EXTRA_TRIALS = 4
        const val ROOM_LIGHT_ABS_LUX = 30f
        const val ROOM_LIGHT_DELTA_LUX = 20f
        const val ROOM_LIGHT_BONUS_POINTS = 10
    }

    var state: AdaptivePvtState = AdaptivePvtState(
        baseTrials = config.basePvtTrials,
        targetTrials = config.basePvtTrials
    )
        private set

    private var generatedCount = 0
    private var lastWasNoGo = false

    fun nextTrial(): PvtTrialPlan {
        generatedCount++
        val foreperiod = random.nextLong(MIN_FOREPERIOD_MS, MAX_FOREPERIOD_MS + 1L)
        // Never put NO-GO on trial 1 and avoid back-to-back NO-GO cues
        val isNoGo = generatedCount > 1 && !lastWasNoGo && random.nextFloat() < config.noGoRatio
        lastWasNoGo = isNoGo
        return PvtTrialPlan(
            trialNumber = generatedCount,
            foreperiodMs = foreperiod,
            stimulusType = if (isNoGo) PvtStimulusType.NO_GO else PvtStimulusType.GO
        )
    }

    /** Updates live posture; if phone lies flat while upright lock is active, returns true to warn/re-escalate. */
    fun updatePosture(isUpright: Boolean): Boolean {
        state = state.copy(isUpright = isUpright)
        return config.posturalUprightLockEnabled && !isUpright && !state.isCompleted
    }

    /** Applies a one-time Cognitive Readiness boost if user turns on room lights or opens curtains. */
    fun updateAmbientLight(currentLux: Float, baselineLux: Float): AdaptivePvtState {
        val meetsBonus = currentLux >= ROOM_LIGHT_ABS_LUX || (currentLux - baselineLux) >= ROOM_LIGHT_DELTA_LUX
        state = if (meetsBonus && !state.roomLightBonusApplied) {
            val boosted = (state.readinessScore + ROOM_LIGHT_BONUS_POINTS).coerceAtMost(100)
            state.copy(
                latestAmbientLux = currentLux,
                roomLightBonusApplied = true,
                readinessScore = boosted
            )
        } else {
            state.copy(latestAmbientLux = currentLux)
        }
        return state
    }

    /** User tapped during the waiting foreperiod before any cue appeared (impulsive/zombie tap). */
    fun recordFalseStart(): PvtUpdateResult {
        val newScore = (state.readinessScore - 10).coerceAtLeast(0)
        state = state.copy(
            readinessScore = newScore,
            consecutiveAlertResponses = 0,
            falseStarts = state.falseStarts + 1
        )
        return PvtUpdateResult(
            state = state,
            feedbackKind = PvtFeedbackKind.FALSE_START,
            feedbackMessage = "Too early! Wait for the Tap Now signal.",
            inertiaSpike = true
        )
    }

    /** User responded to a GO cue with reaction time [reactionMs]. */
    fun recordGoResponse(reactionMs: Int): PvtUpdateResult {
        val clampedRt = reactionMs.coerceAtLeast(100)
        val newRts = state.reactionTimesMs + clampedRt
        val completed = state.completedTrials + 1
        val maxAllowedTrials = state.baseTrials + MAX_EXTRA_TRIALS

        val perTrialSharpPoints = (92 / state.baseTrials.coerceAtLeast(1)).coerceIn(16, 26)
        val perTrialModeratePoints = (perTrialSharpPoints * 0.65f).toInt().coerceAtLeast(10)

        val result = when {
            clampedRt <= SHARP_RT_THRESHOLD_MS -> {
                val score = (state.readinessScore + perTrialSharpPoints).coerceAtMost(100)
                val streak = state.consecutiveAlertResponses + 1
                val done = isPassMet(completed, state.targetTrials, score, maxAllowedTrials)
                state = state.copy(
                    completedTrials = completed,
                    readinessScore = score,
                    consecutiveAlertResponses = streak,
                    reactionTimesMs = newRts,
                    isCompleted = done
                )
                PvtUpdateResult(
                    state = state,
                    feedbackKind = PvtFeedbackKind.SHARP,
                    feedbackMessage = "${clampedRt} ms · Sharp response!",
                    reactionMs = clampedRt,
                    inertiaSpike = false
                )
            }

            clampedRt <= LAPSE_RT_THRESHOLD_MS -> {
                val score = (state.readinessScore + perTrialModeratePoints).coerceAtMost(100)
                val streak = state.consecutiveAlertResponses + 1
                val done = isPassMet(completed, state.targetTrials, score, maxAllowedTrials)
                state = state.copy(
                    completedTrials = completed,
                    readinessScore = score,
                    consecutiveAlertResponses = streak,
                    reactionTimesMs = newRts,
                    isCompleted = done
                )
                PvtUpdateResult(
                    state = state,
                    feedbackKind = PvtFeedbackKind.MODERATE,
                    feedbackMessage = "${clampedRt} ms · Waking up...",
                    reactionMs = clampedRt,
                    inertiaSpike = false
                )
            }

            else -> {
                // Objective sleep inertia lapse (>650 ms)
                val score = (state.readinessScore - 8).coerceAtLeast(0)
                val extendedTarget = (state.targetTrials + 1).coerceAtMost(maxAllowedTrials)
                val done = completed >= maxAllowedTrials
                state = state.copy(
                    targetTrials = extendedTarget,
                    completedTrials = completed,
                    readinessScore = score,
                    consecutiveAlertResponses = 0,
                    reactionTimesMs = newRts,
                    lapseCount = state.lapseCount + 1,
                    isCompleted = done
                )
                PvtUpdateResult(
                    state = state,
                    feedbackKind = PvtFeedbackKind.LAPSE,
                    feedbackMessage = "${clampedRt} ms · Sleep inertia detected (+1 round)",
                    reactionMs = clampedRt,
                    inertiaSpike = true
                )
            }
        }
        return result
    }

    /** GO cue timed out (>2000 ms) — severe micro-sleep lapse. */
    fun recordGoTimeout(): PvtUpdateResult = recordGoResponse(GO_TIMEOUT_MS.toInt())

    /** User successfully inhibited tapping during a NO-GO cue (DLPFC executive check passed). */
    fun recordNoGoPassed(): PvtUpdateResult {
        val completed = state.completedTrials + 1
        val maxAllowedTrials = state.baseTrials + MAX_EXTRA_TRIALS
        val bonus = (88 / state.baseTrials.coerceAtLeast(1)).coerceIn(15, 24)
        val score = (state.readinessScore + bonus).coerceAtMost(100)
        val streak = state.consecutiveAlertResponses + 1
        val done = isPassMet(completed, state.targetTrials, score, maxAllowedTrials)
        state = state.copy(
            completedTrials = completed,
            readinessScore = score,
            consecutiveAlertResponses = streak,
            isCompleted = done
        )
        return PvtUpdateResult(
            state = state,
            feedbackKind = PvtFeedbackKind.NO_GO_PASSED,
            feedbackMessage = "Good impulse control! Prefrontal check passed.",
            inertiaSpike = false
        )
    }

    /** User mistakenly tapped during a NO-GO cue (autopilot/zombie response). */
    fun recordNoGoError(): PvtUpdateResult {
        val completed = state.completedTrials + 1
        val maxAllowedTrials = state.baseTrials + MAX_EXTRA_TRIALS
        val score = (state.readinessScore - 14).coerceAtLeast(0)
        val extendedTarget = (state.targetTrials + 1).coerceAtMost(maxAllowedTrials)
        val done = completed >= maxAllowedTrials
        state = state.copy(
            targetTrials = extendedTarget,
            completedTrials = completed,
            readinessScore = score,
            consecutiveAlertResponses = 0,
            noGoErrors = state.noGoErrors + 1,
            isCompleted = done
        )
        return PvtUpdateResult(
            state = state,
            feedbackKind = PvtFeedbackKind.NO_GO_ERROR,
            feedbackMessage = "Don't tap on Hold! (+1 round)",
            inertiaSpike = true
        )
    }

    private fun isPassMet(
        completedTrials: Int,
        targetTrials: Int,
        readinessScore: Int,
        maxAllowedTrials: Int
    ): Boolean {
        if (completedTrials >= maxAllowedTrials) return true
        return completedTrials >= targetTrials && readinessScore >= READINESS_PASS_THRESHOLD
    }
}
