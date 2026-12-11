package com.gnakrylive.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Bleu nuit des en-têtes et des boutons principaux. */
val Navy = Color(0xFF0E2238)
val NavySoft = Color(0xFF1B3553)

/** Couleurs des trois thèmes de l'appli (tuiles, onglets, repères). */
val TrafficRed = Color(0xFFD32F2F)
val PowerGreen = Color(0xFF22853A)
val NetworkBlue = Color(0xFF1E6FD9)

/** États (lisibles en plein soleil, contrastes ≥ 4,5:1 sur blanc pour le texte). */
val Green = Color(0xFF2E7D32)
val Orange = Color(0xFFEF8A00)
val Red = Color(0xFFD32F2F)
val Grey = Color(0xFF8A94A3)

val Page = Color(0xFFF4F6F8)
val Line = Color(0xFFE3E7EC)
val Ink = Color(0xFF14202E)
val InkSoft = Color(0xFF5A6675)

private val Colors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    secondary = PowerGreen,
    onSecondary = Color.White,
    tertiary = NetworkBlue,
    background = Page,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF0F3),
    onSurfaceVariant = InkSoft,
    outline = Line,
    outlineVariant = Line,
    error = Red,
)

// Textes plus grands que la normale : lecture rapide, à une main, à l'arrêt.
private val Type = Typography(
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Black),
    titleLarge = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, typography = Type, content = content)
}
