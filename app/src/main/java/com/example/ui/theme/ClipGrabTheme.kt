package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// Emerald Minimal OLED Palette (Design #2 — الزمردي)
object EmeraldColors {
    val Background = Color(0xFF0E1412)
    val SurfaceCard = Color(0xFF151E1B)
    val SurfaceElevated = Color(0xFF1B2723)
    val SurfaceSheet = Color(0xFF18231F)
    val SurfaceChipIdle = Color(0xFF1F2C27)
    val OutlineSoft = Color(0xFF283A33)
    val OutlineStrong = Color(0xFF395248)

    val MintPrimary = Color(0xFF38E29D)
    val OnMint = Color(0xFF052316)
    val MintSoftContainer = Color(0xFF143C2E)
    val MintSoftText = Color(0xFFA4F5D1)
    val ActionCreamPill = Color(0xFFE7F5EE)
    val OnActionCreamPill = Color(0xFF0A1A13)

    val TextPrimary = Color(0xFFF0F6F3)
    val TextSecondary = Color(0xFF9BB4A9)
    val TextTertiary = Color(0xFF6B857A)

    val Success = Color(0xFF38E29D)
    val Warning = Color(0xFFF2C14E)
    val Danger = Color(0xFFFF6B70)
    val TrackInactive = Color(0xFF263630)
}

val IbmPlexArabicFamily = FontFamily(
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Normal),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Medium),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.SemiBold),
    Font(R.font.ibm_plex_sans_arabic, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

private val EmeraldDarkColorScheme = darkColorScheme(
    primary = EmeraldColors.MintPrimary,
    onPrimary = EmeraldColors.OnMint,
    primaryContainer = EmeraldColors.MintSoftContainer,
    onPrimaryContainer = EmeraldColors.MintSoftText,
    secondary = EmeraldColors.ActionCreamPill,
    onSecondary = EmeraldColors.OnActionCreamPill,
    secondaryContainer = EmeraldColors.SurfaceElevated,
    onSecondaryContainer = EmeraldColors.TextPrimary,
    background = EmeraldColors.Background,
    onBackground = EmeraldColors.TextPrimary,
    surface = EmeraldColors.SurfaceCard,
    onSurface = EmeraldColors.TextPrimary,
    surfaceVariant = EmeraldColors.SurfaceElevated,
    onSurfaceVariant = EmeraldColors.TextSecondary,
    outline = EmeraldColors.OutlineStrong,
    outlineVariant = EmeraldColors.OutlineSoft,
    error = EmeraldColors.Danger,
    onError = Color(0xFF320508)
)

val ClipGrabTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    titleLarge = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = IbmPlexArabicFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val ClipGrabShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun ClipGrabTheme(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = EmeraldDarkColorScheme,
            typography = ClipGrabTypography,
            shapes = ClipGrabShapes,
            content = content
        )
    }
}
