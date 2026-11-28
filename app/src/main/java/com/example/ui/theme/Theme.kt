package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val BharatWorldColorScheme = darkColorScheme(
    primary = SaffronPrimary,
    onPrimary = DeepSlateBg,
    primaryContainer = SaffronContainer,
    onPrimaryContainer = OnSaffronContainer,
    secondary = TealSecondary,
    onSecondary = DeepSlateBg,
    secondaryContainer = TealContainer,
    onSecondaryContainer = OnTealContainer,
    tertiary = GoldTertiary,
    onTertiary = DeepSlateBg,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = OnGoldContainer,
    background = DeepSlateBg,
    onBackground = TextPrimaryLight,
    surface = SurfaceDark,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineSubtle,
    error = CoralError,
    onError = DeepSlateBg
)

@Composable
fun BharatWorldTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BharatWorldColorScheme,
        typography = AppTypography,
        content = content
    )
}
