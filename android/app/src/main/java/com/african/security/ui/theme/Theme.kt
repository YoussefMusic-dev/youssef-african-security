package com.african.security.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Navy = Color(0xFF0B1F3A)
val NavyDark = Color(0xFF071528)
val NavySoft = Color(0xFF16314F)
val Gold = Color(0xFFC9A227)
val GoldSoft = Color(0xFFE8D48A)
val GoldPale = Color(0xFFF7F0DA)
val OkGreen = Color(0xFF1E7B4F)
val WarnRed = Color(0xFFB3261E)
val PageBackground = Color(0xFFF1F4F8)
val Ink = Color(0xFF16202C)
val Muted = Color(0xFF5C6B7A)
val Border = Color(0xFFD5DCE5)
val CardWhite = Color(0xFFFFFFFF)

private val AsmsColors = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = NavySoft,
    onPrimaryContainer = Color.White,
    secondary = Gold,
    onSecondary = NavyDark,
    secondaryContainer = GoldPale,
    onSecondaryContainer = NavyDark,
    tertiary = OkGreen,
    onTertiary = Color.White,
    background = PageBackground,
    onBackground = Ink,
    surface = CardWhite,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF1F6),
    onSurfaceVariant = Muted,
    error = WarnRed,
    onError = Color.White,
    outline = Border
)

private val AsmsTypography = Typography(
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun AsmsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AsmsColors,
        typography = AsmsTypography,
        content = content
    )
}
