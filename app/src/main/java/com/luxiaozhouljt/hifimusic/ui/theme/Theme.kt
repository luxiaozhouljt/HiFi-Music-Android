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

/**
 * KIP Carbon & Acid-Lime design system:
 * Matte carbon black canvas (#0B0C0D), subtle olive-lime top ambient radiance,
 * clean neutral charcoal surfaces (#15171A), hairline borders, crisp white typography,
 * and bold electric Acid-Lime (#D8F86A) primary accents with high-contrast black foregrounds.
 */
object VinylColors {
    val ObsidianBg = Color(0xFF0B0C0D)
    val SlateCard = Color(0xFF15171A)
    val GlassCard = Color(0xF5111316)
    val ElevatedCard = Color(0xFF1D2024)
    val SurfaceHighlight = Color(0xFF282C32)
    val HairlineBorder = Color(0x1CFFFFFF)
    val SubtleDivider = Color(0x12FFFFFF)

    // Signature KIP Electric Acid-Lime palette
    val AcidLime = Color(0xFFD8F86A)
    val OnAcidLime = Color(0xFF0B0C0D)
    val KipOliveGlow = Color(0xFF3E4C1A)

    // Semantic aliases preserved across screens/sheets
    val AmberGold = AcidLime
    val ChampagneGold = Color(0xFFE7FC9C)
    val WarmCopper = Color(0xFFB7E84A)
    val AmberContainer = Color(0x24D8F86A)
    val IndigoDeep = Color(0xFF4D6319)
    val CyanSpark = Color(0xFFD8F86A)
    val VioletBright = AcidLime

    val MistText = Color(0xFFFFFFFF)
    val MutedSlateText = Color(0xFF8F959E)
    val DimText = Color(0xFF5D636D)

    val HiResGold = AcidLime
    val LosslessEmerald = Color(0xFF4ADE80)
    val OnlineGreen = Color(0xFF4ADE80)
    val ErrorCrimson = Color(0xFFF4607A)
    val ErrorContainer = Color(0xFF2C141A)

    val GlassBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x28FFFFFF),
            Color(0x0AFFFFFF)
        )
    )

    val AccentGradient = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFFD8F86A),
            Color(0xFFE9FD9D)
        )
    )

    val PlayOrbGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFFDDF976),
            Color(0xFFC8EC50)
        )
    )
}

private val KipDarkColorScheme = darkColorScheme(
    primary = VinylColors.AcidLime,
    onPrimary = VinylColors.OnAcidLime,
    primaryContainer = Color(0xFF2A3314),
    onPrimaryContainer = VinylColors.ChampagneGold,
    secondary = Color(0xFFFFFFFF),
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
    onErrorContainer = Color(0xFFFFB4C2)
)

private val KipTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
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
        colorScheme = KipDarkColorScheme,
        typography = KipTypography,
        content = content
    )
}
