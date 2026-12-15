package com.etrisad.zenith.ui.components.neuro

import android.Manifest
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.etrisad.zenith.data.model.NeuroWakeConfig
import com.etrisad.zenith.data.model.NeuroWakeSessionResult
import com.etrisad.zenith.service.neuro.AcousticMonitorMode
import com.etrisad.zenith.service.neuro.AcousticWakeMonitor
import com.etrisad.zenith.service.neuro.AdaptivePvtEngine
import com.etrisad.zenith.service.neuro.AdaptivePvtState
import com.etrisad.zenith.service.neuro.PvtFeedbackKind
import com.etrisad.zenith.service.neuro.PvtStimulusType
import com.etrisad.zenith.service.neuro.PvtTrialPlan
import com.etrisad.zenith.service.neuro.VocalListenStatus
import com.etrisad.zenith.service.neuro.VocalPromptGenerator
import com.etrisad.zenith.service.neuro.WakeSensorUiState
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import kotlinx.coroutines.delay

private enum class NeuroGateStage {
    AROUSAL_BREATH,
    VOCAL_AWAKENING,
    ADAPTIVE_PVT,
    SUMMARY
}

private enum class PvtArenaPhase {
    WAITING,
    STIMULUS_ACTIVE,
    FEEDBACK
}

