package com.luxiaozhouljt.hifimusic.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Dark canvas for controls, with separate ink for light song and library cards. */
object VinylColors {
    val Background = Color(0xFF202022)
    val Panel = Color(0xFF2C2B30)
    val Dock = Color(0xFF39383F)
    val ElevatedCard = Color(0xFF36353B)
    val SurfaceHighlight = Color(0xFF4C4953)
    val HairlineBorder = Color(0x38FFFFFF)
    val SubtleDivider = Color(0x1FFFFFFF)
    val Rose = Color(0xFFFE98D7)
    val Purple = Color(0xFF9747D5)
    val Orange = Color(0xFFFF8500)
    val Accent = Color(0xFFDFB5FF)
    val OnAccent = Color(0xFF29123E)
    val Glow = Color(0xFF604275)
    val DeepAccent = Color(0xFFF5D9FF)
    val AccentContainer = Color(0xFF4E3266)
    val AccentShadow = Color(0xFF9054C5)
    val Ink = Color(0xFFFCFBFF)
    val SecondaryInk = Color(0xFFC5C2CE)
    val DimText = Color(0xFFB5B2BD)
    val Tile = Color(0xFFFEFDFF)
    val TileInk = Color(0xFF201D26)
    val TileSecondary = Color(0xFF605C69)
    val TileAccent = Color(0xFF7131A4)
    val LosslessEmerald = Color(0xFF77E5B5)
    val OnlineGreen = LosslessEmerald
    val ErrorCrimson = Color(0xFFFFA7B4)
    val ErrorContainer = Color(0xFF572A38)
}

private val AppColors = darkColorScheme(
    primary = VinylColors.Accent,
    onPrimary = VinylColors.OnAccent,
    primaryContainer = VinylColors.AccentContainer,
    onPrimaryContainer = VinylColors.DeepAccent,
    secondary = VinylColors.Ink,
    onSecondary = VinylColors.Background,
    secondaryContainer = VinylColors.ElevatedCard,
    onSecondaryContainer = VinylColors.Ink,
    background = VinylColors.Background,
    onBackground = VinylColors.Ink,
    surface = VinylColors.Background,
    onSurface = VinylColors.Ink,
    surfaceVariant = VinylColors.Panel,
    onSurfaceVariant = VinylColors.SecondaryInk,
    surfaceContainerLowest = VinylColors.Background,
    surfaceContainerLow = VinylColors.Panel,
    surfaceContainer = VinylColors.Panel,
    surfaceContainerHigh = VinylColors.ElevatedCard,
    surfaceContainerHighest = VinylColors.SurfaceHighlight,
    outline = VinylColors.SecondaryInk,
    outlineVariant = VinylColors.SubtleDivider,
    error = VinylColors.ErrorCrimson,
    onError = VinylColors.OnAccent,
    errorContainer = VinylColors.ErrorContainer,
    onErrorContainer = VinylColors.ErrorCrimson
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.3).sp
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
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.15.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun VinylHiFiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        typography = AppTypography,
        content = content
    )
}
