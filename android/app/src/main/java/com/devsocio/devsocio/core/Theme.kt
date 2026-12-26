package com.devsocio.devsocio.core

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * DevSocio "Paper & Ink" design system - mirrors the web tailwind tokens
 * (tailwind.config.js): warm paper #F7F5F0, white surfaces, ink #161513,
 * hairline borders #E4DFD5, electric cobalt #2743F0, tangerine #FF5A2B.
 */
object Paper {
    val Bg = Color(0xFFF7F5F0)
    val Surface = Color(0xFFFFFFFF)
    val Surface2 = Color(0xFFF1EEE7)
    val Surface3 = Color(0xFFE9E4DA)
    val Border = Color(0xFFE4DFD5)
    val BorderLight = Color(0xFFEFEBE3)

    val Ink = Color(0xFF161513)
    val InkSoft = Color(0xFF3B3833)
    val Muted = Color(0xFF6B675F)

    val Cobalt = Color(0xFF2743F0)
    val CobaltSoft = Color(0xFF4E66F7)
    val CobaltDark = Color(0xFF1C33C7)
    val CobaltTint = Color(0xFFEDF0FE)
    val Tangerine = Color(0xFFFF5A2B)
    val TangerineTint = Color(0xFFFFF0EA)
    val TangerineDark = Color(0xFFD9410F)

    val Success = Color(0xFF0B7A45)
    val SuccessTint = Color(0xFFE6F4EC)
    val Warning = Color(0xFFB45309)
    val WarningTint = Color(0xFFFDF3E2)
    val Danger = Color(0xFFC8322B)
    val DangerTint = Color(0xFFFDECEA)
    val Info = Color(0xFF1A5FC4)
    val InfoTint = Color(0xFFEAF1FC)

    // Dark ("night desk") palette - used when the system is in dark mode or
    // the user picked the dark appearance in Settings.
    val DarkBg = Color(0xFF12110F)
    val DarkSurface = Color(0xFF1C1A17)
    val DarkSurface2 = Color(0xFF26231F)
    val DarkSurface3 = Color(0xFF322E28)
    val DarkBorder = Color(0xFF38342D)
    val DarkInk = Color(0xFFF4F1EA)
    val DarkMuted = Color(0xFFA8A296)
    val DarkCobalt = Color(0xFF6D82FF)
    val DarkTangerine = Color(0xFFFF7A52)
}

val DisplayFont: FontFamily = FontFamily.Serif
val BodyFont: FontFamily = FontFamily.SansSerif
val MonoFont: FontFamily = FontFamily.Monospace

private val LightColors = lightColorScheme(
    primary = Paper.Cobalt,
    onPrimary = Color.White,
    primaryContainer = Paper.CobaltTint,
    onPrimaryContainer = Paper.CobaltDark,
    secondary = Paper.Tangerine,
    onSecondary = Color.White,
    secondaryContainer = Paper.TangerineTint,
    onSecondaryContainer = Paper.TangerineDark,
    tertiary = Paper.Success,
    onTertiary = Color.White,
    background = Paper.Bg,
    onBackground = Paper.Ink,
    surface = Paper.Surface,
    onSurface = Paper.Ink,
    surfaceVariant = Paper.Surface2,
    onSurfaceVariant = Paper.Muted,
    surfaceContainer = Paper.Surface,
    surfaceContainerHigh = Paper.Surface2,
    surfaceContainerLow = Paper.Bg,
    outline = Paper.Border,
    outlineVariant = Paper.BorderLight,
    error = Paper.Danger,
    onError = Color.White,
    errorContainer = Paper.DangerTint,
    onErrorContainer = Paper.Danger,
    scrim = Color(0x99000000),
)

private val DarkColors = darkColorScheme(
    primary = Paper.DarkCobalt,
    onPrimary = Color(0xFF0B1233),
    primaryContainer = Color(0xFF1E2A66),
    onPrimaryContainer = Color(0xFFDCE2FF),
    secondary = Paper.DarkTangerine,
    onSecondary = Color(0xFF3A1204),
    secondaryContainer = Color(0xFF4A1C0B),
    onSecondaryContainer = Color(0xFFFFD9CC),
    tertiary = Color(0xFF63C995),
    background = Paper.DarkBg,
    onBackground = Paper.DarkInk,
    surface = Paper.DarkSurface,
    onSurface = Paper.DarkInk,
    surfaceVariant = Paper.DarkSurface2,
    onSurfaceVariant = Paper.DarkMuted,
    surfaceContainer = Paper.DarkSurface,
    surfaceContainerHigh = Paper.DarkSurface2,
    surfaceContainerLow = Paper.DarkBg,
    outline = Paper.DarkBorder,
    outlineVariant = Color(0xFF2B2823),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF3B0905),
    errorContainer = Color(0xFF5C1712),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp),
    displayMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 38.sp, letterSpacing = (-0.5).sp),
    headlineLarge = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.Bold, fontSize = 25.sp, lineHeight = 30.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = DisplayFont, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = BodyFont, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.3.sp),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

data class PaperColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val ink: Color,
    val inkSoft: Color,
    val muted: Color,
    val cobalt: Color,
    val cobaltSoft: Color,
    val cobaltTint: Color,
    val tangerine: Color,
    val tangerineTint: Color,
    val success: Color,
    val successTint: Color,
    val warning: Color,
    val warningTint: Color,
    val danger: Color,
    val dangerTint: Color,
)

val LightPaperColors = PaperColors(
    bg = Paper.Bg, surface = Paper.Surface, surface2 = Paper.Surface2, surface3 = Paper.Surface3,
    border = Paper.Border, ink = Paper.Ink, inkSoft = Paper.InkSoft, muted = Paper.Muted,
    cobalt = Paper.Cobalt, cobaltSoft = Paper.CobaltSoft, cobaltTint = Paper.CobaltTint,
    tangerine = Paper.Tangerine, tangerineTint = Paper.TangerineTint,
    success = Paper.Success, successTint = Paper.SuccessTint,
    warning = Paper.Warning, warningTint = Paper.WarningTint,
    danger = Paper.Danger, dangerTint = Paper.DangerTint,
)

val DarkPaperColors = PaperColors(
    bg = Paper.DarkBg, surface = Paper.DarkSurface, surface2 = Paper.DarkSurface2, surface3 = Paper.DarkSurface3,
    border = Paper.DarkBorder, ink = Paper.DarkInk, inkSoft = Color(0xFFD7D1C6), muted = Paper.DarkMuted,
    cobalt = Paper.DarkCobalt, cobaltSoft = Color(0xFF8C9DFF), cobaltTint = Color(0xFF1E2A66),
    tangerine = Paper.DarkTangerine, tangerineTint = Color(0xFF4A1C0B),
    success = Color(0xFF63C995), successTint = Color(0xFF123524),
    warning = Color(0xFFF2B15C), warningTint = Color(0xFF3E2A0C),
    danger = Color(0xFFFF8A80), dangerTint = Color(0xFF4A1410),
)

val LocalPaperColors = androidx.compose.runtime.staticCompositionLocalOf { LightPaperColors }

@Composable
fun paperColors(): PaperColors = LocalPaperColors.current

@Composable
fun DevSocioTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPaperColors provides if (darkTheme) DarkPaperColors else LightPaperColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
