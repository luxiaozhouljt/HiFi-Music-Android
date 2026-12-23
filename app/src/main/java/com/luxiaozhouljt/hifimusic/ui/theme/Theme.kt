package com.luxiaozhouljt.hifimusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VinylColors {
    val ObsidianBg = Color(0xFF08090D)
    val SlateCard = Color(0xFF12151E)
    val GlassCard = Color(0xE0151924)
    val ElevatedCard = Color(0xFF1A1F2C)
    val SurfaceHighlight = Color(0xFF23293A)
    val HairlineBorder = Color(0x16FFFFFF)
    val SubtleDivider = Color(0x12FFFFFF)

    val AmberGold = Color(0xFFE6B45A)
    val ChampagneGold = Color(0xFFF6D99A)
    val WarmCopper = Color(0xFFC28238)
    val AmberContainer = Color(0x28E6B45A)

    val MistText = Color(0xFFF5F6FA)
    val MutedSlateText = Color(0xFF939CAE)
    val DimText = Color(0xFF5F687B)

    val HiResGold = Color(0xFFE6B45A)
    val LosslessEmerald = Color(0xFF42C793)
    val OnlineGreen = Color(0xFF34D399)
    val ErrorCrimson = Color(0xFFE86475)
    val ErrorContainer = Color(0xFF2B141A)

    val GlassBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x22FFFFFF),
            Color(0x08FFFFFF)
        )
    )
}

private val XingXianDarkColorScheme = darkColorScheme(
    primary = VinylColors.AmberGold,
    onPrimary = VinylColors.ObsidianBg,
    primaryContainer = Color(0xFF2C2314),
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
    outlineVariant = VinylColors.SubtleDivider,
    error = VinylColors.ErrorCrimson,
    onError = VinylColors.MistText,
    errorContainer = VinylColors.ErrorContainer,
    onErrorContainer = Color(0xFFFFB4BE)
)

private val XingXianTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp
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
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.3.sp
    )
)

@Composable
fun VinylHiFiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XingXianDarkColorScheme,
        typography = XingXianTypography,
        content = content
    )
}
