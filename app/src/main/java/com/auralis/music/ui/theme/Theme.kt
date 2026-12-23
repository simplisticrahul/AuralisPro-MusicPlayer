package com.auralis.music.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

object AuralisColors {
    val Background = Color(0xFF06080D)
    val BackgroundElevated = Color(0xFF0C1019)
    val SurfaceCard = Color(0xFF121723)
    val SurfaceGlass = Color(0xD9131926)
    val SurfaceHighlight = Color(0xFF1B2335)
    val BorderHairline = Color(0x1FFFFFFF)
    val BorderGlow = Color(0x4022D3EE)

    val TextPrimary = Color(0xFFF5F7FB)
    val TextSecondary = Color(0xFF9BA6BF)
    val TextMuted = Color(0xFF63708A)

    val Cyan = Color(0xFF22D3EE)
    val Violet = Color(0xFF8B5CF6)
    val Amber = Color(0xFFF59E0B)
    val Emerald = Color(0xFF10B981)
    val Coral = Color(0xFFFB7185)
}

@Immutable
data class DynamicAccent(
    val primary: Color = AuralisColors.Cyan,
    val secondary: Color = AuralisColors.Violet
)

val LocalDynamicAccent = staticCompositionLocalOf { DynamicAccent() }

@Composable
fun AuralisTheme(
    accentPrimary: Color = AuralisColors.Cyan,
    accentSecondary: Color = AuralisColors.Violet,
    content: @Composable () -> Unit
) {
    val scheme = darkColorScheme(
        primary = accentPrimary,
        onPrimary = Color(0xFF04070B),
        secondary = accentSecondary,
        onSecondary = Color(0xFFFFFFFF),
        tertiary = AuralisColors.Amber,
        background = AuralisColors.Background,
        onBackground = AuralisColors.TextPrimary,
        surface = AuralisColors.SurfaceCard,
        onSurface = AuralisColors.TextPrimary,
        surfaceVariant = AuralisColors.SurfaceHighlight,
        onSurfaceVariant = AuralisColors.TextSecondary,
        outline = AuralisColors.BorderHairline,
        error = AuralisColors.Coral
    )

    CompositionLocalProvider(
        LocalDynamicAccent provides DynamicAccent(accentPrimary, accentSecondary)
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AuralisTypography,
            content = content
        )
    }
}
