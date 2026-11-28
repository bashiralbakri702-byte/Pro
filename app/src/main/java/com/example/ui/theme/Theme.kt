package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val IdeDarkColorScheme = darkColorScheme(
    primary = LiquidRimBlue,
    onPrimary = Color.White,
    primaryContainer = PhpIndigoContainer,
    onPrimaryContainer = PhpOnIndigoContainer,
    secondary = LiquidRimCyan,
    onSecondary = Color(0xFF041528),
    secondaryContainer = ServerCyanContainer,
    onSecondaryContainer = Color(0xFFE0F7FF),
    tertiary = ServerEmerald,
    onTertiary = Color(0xFF042419),
    tertiaryContainer = ServerEmeraldContainer,
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = LiquidNavyDeep,
    onBackground = IdeTextPrimary,
    surface = IdeSurface,
    onSurface = IdeTextPrimary,
    surfaceVariant = IdeSurfaceElevated,
    onSurfaceVariant = IdeTextSecondary,
    surfaceContainerLowest = LiquidNavyDeep,
    surfaceContainerLow = IdeSurface,
    surfaceContainer = IdeSurfaceElevated,
    surfaceContainerHigh = IdeSurfaceBright,
    outline = IdeOutline,
    outlineVariant = IdeOutlineSubtle,
    error = LogError,
    onError = Color.White,
    errorContainer = LogErrorContainer,
    onErrorContainer = Color(0xFFFFE4E6),
)

// Soft, continuous rounded corners (squircle feel) — no sharp corners anywhere
private val IdeShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun PhpStudioTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = IdeDarkColorScheme,
            typography = AppTypography,
            shapes = IdeShapes,
            content = content,
        )
    }
}
