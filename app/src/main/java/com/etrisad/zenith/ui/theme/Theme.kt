package com.etrisad.zenith.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.etrisad.zenith.data.preferences.FontOption

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight
)

@Composable
fun ZenithTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    fontOption: FontOption = FontOption.GOOGLE_SANS_FLEX,
    expressiveColors: Boolean = false,
    gsFlexSettings: GSFlexSettings = GSFlexSettings(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (expressiveColors) {
                if (darkTheme) {
                    base.copy(
                        background = base.surfaceContainerLow,
                        surface = base.surfaceContainerLow,
                        surfaceContainer = base.surfaceContainerHigh,
                        surfaceContainerLow = base.surfaceContainerHigh,
                        surfaceContainerHigh = base.surfaceContainerHigh,
                        surfaceContainerHighest = base.surfaceContainerHigh,
                        surfaceContainerLowest = base.surfaceContainerHigh
                    )
                } else {
                    base.copy(
                        background = base.surfaceContainerLow,
                        surface = base.surfaceContainerLow,
                        surfaceContainer = Color.White,
                        surfaceContainerLow = Color.White,
                        surfaceContainerHigh = Color.White,
                        surfaceContainerHighest = Color.White,
                        surfaceContainerLowest = Color.White
                    )
                }
            } else base
        }

        darkTheme -> {
            if (expressiveColors) {
                DarkColorScheme.copy(
                    background = DarkColorScheme.surfaceContainerLow,
                    surface = DarkColorScheme.surfaceContainerLow,
                    surfaceContainer = DarkColorScheme.surfaceContainerHigh,
                    surfaceContainerLow = DarkColorScheme.surfaceContainerHigh,
                    surfaceContainerHigh = DarkColorScheme.surfaceContainerHigh,
                    surfaceContainerHighest = DarkColorScheme.surfaceContainerHigh,
                    surfaceContainerLowest = DarkColorScheme.surfaceContainerHigh
                )
            } else DarkColorScheme
        }

        else -> {
            if (expressiveColors) {
                LightColorScheme.copy(
                    background = LightColorScheme.surfaceContainerLow,
                    surface = LightColorScheme.surfaceContainerLow,
                    surfaceContainer = Color.White,
                    surfaceContainerLow = Color.White,
                    surfaceContainerHigh = Color.White,
                    surfaceContainerHighest = Color.White,
                    surfaceContainerLowest = Color.White
                )
            } else LightColorScheme
        }
    }

    val typography = remember(fontOption, gsFlexSettings) {
        when (fontOption) {
            FontOption.SYSTEM -> SystemTypography
            FontOption.GOOGLE_SANS_FLEX -> VariableFontFactory.createTypography(gsFlexSettings)
            FontOption.NUNITO -> NunitoTypography
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val context = view.context
            if (context is Activity) {
                val window = context.window
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val reduceMotion = rememberSystemReduceMotion()
    androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
