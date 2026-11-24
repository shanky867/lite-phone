package com.litephone.app.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Botanical Calm — Light palette (warm linen & forest sage)
val LinenBackground = Color(0xFFF7F5EE)
val LinenSurfaceContainerLowest = Color(0xFFFDFBF6)
val LinenSurfaceContainerLow = Color(0xFFF0EDE3)
val LinenSurfaceContainer = Color(0xFFE8E6DA)
val LinenSurfaceContainerHigh = Color(0xFFDFDDD0)
val LinenSurfaceContainerHighest = Color(0xFFD6D4C6)

val ForestSagePrimary = Color(0xFF2D5A3D)
val ForestSageOnPrimary = Color(0xFFFFFFFF)
val ForestSagePrimaryContainer = Color(0xFFB6E5C1)
val ForestSageOnPrimaryContainer = Color(0xFF072110)

val MossSecondary = Color(0xFF4F6353)
val MossOnSecondary = Color(0xFFFFFFFF)
val MossSecondaryContainer = Color(0xFFD2E8D5)
val MossOnSecondaryContainer = Color(0xFF0D1F13)

val TerracottaTertiary = Color(0xFFA85134)
val TerracottaOnTertiary = Color(0xFFFFFFFF)
val TerracottaTertiaryContainer = Color(0xFFFFDBD0)
val TerracottaOnTertiaryContainer = Color(0xFF3A0B00)

val LightOnSurface = Color(0xFF1A1D19)
val LightSurfaceVariant = Color(0xFFE2E0D5)
val LightOnSurfaceVariant = Color(0xFF434840)
val LightOutline = Color(0xFF73796F)
val LightOutlineVariant = Color(0xFFC3C8BC)
val LightError = Color(0xFFBA1A1A)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnErrorContainer = Color(0xFF410002)
val LightInverseSurface = Color(0xFF2E312C)
val LightInverseOnSurface = Color(0xFFF1EFE8)

// Botanical Calm — Dark palette (obsidian olive & luminous sage)
val ObsidianBackground = Color(0xFF101410)
val ObsidianSurfaceContainerLowest = Color(0xFF0B0F0B)
val ObsidianSurfaceContainerLow = Color(0xFF181D18)
val ObsidianSurfaceContainer = Color(0xFF1E251F)
val ObsidianSurfaceContainerHigh = Color(0xFF273028)
val ObsidianSurfaceContainerHighest = Color(0xFF323B33)

val LuminousSagePrimary = Color(0xFF9CD4AE)
val LuminousSageOnPrimary = Color(0xFF00391D)
val LuminousSagePrimaryContainer = Color(0xFF134227)
val LuminousSageOnPrimaryContainer = Color(0xFFB6E5C1)

val EucalyptusSecondary = Color(0xFFB5CCBA)
val EucalyptusOnSecondary = Color(0xFF223527)
val EucalyptusSecondaryContainer = Color(0xFF384B3C)
val EucalyptusOnSecondaryContainer = Color(0xFFD2E8D5)

val ClayTertiary = Color(0xFFF2B49C)
val ClayOnTertiary = Color(0xFF4E1F0C)
val ClayTertiaryContainer = Color(0xFF6A321D)
val ClayOnTertiaryContainer = Color(0xFFFFDBD0)

val DarkOnSurface = Color(0xFFE1E3DC)
val DarkSurfaceVariant = Color(0xFF424941)
val DarkOnSurfaceVariant = Color(0xFFC2C8BE)
val DarkOutline = Color(0xFF8C9389)
val DarkOutlineVariant = Color(0xFF424941)
val DarkError = Color(0xFFFFB4AB)
val DarkOnError = Color(0xFF690005)
val DarkErrorContainer = Color(0xFF93000A)
val DarkOnErrorContainer = Color(0xFFFFDAD6)
val DarkInverseSurface = Color(0xFFE1E3DC)
val DarkInverseOnSurface = Color(0xFF2E312C)

