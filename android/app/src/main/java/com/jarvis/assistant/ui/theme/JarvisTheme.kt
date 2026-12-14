package com.jarvis.assistant.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object JarvisColors {
    val Background = Color(0xFF070B12)
    val Surface = Color(0xFF0E1520)
    val SurfaceAlt = Color(0xFF151F2E)
    val Border = Color(0xFF223047)
    val CyanPrimary = Color(0xFF38BDF8)
    val CyanDeep = Color(0xFF0284C7)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextMuted = Color(0xFF94A3B8)
    val OnlineGreen = Color(0xFF10B981)
    val OfflineAmber = Color(0xFFF59E0B)
    val DangerRed = Color(0xFFEF4444)
}

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisColors.CyanPrimary,
    onPrimary = JarvisColors.Background,
    secondary = JarvisColors.CyanDeep,
    onSecondary = JarvisColors.TextPrimary,
    background = JarvisColors.Background,
    onBackground = JarvisColors.TextPrimary,
    surface = JarvisColors.Surface,
    onSurface = JarvisColors.TextPrimary,
    surfaceVariant = JarvisColors.SurfaceAlt,
    onSurfaceVariant = JarvisColors.TextMuted,
    outline = JarvisColors.Border,
    error = JarvisColors.DangerRed
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        content = content
    )
}
