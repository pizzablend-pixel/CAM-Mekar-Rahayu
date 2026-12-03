package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FieldCamDarkColorScheme = darkColorScheme(
    primary = EmeraldHighlight,
    onPrimary = ObsidianVoid,
    primaryContainer = SignalEmeraldContainer,
    onPrimaryContainer = EmeraldHighlight,
    secondary = SignalEmerald,
    onSecondary = ObsidianVoid,
    secondaryContainer = SignalEmeraldContainer,
    onSecondaryContainer = EmeraldHighlight,
    tertiary = EmeraldHighlight,
    onTertiary = ObsidianVoid,
    tertiaryContainer = SignalEmeraldContainer,
    onTertiaryContainer = PureWhite,
    background = ObsidianVoid,
    onBackground = PureWhite,
    surface = ObsidianVoid,
    onSurface = PureWhite,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = SoftSlate,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = AlertCoral,
    onError = PureWhite,
    errorContainer = AlertCoralContainer,
    onErrorContainer = AlertCoral
)

private val FieldCamShapes = Shapes(
    small = RoundedCornerShape(DesignTokens.Radius.sm),
    medium = RoundedCornerShape(DesignTokens.Radius.md),
    large = RoundedCornerShape(DesignTokens.Radius.lg),
    extraLarge = RoundedCornerShape(DesignTokens.Radius.xl)
)

@Composable
fun FieldCamProTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FieldCamDarkColorScheme,
        typography = FieldCamTypography,
        shapes = FieldCamShapes,
        content = content
    )
}
