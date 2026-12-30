package com.etrisad.zenith.ui.screens.settings

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val TranslationWavyStrokeWidth = 4.dp
private val TranslationLinearWavyHeight = 10.dp
private val TranslationLinearWavelength = 32.dp
private val TranslationCircularWavelength = 24.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslationLinearWavyProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val strokePx = with(LocalDensity.current) { TranslationWavyStrokeWidth.toPx() }
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
    LinearWavyProgressIndicator(
        progress = progress,
        modifier = modifier
            .fillMaxWidth()
            .height(TranslationLinearWavyHeight),
        color = color,
        trackColor = color.copy(alpha = 0.14f),
        stroke = stroke,
        trackStroke = stroke,
        wavelength = TranslationLinearWavelength
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun TranslationCircularWavyProgress(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val strokePx = with(LocalDensity.current) { TranslationWavyStrokeWidth.toPx() }
    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
    CircularWavyProgressIndicator(
        progress = progress,
        modifier = modifier.fillMaxSize(),
        color = color,
        trackColor = color.copy(alpha = 0.14f),
        stroke = stroke,
        trackStroke = stroke,
        wavelength = TranslationCircularWavelength
    )
}
