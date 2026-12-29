package com.milmargens.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private fun buildMaterialColorScheme(c: MilMargensColors) = if (c.isDark) {
    darkColorScheme(
        primary = c.acao,
        onPrimary = c.acaoTexto,
        primaryContainer = c.acaoSuave,
        onPrimaryContainer = c.tinta,
        secondary = c.latao,
        onSecondary = c.acaoTexto,
        secondaryContainer = c.ouroSuave,
        onSecondaryContainer = c.tinta,
        tertiary = c.poder,
        onTertiary = c.acaoTexto,
        tertiaryContainer = c.poderSuave,
        onTertiaryContainer = c.tinta,
        background = c.fundo,
        onBackground = c.tinta,
        surface = c.superficie,
        onSurface = c.tinta,
        surfaceVariant = c.rebaixo,
        onSurfaceVariant = c.tintaSecundaria,
        outline = c.linhaForte,
        outlineVariant = c.linha,
        error = c.erro,
        onError = c.acaoTexto
    )
} else {
    lightColorScheme(
        primary = c.acao,
        onPrimary = c.acaoTexto,
        primaryContainer = c.acaoSuave,
        onPrimaryContainer = c.tinta,
        secondary = c.latao,
        onSecondary = c.acaoTexto,
        secondaryContainer = c.ouroSuave,
        onSecondaryContainer = c.tinta,
        tertiary = c.poder,
        onTertiary = c.acaoTexto,
        tertiaryContainer = c.poderSuave,
        onTertiaryContainer = c.tinta,
        background = c.fundo,
        onBackground = c.tinta,
        surface = c.superficie,
        onSurface = c.tinta,
        surfaceVariant = c.rebaixo,
        onSurfaceVariant = c.tintaSecundaria,
        outline = c.linhaForte,
        outlineVariant = c.linha,
        error = c.erro,
        onError = c.acaoTexto
    )
}

val MilMargensShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

val LocalTextScale = staticCompositionLocalOf { 1.0f }

@Composable
fun MilMargensTheme(
    darkTheme: Boolean = false,
    textScale: Float = 1.0f,
    colorblindProfile: String = "STANDARD",
    highContrast: Boolean = false,
    content: @Composable () -> Unit
) {
    val extendedColors = resolveAtlasColors(
        darkTheme = darkTheme,
        colorblindProfile = colorblindProfile,
        highContrast = highContrast
    )
    val colorScheme = buildMaterialColorScheme(extendedColors)

    CompositionLocalProvider(
        LocalMilMargensColors provides extendedColors,
        LocalTextScale provides textScale
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildMilMargensTypography(textScale),
            shapes = MilMargensShapes,
            content = content
        )
    }
}

object MilTheme {
    val colors: MilMargensColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMilMargensColors.current

    @Composable
    @ReadOnlyComposable
    fun mono(sizeSp: Float = 12f, bold: Boolean = true): TextStyle =
        buildMonoTelemetryStyle(sizeSp = sizeSp, bold = bold, scale = LocalTextScale.current)
}
