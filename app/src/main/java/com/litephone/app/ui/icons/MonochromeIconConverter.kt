package com.litephone.app.ui.icons

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.math.roundToInt

enum class MonochromeRenderMode {
    ALPHA_MASK,
    LUMINANCE_DUOTONE,
}

data class MonochromePixelResult(
    val pixels: IntArray,
    val width: Int,
    val height: Int,
    val mode: MonochromeRenderMode,
    val fromNativeMonochrome: Boolean,
    val hasTransparentPadding: Boolean = true,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MonochromePixelResult) return false
        return width == other.width &&
            height == other.height &&
            mode == other.mode &&
            fromNativeMonochrome == other.fromNativeMonochrome &&
            hasTransparentPadding == other.hasTransparentPadding &&
            pixels.contentEquals(other.pixels)
    }

    override fun hashCode(): Int {
        var result = pixels.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + mode.hashCode()
        result = 31 * result + fromNativeMonochrome.hashCode()
        result = 31 * result + hasTransparentPadding.hashCode()
        return result
    }
}

data class MonochromeIconData(
    val bitmap: ImageBitmap,
    val mode: MonochromeRenderMode,
    val fromNativeMonochrome: Boolean,
    val hasTransparentPadding: Boolean,
)

/**
 * Pure-Kotlin pixel converter producing clean monochrome icon masks or duotone luminance maps
 * from native monochrome layers, adaptive foregrounds, or full launcher icons.
 */
object MonochromeIconProcessor {

    private const val ALPHA_VISIBLE_THRESHOLD = 32
    private const val ALPHA_BORDER_OPAQUE_THRESHOLD = 128

    /** Converts a native `<monochrome>` drawable's pixels into a pure white alpha mask. */
    fun convertNativeMonochromePixels(
        argb: IntArray,
        width: Int,
        height: Int,
    ): MonochromePixelResult {
        val out = IntArray(argb.size)
        for (i in argb.indices) {
            val alpha = (argb[i] ushr 24) and 0xFF
            out[i] = if (alpha == 0) 0 else (alpha shl 24) or 0x00FFFFFF
        }
        return MonochromePixelResult(
            pixels = out,
            width = width,
            height = height,
            mode = MonochromeRenderMode.ALPHA_MASK,
            fromNativeMonochrome = true,
            hasTransparentPadding = true,
        )
    }

