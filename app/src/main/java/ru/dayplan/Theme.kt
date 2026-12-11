package ru.dayplan

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = darkColorScheme(
    primary = Color(0xFFFF696A),
    onPrimary = Color(0xFF210708),
    primaryContainer = Color(0xFF562829),
    onPrimaryContainer = Color(0xFFFFDAD8),
    secondary = Color(0xFFF2ACA9),
    onSecondary = Color(0xFF411B1C),
    secondaryContainer = Color(0xFF432B2E),
    onSecondaryContainer = Color(0xFFFFDAD8),
    background = Color(0xFF090A0D),
    onBackground = Color(0xFFF7F7F9),
    surface = Color(0xFF090A0D),
    onSurface = Color(0xFFF7F7F9),
    surfaceVariant = Color(0xFF25262D),
    onSurfaceVariant = Color(0xFFA8A9B2),
    surfaceDim = Color(0xFF090A0D),
    surfaceBright = Color(0xFF383940),
    surfaceContainerLowest = Color(0xFF08090B),
    surfaceContainerLow = Color(0xFF131418),
    surfaceContainer = Color(0xFF1A1B20),
    surfaceContainerHigh = Color(0xFF23242A),
    surfaceContainerHighest = Color(0xFF303138),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF81828B),
    outlineVariant = Color(0xFF36373D),
    error = Color(0xFFFF776E),
)

private val Day = lightColorScheme(
    primary = Color(0xFFC12730),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0DF),
    onPrimaryContainer = Color(0xFF7D171A),
    secondary = Color(0xFF934445),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5E4),
    onSecondaryContainer = Color(0xFF652B2C),
    background = Color(0xFFF8F8FA),
    onBackground = Color(0xFF181820),
    surface = Color(0xFFF8F8FA),
    onSurface = Color(0xFF181820),
    surfaceVariant = Color(0xFFECECF0),
    onSurfaceVariant = Color(0xFF646570),
    surfaceDim = Color(0xFFE4E4EA),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF1F1F5),
    surfaceContainerHighest = Color(0xFFE7E7ED),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF787983),
    outlineVariant = Color(0xFFDADBE1),
    error = Color(0xFFBC2428),
)

@OptIn(ExperimentalTextApi::class)
private fun onest(weight: FontWeight) = Font(
    resId = R.font.onest,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

private val font = FontFamily(
    onest(FontWeight.Normal),
    onest(FontWeight.Medium),
    onest(FontWeight.SemiBold),
    onest(FontWeight.Bold),
)

private fun style(size: Int, leading: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = font,
    fontSize = size.sp,
    lineHeight = leading.sp,
    fontWeight = weight,
    letterSpacing = tracking.sp,
)

private val type = Typography(
    displayLarge = style(52, 59, FontWeight.Bold, -1.7),
    displayMedium = style(46, 52, FontWeight.Bold, -1.5),
    displaySmall = style(38, 44, FontWeight.SemiBold, -1.3),
    headlineLarge = style(34, 41, FontWeight.SemiBold, -1.05),
    headlineMedium = style(29, 35, FontWeight.SemiBold, -0.9),
    headlineSmall = style(24, 30, FontWeight.SemiBold, -0.6),
    titleLarge = style(21, 27, FontWeight.SemiBold, -0.5),
    titleMedium = style(17, 22, FontWeight.SemiBold, -0.3),
    titleSmall = style(15, 20, FontWeight.Medium, -0.15),
    bodyLarge = style(17, 24, FontWeight.Normal, -0.1),
    bodyMedium = style(15, 21, FontWeight.Normal, -0.05),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(15, 19, FontWeight.Medium, -0.1),
    labelMedium = style(13, 17, FontWeight.Medium, 0.1),
    labelSmall = style(11, 15, FontWeight.Medium, 0.2),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(15.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(25.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun DayPlanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Night else Day,
        typography = type,
        shapes = shapes,
        content = content,
    )
}
