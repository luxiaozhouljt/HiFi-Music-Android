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
    val ObsidianBg = Color(0xFF07090E)
    val SlateCard = Color(0xFF10141F)
    val GlassCard = Color(0xCC131826)
    val ElevatedCard = Color(0xFF181F2F)
    val SurfaceHighlight = Color(0xFF212A3E)
    val HairlineBorder = Color(0xFF263046)
    val GlassRimLight = Color(0x38F6D286)

    val AmberGold = Color(0xFFE5A93B)
    val ChampagneGold = Color(0xFFF6D286)
    val WarmCopper = Color(0xFFC57B2E)
    val AmberContainer = Color(0xFF2F2310)

    val MistText = Color(0xFFF4F6FA)
    val MutedSlateText = Color(0xFF9BA5B8)
    val DimText = Color(0xFF677288)

    val HiResGold = Color(0xFFE5A93B)
    val LosslessEmerald = Color(0xFF39C992)
    val OnlineGreen = Color(0xFF34D399)
    val ErrorCrimson = Color(0xFFE55D71)
    val ErrorContainer = Color(0xFF2D131A)

    val GlassBorderBrush = Brush.linearGradient(
        colors = listOf(
            Color(0x40F6D286),
            Color(0x18FFFFFF),
            Color(0x0DFFFFFF)
        )
    )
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
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp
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
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.35.sp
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
