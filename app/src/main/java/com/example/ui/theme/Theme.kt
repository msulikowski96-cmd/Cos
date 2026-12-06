package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val RajdhaniFont = FontFamily(
    Font(R.font.rajdhani, FontWeight.SemiBold),
    Font(R.font.rajdhani, FontWeight.Bold)
)

val BarlowCondensedFont = FontFamily(
    Font(R.font.barlow_condensed, FontWeight.SemiBold),
    Font(R.font.barlow_condensed, FontWeight.Bold)
)

val InterFont = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

@Immutable
data class NexusExtendedColors(
    val gold: Color = Color(0xFFC8AA6E),
    val goldBright: Color = Color(0xFFF0D79E),
    val blueSide: Color = Color(0xFF38BDF8),
    val blueSideBg: Color = Color(0x1E38BDF8),
    val redSide: Color = Color(0xFFE84057),
    val redSideBg: Color = Color(0x1EE84057),
    val win: Color = Color(0xFF22C55E),
    val winBg: Color = Color(0x1E22C55E),
    val loss: Color = Color(0xFFEF4444),
    val lossBg: Color = Color(0x1EEF4444),
    val warning: Color = Color(0xFFF59E0B),
    val warningBg: Color = Color(0x1EF59E0B),
    val cardBorder: Color = Color(0xFF23304A),
    val cardElevated: Color = Color(0xFF131B2E),
    val bgTop: Color = Color(0xFF070A12),
    val bgBottom: Color = Color(0xFF0C1221)
)

val LocalNexusColors = staticCompositionLocalOf { NexusExtendedColors() }

private val NexusDarkColorScheme = darkColorScheme(
    primary = Color(0xFFC8AA6E),
    onPrimary = Color(0xFF171206),
    primaryContainer = Color(0xFF2C2312),
    onPrimaryContainer = Color(0xFFF5DFAF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF051B29),
    secondaryContainer = Color(0xFF102A3E),
    onSecondaryContainer = Color(0xFFBAE6FD),
    tertiary = Color(0xFFE84057),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFF38131D),
    onTertiaryContainer = Color(0xFFFFD9DF),
    background = Color(0xFF070A12),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0D1322),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF141D31),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLow = Color(0xFF0A0F1B),
    surfaceContainer = Color(0xFF101729),
    surfaceContainerHigh = Color(0xFF172136),
    surfaceContainerHighest = Color(0xFF1E2A44),
    outline = Color(0xFF2A3854),
    outlineVariant = Color(0xFF1D273D),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private val NexusTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = BarlowCondensedFont,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.5.sp
    ),
    displaySmall = TextStyle(
        fontFamily = RajdhaniFont,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.4.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = RajdhaniFont,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = RajdhaniFont,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    ),
    labelSmall = TextStyle(
        fontFamily = InterFont,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 12.sp
    )
)

private val NexusShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NexusDraftTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNexusColors provides NexusExtendedColors()) {
        MaterialTheme(
            colorScheme = NexusDarkColorScheme,
            typography = NexusTypography,
            shapes = NexusShapes,
            content = content
        )
    }
}