@Composable
private fun rememberMaterialShape(polygon: RoundedPolygon): Shape = remember(polygon) {
    GenericShape { size, _ ->
        val path = polygon.toPath().asComposePath()
        val matrix = androidx.compose.ui.graphics.Matrix()
        matrix.scale(size.width, size.height)
        path.transform(matrix)
        addPath(path)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NeuroWakeOverlay(
    config: NeuroWakeConfig,
    alarmTime: String = "07:00",
    sensorState: WakeSensorUiState,
    onRequestScreenBrightness: (Float) -> Unit,
    onInertiaSpike: () -> Unit,
    onRecovered: () -> Unit = {},
    onDuckAudioForMic: (Boolean) -> Unit = {},
    onBreathHaptic: (Boolean) -> Unit,
    onCompleted: (NeuroWakeSessionResult) -> Unit,
    onBackToAlarm: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val durationScale = LocalAnimationDurationScale.current
    val reduceMotion = LocalReduceMotion.current
    val acousticMonitor = remember(context) { AcousticWakeMonitor(context, scope) }

    // Never allow hardware Back to dismiss the alarm — only return to the active ringing overlay before completion
    BackHandler(enabled = true) {
        onBackToAlarm()
    }

    val initialStage = remember(config) {
        when {
            config.arousalBreathEnabled -> NeuroGateStage.AROUSAL_BREATH
            config.vocalAwakeningEnabled -> NeuroGateStage.VOCAL_AWAKENING
            config.adaptivePvtEnabled -> NeuroGateStage.ADAPTIVE_PVT
            else -> NeuroGateStage.SUMMARY
        }
    }
    var stage by remember(config) { mutableStateOf(initialStage) }
    val pvtEngine = remember(config) { AdaptivePvtEngine(config) }
    var pvtState by remember(config) { mutableStateOf(pvtEngine.state) }
    var vocalVerified by remember(config) { mutableStateOf(false) }
    var breathVerifiedByMic by remember(config) { mutableStateOf(false) }
    var finalResult by remember { mutableStateOf<NeuroWakeSessionResult?>(null) }

    fun buildSessionResult(): NeuroWakeSessionResult {
        val base = pvtState.toSessionResult(config.relapseGuardEnabled)
        val effectiveScore = if (!config.adaptivePvtEnabled && (vocalVerified || config.arousalBreathEnabled)) {
            maxOf(base.readinessScore, 88)
        } else {
            (base.readinessScore + if (vocalVerified) 5 else 0).coerceAtMost(100)
        }
        return base.copy(
            readinessScore = effectiveScore,
            vocalVerified = vocalVerified,
            breathVerifiedByMic = breathVerifiedByMic
        )
    }

    // Smooth non-strobing screen brightness ramp for Melanopic photic alerting while preserving Material You palette
    var brightnessLevel by remember { mutableFloatStateOf(0.25f) }
    LaunchedEffect(config.melanopicLightEnabled, stage) {
        if (!config.melanopicLightEnabled) return@LaunchedEffect
        val target = when (stage) {
            NeuroGateStage.AROUSAL_BREATH -> 0.68f
            NeuroGateStage.VOCAL_AWAKENING -> 0.78f
            NeuroGateStage.ADAPTIVE_PVT -> 0.90f
            NeuroGateStage.SUMMARY -> 0.60f
        }
        val start = brightnessLevel
        val steps = 28
        for (i in 1..steps) {
            val current = start + (target - start) * (i.toFloat() / steps)
            brightnessLevel = current
            onRequestScreenBrightness(current.coerceIn(0.25f, 0.92f))
            delay(240L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            acousticMonitor.stop()
            onDuckAudioForMic(false)
            onRequestScreenBrightness(-1f)
        }
    }

    // Feed live sensor telemetry into AdaptivePvtEngine
    LaunchedEffect(sensorState.currentLux, sensorState.baselineLux) {
        if (sensorState.hasLightSensor) {
            pvtState = pvtEngine.updateAmbientLight(sensorState.currentLux, sensorState.baselineLux)
        }
    }

    val postureBlocked = config.posturalUprightLockEnabled &&
        sensorState.hasPostureSensor &&
        !sensorState.isUpright &&
        stage == NeuroGateStage.ADAPTIVE_PVT

    LaunchedEffect(sensorState.isUpright) {
        if (sensorState.hasPostureSensor) {
            val shouldWarn = pvtEngine.updatePosture(sensorState.isUpright)
            pvtState = pvtEngine.state
            if (shouldWarn) {
                onInertiaSpike()
            } else if (sensorState.isUpright && stage == NeuroGateStage.ADAPTIVE_PVT) {
                onRecovered()
            }
        }
    }

    // Same Material You ambient gradient background as AlarmOverlayContent
    val infiniteTransition = rememberInfiniteTransition(label = "neuroAmbient")
    val backgroundAlpha by infiniteTransition.animateFloat(
        initialValue = 0.04f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(5_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "neuroBgAlpha"
    )
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(14_000, easing = LinearEasing)
        ),
        label = "neuroRotation"
    )
    val pulseProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(4_000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neuroPulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = backgroundAlpha),
                            Color.Transparent,
                            MaterialTheme.colorScheme.secondary.copy(alpha = backgroundAlpha)
                        )
                    )
                )
        )

        // Slide-fade left transition: old screen slides left (-width/2), new screen moves left (+width/2 -> 0)
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(ZenithMotion.defaultEffects(durationScale)) togetherWith
                        fadeOut(ZenithMotion.fastEffects(durationScale))
                } else {
                    (slideInHorizontally(
                        animationSpec = ZenithMotion.defaultSpatial(durationScale),
                        initialOffsetX = { fullWidth -> fullWidth / 2 }
                    ) + fadeIn(
                        animationSpec = ZenithMotion.defaultEffects(durationScale)
                    )) togetherWith (slideOutHorizontally(
                        animationSpec = ZenithMotion.defaultSpatial(durationScale),
                        targetOffsetX = { fullWidth -> -fullWidth / 2 }
                    ) + fadeOut(
                        animationSpec = ZenithMotion.fastEffects(durationScale)
                    ))
                }
            },
            label = "neuroStageTransition"
        ) { currentStage ->
            when (currentStage) {
                NeuroGateStage.AROUSAL_BREATH -> {
                    ArousalBreathStage(
                        totalCycles = config.arousalBreathCycles,
                        acousticVerifyEnabled = config.acousticBreathVerifyEnabled,
                        acousticMonitor = acousticMonitor,
                        rotationAngle = rotationAngle,
                        pulseProgress = pulseProgress,
                        onDuckAudioForMic = onDuckAudioForMic,
                        onBreathHaptic = onBreathHaptic,
                        onFinished = { verifiedMic ->
                            breathVerifiedByMic = verifiedMic
                            stage = when {
                                config.vocalAwakeningEnabled -> NeuroGateStage.VOCAL_AWAKENING
                                config.adaptivePvtEnabled -> NeuroGateStage.ADAPTIVE_PVT
                                else -> {
                                    finalResult = buildSessionResult()
                                    NeuroGateStage.SUMMARY
                                }
                            }
                        },
                        onBack = onBackToAlarm
                    )
                }

                NeuroGateStage.VOCAL_AWAKENING -> {
                    VocalAwakeningStage(
                        alarmTime = alarmTime,
                        userName = config.userDisplayName,
                        acousticMonitor = acousticMonitor,
                        rotationAngle = rotationAngle,
                        onDuckAudioForMic = onDuckAudioForMic,
                        onFinished = { verified ->
                            vocalVerified = verified
                            stage = if (config.adaptivePvtEnabled) {
                                NeuroGateStage.ADAPTIVE_PVT
                            } else {
                                finalResult = buildSessionResult()
                                NeuroGateStage.SUMMARY
                            }
                        },
                        onBack = onBackToAlarm
                    )
                }

                NeuroGateStage.ADAPTIVE_PVT -> {
                    AdaptivePvtStage(
                        engine = pvtEngine,
                        pvtState = pvtState,
                        sensorState = sensorState,
                        postureBlocked = postureBlocked,
                        uprightLockEnabled = config.posturalUprightLockEnabled,
                        onStateUpdated = { newState, spike ->
                            pvtState = newState
                            if (spike) onInertiaSpike() else onRecovered()
                            if (newState.isCompleted) {
                                finalResult = buildSessionResult()
                                stage = NeuroGateStage.SUMMARY
                            }
                        },
                        onBack = onBackToAlarm
                    )
                }

                NeuroGateStage.SUMMARY -> {
                    val summary = finalResult ?: buildSessionResult()
                    ReadinessSummaryStage(
                        result = summary,
                        rotationAngle = rotationAngle,
                        pulseProgress = pulseProgress,
                        onDone = { onCompleted(summary) }
                    )
                }
            }
        }
    }
}

