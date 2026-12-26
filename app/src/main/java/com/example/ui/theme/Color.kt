package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val IgBlue = Color(0xFF0095F6)
val IgBluePressed = Color(0xFF1877F2)
val IgHeartRed = Color(0xFFED4956)

// Instagram Brand Gradient Colors
val IgGradientYellow = Color(0xFFFCAF45)
val IgGradientOrange = Color(0xFFF77737)
val IgGradientPink = Color(0xFFE1306C)
val IgGradientPurple = Color(0xFFC13584)
val IgGradientDeepPurple = Color(0xFF833AB4)

val InstagramStoryBrush = Brush.linearGradient(
    colors = listOf(
        IgGradientYellow,
        IgGradientOrange,
        IgGradientPink,
        IgGradientPurple,
        IgGradientDeepPurple
    )
)

val InstagramStorySeenBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xFFD0D0D0),
        Color(0xFFA0A0A0)
    )
)

// Light Theme Tokens
val IgLightBg = Color(0xFFFAFAFA)
val IgLightSurface = Color(0xFFFFFFFF)
val IgLightTextPrimary = Color(0xFF262626)
val IgLightTextSecondary = Color(0xFF737373)
val IgLightBorder = Color(0xFFDBDBDB)
val IgLightDivider = Color(0xFFEFEFEF)

// Dark Theme Tokens
val IgDarkBg = Color(0xFF000000)
val IgDarkSurface = Color(0xFF121212)
val IgDarkSurfaceVariant = Color(0xFF1F1F1F)
val IgDarkTextPrimary = Color(0xFFF5F5F5)
val IgDarkTextSecondary = Color(0xFFA8A8A8)
val IgDarkBorder = Color(0xFF262626)
val IgDarkDivider = Color(0xFF2A2A2A)
