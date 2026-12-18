package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = PureWhite,
    primaryContainer = SkyContainer,
    onPrimaryContainer = ColorTokens.OnSkyContainer,
    secondary = SkyPrimaryBright,
    onSecondary = PureWhite,
    secondaryContainer = SkySurfaceTint,
    onSecondaryContainer = SlateInk,
    tertiary = SkyPrimary,
    onTertiary = PureWhite,
    background = PureWhite,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhite,
    surfaceContainerLow = SoftSlateSurface,
    surfaceContainer = SkySurfaceTint,
    surfaceContainerHigh = SkyContainer,
    outline = OutlineHairline,
    outlineVariant = OutlineHairline,
    error = ErrorRed,
    onError = PureWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkSkyPrimary,
    onPrimary = DarkOnSkyPrimary,
    primaryContainer = DarkSkyContainer,
    onPrimaryContainer = DarkOnSkyContainer,
    secondary = SkyPrimaryBright,
    onSecondary = DarkOnSkyPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkTextPrimary,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = ColorTokens.DarkError,
    onError = ColorTokens.DarkOnError,
)

private object ColorTokens {
    val OnSkyContainer = androidx.compose.ui.graphics.Color(0xFF075985)
    val DarkError = androidx.compose.ui.graphics.Color(0xFFF87171)
    val DarkOnError = androidx.compose.ui.graphics.Color(0xFF450A0A)
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AIStoryMakerTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
