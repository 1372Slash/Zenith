package com.etrisad.zenith.ui.screens.recap

import android.graphics.BitmapFactory
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.palette.graphics.Palette
import com.etrisad.zenith.ui.components.overlay.createM3ColorSchemeFromSeed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Choices made in the export sheet before rendering a card. */
internal data class ExportOptions(
    val isYouTubeMusicRatio: Boolean = true,
    val showBackgroundShape: Boolean = true,
    val showDecorShapes: Boolean = true,
    val useBannerColors: Boolean = false
)

private const val BannerSampleSize = 192

/**
 * Picks a seed color from the user's banner so the export can be tinted with the same
 * Material You tokens the rest of the app uses.
 */
internal suspend fun bannerSeedColor(bannerUri: String): Color? = withContext(Dispatchers.IO) {
    runCatching {
        if (bannerUri.isBlank()) return@runCatching null
        val file = File(bannerUri)
        if (!file.isFile) return@runCatching null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

        var sample = 1
        while (bounds.outWidth / sample > BannerSampleSize ||
            bounds.outHeight / sample > BannerSampleSize
        ) {
            sample *= 2
        }
        val bitmap = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        ) ?: return@runCatching null

        val palette = Palette.from(bitmap).maximumColorCount(24).generate()
        bitmap.recycle()

        val argb = palette.vibrantSwatch?.rgb
            ?: palette.dominantSwatch?.rgb
            ?: palette.getDarkVibrantColor(0).takeIf { it != 0 }
            ?: palette.getMutedColor(0).takeIf { it != 0 }
            ?: return@runCatching null
        Color(argb)
    }.getOrNull()
}

/**
 * Returns [fallback] unchanged unless banner colors were requested and the banner yields a
 * usable seed; otherwise a full Material You scheme is generated from that seed.
 */
internal suspend fun exportColorScheme(
    bannerUri: String,
    isDark: Boolean,
    useBannerColors: Boolean,
    fallback: ColorScheme
): ColorScheme {
    if (!useBannerColors) return fallback
    val seed = bannerSeedColor(bannerUri) ?: return fallback
    return createM3ColorSchemeFromSeed(seed, isDark)
}
