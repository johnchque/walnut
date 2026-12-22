package com.johnchque.musicplayer.feature.playback.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

// Colours for Now Playing's background, picked from the cover and toned for the theme.
// Plain math on ARGB ints, free of Android types, so it can be unit tested on the JVM.

/**
 * The cover's [count] strongest distinct colours from a small decode ([argbPixels]), strongest
 * first. Pixels are grouped by hue, saturated ones counting more, so a cover's vivid colours win
 * over a muddy average of everything. With fewer distinct hues than [count], they repeat in order
 * (one hue fills every slot); a cover with no clear hue (black and white, grey) gives its average
 * grey in every slot. Null when the decode has no opaque pixel.
 */
fun coverPalette(argbPixels: IntArray, count: Int): List<Int>? {
    require(count > 0)
    val score = DoubleArray(Buckets)
    val red = DoubleArray(Buckets)
    val green = DoubleArray(Buckets)
    val blue = DoubleArray(Buckets)
    for (pixel in argbPixels) {
        if ((pixel ushr 24) < 128) continue
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        val hsl = rgbToHsl(r, g, b)
        val grey = hsl.saturation < 0.15f || hsl.lightness < 0.08f || hsl.lightness > 0.92f
        val bucket = if (grey) GreyBucket else (hsl.hue / 360f * HueBuckets).toInt() % HueBuckets
        val weight = if (grey) 1.0 else 1.0 + 3.0 * hsl.saturation
        score[bucket] += weight
        red[bucket] += r * weight
        green[bucket] += g * weight
        blue[bucket] += b * weight
    }
    val total = score.sum()
    if (total == 0.0) return null
    fun mean(bucket: Int) = argb(red[bucket] / score[bucket], green[bucket] / score[bucket], blue[bucket] / score[bucket])

    val found = (0 until HueBuckets).filter { score[it] >= total * MinShare }
        .sortedByDescending { score[it] }
        .take(count)
        .map(::mean)
        .ifEmpty { listOf(mean(GreyBucket)) }
    return List(count) { found[it % found.size] }
}

/**
 * [color] for the background in the given theme: a little more saturated, and moved (keeping its
 * hue) into a brightness band where the theme's text stays readable on it, at 4.5:1 even for the
 * secondary text and wherever blobs of it overlap each other and the theme's surface. Dark theme: deep and dark,
 * for light text. Light theme: light, for dark text.
 */
fun backdropTone(color: Int, darkTheme: Boolean): Int {
    val hsl = rgbToHsl(color)
    val band = if (darkTheme) DarkLuminance else LightLuminance
    // In the dark, full saturation turns neon (an electric blue rather than a deep navy).
    val maxSaturation = if (darkTheme) DarkMaxSaturation else 1f
    return fitLuminance(hsl.hue, min(maxSaturation, hsl.saturation * SaturationBoost), hsl.lightness, band)
}

/**
 * Dark theme only: the colour under the blobs, a very dark tint of the cover's main [color]. The
 * blobs fade into their own colour this way, not into a neutral grey (which looks muddy).
 */
fun darkBackdropBase(color: Int): Int {
    val hsl = rgbToHsl(color)
    return fitLuminance(hsl.hue, min(DarkMaxSaturation, hsl.saturation), hsl.lightness, DarkBaseLuminance)
}

/** WCAG relative luminance of an ARGB colour, 0 (black) to 1 (white). */
fun relativeLuminance(color: Int): Double {
    fun channel(c: Int): Double {
        val v = c / 255.0
        return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel((color shr 16) and 0xFF) + 0.7152 * channel((color shr 8) and 0xFF) + 0.0722 * channel(color and 0xFF)
}

/** WCAG contrast ratio between two colours, 1 to 21. */
fun contrastRatio(a: Int, b: Int): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
}

private const val HueBuckets = 12
private const val GreyBucket = HueBuckets
private const val Buckets = HueBuckets + 1

/** A hue needs this share of the cover (weighted) to count as one of its colours. */
private const val MinShare = 0.03

private const val SaturationBoost = 1.25f

/**
 * Brightness bands, with margins for rounding and for blended in-between colours. Dark theme:
 * light secondary text (luminance about 0.57) needs 0.08 or less for 4.5:1, so 0.07; the bottom
 * of the band keeps the blobs visible over the darker base. Light theme: dark secondary text
 * (about 0.06) needs about 0.45 or more, but blending colours in sRGB comes out darker than either
 * end, so 0.55. The band's top keeps some colour rather than washing out to white.
 */
private val DarkLuminance = 0.04..0.07
private val LightLuminance = 0.55..0.75
private val DarkBaseLuminance = 0.012..0.02

private const val DarkMaxSaturation = 0.7f

/** Moves lightness (hue and saturation kept) until the luminance is inside [band]. */
private fun fitLuminance(hue: Float, saturation: Float, lightness: Float, band: ClosedFloatingPointRange<Double>): Int {
    val current = hslToArgb(hue, saturation, lightness)
    val luminance = relativeLuminance(current)
    if (luminance in band) return current
    val target = if (luminance < band.start) band.start else band.endInclusive
    var low = 0f
    var high = 1f
    repeat(24) {
        val mid = (low + high) / 2f
        if (relativeLuminance(hslToArgb(hue, saturation, mid)) < target) low = mid else high = mid
    }
    // Rounded to the side that lands inside the band.
    return hslToArgb(hue, saturation, if (luminance < band.start) high else low)
}

private fun argb(r: Double, g: Double, b: Double): Int =
    (0xFF shl 24) or (r.toInt().coerceIn(0, 255) shl 16) or (g.toInt().coerceIn(0, 255) shl 8) or b.toInt().coerceIn(0, 255)

private class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private fun rgbToHsl(color: Int): Hsl = rgbToHsl((color shr 16) and 0xFF, (color shr 8) and 0xFF, color and 0xFF)

private fun rgbToHsl(r8: Int, g8: Int, b8: Int): Hsl {
    val r = r8 / 255f
    val g = g8 / 255f
    val b = b8 / 255f
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val lightness = (maxC + minC) / 2f
    val delta = maxC - minC
    if (delta == 0f) return Hsl(0f, 0f, lightness)
    val saturation = delta / (1f - abs(2f * lightness - 1f))
    val hue = when (maxC) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    return Hsl((hue + 360f) % 360f, saturation.coerceIn(0f, 1f), lightness)
}

private fun hslToArgb(hue: Float, saturation: Float, lightness: Float): Int {
    val c = (1f - abs(2f * lightness - 1f)) * saturation
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = lightness - c / 2f
    val (r, g, b) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return argb(((r + m) * 255f).toDouble() + 0.5, ((g + m) * 255f).toDouble() + 0.5, ((b + m) * 255f).toDouble() + 0.5)
}
