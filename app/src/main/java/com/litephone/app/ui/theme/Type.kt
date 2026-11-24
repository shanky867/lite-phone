package com.litephone.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.litephone.app.R
import com.litephone.app.domain.model.LauncherFontStyle

val GoogleSansFontFamily = FontFamily(
    Font(resId = R.font.google_sans_regular, weight = FontWeight.Normal),
    Font(resId = R.font.google_sans_medium, weight = FontWeight.Medium),
    Font(resId = R.font.google_sans_medium, weight = FontWeight.SemiBold),
    Font(resId = R.font.google_sans_bold, weight = FontWeight.Bold),
)

private val WEIGHT_LADDER = listOf(
    FontWeight.Light,
    FontWeight.Normal,
    FontWeight.Medium,
    FontWeight.SemiBold,
    FontWeight.Bold,
)

private fun TextStyle.customize(
    family: FontFamily,
    scale: Float,
    weightOffset: Int,
): TextStyle {
    val safeScale = scale.coerceIn(0.85f, 1.25f)
    val baseWeight = fontWeight ?: FontWeight.Normal
    val baseIdx = WEIGHT_LADDER.indexOfFirst { it.weight >= baseWeight.weight }.let {
        if (it >= 0) it else 1
    }
    val adjustedWeight = WEIGHT_LADDER[(baseIdx + weightOffset).coerceIn(0, WEIGHT_LADDER.lastIndex)]
    return copy(
        fontFamily = family,
        fontSize = fontSize * safeScale,
        lineHeight = lineHeight * safeScale,
        fontWeight = adjustedWeight,
    )
}

fun buildLitePhoneTypography(
    fontStyle: LauncherFontStyle = LauncherFontStyle.SANS,
    fontScale: Float = 1.0f,
    fontWeightOffset: Int = 0,
): Typography {
    if (fontStyle == LauncherFontStyle.SANS && fontScale == 1.0f && fontWeightOffset == 0) {
        return LitePhoneTypography
    }
    val family = when (fontStyle) {
        LauncherFontStyle.SANS -> GoogleSansFontFamily
        LauncherFontStyle.SERIF -> FontFamily.Serif
        LauncherFontStyle.MONO -> FontFamily.Monospace
    }
    val s = fontScale.coerceIn(0.85f, 1.25f)
    val w = fontWeightOffset.coerceIn(-1, 1)
    val base = LitePhoneTypography
    return Typography(
        displayLarge = base.displayLarge.customize(family, s, w),
        displayMedium = base.displayMedium.customize(family, s, w),
        displaySmall = base.displaySmall.customize(family, s, w),
        headlineLarge = base.headlineLarge.customize(family, s, w),
        headlineMedium = base.headlineMedium.customize(family, s, w),
        headlineSmall = base.headlineSmall.customize(family, s, w),
        titleLarge = base.titleLarge.customize(family, s, w),
        titleMedium = base.titleMedium.customize(family, s, w),
        titleSmall = base.titleSmall.customize(family, s, w),
        bodyLarge = base.bodyLarge.customize(family, s, w),
        bodyMedium = base.bodyMedium.customize(family, s, w),
        bodySmall = base.bodySmall.customize(family, s, w),
        labelLarge = base.labelLarge.customize(family, s, w),
        labelMedium = base.labelMedium.customize(family, s, w),
        labelSmall = base.labelSmall.customize(family, s, w),
        displayLargeEmphasized = base.displayLargeEmphasized.customize(family, s, w),
        displayMediumEmphasized = base.displayMediumEmphasized.customize(family, s, w),
        displaySmallEmphasized = base.displaySmallEmphasized.customize(family, s, w),
        headlineLargeEmphasized = base.headlineLargeEmphasized.customize(family, s, w),
        headlineMediumEmphasized = base.headlineMediumEmphasized.customize(family, s, w),
        headlineSmallEmphasized = base.headlineSmallEmphasized.customize(family, s, w),
        titleLargeEmphasized = base.titleLargeEmphasized.customize(family, s, w),
        titleMediumEmphasized = base.titleMediumEmphasized.customize(family, s, w),
        titleSmallEmphasized = base.titleSmallEmphasized.customize(family, s, w),
        bodyLargeEmphasized = base.bodyLargeEmphasized.customize(family, s, w),
        bodyMediumEmphasized = base.bodyMediumEmphasized.customize(family, s, w),
        bodySmallEmphasized = base.bodySmallEmphasized.customize(family, s, w),
        labelLargeEmphasized = base.labelLargeEmphasized.customize(family, s, w),
        labelMediumEmphasized = base.labelMediumEmphasized.customize(family, s, w),
        labelSmallEmphasized = base.labelSmallEmphasized.customize(family, s, w),
    )
}

val TabularStyle = TextStyle(
    fontFamily = GoogleSansFontFamily,
    fontFeatureSettings = "tnum",
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

val LitePhoneTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.5).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.25).sp,
    ),
    displaySmall = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.15.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.2.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp,
    ),
    displayLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 56.sp,
        lineHeight = 62.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp,
    ),
    displayMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    displaySmallEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 36.sp,
        lineHeight = 42.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    headlineLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.25).sp,
    ),
    headlineMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    headlineSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    ),
    titleLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    titleMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp,
    ),
    titleSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp,
    ),
    bodyLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp,
    ),
    bodyMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.15.sp,
    ),
    bodySmallEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.2.sp,
    ),
    labelLargeEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.1.sp,
    ),
    labelMediumEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.3.sp,
    ),
    labelSmallEmphasized = TextStyle(
        fontFamily = GoogleSansFontFamily,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    ),
)
