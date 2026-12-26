package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = IgBlue,
    onPrimary = Color.White,
    secondary = IgGradientPink,
    onSecondary = Color.White,
    tertiary = IgGradientOrange,
    background = IgDarkBg,
    onBackground = IgDarkTextPrimary,
    surface = IgDarkSurface,
    onSurface = IgDarkTextPrimary,
    surfaceVariant = IgDarkSurfaceVariant,
    onSurfaceVariant = IgDarkTextSecondary,
    outline = IgDarkBorder,
    outlineVariant = IgDarkDivider
)

private val LightColorScheme = lightColorScheme(
    primary = IgBlue,
    onPrimary = Color.White,
    secondary = IgGradientPink,
    onSecondary = Color.White,
    tertiary = IgGradientOrange,
    background = IgLightBg,
    onBackground = IgLightTextPrimary,
    surface = IgLightSurface,
    onSurface = IgLightTextPrimary,
    surfaceVariant = Color(0xFFF0F2F5),
    onSurfaceVariant = IgLightTextSecondary,
    outline = IgLightBorder,
    outlineVariant = IgLightDivider
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) {
                androidx.compose.material3.dynamicDarkColorScheme(context)
            } else {
                androidx.compose.material3.dynamicLightColorScheme(context)
            }
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
