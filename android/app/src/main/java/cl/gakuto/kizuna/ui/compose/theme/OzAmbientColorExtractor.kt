package cl.gakuto.kizuna.ui.compose.theme

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Antigravity Paleta Viva: extracts a balanced, WCAG-safe dominant & secondary glow colour from
 * any game cover bitmap without adding external palette libraries. Results are cached in an
 * in-memory LRU cache so scrolling or revisiting a game is instantaneous.
 */
data class OzAmbientPalette(
    val primaryGlow: Color,
    val secondaryGlow: Color,
)

object OzAmbientColorExtractor {
    private val cache = LruCache<String, OzAmbientPalette>(64)

    fun cached(key: String?): OzAmbientPalette? =
        key?.takeIf { it.isNotBlank() }?.let { cache.get(it) }

    suspend fun extract(
        cacheKey: String,
        bitmap: Bitmap,
        fallbackPrimary: Color,
        fallbackSecondary: Color,
    ): OzAmbientPalette {
        cache.get(cacheKey)?.let { return it }
        return withContext(Dispatchers.Default) {
            val palette = computeFromBitmap(bitmap, fallbackPrimary, fallbackSecondary)
            if (cacheKey.isNotBlank()) cache.put(cacheKey, palette)
            palette
        }
    }

    internal fun computeFromBitmap(
        bitmap: Bitmap,
        fallbackPrimary: Color,
        fallbackSecondary: Color,
    ): OzAmbientPalette {
        if (bitmap.width <= 0 || bitmap.height <= 0) {
            return OzAmbientPalette(fallbackPrimary, fallbackSecondary)
        }
        val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        val pixels = IntArray(24 * 24)
        scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24)
        if (scaled !== bitmap) scaled.recycle()

        val hsl = FloatArray(3)
        // 12 hue buckets (30 degrees each) weighted by saturation & mid-luminance.
        val bucketWeight = FloatArray(12)
        val bucketR = FloatArray(12)
        val bucketG = FloatArray(12)
        val bucketB = FloatArray(12)

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) continue
            ColorUtils.colorToHSL(px, hsl)
            val sat = hsl[1]
            val lum = hsl[2]
            if (sat < 0.16f || lum < 0.10f || lum > 0.90f) continue
            val weight = (sat * sat) * (1f - kotlin.math.abs(lum - 0.5f) * 1.3f).coerceAtLeast(0.15f)
            val bucket = ((hsl[0] / 30f).toInt()).coerceIn(0, 11)
            bucketWeight[bucket] += weight
            bucketR[bucket] += ((px ushr 16) and 0xFF) * weight
            bucketG[bucket] += ((px ushr 8) and 0xFF) * weight
            bucketB[bucket] += (px and 0xFF) * weight
        }

        val primaryIdx = bucketWeight.indices.maxByOrNull { bucketWeight[it] } ?: -1
        if (primaryIdx < 0 || bucketWeight[primaryIdx] <= 0.01f) {
            return OzAmbientPalette(fallbackPrimary, fallbackSecondary)
        }

        fun bucketColor(idx: Int): Color {
            val w = bucketWeight[idx].coerceAtLeast(0.001f)
            val r = (bucketR[idx] / w).toInt().coerceIn(0, 255)
            val g = (bucketG[idx] / w).toInt().coerceIn(0, 255)
            val b = (bucketB[idx] / w).toInt().coerceIn(0, 255)
            val outHsl = FloatArray(3)
            ColorUtils.RGBToHSL(r, g, b, outHsl)
            // Keep glow vibrant yet calm enough behind HUD text.
            outHsl[1] = outHsl[1].coerceIn(0.42f, 0.85f)
            outHsl[2] = outHsl[2].coerceIn(0.38f, 0.62f)
            return Color(ColorUtils.HSLToColor(outHsl))
        }

        val primary = bucketColor(primaryIdx)
        val secondaryIdx = bucketWeight.indices
            .filter { idx ->
                idx != primaryIdx &&
                    bucketWeight[idx] > bucketWeight[primaryIdx] * 0.20f &&
                    kotlin.math.abs(idx - primaryIdx) >= 2
            }
            .maxByOrNull { bucketWeight[it] }

        val secondary = if (secondaryIdx != null) bucketColor(secondaryIdx) else fallbackSecondary
        return OzAmbientPalette(primaryGlow = primary, secondaryGlow = secondary)
    }

    /** Pure helper for blending an ambient tint over a base surface without washing out contrast. */
    fun ambientTint(glow: Color, base: Color, ratio: Float = 0.14f): Color {
        val mixed = ColorUtils.blendARGB(base.toArgb(), glow.toArgb(), ratio.coerceIn(0f, 0.35f))
        return Color(mixed)
    }
}
