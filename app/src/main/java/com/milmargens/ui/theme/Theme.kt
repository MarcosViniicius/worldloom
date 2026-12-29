package com.milmargens.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = LightAcao,
    onPrimary = LightAcaoTexto,
    primaryContainer = LightAcaoSuave,
    onPrimaryContainer = LightTinta,
    secondary = LightOuro,
    onSecondary = LightAcaoTexto,
    secondaryContainer = LightOuroSuave,
    onSecondaryContainer = LightTinta,
    tertiary = LightPoder,
    onTertiary = LightAcaoTexto,
    tertiaryContainer = LightPoderSuave,
    onTertiaryContainer = LightTinta,
    background = LightFundo,
    onBackground = LightTinta,
    surface = LightSuperficie,
    onSurface = LightTinta,
    surfaceVariant = LightRebaixo,
    onSurfaceVariant = LightTintaSecundaria,
    outline = LightLinhaForte,
    outlineVariant = LightLinha,
    error = LightErro,
    onError = LightAcaoTexto
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkAcao,
    onPrimary = DarkAcaoTexto,
    primaryContainer = DarkAcaoSuave,
    onPrimaryContainer = DarkTinta,
    secondary = DarkOuro,
    onSecondary = DarkAcaoTexto,
    secondaryContainer = DarkOuroSuave,
    onSecondaryContainer = DarkTinta,
    tertiary = DarkPoder,
    onTertiary = DarkAcaoTexto,
    tertiaryContainer = DarkPoderSuave,
    onTertiaryContainer = DarkTinta,
    background = DarkFundo,
    onBackground = DarkTinta,
    surface = DarkSuperficie,
    onSurface = DarkTinta,
    surfaceVariant = DarkRebaixo,
    onSurfaceVariant = DarkTintaSecundaria,
    outline = DarkLinhaForte,
    outlineVariant = DarkLinha,
    error = DarkErro,
    onError = DarkAcaoTexto
)

val MilMargensShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MilMargensTheme(
    darkTheme: Boolean = false,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val extendedColors = if (darkTheme) DarkMilMargensColors else LightMilMargensColors
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalMilMargensColors provides extendedColors) {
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
}
