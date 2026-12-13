package com.litephone.app.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.litephone.app.ui.icons.MonochromeIconData
import com.litephone.app.ui.icons.MonochromeIconExtractor
import com.litephone.app.ui.icons.MonochromeIconProcessor
import com.litephone.app.ui.icons.MonochromeRenderMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private object MonochromeIconCache {
    private const val MAX_ENTRIES = 256
    private val entries = ConcurrentHashMap<String, MonochromeIconData>()

    fun get(packageName: String): MonochromeIconData? = entries[packageName]

    fun put(packageName: String, data: MonochromeIconData) {
        if (entries.size >= MAX_ENTRIES && !entries.containsKey(packageName)) {
            entries.clear()
        }
        entries.putIfAbsent(packageName, data)
    }
}

/**
 * Renders an application icon inside a themed Material 3 Expressive squircle badge using
 * native `<monochrome>` drawables when supported or forced monochrome conversion otherwise.
 */
@Composable
fun MonochromeAppIcon(
    packageName: String,
    label: String,
    loadAppIcon: suspend (String) -> Drawable?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    highlighted: Boolean = false,
) {
    val cachedIcon = remember(packageName) { MonochromeIconCache.get(packageName) }
    val iconData by produceState<MonochromeIconData?>(initialValue = cachedIcon, packageName) {
        val current = MonochromeIconCache.get(packageName)
        if (current != null) {
            value = current
            return@produceState
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = loadAppIcon(packageName) ?: return@runCatching null
                MonochromeIconExtractor.extract(drawable)
            }.getOrNull()
        }
        if (extracted != null) {
            MonochromeIconCache.put(packageName, extracted)
        }
        value = extracted
    }

    val motionScheme = MaterialTheme.motionScheme
    val containerColor by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "monoIconContainer",
    )
    val iconTint by animateColorAsState(
        targetValue = if (highlighted) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        },
        animationSpec = motionScheme.fastEffectsSpec(),
        label = "monoIconTint",
    )
    val iconShape = if (size >= 40.dp) {
        MaterialTheme.shapes.large
    } else {
        MaterialTheme.shapes.medium
    }

    Surface(
        modifier = modifier.size(size),
        shape = iconShape,
        color = containerColor,
    ) {
        val loaded = iconData
        if (loaded != null) {
            when (loaded.mode) {
                MonochromeRenderMode.ALPHA_MASK -> {
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.tint(iconTint, BlendMode.SrcIn),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp),
                    )
                }

                MonochromeRenderMode.LUMINANCE_DUOTONE -> {
                    val colorMatrix = remember(containerColor, iconTint) {
                        val darkColor = if (containerColor.luminance() < iconTint.luminance()) {
                            containerColor
                        } else {
                            iconTint
                        }
                        val lightColor = if (containerColor.luminance() < iconTint.luminance()) {
                            iconTint
                        } else {
                            containerColor
                        }
                        ColorMatrix(
                            MonochromeIconProcessor.createDuotoneColorMatrixValues(
                                darkRed = darkColor.red,
                                darkGreen = darkColor.green,
                                darkBlue = darkColor.blue,
                                lightRed = lightColor.red,
                                lightGreen = lightColor.green,
                                lightBlue = lightColor.blue,
                            ),
                        )
                    }
                    Image(
                        bitmap = loaded.bitmap,
                        contentDescription = null,
                        contentScale = if (loaded.hasTransparentPadding) {
                            ContentScale.Fit
                        } else {
                            ContentScale.Crop
                        },
                        colorFilter = ColorFilter.colorMatrix(colorMatrix),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (loaded.hasTransparentPadding) 4.dp else 0.dp),
                    )
                }
            }
        } else {
            Box(contentAlignment = Alignment.Center) {
                val fallbackStyle = when {
                    size >= 52.dp -> MaterialTheme.typography.titleLargeEmphasized
                    size >= 36.dp -> MaterialTheme.typography.titleSmallEmphasized
                    else -> MaterialTheme.typography.labelMediumEmphasized
                }
                Text(
                    text = label.firstOrNull()?.uppercase() ?: "?",
                    style = fallbackStyle,
                    color = iconTint,
                )
            }
        }
    }
}