    /**
     * Converts an adaptive icon foreground layer with transparent margins into monochrome.
     * Returns `null` if the foreground is opaque/full-bleed so the full-icon analyzer handles it.
     */
    fun forceMonochromeFromForegroundPixels(
        argb: IntArray,
        width: Int,
        height: Int,
    ): MonochromePixelResult? {
        if (argb.isEmpty()) return null

        var transparentCount = 0
        val luminances = ArrayList<Float>(argb.size)

        for (px in argb) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < ALPHA_VISIBLE_THRESHOLD) {
                transparentCount++
            } else {
                luminances.add(relativeLuminance(px))
            }
        }

        val transparentRatio = transparentCount.toFloat() / argb.size.toFloat()
        if (transparentRatio < 0.12f || luminances.isEmpty()) {
            return null
        }

        luminances.sort()
        val p5 = percentileSorted(luminances, 0.05f)
        val p10 = percentileSorted(luminances, 0.10f)
        val p90 = percentileSorted(luminances, 0.90f)
        val p95 = percentileSorted(luminances, 0.95f)

        val out = IntArray(argb.size)
        if (p90 - p10 < 0.22f) {
            for (i in argb.indices) {
                val alpha = (argb[i] ushr 24) and 0xFF
                out[i] = if (alpha == 0) 0 else (alpha shl 24) or 0x00FFFFFF
            }
            return MonochromePixelResult(
                pixels = out,
                width = width,
                height = height,
                mode = MonochromeRenderMode.ALPHA_MASK,
                fromNativeMonochrome = false,
                hasTransparentPadding = true,
            )
        }

        val span = (p95 - p5).coerceAtLeast(0.08f)
        for (i in argb.indices) {
            val px = argb[i]
            val alpha = (px ushr 24) and 0xFF
            if (alpha == 0) {
                out[i] = 0
            } else {
                val norm = ((relativeLuminance(px) - p5) / span).coerceIn(0f, 1f)
                val stretched = 0.18f + norm * 0.82f
                val gray = (stretched * 255f).roundToInt().coerceIn(0, 255)
                out[i] = (alpha shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }
        return MonochromePixelResult(
            pixels = out,
            width = width,
            height = height,
            mode = MonochromeRenderMode.LUMINANCE_DUOTONE,
            fromNativeMonochrome = false,
            hasTransparentPadding = true,
        )
    }

    /**
     * Forces monochrome from a composite full icon drawable, stripping solid uniform backgrounds
     * around centered symbols into an [MonochromeRenderMode.ALPHA_MASK] when clear contrast exists,
     * or falling back to a stretched [MonochromeRenderMode.LUMINANCE_DUOTONE] map.
     */
    fun forceMonochromeFromFullIconPixels(
        argb: IntArray,
        width: Int,
        height: Int,
    ): MonochromePixelResult {
        if (argb.isEmpty() || width <= 0 || height <= 0) {
            return MonochromePixelResult(
                pixels = IntArray(argb.size),
                width = width,
                height = height,
                mode = MonochromeRenderMode.ALPHA_MASK,
                fromNativeMonochrome = false,
                hasTransparentPadding = true,
            )
        }

        var transparentCount = 0
        for (px in argb) {
            if (((px ushr 24) and 0xFF) < ALPHA_VISIBLE_THRESHOLD) {
                transparentCount++
            }
        }
        if (transparentCount.toFloat() / argb.size.toFloat() >= 0.18f) {
            forceMonochromeFromForegroundPixels(argb, width, height)?.let { return it }
        }

        val marginX = (width * 0.10f).roundToInt().coerceAtLeast(1)
        val marginY = (height * 0.10f).roundToInt().coerceAtLeast(1)

        val borderLuminances = ArrayList<Float>(width * height / 3)
        val interiorLuminances = ArrayList<Float>(width * height)

        for (y in 0 until height) {
            val isBorderY = y < marginY || y >= height - marginY
            for (x in 0 until width) {
                val px = argb[y * width + x]
                val alpha = (px ushr 24) and 0xFF
                if (alpha >= ALPHA_BORDER_OPAQUE_THRESHOLD) {
                    val lum = relativeLuminance(px)
                    interiorLuminances.add(lum)
                    val isBorder = isBorderY || x < marginX || x >= width - marginX
                    if (isBorder) {
                        borderLuminances.add(lum)
                    }
                }
            }
        }

        if (interiorLuminances.isEmpty()) {
            return MonochromePixelResult(
                pixels = IntArray(argb.size),
                width = width,
                height = height,
                mode = MonochromeRenderMode.ALPHA_MASK,
                fromNativeMonochrome = false,
                hasTransparentPadding = true,
            )
        }

        interiorLuminances.sort()
        val p5 = percentileSorted(interiorLuminances, 0.05f)
        val p95 = percentileSorted(interiorLuminances, 0.95f)

        if (borderLuminances.size >= 16) {
            borderLuminances.sort()
            var borderSum = 0f
            for (lum in borderLuminances) {
                borderSum += lum
            }
            val borderMeanL = borderSum / borderLuminances.size.toFloat()
            val borderSpread = percentileSorted(borderLuminances, 0.90f) -
                percentileSorted(borderLuminances, 0.10f)

            if (borderSpread < 0.16f && borderMeanL > 0.78f && (borderMeanL - p5) > 0.22f) {
                val denom = (borderMeanL - p5).coerceAtLeast(0.20f)
                val out = IntArray(argb.size)
                for (i in argb.indices) {
                    val px = argb[i]
                    val alpha = (px ushr 24) and 0xFF
                    if (alpha == 0) {
                        out[i] = 0
                    } else {
                        val raw = ((borderMeanL - relativeLuminance(px)) / denom).coerceIn(0f, 1f)
                        val strength = smoothstep(0.10f, 0.85f, raw)
                        val outAlpha = (alpha * strength).roundToInt().coerceIn(0, 255)
                        out[i] = if (outAlpha == 0) 0 else (outAlpha shl 24) or 0x00FFFFFF
                    }
                }
                return MonochromePixelResult(
                    pixels = out,
                    width = width,
                    height = height,
                    mode = MonochromeRenderMode.ALPHA_MASK,
                    fromNativeMonochrome = false,
                    hasTransparentPadding = true,
                )
            }

            if (borderSpread < 0.16f && borderMeanL <= 0.78f && (p95 - borderMeanL) > 0.25f) {
                val denom = (p95 - borderMeanL).coerceAtLeast(0.20f)
                val out = IntArray(argb.size)
                for (i in argb.indices) {
                    val px = argb[i]
                    val alpha = (px ushr 24) and 0xFF
                    if (alpha == 0) {
                        out[i] = 0
                    } else {
                        val raw = ((relativeLuminance(px) - borderMeanL) / denom).coerceIn(0f, 1f)
                        val strength = smoothstep(0.15f, 0.80f, raw)
                        val outAlpha = (alpha * strength).roundToInt().coerceIn(0, 255)
                        out[i] = if (outAlpha == 0) 0 else (outAlpha shl 24) or 0x00FFFFFF
                    }
                }
                return MonochromePixelResult(
                    pixels = out,
                    width = width,
                    height = height,
                    mode = MonochromeRenderMode.ALPHA_MASK,
                    fromNativeMonochrome = false,
                    hasTransparentPadding = true,
                )
            }
        }

        val span = (p95 - p5).coerceAtLeast(0.08f)
        val out = IntArray(argb.size)
        for (i in argb.indices) {
            val px = argb[i]
            val alpha = (px ushr 24) and 0xFF
            if (alpha == 0) {
                out[i] = 0
            } else {
                val norm = ((relativeLuminance(px) - p5) / span).coerceIn(0f, 1f)
                val gray = (norm * 255f).roundToInt().coerceIn(0, 255)
                out[i] = (alpha shl 24) or (gray shl 16) or (gray shl 8) or gray
            }
        }
        return MonochromePixelResult(
            pixels = out,
            width = width,
            height = height,
            mode = MonochromeRenderMode.LUMINANCE_DUOTONE,
            fromNativeMonochrome = false,
            hasTransparentPadding = false,
        )
    }

    /**
     * Builds the 4x5 Android/Compose ColorMatrix array mapping grayscale luminance `[0..255]`
     * linearly between `dark` and `light` RGB channels (`0f..1f`) while preserving alpha.
     */
    fun createDuotoneColorMatrixValues(
        darkRed: Float,
        darkGreen: Float,
        darkBlue: Float,
        lightRed: Float,
        lightGreen: Float,
        lightBlue: Float,
    ): FloatArray = floatArrayOf(
        lightRed - darkRed, 0f, 0f, 0f, darkRed * 255f,
        0f, lightGreen - darkGreen, 0f, 0f, darkGreen * 255f,
        0f, 0f, lightBlue - darkBlue, 0f, darkBlue * 255f,
        0f, 0f, 0f, 1f, 0f,
    )

    private fun relativeLuminance(argb: Int): Float {
        val r = ((argb ushr 16) and 0xFF) / 255f
        val g = ((argb ushr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0f, 1f)
    }

    private fun percentileSorted(sorted: List<Float>, fraction: Float): Float {
        if (sorted.isEmpty()) return 0f
        val index = ((sorted.size - 1) * fraction).roundToInt().coerceIn(0, sorted.lastIndex)
        return sorted[index]
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Extracts a theme-ready [MonochromeIconData] from an installed app [Drawable],
 * preferring native `<monochrome>` layers on Android 13+ and falling back to forced monochrome.
 */
object MonochromeIconExtractor {

    fun extract(drawable: Drawable, sizePx: Int = 108): MonochromeIconData {
        val targetSize = sizePx.coerceAtLeast(32)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val monoLayer = drawable.monochrome
            if (monoLayer != null) {
                val monoPixels = renderLayerPixels(monoLayer, targetSize, expandAdaptiveInset = true)
                if (monoPixels.any { ((it ushr 24) and 0xFF) >= 32 }) {
                    val result = MonochromeIconProcessor.convertNativeMonochromePixels(
                        argb = monoPixels,
                        width = targetSize,
                        height = targetSize,
                    )
                    return result.toIconData()
                }
            }
        }

        if (drawable is AdaptiveIconDrawable) {
            val fgLayer = drawable.foreground
            if (fgLayer != null) {
                val fgPixels = renderLayerPixels(fgLayer, targetSize, expandAdaptiveInset = true)
                val fgResult = MonochromeIconProcessor.forceMonochromeFromForegroundPixels(
                    argb = fgPixels,
                    width = targetSize,
                    height = targetSize,
                )
                if (fgResult != null) {
                    return fgResult.toIconData()
                }
            }
        }

        val fullPixels = renderLayerPixels(drawable, targetSize, expandAdaptiveInset = false)
        val fullResult = MonochromeIconProcessor.forceMonochromeFromFullIconPixels(
            argb = fullPixels,
            width = targetSize,
            height = targetSize,
        )
        return fullResult.toIconData()
    }

    private fun renderLayerPixels(
        layer: Drawable,
        sizePx: Int,
        expandAdaptiveInset: Boolean,
    ): IntArray {
        val copy = layer.constantState?.newDrawable()?.mutate()
        val drawableToDraw = copy ?: layer
        val savedBounds = if (copy == null) drawableToDraw.copyBounds() else null

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            val extraInset = if (expandAdaptiveInset) (sizePx * 0.18f).roundToInt() else 0
            drawableToDraw.setBounds(
                -extraInset,
                -extraInset,
                sizePx + extraInset,
                sizePx + extraInset,
            )
            drawableToDraw.draw(canvas)

            val pixels = IntArray(sizePx * sizePx)
            bitmap.getPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            return pixels
        } finally {
            if (savedBounds != null) {
                drawableToDraw.bounds = savedBounds
            }
            bitmap.recycle()
        }
    }

    private fun MonochromePixelResult.toIconData(): MonochromeIconData {
        val outBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        outBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return MonochromeIconData(
            bitmap = outBitmap.asImageBitmap(),
            mode = mode,
            fromNativeMonochrome = fromNativeMonochrome,
            hasTransparentPadding = hasTransparentPadding,
        )
    }
}
