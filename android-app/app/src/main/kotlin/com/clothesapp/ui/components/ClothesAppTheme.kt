package com.clothesapp.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DayColors = lightColorScheme(
    primary = Color(0xFF365E51), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDECE3), onPrimaryContainer = Color(0xFF153E31),
    background = Color(0xFFFAF8F3), surface = Color(0xFFFAF8F3),
    surfaceContainerLow = Color(0xFFF0EEE7), secondary = Color(0xFF78634E),
)
@Composable
fun ClothesAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFA0CFB8)) else DayColors, content = content)
}