val BotanicalLightColorScheme = lightColorScheme(
    primary = ForestSagePrimary,
    onPrimary = ForestSageOnPrimary,
    primaryContainer = ForestSagePrimaryContainer,
    onPrimaryContainer = ForestSageOnPrimaryContainer,
    secondary = MossSecondary,
    onSecondary = MossOnSecondary,
    secondaryContainer = MossSecondaryContainer,
    onSecondaryContainer = MossOnSecondaryContainer,
    tertiary = TerracottaTertiary,
    onTertiary = TerracottaOnTertiary,
    tertiaryContainer = TerracottaTertiaryContainer,
    onTertiaryContainer = TerracottaOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = LinenBackground,
    onBackground = LightOnSurface,
    surface = LinenBackground,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LinenSurfaceContainerLowest,
    surfaceContainerLow = LinenSurfaceContainerLow,
    surfaceContainer = LinenSurfaceContainer,
    surfaceContainerHigh = LinenSurfaceContainerHigh,
    surfaceContainerHighest = LinenSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = LightInverseOnSurface,
    inversePrimary = LuminousSagePrimary,
    surfaceTint = ForestSagePrimary,
)

val BotanicalDarkColorScheme = darkColorScheme(
    primary = LuminousSagePrimary,
    onPrimary = LuminousSageOnPrimary,
    primaryContainer = LuminousSagePrimaryContainer,
    onPrimaryContainer = LuminousSageOnPrimaryContainer,
    secondary = EucalyptusSecondary,
    onSecondary = EucalyptusOnSecondary,
    secondaryContainer = EucalyptusSecondaryContainer,
    onSecondaryContainer = EucalyptusOnSecondaryContainer,
    tertiary = ClayTertiary,
    onTertiary = ClayOnTertiary,
    tertiaryContainer = ClayTertiaryContainer,
    onTertiaryContainer = ClayOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = ObsidianBackground,
    onBackground = DarkOnSurface,
    surface = ObsidianBackground,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = ObsidianSurfaceContainerLowest,
    surfaceContainerLow = ObsidianSurfaceContainerLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    surfaceContainerHighest = ObsidianSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = DarkInverseOnSurface,
    inversePrimary = ForestSagePrimary,
    surfaceTint = LuminousSagePrimary,
)

val AmoledDarkColorScheme = darkColorScheme(
    primary = Color(0xFFE6ECE8),
    onPrimary = Color(0xFF0A0D0B),
    primaryContainer = Color(0xFF1E2420),
    onPrimaryContainer = Color(0xFFE6ECE8),
    secondary = Color(0xFFB5C4BA),
    onSecondary = Color(0xFF101612),
    secondaryContainer = Color(0xFF161B18),
    onSecondaryContainer = Color(0xFFD5E2D9),
    tertiary = Color(0xFFD8B8A8),
    onTertiary = Color(0xFF1A100B),
    tertiaryContainer = Color(0xFF241812),
    onTertiaryContainer = Color(0xFFF5DDD0),
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = Color.Black,
    onBackground = Color(0xFFF2F3F0),
    surface = Color.Black,
    onSurface = Color(0xFFF2F3F0),
    surfaceVariant = Color(0xFF161816),
    onSurfaceVariant = Color(0xFFB0B5AF),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0C),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF1A1A1A),
    surfaceContainerHighest = Color(0xFF242424),
    outline = Color(0xFF545854),
    outlineVariant = Color(0xFF2A2D2A),
    inverseSurface = Color(0xFFF2F3F0),
    inverseOnSurface = Color.Black,
    inversePrimary = Color(0xFF2D5A3D),
    surfaceTint = Color.Black,
)

val EInkColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6E6E6),
    onPrimaryContainer = Color.Black,
    secondary = Color(0xFF262626),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBEBEB),
    onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF404040),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0E0E0),
    onTertiaryContainer = Color.Black,
    error = Color.Black,
    onError = Color.White,
    errorContainer = Color(0xFFD9D9D9),
    onErrorContainer = Color.Black,
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE8E8E8),
    onSurfaceVariant = Color(0xFF2E2E2E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF2F2F2),
    surfaceContainer = Color(0xFFEAEAEA),
    surfaceContainerHigh = Color(0xFFE0E0E0),
    surfaceContainerHighest = Color(0xFFD4D4D4),
    outline = Color.Black,
    outlineVariant = Color(0xFFB0B0B0),
    inverseSurface = Color.Black,
    inverseOnSurface = Color.White,
    inversePrimary = Color.White,
    surfaceTint = Color.White,
)
