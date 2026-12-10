package com.gnakrylive.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Couleurs provisoires (vert/jaune/rouge lisibles en plein soleil). À affiner avec le designer.
val Green = Color(0xFF2E7D32)
val Orange = Color(0xFFF57C00)
val Red = Color(0xFFD32F2F)

private val Colors = lightColorScheme(
    primary = Color(0xFF0E7C3A),
    onPrimary = Color.White,
    secondary = Color(0xFFFCD116),
    background = Color(0xFFF7F7F2),
    surface = Color.White,
    error = Red,
)

// Textes plus grands que la normale : lecture rapide, à une main, à l'arrêt.
private val Type = Typography(
    titleLarge = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 18.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
