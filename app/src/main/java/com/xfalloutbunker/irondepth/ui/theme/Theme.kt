package com.xfalloutbunker.irondepth.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object IronColors {
    val Bg = Color(0xFF121214)
    val Drawer = Color(0xFF151518)
    val Surface = Color(0xFF1A1A1E)
    val Raised = Color(0xFF222227)
    val Border = Color(0xFF2C2C33)
    val BorderHover = Color(0xFF52525B)

    val Accent = Color(0xFFF38020)
    val AccentBright = Color(0xFFFAAD3F)
    val AccentContainer = Color(0xFF2B1B0E)

    val Success = Color(0xFF22C55E)
    val SuccessContainer = Color(0xFF0E2918)
    val Water = Color(0xFF38BDF8)
    val WaterContainer = Color(0xFF0C2433)
    val Oxygen = Color(0xFF2DD4BF)
    val Danger = Color(0xFFEF4444)
    val DangerContainer = Color(0xFF331417)
    val Gold = Color(0xFFFACC15)

    val TextPrimary = Color(0xFFF4F4F5)
    val TextMuted = Color(0xFFA1A1AA)
    val TextSubtle = Color(0xFF71717A)
}

private val IronDarkScheme = darkColorScheme(
    primary = IronColors.Accent,
    onPrimary = IronColors.Bg,
    primaryContainer = IronColors.AccentContainer,
    onPrimaryContainer = IronColors.AccentBright,
    secondary = IronColors.Water,
    onSecondary = IronColors.Bg,
    background = IronColors.Bg,
    onBackground = IronColors.TextPrimary,
    surface = IronColors.Surface,
    onSurface = IronColors.TextPrimary,
    surfaceVariant = IronColors.Raised,
    onSurfaceVariant = IronColors.TextMuted,
    outline = IronColors.Border,
    error = IronColors.Danger
)

@Composable
fun IronDepthTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = IronDarkScheme,
        content = content
    )
}
