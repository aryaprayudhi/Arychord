package com.arychord.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val scheme = darkColorScheme(
    primary = Color(0xFF9B8CFF),
    onPrimary = Color(0xFF14102E),
    secondary = Color(0xFF55A9FF),
    onSecondary = Color(0xFF06182B),
    background = Color(0xFF0B1020),
    onBackground = Color(0xFFEDEFFA),
    surface = Color(0xFF121A30),
    onSurface = Color(0xFFEDEFFA),
    surfaceVariant = Color(0xFF1B2644),
    onSurfaceVariant = Color(0xFFB4BCDD),
    error = Color(0xFFFF6B7A),
    outline = Color(0xFF3A4570)
)

@Composable
fun ArychordTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
