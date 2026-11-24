package com.litephone.app.ui.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonochromeIconProcessorTest {

    @Test
    fun convertNativeMonochromePixels_producesWhiteAlphaMask() {
        val width = 4
        val height = 4
        val input = IntArray(width * height) { idx ->
            if (idx % 2 == 0) 0x00000000 else 0xC82255AA.toInt()
        }

        val result = MonochromeIconProcessor.convertNativeMonochromePixels(input, width, height)

        assertEquals(MonochromeRenderMode.ALPHA_MASK, result.mode)
        assertTrue(result.fromNativeMonochrome)
        for (i in input.indices) {
            if (i % 2 == 0) {
                assertEquals(0, result.pixels[i])
            } else {
                assertEquals(0xC8FFFFFF.toInt(), result.pixels[i])
            }
        }
    }

    @Test
    fun forceMonochromeFromForegroundPixels_flatSilhouetteUsesAlphaMask() {
        val size = 20
        val pixels = IntArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            if (x in 5..14 && y in 5..14) 0xFF3377EE.toInt() else 0x00000000
        }

        val result = MonochromeIconProcessor.forceMonochromeFromForegroundPixels(pixels, size, size)

        assertNotNull(result)
        result!!
        assertEquals(MonochromeRenderMode.ALPHA_MASK, result.mode)
        assertFalse(result.fromNativeMonochrome)
        assertTrue(result.hasTransparentPadding)
        assertEquals(0, result.pixels[0])
        assertEquals(0xFFFFFFFF.toInt(), result.pixels[10 * size + 10])
    }

    @Test
    fun forceMonochromeFromForegroundPixels_multiToneForegroundUsesGrayscaleDuotone() {
        val size = 20
        val pixels = IntArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            when {
                x !in 4..15 || y !in 4..15 -> 0x00000000
                x in 7..12 && y in 7..12 -> 0xFFFFFFFF.toInt()
                else -> 0xFF1A237E.toInt()
            }
        }

        val result = MonochromeIconProcessor.forceMonochromeFromForegroundPixels(pixels, size, size)

        assertNotNull(result)
        result!!
        assertEquals(MonochromeRenderMode.LUMINANCE_DUOTONE, result.mode)
        assertFalse(result.fromNativeMonochrome)
        assertTrue(result.hasTransparentPadding)
        assertEquals(0, result.pixels[0])
        for (px in result.pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha > 0) {
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                assertEquals(r, g)
                assertEquals(g, b)
            }
        }
    }

    @Test
    fun forceMonochromeFromForegroundPixels_opaqueForegroundReturnsNull() {
        val size = 10
        val opaque = IntArray(size * size) { 0xFF4285F4.toInt() }

        val result = MonochromeIconProcessor.forceMonochromeFromForegroundPixels(opaque, size, size)

        assertNull(result)
    }

    @Test
    fun forceMonochromeFromFullIconPixels_lightBackgroundStripsBorderIntoAlphaMask() {
        val size = 24
        val pixels = IntArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            if (x in 7..16 && y in 7..16) 0xFF2030C0.toInt() else 0xFFFFFFFF.toInt()
        }

        val result = MonochromeIconProcessor.forceMonochromeFromFullIconPixels(pixels, size, size)

        assertEquals(MonochromeRenderMode.ALPHA_MASK, result.mode)
        assertFalse(result.fromNativeMonochrome)
        val borderAlpha = (result.pixels[0] ushr 24) and 0xFF
        val symbolPixel = result.pixels[12 * size + 12]
        assertEquals(0, borderAlpha)
        assertEquals(0xFFFFFFFF.toInt(), symbolPixel)
    }

    @Test
    fun forceMonochromeFromFullIconPixels_darkBackgroundWithWhiteSymbolExtractsAlphaMask() {
        val size = 24
        val pixels = IntArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            if (x in 7..16 && y in 7..16) 0xFFFFFFFF.toInt() else 0xFF1F3B70.toInt()
        }

        val result = MonochromeIconProcessor.forceMonochromeFromFullIconPixels(pixels, size, size)

        assertEquals(MonochromeRenderMode.ALPHA_MASK, result.mode)
        assertFalse(result.fromNativeMonochrome)
        val borderAlpha = (result.pixels[0] ushr 24) and 0xFF
        val symbolPixel = result.pixels[12 * size + 12]
        assertEquals(0, borderAlpha)
        assertEquals(0xFFFFFFFF.toInt(), symbolPixel)
    }

    @Test
    fun forceMonochromeFromFullIconPixels_complexIconProducesGrayscaleDuotone() {
        val size = 24
        val pixels = IntArray(size * size) { idx ->
            val x = idx % size
            val y = idx / size
            val r = (x * 10).coerceIn(0, 255)
            val g = (y * 10).coerceIn(0, 255)
            val b = (((x + y) * 5)).coerceIn(0, 255)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }

        val result = MonochromeIconProcessor.forceMonochromeFromFullIconPixels(pixels, size, size)

        assertEquals(MonochromeRenderMode.LUMINANCE_DUOTONE, result.mode)
        assertFalse(result.hasTransparentPadding)
        for (px in result.pixels) {
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            assertEquals(r, g)
            assertEquals(g, b)
        }
    }

    @Test
    fun createDuotoneColorMatrixValues_mapsZeroAndOneEndpointsAccurately() {
        val matrix = MonochromeIconProcessor.createDuotoneColorMatrixValues(
            darkRed = 0.1f,
            darkGreen = 0.2f,
            darkBlue = 0.3f,
            lightRed = 0.9f,
            lightGreen = 0.8f,
            lightBlue = 0.7f,
        )

        assertEquals(20, matrix.size)

        // Grayscale input (0, 0, 0, 255) -> dark color
        val rAtZero = matrix[0] * 0f + matrix[4]
        val gAtZero = matrix[6] * 0f + matrix[9]
        val bAtZero = matrix[12] * 0f + matrix[14]
        assertEquals(0.1f * 255f, rAtZero, 0.01f)
        assertEquals(0.2f * 255f, gAtZero, 0.01f)
        assertEquals(0.3f * 255f, bAtZero, 0.01f)

        // Grayscale input (255, 255, 255, 255) -> light color
        val rAtOne = matrix[0] * 255f + matrix[4]
        val gAtOne = matrix[6] * 255f + matrix[9]
        val bAtOne = matrix[12] * 255f + matrix[14]
        assertEquals(0.9f * 255f, rAtOne, 0.01f)
        assertEquals(0.8f * 255f, gAtOne, 0.01f)
        assertEquals(0.7f * 255f, bAtOne, 0.01f)
    }
}
