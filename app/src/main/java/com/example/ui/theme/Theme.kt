package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EmperorDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = NavyAbyss,
    primaryContainer = GoldContainer,
    onPrimaryContainer = GoldBright,
    secondary = AiSapphire,
    onSecondary = NavyAbyss,
    secondaryContainer = AiContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldGain,
    onTertiary = NavyAbyss,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = EmeraldGain,
    error = CrimsonAlert,
    onError = NavyAbyss,
    errorContainer = CrimsonContainer,
    onErrorContainer = CrimsonAlert,
    background = NavyAbyss,
    onBackground = TextPrimary,
    surface = NavyDeep,
    onSurface = TextPrimary,
    surfaceVariant = NavyCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = NavyDeep,
    surfaceContainer = NavyCard,
    surfaceContainerHigh = NavyElevated,
    outline = NavyBorder
)

private val EmperorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EmperorBotTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EmperorDarkColorScheme,
        typography = EmperorTypography,
        shapes = EmperorShapes,
        content = content
    )
}
