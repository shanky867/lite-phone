package com.litephone.app.ui.theme

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize

/**
 * Renders text where only changing digits/characters roll vertically via the active
 * M3 [MotionScheme] fast spatial & effects springs, keeping TalkBack and UI-test semantics intact.
 */
@Composable
fun RollingCountdownText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    rollUp: Boolean = true,
) {
    val motionScheme = MaterialTheme.motionScheme

    Row(
        modifier = modifier.clearAndSetSemantics {
            this.text = AnnotatedString(text)
        },
        horizontalArrangement = when (textAlign) {
            TextAlign.Center -> Arrangement.Center
            TextAlign.End, TextAlign.Right -> Arrangement.End
            else -> Arrangement.Start
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        text.forEachIndexed { index, ch ->
            val slotKey = text.length - 1 - index
            key(slotKey) {
                AnimatedContent(
                    targetState = ch,
                    transitionSpec = {
                        val dir = if (rollUp) 1 else -1
                        val slideIn = slideInVertically(motionScheme.fastSpatialSpec<IntOffset>()) { h -> dir * (h / 2) }
                        val fadeInSpec = fadeIn(motionScheme.fastEffectsSpec<Float>())
                        val slideOut = slideOutVertically(motionScheme.fastSpatialSpec<IntOffset>()) { h -> -dir * (h / 2) }
                        val fadeOutSpec = fadeOut(motionScheme.fastEffectsSpec<Float>())
                        val sizeTransform = SizeTransform(clip = false) { _, _ ->
                            motionScheme.fastSpatialSpec<IntSize>()
                        }
                        (slideIn + fadeInSpec) togetherWith (slideOut + fadeOutSpec) using sizeTransform
                    },
                    label = "rollingChar_$slotKey",
                ) { char ->
                    Text(
                        text = char.toString(),
                        style = style,
                        color = color,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** Applies the active M3 [MotionScheme] fast spatial spring press scale while pressed. */
@Composable
fun Modifier.springPressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.96f,
): Modifier {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "springPressScale",
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Slow spatial + effects spring transition for screen-level destination changes. */
fun expressiveScreenTransition(motionScheme: MotionScheme): ContentTransform {
    val enter = scaleIn(
        initialScale = 0.96f,
        animationSpec = motionScheme.slowSpatialSpec(),
    ) + fadeIn(motionScheme.slowEffectsSpec())
    val exit = scaleOut(
        targetScale = 1.02f,
        animationSpec = motionScheme.slowEffectsSpec(),
    ) + fadeOut(motionScheme.slowEffectsSpec())
    return enter togetherWith exit
}

/** Default spatial + effects spring directional transition for tab and mode switches. */
fun expressiveTabTransition(
    motionScheme: MotionScheme,
    direction: Int,
): ContentTransform {
    val dir = if (direction >= 0) 1 else -1
    val enter = slideInHorizontally(motionScheme.defaultSpatialSpec()) { w -> dir * (w / 5) } +
        fadeIn(motionScheme.defaultEffectsSpec())
    val exit = slideOutHorizontally(motionScheme.defaultSpatialSpec()) { w -> -dir * (w / 5) } +
        fadeOut(motionScheme.defaultEffectsSpec())
    return enter togetherWith exit
}

/** Fast spatial + effects spring transition for compact dock/tool pane swaps. */
fun expressiveCompactTransition(motionScheme: MotionScheme): ContentTransform {
    val enter = scaleIn(
        initialScale = 0.95f,
        animationSpec = motionScheme.fastSpatialSpec(),
    ) + fadeIn(motionScheme.fastEffectsSpec())
    val exit = scaleOut(
        targetScale = 0.95f,
        animationSpec = motionScheme.fastEffectsSpec(),
    ) + fadeOut(motionScheme.fastEffectsSpec())
    return enter togetherWith exit
}
