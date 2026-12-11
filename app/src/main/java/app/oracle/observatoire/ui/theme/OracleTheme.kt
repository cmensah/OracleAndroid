package app.oracle.observatoire.ui.theme

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object OracleColors {
    // Clair
    val LightBackground = Color(0xFFF7F6F3)
    val LightSurface = Color(0xFFFFFFFF)
    val LightInk = Color(0xFF17151F)
    val LightSecondary = Color(0xFF66636F)

    // Sombre
    val DarkBackground = Color(0xFF111016)
    val DarkSurface = Color(0xFF1C1A23)
    val DarkInk = Color(0xFFF5F4F8)
    val DarkSecondary = Color(0xFFA5A1B0)

    // Encre universelle sur cartes colorées
    val CardInk = Color(0xFF17151F)
    val PastCardSurfaceLight = Color(0xFFDCDADF)
    val PastCardSurfaceDark = Color(0xFF34313D)
    val DefaultUniverseColor = Color(0xFFD5D2DC)
}

data class OracleMotionPrefs(val reducedMotion: Boolean)

val LocalOracleMotion = staticCompositionLocalOf { OracleMotionPrefs(false) }

private val LightColorPalette = lightColorScheme(
    primary = OracleColors.LightInk,
    onPrimary = OracleColors.LightSurface,
    background = OracleColors.LightBackground,
    onBackground = OracleColors.LightInk,
    surface = OracleColors.LightSurface,
    onSurface = OracleColors.LightInk,
    surfaceVariant = Color(0xFFECEAE4),
    onSurfaceVariant = OracleColors.LightSecondary,
    outline = Color(0x1F17151F)
)

private val DarkColorPalette = darkColorScheme(
    primary = OracleColors.DarkInk,
    onPrimary = OracleColors.DarkBackground,
    background = OracleColors.DarkBackground,
    onBackground = OracleColors.DarkInk,
    surface = OracleColors.DarkSurface,
    onSurface = OracleColors.DarkInk,
    surfaceVariant = Color(0xFF282532),
    onSurfaceVariant = OracleColors.DarkSecondary,
    outline = Color(0x26F5F4F8)
)

fun parseHexColor(hex: String?, fallback: Color = OracleColors.DefaultUniverseColor): Color {
    if (hex.isNullOrBlank()) return fallback
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}

private fun loadAssetFontFamily(
    context: Context,
    entries: List<Pair<String, FontWeight>>
): FontFamily {
    val loaded = entries.mapNotNull { (path, weight) ->
        runCatching {
            context.assets.open(path).close()
            Font(path = path, assetManager = context.assets, weight = weight)
        }.getOrNull()
    }
    return if (loaded.isNotEmpty()) FontFamily(loaded) else FontFamily.SansSerif
}

private fun isReducedMotionEnabled(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale == 0f
    }.getOrDefault(false)
}

@Composable
fun OracleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val displayFont = remember(context) {
        loadAssetFontFamily(
            context,
            listOf(
                "fonts/bricolage_grotesque_semibold.ttf" to FontWeight.SemiBold,
                "fonts/bricolage_grotesque_bold.ttf" to FontWeight.Bold,
                "fonts/bricolage_grotesque_extrabold.ttf" to FontWeight.ExtraBold
            )
        )
    }

    val bodyFont = remember(context) {
        loadAssetFontFamily(
            context,
            listOf(
                "fonts/figtree_regular.ttf" to FontWeight.Normal,
                "fonts/figtree_medium.ttf" to FontWeight.Medium,
                "fonts/figtree_semibold.ttf" to FontWeight.SemiBold
            )
        )
    }

    val typography = remember(displayFont, bodyFont) {
        Typography(
            displayLarge = TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 48.sp,
                lineHeight = 50.sp,
                letterSpacing = (-1.5).sp,
                fontFeatureSettings = "tnum"
            ),
            displayMedium = TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 36.sp,
                lineHeight = 40.sp,
                letterSpacing = (-1.0).sp,
                fontFeatureSettings = "tnum"
            ),
            headlineMedium = TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                letterSpacing = (-0.5).sp
            ),
            titleLarge = TextStyle(
                fontFamily = displayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                lineHeight = 25.sp,
                letterSpacing = (-0.3).sp
            ),
            titleMedium = TextStyle(
                fontFamily = bodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp
            ),
            bodyLarge = TextStyle(
                fontFamily = bodyFont,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 24.sp
            ),
            bodyMedium = TextStyle(
                fontFamily = bodyFont,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 21.sp
            ),
            labelLarge = TextStyle(
                fontFamily = bodyFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontFeatureSettings = "tnum"
            ),
            labelMedium = TextStyle(
                fontFamily = bodyFont,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontFeatureSettings = "tnum"
            )
        )
    }

    val motionPrefs = remember(context) {
        OracleMotionPrefs(reducedMotion = isReducedMotionEnabled(context))
    }

    CompositionLocalProvider(LocalOracleMotion provides motionPrefs) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColorPalette else LightColorPalette,
            typography = typography,
            content = content
        )
    }
}
