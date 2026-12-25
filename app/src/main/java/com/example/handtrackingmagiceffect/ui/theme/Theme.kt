package com.example.handtrackingmagiceffect.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MagicDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = Color.White,
    secondary = NeonCyan,
    onSecondary = ObsidianBg,
    tertiary = FlameOrange,
    onTertiary = Color.White,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    error = HotBadgeRed,
    onError = Color.White,
)

/**
 * Theme mặc định dùng phong cách tối Neon Magic xuyên suốt toàn bộ ứng dụng.
 */
@Composable
fun HandTrackingMagicEffectTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MagicDarkColorScheme,
        typography = Typography,
        content = content,
    )
}
