package ru.dotmark.app.ui.theme

import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ru.dotmark.app.R
import java.io.File

data class NothingPalette(
    val background: Color,
    val surface1: Color,
    val surface2: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentRed: Color = Color(0xFFD71921),
    val grade5: Color = Color(0xFF34C759),
    val grade4: Color = Color(0xFF32ADE6),
    val grade3: Color = Color(0xFFFF9F0A),
    val grade2: Color = Color(0xFFD71921),
    val isDark: Boolean = true
)

val NothingDarkPalette = NothingPalette(
    background = Color(0xFF000000),
    surface1 = Color(0xFF0D0D0D),
    surface2 = Color(0xFF171717),
    border = Color(0xFF282828),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8E8E93),
    isDark = true
)

val NothingLightPalette = NothingPalette(
    background = Color(0xFFF3F3F1),
    surface1 = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEBEBE8),
    border = Color(0xFFD5D5D0),
    textPrimary = Color(0xFF0E0E0E),
    textSecondary = Color(0xFF636366),
    isDark = false
)

val LocalNothingColors = staticCompositionLocalOf { NothingDarkPalette }

val DotStaticFont = FontFamily(
    Font(R.font.dotgothic16_regular, weight = FontWeight.Normal)
)

@OptIn(ExperimentalTextApi::class)
val DotoFallbackFont = FontFamily(
    Font(
        resId = R.font.doto_var,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(700),
            FontVariation.Setting("ROND", 100f)
        )
    ),
    Font(
        resId = R.font.doto_var,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(
            FontVariation.weight(500),
            FontVariation.Setting("ROND", 100f)
        )
    )
)

private fun loadSystemFontOrFallback(paths: List<String>, fallback: FontFamily): FontFamily {
    for (path in paths) {
        val f = File(path)
        if (f.exists() && f.canRead()) {
            val tf = runCatching { Typeface.createFromFile(f) }.getOrNull()
            if (tf != null) {
                return FontFamily(tf)
            }
        }
    }
    return fallback
}

val DotCyrillicFont: FontFamily by lazy {
    loadSystemFontOrFallback(
        paths = listOf(
            "/system/fonts/NDot57Caps.otf",
            "/system/fonts/NDot55Caps.otf"
        ),
        fallback = DotStaticFont
    )
}

val DotNumericFont: FontFamily by lazy {
    loadSystemFontOrFallback(
        paths = listOf(
            "/system/fonts/NDot57Caps.otf",
            "/system/fonts/NDot55Caps.otf"
        ),
        fallback = DotoFallbackFont
    )
}

fun nothingTypography(textPrimary: Color, textSecondary: Color) = Typography(
    displayLarge = TextStyle(
        fontFamily = DotNumericFont,
        fontWeight = FontWeight.Normal,
        fontSize = 42.sp,
        lineHeight = 46.sp,
        letterSpacing = 2.sp,
        color = textPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = DotCyrillicFont,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 2.2.sp,
        color = textPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = DotCyrillicFont,
        fontWeight = FontWeight.Normal,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 1.6.sp,
        color = textPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = textPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = textPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = textSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = DotCyrillicFont,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        letterSpacing = 1.5.sp,
        color = textPrimary
    ),
    labelSmall = TextStyle(
        fontFamily = DotCyrillicFont,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        letterSpacing = 1.5.sp,
        color = textSecondary
    )
)

@Composable
fun DotMarkTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) NothingDarkPalette else NothingLightPalette
    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.textPrimary,
            onPrimary = palette.background,
            secondary = palette.accentRed,
            onSecondary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.textPrimary,
            onPrimary = palette.background,
            secondary = palette.accentRed,
            onSecondary = Color.White,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface1,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surface2,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalNothingColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = nothingTypography(palette.textPrimary, palette.textSecondary),
            content = content
        )
    }
}

fun NothingPalette.colorForMark(mark: String?): Color {
    val clean = mark?.trim()?.replace(',', '.') ?: return textPrimary
    val v = clean.toDoubleOrNull()?.let { kotlin.math.round(it).toInt() }
    return when (v) {
        5 -> grade5
        4 -> grade4
        3 -> grade3
        2, 1 -> grade2
        else -> textPrimary
    }
}
