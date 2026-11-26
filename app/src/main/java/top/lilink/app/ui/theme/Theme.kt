package top.lilink.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import top.lilink.app.R

enum class AppFont(val preferenceValue: String, val label: String) {
    MapleMono("maple_mono", "Maple Mono"),
    Classic("classic", "Classic");

    val previewFamily: FontFamily
        get() = when (this) {
            MapleMono -> MapleMonoFamily
            Classic -> FontFamily.SansSerif
        }

    val codeFamily: FontFamily
        get() = when (this) {
            MapleMono -> MapleMonoFamily
            Classic -> FontFamily.Monospace
        }

    companion object {
        fun fromPreference(value: String?): AppFont =
            entries.firstOrNull { it.preferenceValue == value } ?: MapleMono
    }
}

val LocalAppFont = staticCompositionLocalOf { AppFont.MapleMono }

// Static Maple Mono NL CN 7.9 supports Chinese text and works on API 23.
private val MapleMonoFamily = FontFamily(Font(R.font.maple_mono_cn_regular))

/**
 * Brand tokens mirrored from the web design system (`apps/web/src/styles/tokens.css`).
 * Keep this file in sync with the token table in docs/plans §4.1.
 */
object LiLinkColors {
    val Canvas = Color(0xFFFAF8F5)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF2EEE8)
    val SurfaceTinted = Color(0xFFF7F6EF)
    val Ink = Color(0xFF1A1210)
    val InkSecondary = Color(0xFF6B5B50)
    val InkMuted = Color(0xFF9C8C80)
    val OnBrand = Color(0xFFFFF7EE)

    val Brand = Color(0xFF8B3A4A)
    val BrandHover = Color(0xFFA04858)
    val BrandSoft = Color(0xFFF5DDE3)
    val BrandTint = Color(0xFFFBE9EE)
    val BrandInk = Color(0xFF5D2330)

    val Accent = Color(0xFFC8756A)
    val AccentSoft = Color(0xFFFCEAE6)
    val AccentInk = Color(0xFF8B3A32)

    /** Warm coral used for avatars and match surfaces on the web. */
    val Coral = Color(0xFFE57A6B)
    val CoralSoft = Color(0xFFFBE5DF)

    val Gold = Color(0xFFC9A86A)
    val GoldSoft = Color(0xFFF3EADA)
    val GoldStroke = Color(0xFFC8A36B)
    val GoldInk = Color(0xFF742C41)

    val Danger = Color(0xFFB8423A)
    val DangerSoft = Color(0xFFFBE1DE)
    val Success = Color(0xFF2A7D62)
    val SuccessSoft = Color(0xFFD8ECE3)
    val Warning = Color(0xFFB6802A)
    val WarningSoft = Color(0xFFF6E6C4)

    /** 10% ink, matches `--border` (1A2C1810). */
    val Border = Color(0x1A2C1810)
}

private val LiLinkColorScheme = lightColorScheme(
    primary = LiLinkColors.Brand,
    onPrimary = LiLinkColors.OnBrand,
    primaryContainer = LiLinkColors.BrandSoft,
    onPrimaryContainer = LiLinkColors.BrandInk,
    secondary = LiLinkColors.Accent,
    onSecondary = LiLinkColors.OnBrand,
    secondaryContainer = LiLinkColors.AccentSoft,
    onSecondaryContainer = LiLinkColors.AccentInk,
    tertiary = LiLinkColors.Gold,
    onTertiary = LiLinkColors.Ink,
    background = LiLinkColors.Canvas,
    onBackground = LiLinkColors.Ink,
    surface = LiLinkColors.Surface,
    onSurface = LiLinkColors.Ink,
    surfaceVariant = LiLinkColors.SurfaceMuted,
    onSurfaceVariant = LiLinkColors.InkSecondary,
    outline = LiLinkColors.Border,
    outlineVariant = LiLinkColors.Border,
    error = LiLinkColors.Danger,
    onError = Color.White,
    errorContainer = LiLinkColors.DangerSoft,
    onErrorContainer = LiLinkColors.Danger,
)

private val ClassicTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 34.sp,
        lineHeight = 42.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 26.sp,
        lineHeight = 34.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 28.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 16.sp,
        lineHeight = 26.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 22.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
)

private fun TextStyle.withMapleMono() = copy(fontFamily = MapleMonoFamily)

private val MapleMonoTypography = ClassicTypography.run {
    copy(
        displayLarge = displayLarge.withMapleMono(),
        displayMedium = displayMedium.withMapleMono(),
        displaySmall = displaySmall.withMapleMono(),
        headlineLarge = headlineLarge.withMapleMono(),
        headlineMedium = headlineMedium.withMapleMono(),
        headlineSmall = headlineSmall.withMapleMono(),
        titleLarge = titleLarge.withMapleMono(),
        titleMedium = titleMedium.withMapleMono(),
        titleSmall = titleSmall.withMapleMono(),
        bodyLarge = bodyLarge.withMapleMono(),
        bodyMedium = bodyMedium.withMapleMono(),
        bodySmall = bodySmall.withMapleMono(),
        labelLarge = labelLarge.withMapleMono(),
        labelMedium = labelMedium.withMapleMono(),
        labelSmall = labelSmall.withMapleMono(),
    )
}

@Composable
fun LiLinkTheme(font: AppFont, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAppFont provides font) {
        MaterialTheme(
            colorScheme = LiLinkColorScheme,
            typography = if (font == AppFont.Classic) ClassicTypography else MapleMonoTypography,
            content = content,
        )
    }
}
