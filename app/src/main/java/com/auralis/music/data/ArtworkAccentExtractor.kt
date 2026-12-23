package com.auralis.music.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracts a luminous ambient accent color from the currently playing song's album art
 * using AndroidX Palette, ensuring high visual contrast against the obsidian dark UI.
 */
object ArtworkAccentExtractor {
    val DEFAULT_ACCENT = Color(0xFF22D3EE)
    val DEFAULT_SECONDARY = Color(0xFF8B5CF6)

    data class AccentPair(
        val primary: Color,
        val secondary: Color
    )

    private val cache = LruCache<String, AccentPair>(64)

    suspend fun extract(context: Context, artworkUri: Uri?): AccentPair {
        if (artworkUri == null) return AccentPair(DEFAULT_ACCENT, DEFAULT_SECONDARY)
        val key = artworkUri.toString()
        cache.get(key)?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val bitmap: Bitmap? = context.contentResolver.openInputStream(artworkUri)?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    BitmapFactory.decodeStream(stream, null, opts)
                }
                if (bitmap == null) {
                    return@withContext AccentPair(DEFAULT_ACCENT, DEFAULT_SECONDARY)
                }
                val palette = Palette.from(bitmap).maximumColorCount(16).generate()
                bitmap.recycle()

                val rawPrimary = palette.getVibrantColor(
                    palette.getLightVibrantColor(
                        palette.getDominantColor(DEFAULT_ACCENT.toArgb())
                    )
                )
                val rawSecondary = palette.getMutedColor(
                    palette.getDarkVibrantColor(DEFAULT_SECONDARY.toArgb())
                )

                val pair = AccentPair(
                    primary = liftForDarkUi(rawPrimary, minLightness = 0.56f, maxLightness = 0.72f),
                    secondary = liftForDarkUi(rawSecondary, minLightness = 0.44f, maxLightness = 0.64f)
                )
                cache.put(key, pair)
                pair
            } catch (_: Exception) {
                AccentPair(DEFAULT_ACCENT, DEFAULT_SECONDARY)
            }
        }
    }

    private fun liftForDarkUi(colorInt: Int, minLightness: Float, maxLightness: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorInt, hsl)
        hsl[1] = hsl[1].coerceIn(0.45f, 0.92f)
        hsl[2] = hsl[2].coerceIn(minLightness, maxLightness)
        return Color(ColorUtils.HSLToColor(hsl))
    }
}
