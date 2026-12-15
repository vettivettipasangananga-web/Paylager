package com.pv.payledger.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF16845B)
private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1F3E2),
    secondary = Color(0xFF476454),
    background = Color(0xFFF5F7F5),
    surface = Color.White,
    surfaceVariant = Color(0xFFE9EFEB),
)
private val DarkColors = darkColorScheme(
    primary = Color(0xFF74D9A6),
    onPrimary = Color(0xFF003922),
    primaryContainer = Color(0xFF005233),
    secondary = Color(0xFFA8D4BB),
    background = Color(0xFF101511),
    surface = Color(0xFF181F1A),
    surfaceVariant = Color(0xFF26312A),
)

@Composable
fun PayLedgerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
