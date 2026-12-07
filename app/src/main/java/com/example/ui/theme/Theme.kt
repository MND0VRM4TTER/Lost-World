package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val IslaDarkColorScheme = darkColorScheme(
    primary = BioCoreAmber,
    onPrimary = JungleAbyss,
    primaryContainer = BioCoreAmberDim,
    onPrimaryContainer = BoneParchment,
    secondary = FernSage,
    onSecondary = JungleAbyss,
    secondaryContainer = FernSageMuted,
    onSecondaryContainer = BoneParchment,
    tertiary = VitalCrimson,
    onTertiary = BoneParchment,
    background = JungleAbyss,
    onBackground = BoneParchment,
    surface = JungleSurface,
    onSurface = BoneParchment,
    surfaceVariant = JungleSurfaceElevated,
    onSurfaceVariant = SlateMist,
    outline = SteelBorder
)

@Composable
fun IslaPerditaTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = IslaDarkColorScheme,
        typography = IslaTypography,
        content = content
    )
}
