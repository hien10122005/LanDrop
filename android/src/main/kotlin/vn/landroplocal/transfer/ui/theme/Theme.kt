package vn.landroplocal.transfer.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import vn.landroplocal.transfer.R

@OptIn(ExperimentalTextApi::class)
object LanFonts {
    val Display: FontFamily = FontFamily(
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400))
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(FontVariation.weight(500))
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600))
        ),
        Font(
            resId = R.font.plus_jakarta_sans,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(FontVariation.weight(700))
        )
    )

    val Mono: FontFamily = FontFamily(
        Font(
            resId = R.font.jetbrains_mono,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(FontVariation.weight(400))
        ),
        Font(
            resId = R.font.jetbrains_mono,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(FontVariation.weight(600))
        )
    )
}

@Immutable
data class LanPalette(
    val heroStart: Color,
    val heroEnd: Color,
    val onHero: Color,
    val heroSoftOverlay: Color,
    val skyAccent: Color,
    val onSkyAccent: Color,
    val skySoft: Color,
    val onSkySoft: Color,
    val amberAccent: Color,
    val onAmberAccent: Color,
    val amberSoft: Color,
    val onAmberSoft: Color,
    val emeraldOk: Color,
    val emeraldSoft: Color,
    val onEmeraldSoft: Color,
    val cardBorder: Color,
    val cardShadow: Color,
    val snackbarBg: Color,
    val snackbarInk: Color,
    val snackbarAction: Color,
    val isDark: Boolean
) {
    val heroBrush: Brush
        get() = Brush.linearGradient(colors = listOf(heroStart, heroEnd))
}

private val LightBrandPalette = LanPalette(
    heroStart = Color(0xFF6342FF),
    heroEnd = Color(0xFF8360FF),
    onHero = Color(0xFFFFFFFF),
    heroSoftOverlay = Color(0x56160A42),
    skyAccent = Color(0xFF0E8AE6),
    onSkyAccent = Color(0xFFFFFFFF),
    skySoft = Color(0xFFE6F4FF),
    onSkySoft = Color(0xFF074C82),
    amberAccent = Color(0xFFF59E0B),
    onAmberAccent = Color(0xFF2B1800),
    amberSoft = Color(0xFFFFF4DF),
    onAmberSoft = Color(0xFF7A4400),
    emeraldOk = Color(0xFF16A34A),
    emeraldSoft = Color(0xFFE8FAEE),
    onEmeraldSoft = Color(0xFF0C5B29),
    cardBorder = Color(0xFFE4E7F5),
    cardShadow = Color(0x186342FF),
    snackbarBg = Color(0xFF1E1B38),
    snackbarInk = Color(0xFFF8F8FF),
    snackbarAction = Color(0xFF56C7FF),
    isDark = false
)

private val DarkBrandPalette = LanPalette(
    heroStart = Color(0xFF4F2EDB),
    heroEnd = Color(0xFF6E4CF6),
    onHero = Color(0xFFFFFFFF),
    heroSoftOverlay = Color(0x52120838),
    skyAccent = Color(0xFF4CC3FF),
    onSkyAccent = Color(0xFF052438),
    skySoft = Color(0xFF132D42),
    onSkySoft = Color(0xFF8FD9FF),
    amberAccent = Color(0xFFFFB54C),
    onAmberAccent = Color(0xFF2B1700),
    amberSoft = Color(0xFF33240D),
    onAmberSoft = Color(0xFFFFCF86),
    emeraldOk = Color(0xFF34D399),
    emeraldSoft = Color(0xFF103324),
    onEmeraldSoft = Color(0xFF8FF0C3),
    cardBorder = Color(0xFF2B2848),
    cardShadow = Color(0x40000000),
    snackbarBg = Color(0xFF252242),
    snackbarInk = Color(0xFFF3F2FF),
    snackbarAction = Color(0xFF56C7FF),
    isDark = true
)

val LocalLanPalette = staticCompositionLocalOf { LightBrandPalette }

object LanTheme {
    val palette: LanPalette
        @Composable get() = LocalLanPalette.current
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF6342FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEAE5FF),
    onPrimaryContainer = Color(0xFF231168),
    secondary = Color(0xFF0E8AE6),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE6F4FF),
    onSecondaryContainer = Color(0xFF074C82),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFF3DF),
    onTertiaryContainer = Color(0xFF5E3300),
    background = Color(0xFFF5F6FC),
    onBackground = Color(0xFF16142B),
    surface = Color(0xFFF5F6FC),
    onSurface = Color(0xFF16142B),
    surfaceVariant = Color(0xFFECEEF9),
    onSurfaceVariant = Color(0xFF545272),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEEF0FA),
    surfaceContainerHigh = Color(0xFFE5E8F6),
    surfaceContainerHighest = Color(0xFFDCDFF0),
    outline = Color(0xFF7B789C),
    outlineVariant = Color(0xFFE3E6F4),
    error = Color(0xFFE11D48),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE5EB),
    onErrorContainer = Color(0xFF6E0A21)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9A85FF),
    onPrimary = Color(0xFF1B0961),
    primaryContainer = Color(0xFF33237D),
    onPrimaryContainer = Color(0xFFE8E2FF),
    secondary = Color(0xFF4CC3FF),
    onSecondary = Color(0xFF052438),
    secondaryContainer = Color(0xFF132D42),
    onSecondaryContainer = Color(0xFF9CDCFF),
    tertiary = Color(0xFFFFB54C),
    onTertiary = Color(0xFF331B00),
    tertiaryContainer = Color(0xFF3B270C),
    onTertiaryContainer = Color(0xFFFFDCAA),
    background = Color(0xFF0D0C18),
    onBackground = Color(0xFFECEBFA),
    surface = Color(0xFF0D0C18),
    onSurface = Color(0xFFECEBFA),
    surfaceVariant = Color(0xFF211F38),
    onSurfaceVariant = Color(0xFFB3B0D1),
    surfaceContainerLowest = Color(0xFF161528),
    surfaceContainerLow = Color(0xFF161528),
    surfaceContainer = Color(0xFF1E1C34),
    surfaceContainerHigh = Color(0xFF262442),
    surfaceContainerHighest = Color(0xFF302E52),
    outline = Color(0xFF78759A),
    outlineVariant = Color(0xFF2B2848),
    error = Color(0xFFFB7185),
    onError = Color(0xFF54051A),
    errorContainer = Color(0xFF4B1424),
    onErrorContainer = Color(0xFFFFD8DF)
)

private val LanDropTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 23.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontFamily = LanFonts.Display,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

private val LanDropShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

object LanSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val touchMin = 48.dp
}

@Composable
fun LanDropTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    val palette = if (darkTheme) DarkBrandPalette else LightBrandPalette
    CompositionLocalProvider(LocalLanPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LanDropTypography,
            shapes = LanDropShapes,
            content = content
        )
    }
}
