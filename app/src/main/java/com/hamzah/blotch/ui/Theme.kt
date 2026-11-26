package com.hamzah.blotch.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hamzah.blotch.R

val Paper = Color(0xFFFFF8EF)
val Ink = Color(0xFF211B33)
val InkSoft = Color(0xFF5E5870)
val Coral = Color(0xFFFF6B6B)
val CoralDark = Color(0xFFC73E54)
val Teal = Color(0xFF2AC4AE)
val TealDark = Color(0xFF087F73)
val Yellow = Color(0xFFFFD166)
val Blue = Color(0xFF3D7BFF)
val Purple = Color(0xFF8F6BFF)
val Mint = Color(0xFFC8F4E9)
val Peach = Color(0xFFFFC7A8)
val Rose = Color(0xFFFFB3C7)

val AvatarColors = listOf(Coral, Teal, Yellow, Blue, Purple, Peach, Mint, Rose)

val Tajawal = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.SemiBold),
    Font(R.font.tajawal_bold, FontWeight.Bold),
    Font(R.font.tajawal_extrabold, FontWeight.ExtraBold),
    Font(R.font.tajawal_black, FontWeight.Black)
)

private val BlotchColors = lightColorScheme(
    primary = CoralDark,
    onPrimary = Color.White,
    primaryContainer = Peach,
    onPrimaryContainer = Ink,
    secondary = TealDark,
    onSecondary = Color.White,
    secondaryContainer = Mint,
    onSecondaryContainer = Ink,
    tertiary = TealDark,
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF2EADF),
    onSurfaceVariant = InkSoft,
    outline = InkSoft,
    error = CoralDark,
    onError = Color.White
)

private fun tajawal(
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double = 0.0
) = TextStyle(
    fontFamily = Tajawal,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

private val BlotchTypography = Typography(
    displayLarge = tajawal(FontWeight.Black, 58, 64, -1.6),
    displayMedium = tajawal(FontWeight.Black, 42, 48, -1.0),
    displaySmall = tajawal(FontWeight.ExtraBold, 34, 40, -0.5),
    headlineLarge = tajawal(FontWeight.ExtraBold, 30, 37),
    headlineMedium = tajawal(FontWeight.ExtraBold, 24, 31),
    headlineSmall = tajawal(FontWeight.Bold, 21, 28),
    titleLarge = tajawal(FontWeight.Bold, 20, 27),
    titleMedium = tajawal(FontWeight.Bold, 16, 23),
    titleSmall = tajawal(FontWeight.Bold, 14, 20),
    bodyLarge = tajawal(FontWeight.Medium, 17, 25),
    bodyMedium = tajawal(FontWeight.Normal, 15, 23),
    bodySmall = tajawal(FontWeight.Normal, 13, 19),
    labelLarge = tajawal(FontWeight.Bold, 16, 21, 0.2),
    labelMedium = tajawal(FontWeight.SemiBold, 13, 18, 0.3),
    labelSmall = tajawal(FontWeight.Bold, 11, 16, 0.7)
)

private val BlotchShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun BlotchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlotchColors,
        typography = BlotchTypography,
        shapes = BlotchShapes,
        content = content
    )
}
