package com.litephone.app.system

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Generates and applies a calm minimalist wallpaper matching the active Lite Phone color scheme
 * so the system home and lock wallpaper blend seamlessly with the launcher.
 */
class LauncherWallpaperController(context: Context) {

    private val appContext: Context = context.applicationContext

    @Volatile
    private var lastAppliedSignature: String? = null

    /**
     * Generates a smooth, minimalist gradient wallpaper matching [backgroundColorArgb],
     * [primaryAccentArgb], and [secondaryAccentArgb], and applies it to the device home wallpaper.
     */
    suspend fun applyMatchingWallpaper(
        backgroundColorArgb: Int,
        surfaceContainerArgb: Int,
        primaryAccentArgb: Int,
        isDark: Boolean,
        dimAtNight: Boolean = false,
        force: Boolean = false,
    ): Boolean = withContext(Dispatchers.IO) {
        val effBg = if (dimAtNight) blendArgb(backgroundColorArgb, 0xFF000000.toInt(), 0.48f) else backgroundColorArgb
        val effSurface = if (dimAtNight) blendArgb(surfaceContainerArgb, 0xFF000000.toInt(), 0.48f) else surfaceContainerArgb
        val effAccent = if (dimAtNight) blendArgb(primaryAccentArgb, 0xFF000000.toInt(), 0.48f) else primaryAccentArgb
        val signature = "$effBg:$effSurface:$effAccent:$isDark:$dimAtNight"
        if (!force && signature == lastAppliedSignature) {
            return@withContext true
        }

        runCatching {
            val wallpaperManager = WallpaperManager.getInstance(appContext)
            val metrics = appContext.resources.displayMetrics
            val width = (metrics.widthPixels.takeIf { it > 0 } ?: 1080).coerceIn(720, 1440)
            val height = (metrics.heightPixels.takeIf { it > 0 } ?: 2400).coerceIn(1280, 3200)

            val bitmap = renderMinimalistWallpaper(
                width = width,
                height = height,
                backgroundColorArgb = effBg,
                surfaceContainerArgb = effSurface,
                primaryAccentArgb = effAccent,
                isDark = isDark,
            )
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    wallpaperManager.setBitmap(
                        bitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_SYSTEM,
                    )
                } else {
                    wallpaperManager.setBitmap(bitmap)
                }
                lastAppliedSignature = signature
                true
            } finally {
                bitmap.recycle()
            }
        }.getOrDefault(false)
    }

    internal fun renderMinimalistWallpaper(
        width: Int,
        height: Int,
        backgroundColorArgb: Int,
        surfaceContainerArgb: Int,
        primaryAccentArgb: Int,
        isDark: Boolean,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Base vertical gradient from background to soft surface container tone
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(
                    backgroundColorArgb,
                    blendArgb(backgroundColorArgb, surfaceContainerArgb, 0.55f),
                    backgroundColorArgb,
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), basePaint)

        // Soft organic ambient glow in the upper-right third matching the primary botanical accent
        val glowAlpha = if (isDark) 0.14f else 0.12f
        val glowCenterColor = withAlpha(
            blendArgb(backgroundColorArgb, primaryAccentArgb, if (isDark) 0.35f else 0.25f),
            (glowAlpha * 255).toInt(),
        )
        val glowEdgeColor = withAlpha(backgroundColorArgb, 0)
        val glowRadius = width * 0.85f
        val glowX = width * 0.78f
        val glowY = height * 0.22f

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            shader = RadialGradient(
                glowX,
                glowY,
                glowRadius,
                intArrayOf(glowCenterColor, glowEdgeColor),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(glowX, glowY, glowRadius, glowPaint)

        // Second subtle lower-left horizon glow for depth
        val lowerRadius = width * 0.95f
        val lowerX = width * 0.18f
        val lowerY = height * 0.82f
        val lowerColor = withAlpha(
            blendArgb(backgroundColorArgb, surfaceContainerArgb, if (isDark) 0.8f else 0.7f),
            if (isDark) 50 else 64,
        )
        val lowerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            isDither = true
            shader = RadialGradient(
                lowerX,
                lowerY,
                lowerRadius,
                intArrayOf(lowerColor, glowEdgeColor),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawCircle(lowerX, lowerY, lowerRadius, lowerPaint)

        return bitmap
    }

    private fun blendArgb(colorA: Int, colorB: Int, ratioB: Float): Int {
        val clamped = ratioB.coerceIn(0f, 1f)
        val ratioA = 1f - clamped
        val r = (((colorA shr 16) and 0xFF) * ratioA + ((colorB shr 16) and 0xFF) * clamped).toInt()
        val g = (((colorA shr 8) and 0xFF) * ratioA + ((colorB shr 8) and 0xFF) * clamped).toInt()
        val b = ((colorA and 0xFF) * ratioA + (colorB and 0xFF) * clamped).toInt()
        return (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)
    }

    private fun withAlpha(argb: Int, alpha: Int): Int =
        (alpha.coerceIn(0, 255) shl 24) or (argb and 0x00FFFFFF)
}
