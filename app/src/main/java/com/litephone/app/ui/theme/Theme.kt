package com.litephone.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.litephone.app.domain.model.LauncherFontStyle
import com.litephone.app.domain.model.ThemeMode

@Composable
fun LitePhoneTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    useDynamicColor: Boolean = true,
    fontStyle: LauncherFontStyle = LauncherFontStyle.SANS,
    fontScale: Float = 1.0f,
    fontWeightOffset: Int = 0,
    isLowBatteryMinimal: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when {
        isLowBatteryMinimal -> true
        themeMode == ThemeMode.SYSTEM -> systemDark
        themeMode == ThemeMode.LIGHT -> false
        themeMode == ThemeMode.DARK -> true
        themeMode == ThemeMode.AMOLED -> true
        themeMode == ThemeMode.E_INK -> false
        else -> systemDark
    }

    val context = LocalContext.current
    val colorScheme = when {
        isLowBatteryMinimal -> AmoledDarkColorScheme
        themeMode == ThemeMode.AMOLED -> AmoledDarkColorScheme
        themeMode == ThemeMode.E_INK -> EInkColorScheme
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> BotanicalDarkColorScheme
        else -> BotanicalLightColorScheme
    }

    val typography = remember(fontStyle, fontScale, fontWeightOffset) {
        buildLitePhoneTypography(
            fontStyle = fontStyle,
            fontScale = fontScale,
            fontWeightOffset = fontWeightOffset,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = findActivity(view.context)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val motionScheme = if (themeMode == ThemeMode.E_INK || isLowBatteryMinimal) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = motionScheme,
        shapes = LitePhoneShapes,
        typography = typography,
        content = content,
    )
}

private tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}
