package com.milmargens.ui.theme

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.milmargens.R

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: FontWeight): Font {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Font(
            resId = resId,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
        )
    } else {
        Font(resId = resId, weight = weight)
    }
}

/**
 * Autoral Cartographic Display Family (Cinzel variable weights: 500, 600, 700).
 * Used for Atlas crests, city titles, decree headers, and chapter banners.
 */
val CinzelDisplayFamily = FontFamily(
    variableFont(R.font.cinzel, FontWeight.Normal),
    variableFont(R.font.cinzel, FontWeight.Medium),
    variableFont(R.font.cinzel, FontWeight.SemiBold),
    variableFont(R.font.cinzel, FontWeight.Bold)
)

/**
 * Crisp Geometric Humanist UI Family (Plus Jakarta Sans variable weights: 400..700).
 * High legibility even at 145% accessibility text scale.
 */
val PlusJakartaSansFamily = FontFamily(
    variableFont(R.font.plus_jakarta_sans, FontWeight.Normal),
    variableFont(R.font.plus_jakarta_sans, FontWeight.Medium),
    variableFont(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    variableFont(R.font.plus_jakarta_sans, FontWeight.Bold)
)

/**
 * Tabular Telemetry Family (JetBrains Mono variable weights: 500, 700).
 * Eliminates horizontal jitter on live counters (food, gold, trust, day, seeds, costs).
 */
val JetBrainsMonoFamily = FontFamily(
    variableFont(R.font.jetbrains_mono, FontWeight.Normal),
    variableFont(R.font.jetbrains_mono, FontWeight.Medium),
    variableFont(R.font.jetbrains_mono, FontWeight.SemiBold),
    variableFont(R.font.jetbrains_mono, FontWeight.Bold)
)

// Backwards-compatible aliases if any helper references them
val SourceSerif4Family = CinzelDisplayFamily
val SourceSans3Family = PlusJakartaSansFamily

fun buildMilMargensTypography(scale: Float = 1.0f): Typography {
    val s = scale.coerceIn(0.9f, 1.5f)
    return Typography(
        displayLarge = TextStyle(
            fontFamily = CinzelDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (32 * s).sp,
            lineHeight = (38 * s).sp,
            letterSpacing = (1.6 * s).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = CinzelDisplayFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (24 * s).sp,
            lineHeight = (30 * s).sp,
            letterSpacing = (1.0 * s).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = CinzelDisplayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20 * s).sp,
            lineHeight = (26 * s).sp,
            letterSpacing = (0.7 * s).sp
        ),
        titleLarge = TextStyle(
            fontFamily = CinzelDisplayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (17.5f * s).sp,
            lineHeight = (23 * s).sp,
            letterSpacing = (0.5 * s).sp
        ),
        titleMedium = TextStyle(
            fontFamily = CinzelDisplayFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (15 * s).sp,
            lineHeight = (20 * s).sp,
            letterSpacing = (0.4 * s).sp
        ),
        titleSmall = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (13.5f * s).sp,
            lineHeight = (18 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        bodyLarge = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (14.5f * s).sp,
            lineHeight = (21 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        bodyMedium = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (13 * s).sp,
            lineHeight = (19 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        bodySmall = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Normal,
            fontSize = (11.5f * s).sp,
            lineHeight = (16 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        labelLarge = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (13 * s).sp,
            lineHeight = (17 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11.5f * s).sp,
            lineHeight = (15 * s).sp,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = TextStyle(
            fontFamily = PlusJakartaSansFamily,
            fontWeight = FontWeight.Medium,
            fontSize = (10.5f * s).sp,
            lineHeight = (14 * s).sp,
            fontFeatureSettings = "tnum"
        )
    )
}

fun buildMonoTelemetryStyle(sizeSp: Float, bold: Boolean = true, scale: Float = 1.0f): TextStyle {
    val s = scale.coerceIn(0.9f, 1.35f)
    return TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
        fontSize = (sizeSp * s).sp,
        lineHeight = ((sizeSp + 3f) * s).sp,
        fontFeatureSettings = "tnum"
    )
}
