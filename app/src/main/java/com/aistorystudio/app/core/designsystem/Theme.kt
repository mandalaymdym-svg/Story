package com.aistorystudio.app.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = StudioColors.PrimaryGold,
    onPrimary = StudioColors.Obsidian,
    primaryContainer = StudioColors.GoldSubtleBorder,
    onPrimaryContainer = StudioColors.PrimaryGold,
    secondary = StudioColors.SecondaryGold,
    onSecondary = StudioColors.Obsidian,
    secondaryContainer = StudioColors.CardElevated,
    onSecondaryContainer = StudioColors.PrimaryText,
    background = StudioColors.Obsidian,
    onBackground = StudioColors.PrimaryText,
    surface = StudioColors.Charcoal,
    onSurface = StudioColors.PrimaryText,
    surfaceVariant = StudioColors.CardSurface,
    onSurfaceVariant = StudioColors.SecondaryText,
    outline = StudioColors.GoldSubtleBorder,
    error = StudioColors.DangerRed,
    onError = StudioColors.PrimaryText
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun AIStoryStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
