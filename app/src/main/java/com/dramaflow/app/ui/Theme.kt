package com.dramaflow.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E6B7A),
    onPrimary = Color.White,
    secondary = Color(0xFF1F6F4A),
    background = Color(0xFFF7F8FA),
    surface = Color.White,
    onBackground = Color(0xFF17191F),
    onSurface = Color(0xFF17191F)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF58C4DD),
    onPrimary = Color(0xFF002027),
    secondary = Color(0xFF83C167),
    background = Color(0xFF0B0D12),
    surface = Color(0xFF12141C),
    onBackground = Color(0xFFE8EAEE),
    onSurface = Color(0xFFE8EAEE)
)

@Composable
fun DramaFlowTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
