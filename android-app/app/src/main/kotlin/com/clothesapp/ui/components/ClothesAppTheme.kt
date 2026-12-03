package com.clothesapp.ui.components

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Typography
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

private val DayColors = lightColorScheme(
    primary = Color(0xFF28765B), onPrimary = Color.White,
    primaryContainer = Color(0xFFE3EFE8), onPrimaryContainer = Color(0xFF204F3D),
    secondary = Color(0xFF53665C), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE3EFE8), onSecondaryContainer = Color(0xFF28765B),
    background = Color(0xFFF5F6F4), surface = Color.White,
    surfaceVariant = Color(0xFFEDF0EC), onSurface = Color(0xFF222A26),
    onSurfaceVariant = Color(0xFF748078), outline = Color(0xFFBFC9C1),
    outlineVariant = Color(0xFFE5EAE5), surfaceContainer = Color.White,
    surfaceContainerLow = Color(0xFFF0F3EF), surfaceContainerHigh = Color(0xFFF0F3EF),
    surfaceContainerHighest = Color.White,
)
private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontSize = 10.sp, lineHeight = 14.sp),
)
@Composable
fun ClothesAppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFA0CFB8)) else DayColors,
        typography = AppTypography,
        shapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(20.dp)), content = content)
}
