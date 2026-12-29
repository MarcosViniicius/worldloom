package com.milmargens.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Atlas Cartográfico Vivo — Pergaminho Diurno & Latão (WCAG AA/AAA verified)
val LightFundo = Color(0xFFECE2CE)
val LightSuperficie = Color(0xFFF4ECDC)
val LightSuperficieElevada = Color(0xFFFBF6EA)
val LightRebaixo = Color(0xFFE5DAC2)
val LightVidroHud = Color(0xEEF4ECDC)
val LightTinta = Color(0xFF1E1914)
val LightTintaSecundaria = Color(0xFF4A3F33)
val LightTintaMuted = Color(0xFF6A5D4D)
val LightLinha = Color(0xFFCCB996)
val LightLinhaForte = Color(0xFF8C734B)
val LightLatao = Color(0xFF8F6214)
val LightLataoFilete = Color(0xFFC5A56B)
val LightAcao = Color(0xFF0A5E56)
val LightAcaoTexto = Color(0xFFFFFBF2)
val LightAcaoSuave = Color(0xFFD5EBE6)
val LightOuro = Color(0xFF8F6214)
val LightOuroSuave = Color(0xFFF3E4BE)
val LightPoder = Color(0xFF9F4908)
val LightPoderSuave = Color(0xFFF8E1CC)
val LightFoco = Color(0xFF145388)
val LightSucesso = Color(0xFF235D34)
val LightAlerta = Color(0xFF874E00)
val LightErro = Color(0xFF9E2A2B)
val LightSeloLacreSuave = Color(0xFFF7DDDC)
val LightInformacao = Color(0xFF1E568A)

// Atlas Cartográfico Vivo — Obsidiana Noturna & Latão (WCAG AA/AAA verified)
val DarkFundo = Color(0xFF0C1518)
val DarkSuperficie = Color(0xFF121E22)
val DarkSuperficieElevada = Color(0xFF1A2A30)
val DarkRebaixo = Color(0xFF091114)
val DarkVidroHud = Color(0xE8101C20)
val DarkTinta = Color(0xFFF4ECDC)
val DarkTintaSecundaria = Color(0xFFCBBFA9)
val DarkTintaMuted = Color(0xFF9B907D)
val DarkLinha = Color(0xFF3A4B4E)
val DarkLinhaForte = Color(0xFFA9884B)
val DarkLatao = Color(0xFFD9A74A)
val DarkLataoFilete = Color(0xFF9B7B3F)
val DarkAcao = Color(0xFF4CC5B5)
val DarkAcaoTexto = Color(0xFF0C1719)
val DarkAcaoSuave = Color(0xFF163936)
val DarkOuro = Color(0xFFE5B85C)
val DarkOuroSuave = Color(0xFF362A14)
val DarkPoder = Color(0xFFF29F58)
val DarkPoderSuave = Color(0xFF3E2414)
val DarkFoco = Color(0xFF7EC8F8)
val DarkSucesso = Color(0xFF68C280)
val DarkAlerta = Color(0xFFF2C265)
val DarkErro = Color(0xFFE86F72)
val DarkSeloLacreSuave = Color(0xFF3D1A1C)
val DarkInformacao = Color(0xFF6CB2EC)

// Diorama World Palette (docs/07-arte.md)
object WorldPalette {
    val DeepWater = Color(0xFF225864)
    val MidWater = Color(0xFF347682)
    val ShallowWater = Color(0xFF6DB1A5)
    val Foam = Color(0xFFF4F9F8)
    val Floodplain = Color(0xFF6B9650)
    val Meadow = Color(0xFF97B46A)
    val DenseForest = Color(0xFF39704F)
    val Orchard = Color(0xFF568946)
    val RockyHighland = Color(0xFF9E927E)
    val OreVein = Color(0xFFC87D4B)
    val Marsh = Color(0xFF517866)
    val CoastSand = Color(0xFFD9C79E)
    val AridSteppe = Color(0xFFC9A86A)
    val WallWarm = Color(0xFFEFE1BC)
    val WallWhitewash = Color(0xFFFFF8E7)
    val Timber = Color(0xFF815637)
    val Terracotta = Color(0xFFB8583F)
    val SaffronAwning = Color(0xFFE7B84C)
    val CrimsonAwning = Color(0xFFB5413B)
    val RiverAwning = Color(0xFF2D7A83)
    val LanternGlow = Color(0xFFFFB347)
    val EarthSideDark = Color(0xFF5C4430)
    val EarthSideLight = Color(0xFF785A40)
    val DuskSky = Color(0xFF1A2D3D)
    val DaySky = Color(0xFF9EC8CB)
}

@Immutable
data class MilMargensColors(
    val fundo: Color,
    val superficie: Color,
    val superficieElevada: Color,
    val rebaixo: Color,
    val vidroHud: Color,
    val tinta: Color,
    val tintaSecundaria: Color,
    val tintaMuted: Color,
    val linha: Color,
    val linhaForte: Color,
    val latao: Color,
    val lataoFilete: Color,
    val acao: Color,
    val acaoTexto: Color,
    val acaoSuave: Color,
    val ouro: Color,
    val ouroSuave: Color,
    val poder: Color,
    val poderSuave: Color,
    val foco: Color,
    val sucesso: Color,
    val alerta: Color,
    val erro: Color,
    val seloLacreSuave: Color,
    val informacao: Color,
    val isDark: Boolean,
    val isColorblindMode: Boolean = false,
    val isHighContrast: Boolean = false
)

