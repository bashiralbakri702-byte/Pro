package com.example.ui.theme

import android.provider.Settings
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Dual App UI Theme Mode selectable in Settings:
 * - [CLASSIC_GLASS]: The original calm deep-navy glass look.
 * - [DARK_LIQUID_GLASS]: Ultra-transparent thick liquid glass with soft refracted glows,
 *   finger-following light sheen, droplet splashes on buttons, mercury-stretching nav lens,
 *   and elastic switch thumbs.
 */
enum class AppUiThemeMode(
    val displayName: String,
    val subtitle: String,
) {
    CLASSIC_GLASS(
        displayName = "الثيم الحالي (كلاسيكي)",
        subtitle = "زجاج داكن متزن وهادئ بحواف ناعمة وأداء ثابت",
    ),
    DARK_LIQUID_GLASS(
        displayName = "Dark Liquid Glass",
        subtitle = "زجاج سائل فائق الشفافية بتأثير قطرات اللمس وعدسة زئبقية متفاعلة",
    ),
}

val LocalAppUiThemeMode = compositionLocalOf { AppUiThemeMode.DARK_LIQUID_GLASS }
val LocalReduceMotion = compositionLocalOf { false }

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
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun PhpStudioTheme(
    uiThemeMode: AppUiThemeMode = AppUiThemeMode.DARK_LIQUID_GLASS,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalAppUiThemeMode provides uiThemeMode,
        LocalReduceMotion provides reduceMotion,
    ) {
        MaterialTheme(
            colorScheme = IdeDarkColorScheme,
            typography = AppTypography,
            shapes = IdeShapes,
            content = content,
        )
    }
}