/**
 * Paired split card following the exact geometry and Material You palette of AlarmInfoCard.
 */
@Composable
private fun SplitMetricCard(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    rightHighlightError: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp, topEnd = 8.dp, bottomEnd = 8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = leftValue,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp, topStart = 8.dp, bottomStart = 8.dp),
            color = if (rightHighlightError) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 18.dp, horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = rightLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = if (rightHighlightError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.tertiary
                )
                Text(
                    text = rightValue,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = if (rightHighlightError) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}

@Composable
private fun ExpressiveCenterShape(
    outerSize: Dp,
    innerSize: Dp,
    scale: Float,
    rotationAngle: Float,
    shape: Shape,
    pulseProgress: Float,
    icon: MaterialSymbol,
    label: String? = null,
    outerContainerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
    innerContainerColor: Color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
    contentTint: Color = MaterialTheme.colorScheme.primary
) {
    val pulsePrimary = MaterialTheme.colorScheme.primary
    val pulseSecondary = MaterialTheme.colorScheme.secondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(outerSize)
            .drawBehind {
                val maxRadius = size.minDimension * 0.65f
                val alpha = (1f - pulseProgress).coerceIn(0f, 1f) * 0.22f
                drawCircle(
                    color = pulsePrimary.copy(alpha = alpha),
                    radius = maxRadius * pulseProgress,
                    center = center
                )
                drawCircle(
                    color = pulseSecondary.copy(alpha = alpha * 0.5f),
                    radius = maxRadius * 0.8f * pulseProgress,
                    center = center
                )
            }
    ) {
        Box(
            modifier = Modifier
                .size(outerSize * scale)
                .graphicsLayer { rotationZ = rotationAngle }
                .clip(shape)
                .background(outerContainerColor)
        )
        Box(
            modifier = Modifier
                .size(innerSize * scale)
                .graphicsLayer { rotationZ = -rotationAngle * 0.7f }
                .clip(shape)
                .background(innerContainerColor)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ZenithIcon(
                symbol = icon,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = contentTint
            )
            if (label != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = contentTint,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArousalBreathStage(
    totalCycles: Int,
    acousticVerifyEnabled: Boolean,
    acousticMonitor: AcousticWakeMonitor,
    rotationAngle: Float,
    pulseProgress: Float,
    onDuckAudioForMic: (Boolean) -> Unit,
    onBreathHaptic: (Boolean) -> Unit,
    onFinished: (verifiedByMic: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val durationScale = LocalAnimationDurationScale.current
    var cycle by remember { mutableIntStateOf(1) }
    var isInhale by remember { mutableStateOf(true) }
    val micActive by acousticMonitor.micActive.collectAsState()
    val breathState by acousticMonitor.breathState.collectAsState()
    val flowerShape = rememberMaterialShape(MaterialShapes.Flower)

    DisposableEffect(acousticVerifyEnabled) {
        if (acousticVerifyEnabled && acousticMonitor.hasRecordAudioPermission()) {
            val started = acousticMonitor.start(AcousticMonitorMode.BREATH_AIRFLOW)
            if (started) onDuckAudioForMic(true)
        }
        onDispose {
            acousticMonitor.stop()
            onDuckAudioForMic(false)
        }
    }

    LaunchedEffect(totalCycles) {
        for (c in 1..totalCycles) {
            cycle = c
            acousticMonitor.notifyNewBreathCycle()
            isInhale = true
            onBreathHaptic(true)
            delay(1_500L)
            isInhale = false
            onBreathHaptic(false)
            delay(800L)
        }
        val micVerified = micActive && breathState.verifiedCycles >= (totalCycles / 2).coerceAtLeast(1)
        acousticMonitor.stop()
        onDuckAudioForMic(false)
        onFinished(micVerified)
    }

    val baseScale by animateFloatAsState(
        targetValue = if (isInhale) 1.0f else 0.64f,
        animationSpec = tween(
            durationMillis = ZenithMotion.scaledDurationMillis(if (isInhale) 1_450 else 750, durationScale),
            easing = FastOutSlowInEasing
        ),
        label = "breathScale"
    )
    val acousticBoost = if (micActive) (breathState.liveAirflow01 * 0.10f) else 0f
    val animatedScale = (baseScale + acousticBoost).coerceIn(0.58f, 1.08f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Energizing Breath",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Deep nasal inhale, short crisp exhale",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        SplitMetricCard(
            leftLabel = "Cycle",
            leftValue = "$cycle / $totalCycles",
            rightLabel = if (micActive) "Airflow" else "Pace",
            rightValue = if (micActive) "${breathState.verifiedCycles} / $totalCycles"
            else if (isInhale) "Inhale" else "Exhale"
        )

        Spacer(modifier = Modifier.weight(1f))

        ExpressiveCenterShape(
            outerSize = 270.dp,
            innerSize = 215.dp,
            scale = animatedScale,
            rotationAngle = rotationAngle,
            shape = flowerShape,
            pulseProgress = pulseProgress,
            icon = ZenithIcons.Nature,
            label = if (isInhale) "Inhale" else "Exhale"
        )

        Spacer(modifier = Modifier.weight(1.2f))

        LinearWavyProgressIndicator(
            progress = { cycle.toFloat() / totalCycles.coerceAtLeast(1).toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )

        Spacer(modifier = Modifier.height(24.dp))

        ZenithButton(
            onClick = onBack,
            text = "Back to Alarm",
            type = ZenithButtonType.Outlined,
            size = ZenithButtonSize.Large,
            fillMaxWidth = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun VocalAwakeningStage(
    alarmTime: String,
    userName: String,
    acousticMonitor: AcousticWakeMonitor,
    rotationAngle: Float,
    onDuckAudioForMic: (Boolean) -> Unit,
    onFinished: (vocalVerified: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val durationScale = LocalAnimationDurationScale.current
    val prompt = remember(alarmTime, userName) {
        VocalPromptGenerator.generateMorningPrompt(
            alarmTime = alarmTime,
            userName = userName,
            seed = (System.currentTimeMillis() / 1000L).toInt()
        )
    }
    var hasMicPermission by remember { mutableStateOf(acousticMonitor.hasRecordAudioPermission()) }
    var micStartFailed by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) micStartFailed = false
    }

    val micActive by acousticMonitor.micActive.collectAsState()
    val vocalState by acousticMonitor.vocalState.collectAsState()
    val burstShape = rememberMaterialShape(MaterialShapes.Burst)

    DisposableEffect(hasMicPermission) {
        if (hasMicPermission) {
            val started = acousticMonitor.start(AcousticMonitorMode.VOCAL_PHONATION)
            micStartFailed = !started
            if (started) onDuckAudioForMic(true)
        }
        onDispose {
            acousticMonitor.stop()
            onDuckAudioForMic(false)
        }
    }

    LaunchedEffect(vocalState.isCompleted) {
        if (vocalState.isCompleted) {
            delay(400L)
            acousticMonitor.stop()
            onDuckAudioForMic(false)
            onFinished(true)
        }
    }

    val voiceScale by animateFloatAsState(
        targetValue = 0.78f + (vocalState.liveEnergy01 * 0.28f),
        animationSpec = ZenithMotion.fastSpatial(durationScale),
        label = "vocalScale"
    )
    val activeContainer by animateColorAsState(
        targetValue = if (vocalState.isVoiceActive || vocalState.isCompleted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = ZenithMotion.defaultEffects(durationScale),
        label = "vocalCardColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "Speak Aloud",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = when {
                !hasMicPermission -> "Microphone permission needed"
                micStartFailed -> "Microphone unavailable"
                else -> vocalState.status.userHint
            },
            style = MaterialTheme.typography.titleMedium,
            color = when (vocalState.status) {
                VocalListenStatus.VOICE_DETECTED, VocalListenStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                VocalListenStatus.TOO_QUIET, VocalListenStatus.NON_VOICE_NOISE -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        SplitMetricCard(
            leftLabel = "Progress",
            leftValue = "${(vocalState.progress * 100).toInt()}%",
            rightLabel = "Mic",
            rightValue = when {
                vocalState.isCompleted -> "Done"
                vocalState.isVoiceActive -> "Hearing"
                vocalState.status == VocalListenStatus.TOO_QUIET -> "Louder"
                vocalState.status == VocalListenStatus.NON_VOICE_NOISE -> "Noise"
                micActive -> "Live"
                else -> "Off"
            },
            rightHighlightError = vocalState.status == VocalListenStatus.TOO_QUIET ||
                vocalState.status == VocalListenStatus.NON_VOICE_NOISE
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Word-by-word progressive highlight so user immediately sees their speech advancing
        val promptWords = remember(prompt) { prompt.split(" ") }
        val highlightedWordCount = ((vocalState.progress * promptWords.size).toInt())
            .coerceIn(0, promptWords.size)
        val primaryTextColor = MaterialTheme.colorScheme.primary
        val baseTextColor = if (vocalState.isVoiceActive || vocalState.isCompleted) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        val annotatedPrompt = buildAnnotatedString {
            promptWords.forEachIndexed { idx, word ->
                val spoken = idx < highlightedWordCount
                withStyle(
                    SpanStyle(
                        color = if (spoken) primaryTextColor else baseTextColor,
                        fontWeight = if (spoken) FontWeight.Black else FontWeight.SemiBold
                    )
                ) {
                    append(word)
                }
                if (idx < promptWords.lastIndex) append(" ")
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            shape = RoundedCornerShape(28.dp),
            color = activeContainer
        ) {
            Text(
                text = annotatedPrompt,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (hasMicPermission && !micStartFailed) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(144.dp * voiceScale)
                            .graphicsLayer { rotationZ = rotationAngle * 0.5f }
                            .clip(burstShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f))
                    )
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .clip(CircleShape)
                            .background(
                                if (vocalState.isVoiceActive || vocalState.isCompleted) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondaryContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = if (vocalState.isCompleted) ZenithIcons.Check else ZenithIcons.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = if (vocalState.isVoiceActive || vocalState.isCompleted) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }

                // Live 5-bar mic equalizer proving audio input is active in real time
                val barWeights = listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(32.dp)
                ) {
                    barWeights.forEachIndexed { idx, weight ->
                        val targetBarFrac = (0.18f + vocalState.liveEnergy01 * weight * 0.82f).coerceIn(0.18f, 1f)
                        val barHeight by animateFloatAsState(
                            targetValue = targetBarFrac,
                            animationSpec = ZenithMotion.fastSpatial(durationScale),
                            label = "micBar$idx"
                        )
                        Box(
                            modifier = Modifier
                                .width(8.dp)
                                .height((30f * barHeight).dp)
                                .clip(CircleShape)
                                .background(
                                    if (vocalState.isVoiceActive) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (!hasMicPermission) "Microphone permission is needed to verify your voice."
                        else "Microphone is currently unavailable.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center
                    )
                    if (!hasMicPermission) {
                        ZenithButton(
                            onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            text = "Allow Microphone",
                            icon = ZenithIcons.Mic,
                            type = ZenithButtonType.Filled,
                            size = ZenithButtonSize.Medium,
                            fillMaxWidth = true
                        )
                    }
                    ZenithButton(
                        onClick = { onFinished(false) },
                        text = "Continue Without Mic",
                        type = ZenithButtonType.Outlined,
                        size = ZenithButtonSize.Medium,
                        fillMaxWidth = true
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        if (hasMicPermission && !micStartFailed) {
            LinearWavyProgressIndicator(
                progress = { vocalState.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Spacer(modifier = Modifier.height(20.dp))
        }

        ZenithButton(
            onClick = onBack,
            text = "Back to Alarm",
            type = ZenithButtonType.Outlined,
            size = ZenithButtonSize.Large,
            fillMaxWidth = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AdaptivePvtStage(
    engine: AdaptivePvtEngine,
    pvtState: AdaptivePvtState,
    sensorState: WakeSensorUiState,
    postureBlocked: Boolean,
    uprightLockEnabled: Boolean,
    onStateUpdated: (AdaptivePvtState, Boolean) -> Unit,
    onBack: () -> Unit
) {
    val durationScale = LocalAnimationDurationScale.current
    var trialPlan by remember { mutableStateOf<PvtTrialPlan?>(null) }
    var arenaPhase by remember { mutableStateOf(PvtArenaPhase.WAITING) }
    var stimulusShownAtMs by remember { mutableLongStateOf(0L) }
    var feedbackText by remember { mutableStateOf("Tap on Tap Now, wait on Hold") }
    var feedbackKind by remember { mutableStateOf<PvtFeedbackKind?>(null) }
    var trialNonce by remember { mutableIntStateOf(0) }
    var noGoProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(trialNonce, postureBlocked, pvtState.isCompleted) {
        if (pvtState.isCompleted || postureBlocked) return@LaunchedEffect

        if (trialNonce > 0 && arenaPhase == PvtArenaPhase.FEEDBACK) {
            delay(650L)
            if (postureBlocked || pvtState.isCompleted) return@LaunchedEffect
        }

        val plan = engine.nextTrial()
        trialPlan = plan
        arenaPhase = PvtArenaPhase.WAITING
        noGoProgress = 0f

        delay(plan.foreperiodMs)
        if (postureBlocked || pvtState.isCompleted) return@LaunchedEffect

        arenaPhase = PvtArenaPhase.STIMULUS_ACTIVE
        stimulusShownAtMs = SystemClock.elapsedRealtime()

        if (plan.stimulusType == PvtStimulusType.GO) {
            delay(AdaptivePvtEngine.GO_TIMEOUT_MS)
            if (arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE) {
                val res = engine.recordGoTimeout()
                feedbackKind = res.feedbackKind
                feedbackText = res.feedbackMessage
                arenaPhase = PvtArenaPhase.FEEDBACK
                onStateUpdated(res.state, res.inertiaSpike)
                if (!res.state.isCompleted) trialNonce++
            }
        } else {
            val steps = 28
            val stepMs = AdaptivePvtEngine.NO_GO_HOLD_MS / steps
            for (i in 1..steps) {
                delay(stepMs)
                if (arenaPhase != PvtArenaPhase.STIMULUS_ACTIVE) return@LaunchedEffect
                noGoProgress = i.toFloat() / steps.toFloat()
            }
            if (arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE) {
                val res = engine.recordNoGoPassed()
                feedbackKind = res.feedbackKind
                feedbackText = res.feedbackMessage
                arenaPhase = PvtArenaPhase.FEEDBACK
                onStateUpdated(res.state, res.inertiaSpike)
                if (!res.state.isCompleted) trialNonce++
            }
        }
    }

    fun handleArenaTap() {
        if (postureBlocked || pvtState.isCompleted) return
        when (arenaPhase) {
            PvtArenaPhase.WAITING -> {
                val res = engine.recordFalseStart()
                feedbackKind = res.feedbackKind
                feedbackText = res.feedbackMessage
                arenaPhase = PvtArenaPhase.FEEDBACK
                onStateUpdated(res.state, res.inertiaSpike)
                trialNonce++
            }
            PvtArenaPhase.STIMULUS_ACTIVE -> {
                val plan = trialPlan ?: return
                val res = if (plan.stimulusType == PvtStimulusType.GO) {
                    val rt = (SystemClock.elapsedRealtime() - stimulusShownAtMs).toInt()
                    engine.recordGoResponse(rt)
                } else {
                    engine.recordNoGoError()
                }
                feedbackKind = res.feedbackKind
                feedbackText = res.feedbackMessage
                arenaPhase = PvtArenaPhase.FEEDBACK
                onStateUpdated(res.state, res.inertiaSpike)
                if (!res.state.isCompleted) {
                    trialNonce++
                }
            }
            PvtArenaPhase.FEEDBACK -> Unit
        }
    }

    val arenaInteraction = remember { MutableInteractionSource() }
    val arenaPressed by arenaInteraction.collectIsPressedAsState()
    val arenaScale by animateFloatAsState(
        targetValue = when {
            arenaPressed -> 0.96f
            arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE -> 1.02f
            else -> 1f
        },
        animationSpec = ZenithMotion.fastSpatial(durationScale),
        label = "pvtArenaScale"
    )

    val containerColor by animateColorAsState(
        targetValue = when {
            postureBlocked -> MaterialTheme.colorScheme.errorContainer
            arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.GO ->
                MaterialTheme.colorScheme.primary
            arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.NO_GO ->
                MaterialTheme.colorScheme.tertiaryContainer
            arenaPhase == PvtArenaPhase.FEEDBACK &&
                (feedbackKind == PvtFeedbackKind.SHARP || feedbackKind == PvtFeedbackKind.NO_GO_PASSED) ->
                MaterialTheme.colorScheme.primaryContainer
            arenaPhase == PvtArenaPhase.FEEDBACK &&
                (feedbackKind == PvtFeedbackKind.LAPSE || feedbackKind == PvtFeedbackKind.NO_GO_ERROR || feedbackKind == PvtFeedbackKind.FALSE_START) ->
                MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = ZenithMotion.defaultEffects(durationScale),
        label = "pvtContainerColor"
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            postureBlocked -> MaterialTheme.colorScheme.onErrorContainer
            arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.GO ->
                MaterialTheme.colorScheme.onPrimary
            arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.NO_GO ->
                MaterialTheme.colorScheme.onTertiaryContainer
            arenaPhase == PvtArenaPhase.FEEDBACK &&
                (feedbackKind == PvtFeedbackKind.SHARP || feedbackKind == PvtFeedbackKind.NO_GO_PASSED) ->
                MaterialTheme.colorScheme.onPrimaryContainer
            arenaPhase == PvtArenaPhase.FEEDBACK &&
                (feedbackKind == PvtFeedbackKind.LAPSE || feedbackKind == PvtFeedbackKind.NO_GO_ERROR || feedbackKind == PvtFeedbackKind.FALSE_START) ->
                MaterialTheme.colorScheme.onErrorContainer
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = ZenithMotion.defaultEffects(durationScale),
        label = "pvtContentColor"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Focus Check",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = feedbackText,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        val rightLabel = when {
            uprightLockEnabled && sensorState.hasPostureSensor && !sensorState.isUpright -> "Posture"
            sensorState.hasLightSensor && pvtState.roomLightBonusApplied -> "Light"
            else -> "Round"
        }
        val rightValue = when {
            uprightLockEnabled && sensorState.hasPostureSensor && !sensorState.isUpright -> "Sit Up"
            sensorState.hasLightSensor && pvtState.roomLightBonusApplied -> "+10"
            else -> "${pvtState.completedTrials} / ${pvtState.targetTrials}"
        }

        SplitMetricCard(
            leftLabel = "Readiness",
            leftValue = "${pvtState.readinessScore}%",
            rightLabel = rightLabel,
            rightValue = rightValue,
            rightHighlightError = postureBlocked
        )

        Spacer(modifier = Modifier.height(16.dp))

        LinearWavyProgressIndicator(
            progress = { (pvtState.readinessScore / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )

        // Interactive M3 Expressive target arena
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 8.dp, vertical = 20.dp)
                .graphicsLayer {
                    scaleX = arenaScale
                    scaleY = arenaScale
                }
                .clip(RoundedCornerShape(36.dp))
                .clickable(
                    interactionSource = arenaInteraction,
                    indication = null,
                    onClick = { handleArenaTap() }
                ),
            shape = RoundedCornerShape(36.dp),
            color = containerColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when {
                    postureBlocked -> {
                        ZenithIcon(
                            symbol = ZenithIcons.Smartphone,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = contentColor
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Sit Upright",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Black,
                            color = contentColor
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Lift your phone upright to continue",
                            style = MaterialTheme.typography.bodyLarge,
                            color = contentColor.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    }

                    arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.GO -> {
                        ZenithIcon(
                            symbol = ZenithIcons.ElectricBolt,
                            contentDescription = null,
                            modifier = Modifier.size(76.dp),
                            tint = contentColor
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Tap Now",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = contentColor
                        )
                    }

                    arenaPhase == PvtArenaPhase.STIMULUS_ACTIVE && trialPlan?.stimulusType == PvtStimulusType.NO_GO -> {
                        ZenithIcon(
                            symbol = ZenithIcons.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(68.dp),
                            tint = contentColor
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Hold",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = contentColor
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        LinearWavyProgressIndicator(
                            progress = { noGoProgress },
                            modifier = Modifier.fillMaxWidth(0.62f),
                            color = contentColor,
                            trackColor = contentColor.copy(alpha = 0.22f)
                        )
                    }

                    else -> {
                        ZenithIcon(
                            symbol = ZenithIcons.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Wait...",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = contentColor
                        )
                    }
                }
            }
        }

        ZenithButton(
            onClick = onBack,
            text = "Back to Alarm",
            type = ZenithButtonType.Outlined,
            size = ZenithButtonSize.Large,
            fillMaxWidth = true
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ReadinessSummaryStage(
    result: NeuroWakeSessionResult,
    rotationAngle: Float,
    pulseProgress: Float,
    onDone: () -> Unit
) {
    val sunnyShape = rememberMaterialShape(MaterialShapes.Sunny)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "You're Awake!",
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = if (result.relapseGuardScheduled) "Relapse Guard will check again in 8 minutes"
            else "Have a focused morning",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp)
        )

        Spacer(modifier = Modifier.height(28.dp))

        SplitMetricCard(
            leftLabel = "Readiness",
            leftValue = "${result.readinessScore}%",
            rightLabel = "Reaction",
            rightValue = if (result.medianReactionMs > 0) "${result.medianReactionMs} ms" else "Done"
        )

        Spacer(modifier = Modifier.weight(1f))

        ExpressiveCenterShape(
            outerSize = 260.dp,
            innerSize = 205.dp,
            scale = 1f,
            rotationAngle = rotationAngle,
            shape = sunnyShape,
            pulseProgress = pulseProgress,
            icon = ZenithIcons.CheckCircle
        )

        Spacer(modifier = Modifier.weight(1.2f))

        ZenithButton(
            onClick = onDone,
            text = "Start My Day",
            type = ZenithButtonType.Filled,
            size = ZenithButtonSize.ExtraLarge,
            fillMaxWidth = true
        )
    }
}
