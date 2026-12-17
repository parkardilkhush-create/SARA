package com.sara.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SaraColors = darkColorScheme(
    primary = Color(0xFF00E5FF),
    onPrimary = Color(0xFF001018),
    secondary = Color(0xFFB388FF),
    background = Color(0xFF05080F),
    onBackground = Color(0xFFE6F7FF),
    surface = Color(0xFF0D1420),
    onSurface = Color(0xFFE6F7FF),
    surfaceVariant = Color(0xFF142033),
    onSurfaceVariant = Color(0xFF8FA6BF),
    error = Color(0xFFFF5252)
)

@Composable
fun SaraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = SaraColors, content = content)
}
