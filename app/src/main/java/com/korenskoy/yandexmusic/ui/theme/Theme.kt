package com.korenskoy.yandexmusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.korenskoy.yandexmusic.domain.model.AppStyle
import com.korenskoy.yandexmusic.presentation.hifi.HiFiPalette
import com.korenskoy.yandexmusic.presentation.hifi.LocalHiFiPalette

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF181B24),
    secondary = Color(0xFF3A4152),
    tertiary = Color(0xFF525A6C),
    background = Color(0xFFE6E8EE),
    surface = Color(0xFFF3F5FA),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color.White,
    onBackground = Color(0xFF11131A),
    onSurface = Color(0xFF11131A),
)

@Composable
fun YandexMusicTheme(
    darkTheme: Boolean = true,
    appStyle: AppStyle = AppStyle.HIFI,
    content: @Composable () -> Unit
) {
    val palette = HiFiPalette.forStyle(appStyle, darkTheme)
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            secondary = palette.steelEdge,
            tertiary = palette.textSecondary,
            background = palette.ground,
            surface = palette.sheetFill,
            onPrimary = Color(0xFF11131A),
            onSecondary = Color(0xFF11131A),
            onTertiary = Color(0xFF11131A),
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        LightColorScheme
    }

    CompositionLocalProvider(LocalHiFiPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