val LightMilMargensColors = MilMargensColors(
    fundo = LightFundo,
    superficie = LightSuperficie,
    superficieElevada = LightSuperficieElevada,
    rebaixo = LightRebaixo,
    vidroHud = LightVidroHud,
    tinta = LightTinta,
    tintaSecundaria = LightTintaSecundaria,
    tintaMuted = LightTintaMuted,
    linha = LightLinha,
    linhaForte = LightLinhaForte,
    latao = LightLatao,
    lataoFilete = LightLataoFilete,
    acao = LightAcao,
    acaoTexto = LightAcaoTexto,
    acaoSuave = LightAcaoSuave,
    ouro = LightOuro,
    ouroSuave = LightOuroSuave,
    poder = LightPoder,
    poderSuave = LightPoderSuave,
    foco = LightFoco,
    sucesso = LightSucesso,
    alerta = LightAlerta,
    erro = LightErro,
    seloLacreSuave = LightSeloLacreSuave,
    informacao = LightInformacao,
    isDark = false
)

val DarkMilMargensColors = MilMargensColors(
    fundo = DarkFundo,
    superficie = DarkSuperficie,
    superficieElevada = DarkSuperficieElevada,
    rebaixo = DarkRebaixo,
    vidroHud = DarkVidroHud,
    tinta = DarkTinta,
    tintaSecundaria = DarkTintaSecundaria,
    tintaMuted = DarkTintaMuted,
    linha = DarkLinha,
    linhaForte = DarkLinhaForte,
    latao = DarkLatao,
    lataoFilete = DarkLataoFilete,
    acao = DarkAcao,
    acaoTexto = DarkAcaoTexto,
    acaoSuave = DarkAcaoSuave,
    ouro = DarkOuro,
    ouroSuave = DarkOuroSuave,
    poder = DarkPoder,
    poderSuave = DarkPoderSuave,
    foco = DarkFoco,
    sucesso = DarkSucesso,
    alerta = DarkAlerta,
    erro = DarkErro,
    seloLacreSuave = DarkSeloLacreSuave,
    informacao = DarkInformacao,
    isDark = true
)

/**
 * Applies Okabe-Ito colorblind-safe semantic remapping and optional High Contrast boost
 * while preserving the warm Parchment & Brass cartographic identity.
 */
fun resolveAtlasColors(
    darkTheme: Boolean,
    colorblindProfile: String = "STANDARD",
    highContrast: Boolean = false
): MilMargensColors {
    var c = if (darkTheme) DarkMilMargensColors else LightMilMargensColors
    val cb = colorblindProfile.uppercase()
    if (cb != "STANDARD") {
        c = when (cb) {
            "DEUTERANOPIA", "PROTANOPIA" -> if (darkTheme) {
                c.copy(
                    sucesso = Color(0xFF56B4E9), // Sky Blue (distinguishable from orange/vermilion)
                    erro = Color(0xFFE67E22),    // High-luminance Vermilion-Orange
                    alerta = Color(0xFFF0E442),  // Vivid Yellow
                    acao = Color(0xFF56B4E9),
                    isColorblindMode = true
                )
            } else {
                c.copy(
                    sucesso = Color(0xFF005A9C), // Deep Okabe-Ito Blue
                    erro = Color(0xFFBA3C00),    // Deep Vermilion
                    alerta = Color(0xFF8C5A00),
                    acao = Color(0xFF005A9C),
                    isColorblindMode = true
                )
            }
            "TRITANOPIA" -> if (darkTheme) {
                c.copy(
                    sucesso = Color(0xFF4CC5B5),
                    erro = Color(0xFFFF6B8B),    // Rose-Crimson
                    informacao = Color(0xFF5AD6C6),
                    ouro = Color(0xFFFFA8B8),
                    isColorblindMode = true
                )
            } else {
                c.copy(
                    sucesso = Color(0xFF006D68),
                    erro = Color(0xFFA81D48),
                    informacao = Color(0xFF006D68),
                    ouro = Color(0xFF8C2D4E),
                    isColorblindMode = true
                )
            }
            else -> c
        }
    }
    if (highContrast) {
        c = if (darkTheme) {
            c.copy(
                fundo = Color(0xFF060B0D),
                superficie = Color(0xFF0C1519),
                superficieElevada = Color(0xFF15242A),
                tinta = Color(0xFFFFFFFF),
                tintaSecundaria = Color(0xFFECE2CE),
                linha = Color(0xFFD9A74A),
                linhaForte = Color(0xFFFFD479),
                isHighContrast = true
            )
        } else {
            c.copy(
                fundo = Color(0xFFF7F2E6),
                superficie = Color(0xFFFFFCF5),
                superficieElevada = Color(0xFFFFFFFF),
                tinta = Color(0xFF0B0907),
                tintaSecundaria = Color(0xFF282018),
                linha = Color(0xFF7B5B28),
                linhaForte = Color(0xFF4B3512),
                isHighContrast = true
            )
        }
    }
    return c
}

val LocalMilMargensColors = staticCompositionLocalOf { LightMilMargensColors }
