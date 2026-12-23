package com.luxiaozhouljt.hifimusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VinylColors {
    val ObsidianBg = Color(0xFF090B10)
    val SlateCard = Color(0xFF11151F)
    val ElevatedCard = Color(0xFF171D2B)
    val SurfaceHighlight = Color(0xFF1E2638)
    val HairlineBorder = Color(0xFF232B3D)

    val AmberGold = Color(0xFFE5A93B)
    val ChampagneGold = Color(0xFFF3C86F)
    val AmberContainer = Color(0xFF2D2312)

    val MistText = Color(0xFFF2F4F8)
    val MutedSlateText = Color(0xFF9AA4B5)
    val DimText = Color(0xFF677185)

    val HiResGold = Color(0xFFE5A93B)
    val LosslessEmerald = Color(0xFF3CC28E)
    val ErrorCrimson = Color(0xFFE05D6F)
    val ErrorContainer = Color(0xFF2C141A)
}

private val VinylDarkColorScheme = darkColorScheme(
    primary = VinylColors.AmberGold,
    onPrimary = VinylColors.ObsidianBg,
    primaryContainer = VinylColors.AmberContainer,
    onPrimaryContainer = VinylColors.ChampagneGold,
    secondary = VinylColors.ChampagneGold,
    onSecondary = VinylColors.ObsidianBg,
    secondaryContainer = VinylColors.ElevatedCard,
    onSecondaryContainer = VinylColors.MistText,
    background = VinylColors.ObsidianBg,
    onBackground = VinylColors.MistText,
    surface = VinylColors.ObsidianBg,
    onSurface = VinylColors.MistText,
    surfaceVariant = VinylColors.SlateCard,
    onSurfaceVariant = VinylColors.MutedSlateText,
    surfaceContainerLowest = VinylColors.ObsidianBg,
    surfaceContainerLow = VinylColors.SlateCard,
    surfaceContainer = VinylColors.SlateCard,
    surfaceContainerHigh = VinylColors.ElevatedCard,
    surfaceContainerHighest = VinylColors.SurfaceHighlight,
    outline = VinylColors.HairlineBorder,
    outlineVariant = VinylColors.HairlineBorder,
    error = VinylColors.ErrorCrimson,
    onError = VinylColors.MistText,
    errorContainer = VinylColors.ErrorContainer,
    onErrorContainer = Color(0xFFFFB4BE)
)

private val VinylTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun VinylHiFiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VinylDarkColorScheme,
        typography = VinylTypography,
        content = content
    )
}
