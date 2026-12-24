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
 * Midnight Echo design system — velvet midnight indigo canvas, translucent navy glass
 * surfaces with hairline twilight borders, and luminous electric violet -> cyan starlight accents.
 */
object VinylColors {
    val ObsidianBg = Color(0xFF0B0D18)
    val SlateCard = Color(0xFF131728)
    val GlassCard = Color(0xE8161B30)
    val ElevatedCard = Color(0xFF1B2138)
    val SurfaceHighlight = Color(0xFF242B47)
    val HairlineBorder = Color(0x248EA4FF)
    val SubtleDivider = Color(0x168EA4FF)

    // Midnight Echo signature luminous violet & starlight cyan accents
    val AmberGold = Color(0xFF8B5CF6)       // Primary Electric Violet
    val ChampagneGold = Color(0xFFC4B5FD)   // Soft Lavender-Violet Highlight
    val WarmCopper = Color(0xFF38BDF8)      // Starlight Cyan Spark
    val AmberContainer = Color(0x2E8B5CF6)  // Soft Translucent Violet Fill
    val IndigoDeep = Color(0xFF4F46E5)
    val CyanSpark = Color(0xFF38BDF8)
    val VioletBright = Color(0xFFA855F7)

    val MistText = Color(0xFFF4F6FF)
    val MutedSlateText = Color(0xFF8E97B8)
    val DimText = Color(0xFF5A6384)

    val HiResGold = Color(0xFFA78BFA)
    val LosslessEmerald = Color(0xFF34D399)
    val OnlineGreen = Color(0xFF34D399)
    val ErrorCrimson = Color(0xFFF4607A)
    val ErrorContainer = Color(0xFF2C1422)

    val GlassBorderBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0x389CB0FF),
            Color(0x0D9CB0FF)
        )
    )

    val AccentGradient = Brush.horizontalGradient(
        colors = listOf(
            Color(0xFFA855F7),
            Color(0xFF6366F1),
            Color(0xFF38BDF8)
        )
    )

    val PlayOrbGradient = Brush.linearGradient(
        colors = listOf(
            Color(0xFF7C3AED),
            Color(0xFF4F46E5),
            Color(0xFF2563EB)
        )
    )
}

private val MidnightEchoColorScheme = darkColorScheme(
    primary = VinylColors.AmberGold,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF271F48),
    onPrimaryContainer = VinylColors.ChampagneGold,
    secondary = VinylColors.CyanSpark,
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

private val MidnightEchoTypography = Typography(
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
        fontSize = 10.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    )
)

@Composable
fun VinylHiFiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MidnightEchoColorScheme,
        typography = MidnightEchoTypography,
        content = content
    )
}
