package com.omertv.box.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OmerTvDarkColors = darkColorScheme(
    primary = Color(0xFF00B4D8),
    onPrimary = Color(0xFF001F29),
    primaryContainer = Color(0xFF004D61),
    onPrimaryContainer = Color(0xFFCAF0F8),
    secondary = Color(0xFFFFB703),
    onSecondary = Color(0xFF2B1C00),
    background = Color(0xFF0A0D12),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF121721),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF1C2333),
    onSurfaceVariant = Color(0xFFCBD5E1),
    outline = Color(0xFF334155)
)

@Composable
fun OmerTvTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = OmerTvDarkColors,
        content = content
    )
}
