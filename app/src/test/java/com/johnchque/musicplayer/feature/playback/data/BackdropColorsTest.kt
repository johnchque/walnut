package com.johnchque.musicplayer.feature.playback.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropColorsTest {

    // Material 3 baseline colours: text on top of the background, and the surface the gradient fades to.
    private val lightText = 0xFF1D1B20.toInt()
    private val lightSecondaryText = 0xFF49454F.toInt()
    private val lightSurface = 0xFFFEF7FF.toInt()
    private val darkText = 0xFFE6E0E9.toInt()
    private val darkSecondaryText = 0xFFCAC4D0.toInt()
    private val darkSurface = 0xFF141218.toInt()

    /** A spread of hues and brightnesses, including the hard cases: pure yellow, white, black, grey. */
    private val samples = intArrayOf(
        0xFFFFFF00.toInt(), 0xFF00FFFF.toInt(), 0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(),
        0xFFFF00FF.toInt(), 0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF808080.toInt(), 0xFF3A1C71.toInt(),
        0xFFFFAF7B.toInt(), 0xFF2B5876.toInt(), 0xFFD76D77.toInt(), 0xFF101010.toInt(), 0xFFF0F0F0.toInt(),
    )

    /** Mixes two colours channel by channel in sRGB, as Android draws a gradient between them. */
    private fun mix(a: Int, b: Int, t: Double): Int {
        fun ch(c: Int, shift: Int) = (c shr shift) and 0xFF
        fun m(shift: Int) = (ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t + 0.5).toInt()
        return (0xFF shl 24) or (m(16) shl 16) or (m(8) shl 8) or m(0)
    }

    /** Every colour along the gradient: first colour, through the second, to the surface. */
    private fun gradient(first: Int, second: Int, surface: Int): List<Int> =
        (0..20).map { mix(first, second, it / 20.0) } + (0..20).map { mix(second, surface, it / 20.0) }

    private fun assertReadable(dark: Boolean, text: Int, secondary: Int, surface: Int) {
        for (a in samples) for (b in samples) {
            val first = backdropTone(a, dark)
            val second = backdropTone(b, dark)
            for (color in gradient(first, second, surface)) {
                val worst = minOf(contrastRatio(color, text), contrastRatio(color, secondary))
                assertTrue(
                    "dark=$dark ${Integer.toHexString(a)}/${Integer.toHexString(b)} at ${Integer.toHexString(color)}: $worst",
                    worst >= 4.5,
                )
            }
        }
    }

    @Test
    fun `dark theme keeps light text readable along the whole gradient`() =
        assertReadable(dark = true, text = darkText, secondary = darkSecondaryText, surface = darkSurface)

    @Test
    fun `light theme keeps dark text readable along the whole gradient`() =
        assertReadable(dark = false, text = lightText, secondary = lightSecondaryText, surface = lightSurface)

    @Test
    fun `toning keeps the hue`() {
        // A blue stays blue in both themes: blue is its largest channel.
        for (dark in listOf(true, false)) {
            val tone = backdropTone(0xFF2B5876.toInt(), dark)
            val r = (tone shr 16) and 0xFF
            val g = (tone shr 8) and 0xFF
            val b = tone and 0xFF
            assertTrue("dark=$dark ${Integer.toHexString(tone)}", b > r && b > g)
        }
    }

    @Test
    fun `the two strongest hues win over a larger grey area`() {
        // 70% grey, 20% red, 10% blue: red first, then blue.
        val pixels = IntArray(100) { i ->
            when {
                i < 70 -> 0xFF808080.toInt()
                i < 90 -> 0xFFE02020.toInt()
                else -> 0xFF2040E0.toInt()
            }
        }
        assertEquals(0xFFE02020.toInt() to 0xFF2040E0.toInt(), coverColors(pixels))
    }

    @Test
    fun `one hue is used for both colours`() {
        assertEquals(0xFFE02020.toInt() to 0xFFE02020.toInt(), coverColors(IntArray(64) { 0xFFE02020.toInt() }))
    }

    @Test
    fun `a grey cover gives its grey`() {
        assertEquals(0xFF707070.toInt() to 0xFF707070.toInt(), coverColors(IntArray(64) { 0xFF707070.toInt() }))
    }

    @Test
    fun `a transparent decode gives nothing`() {
        assertNull(coverColors(IntArray(16) { 0 }))
    }
}
