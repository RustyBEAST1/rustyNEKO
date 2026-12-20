package com.rustyneko.app.ui.theme

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Immutable
data class AnimeAtmosphere(
    val dominant: Color,
    val accent: Color,
    val ambientGlow: Color,
    val surfaceTint: Color,
    val onAccent: Color,
) {
    companion object {
        fun default(accent: Color): AnimeAtmosphere = AnimeAtmosphere(
            dominant = accent,
            accent = accent,
            ambientGlow = accent.copy(alpha = 0.28f),
            surfaceTint = accent.copy(alpha = 0.16f),
            onAccent = if (accent.luminance() > 0.48f) Color(0xFF12151C) else Color(0xFFF8F9FC),
        )
    }
}

@Composable
fun animateAnimeAtmosphere(target: AnimeAtmosphere): AnimeAtmosphere {
    val spec = tween<Color>(durationMillis = 550, easing = FastOutSlowInEasing)
    val dominant by animateColorAsState(target.dominant, animationSpec = spec, label = "atmDominant")
    val accent by animateColorAsState(target.accent, animationSpec = spec, label = "atmAccent")
    val ambientGlow by animateColorAsState(target.ambientGlow, animationSpec = spec, label = "atmGlow")
    val surfaceTint by animateColorAsState(target.surfaceTint, animationSpec = spec, label = "atmTint")
    val onAccent by animateColorAsState(target.onAccent, animationSpec = spec, label = "atmOnAccent")
    return AnimeAtmosphere(
        dominant = dominant,
        accent = accent,
        ambientGlow = ambientGlow,
        surfaceTint = surfaceTint,
        onAccent = onAccent,
    )
}

/**
 * Lightweight, off-main-thread dominant color extractor with LRU caching.
 * Quantizes downsampled pixels into 5-bit RGB buckets and picks the most
 * visually expressive non-neutral color for the anime atmosphere.
 */
object AtmosphereExtractor {
    private val cache = LruCache<String, AnimeAtmosphere>(96)

    fun getCached(key: String): AnimeAtmosphere? = cache.get(key)

    fun putCached(key: String, atmosphere: AnimeAtmosphere) {
        cache.put(key, atmosphere)
    }

    suspend fun extract(key: String, bitmap: Bitmap): AnimeAtmosphere {
        cache.get(key)?.let { return it }
        val extracted = withContext(Dispatchers.Default) {
            extractFromBitmap(bitmap)
        }
        cache.put(key, extracted)
        return extracted
    }

    fun extractFromBitmap(bitmap: Bitmap): AnimeAtmosphere {
        val sampleWidth = 48
        val sampleHeight = 48
        val scaled = if (bitmap.width > sampleWidth || bitmap.height > sampleHeight) {
            Bitmap.createScaledBitmap(bitmap, sampleWidth, sampleHeight, true)
        } else {
            bitmap
        }

        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        if (scaled !== bitmap) {
            scaled.recycle()
        }

        return extractFromArgbPixels(pixels)
    }

    fun extractFromArgbPixels(pixels: IntArray): AnimeAtmosphere {
        val buckets = HashMap<Int, Int>(256)
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val r = (pixel ushr 16) and 0xFF
            val g = (pixel ushr 8) and 0xFF
            val b = pixel and 0xFF
            // Quantize to 5 bits per channel
            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            buckets[key] = (buckets[key] ?: 0) + 1
        }

        if (buckets.isEmpty()) {
            return AnimeAtmosphere.default(AccentPreset.CRIMSON.primaryDark)
        }

        var bestScore = -1.0
        var bestColor = Color(0xFFFF5A79)
        var dominantFallback = bestColor
        var maxCount = -1

        for ((bucket, count) in buckets) {
            val r = ((bucket shr 10) and 0x1F) * 8 + 4
            val g = ((bucket shr 5) and 0x1F) * 8 + 4
            val b = (bucket and 0x1F) * 8 + 4
            val color = Color(r, g, b)

            if (count > maxCount) {
                maxCount = count
                dominantFallback = color
            }

            val maxC = max(r, max(g, b)) / 255.0
            val minC = min(r, min(g, b)) / 255.0
            val saturation = if (maxC == 0.0) 0.0 else (maxC - minC) / maxC
            val luminance = color.luminance().toDouble()

            // Prefer saturated, mid-luminance colors; avoid muddy near-blacks and washed-out whites
            val lumPenalty = 1.0 - abs(luminance - 0.45) * 1.4
            val score = count * (0.25 + saturation * 2.2) * max(0.15, lumPenalty)
            if (score > bestScore) {
                bestScore = score
                bestColor = color
            }
        }

        val chosen = if (bestScore <= 0.0) dominantFallback else bestColor
        val accent = boostReadability(chosen)
        return AnimeAtmosphere(
            dominant = chosen,
            accent = accent,
            ambientGlow = chosen.copy(alpha = 0.34f),
            surfaceTint = accent.copy(alpha = 0.18f),
            onAccent = if (accent.luminance() > 0.48f) Color(0xFF12151C) else Color(0xFFF8F9FC),
        )
    }

    private fun boostReadability(color: Color): Color {
        val argb = color.toArgb()
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        var hue = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        if (hue < 0f) hue += 360f
        val sat = (if (maxC == 0f) 0f else delta / maxC).coerceIn(0.35f, 0.88f)
        val value = maxC.coerceIn(0.48f, 0.92f)
        return Color.hsv(hue, sat, value)
    }
}
