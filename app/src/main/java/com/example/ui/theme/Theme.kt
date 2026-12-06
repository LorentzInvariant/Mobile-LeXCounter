package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Warm Archival Editorial Palette matching Lexcount web tokens
object LexcountColors {
    val ParchmentBg = Color(0xFFFBF9F5)
    val AlabasterCard = Color(0xFFF7F4EC)
    val WarmSandSurface = Color(0xFFF3EFE6)
    val WarmSandHover = Color(0xFFEBE5D8)
    val HairlineBorder = Color(0xFFE5DEC9)
    val StrongBorder = Color(0xFFD6CEBE)
    val DashedBorder = Color(0xFFC7BFA8)
    val BarTrackBg = Color(0xFFEFECE3)

    val InkPrimary = Color(0xFF1C1917)
    val InkSecondary = Color(0xFF292524)
    val StoneMuted = Color(0xFF57534E)
    val StoneSubtle = Color(0xFF78716C)

    val TerracottaPrimary = Color(0xFF9A3412)
    val TerracottaDark = Color(0xFF78350F)
    val OxfordNavy = Color(0xFF1E3A8A)
    val ForestSuccess = Color(0xFF15803D)

    val AmberHighlightBg = Color(0xFFFEF3C7)
    val AmberHighlightText = Color(0xFF92400E)

    val ErrorBg = Color(0xFFFEF2F2)
    val ErrorBorder = Color(0xFFFECACA)
    val ErrorText = Color(0xFF991B1B)
    val ErrorIcon = Color(0xFFDC2626)
}

val FrauncesFontFamily = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal),
    Font(R.font.fraunces, FontWeight.Medium),
    Font(R.font.fraunces, FontWeight.SemiBold),
    Font(R.font.fraunces, FontWeight.Bold)
)

val SourceSerifFontFamily = FontFamily(
    Font(R.font.source_serif_4, FontWeight.Normal),
    Font(R.font.source_serif_4, FontWeight.Medium),
    Font(R.font.source_serif_4, FontWeight.SemiBold)
)

val PublicSansFontFamily = FontFamily(
    Font(R.font.public_sans, FontWeight.Normal),
    Font(R.font.public_sans, FontWeight.Medium),
    Font(R.font.public_sans, FontWeight.SemiBold),
    Font(R.font.public_sans, FontWeight.Bold)
)

val IbmPlexMonoFontFamily = FontFamily(
    Font(R.font.ibm_plex_mono, FontWeight.Normal),
    Font(R.font.ibm_plex_mono, FontWeight.Medium),
    Font(R.font.ibm_plex_mono, FontWeight.SemiBold)
)

private val ArchivalColorScheme = lightColorScheme(
    primary = LexcountColors.TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE7DE),
    onPrimaryContainer = LexcountColors.TerracottaDark,
    secondary = LexcountColors.OxfordNavy,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEAFE),
    onSecondaryContainer = LexcountColors.OxfordNavy,
    tertiary = LexcountColors.TerracottaDark,
    onTertiary = Color.White,
    background = LexcountColors.ParchmentBg,
    onBackground = LexcountColors.InkPrimary,
    surface = LexcountColors.ParchmentBg,
    onSurface = LexcountColors.InkPrimary,
    surfaceVariant = LexcountColors.AlabasterCard,
    onSurfaceVariant = LexcountColors.StoneMuted,
    outline = LexcountColors.StrongBorder,
    outlineVariant = LexcountColors.HairlineBorder,
    error = LexcountColors.ErrorIcon,
    onError = Color.White,
    errorContainer = LexcountColors.ErrorBg,
    onErrorContainer = LexcountColors.ErrorText
)

val LexcountTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 23.sp
    ),
    titleMedium = TextStyle(
        fontFamily = PublicSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = PublicSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = SourceSerifFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PublicSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PublicSansFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = PublicSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = IbmPlexMonoFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelSmall = TextStyle(
        fontFamily = IbmPlexMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun LexcountTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArchivalColorScheme,
        typography = LexcountTypography,
        content = content
    )
}
