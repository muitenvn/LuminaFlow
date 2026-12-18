package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LuminaColorScheme =
  darkColorScheme(
    primary = EmeraldAccent,
    onPrimary = OnEmerald,
    primaryContainer = AbyssSelectedContainer,
    onPrimaryContainer = TextPrimary,
    secondary = CyanGlow,
    onSecondary = OnCyan,
    secondaryContainer = AbyssSurfaceVariant,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberWarn,
    onTertiary = OnEmerald,
    background = AbyssBackground,
    onBackground = TextPrimary,
    surface = AbyssSurface,
    onSurface = TextPrimary,
    surfaceVariant = AbyssSurfaceVariant,
    onSurfaceVariant = TextSecondary,
    outline = AbyssOutline,
    outlineVariant = AbyssOutline,
    error = CoralDanger,
    onError = OnEmerald,
  )

private val LuminaShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
  )

@Composable
fun LuminaFlowTheme(content: @Composable () -> Unit) {
  MaterialTheme(
    colorScheme = LuminaColorScheme,
    typography = LuminaTypography,
    shapes = LuminaShapes,
    content = content,
  )
}
