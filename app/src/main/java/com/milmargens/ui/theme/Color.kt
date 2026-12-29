package com.milmargens.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Official DESIGN.md v2.0 Light Palette
val LightFundo = Color(0xFFEFE8D8)
val LightSuperficie = Color(0xFFFFFBF0)
val LightSuperficieElevada = Color(0xFFFFFFFF)
val LightRebaixo = Color(0xFFE5DFCE)
val LightTinta = Color(0xFF182F30)
val LightTintaSecundaria = Color(0xFF385354)
val LightTintaMuted = Color(0xFF536461)
val LightLinha = Color(0xFFCEC7B6)
val LightLinhaForte = Color(0xFF727C71)
val LightAcao = Color(0xFF00685F)
val LightAcaoTexto = Color(0xFFFFFFFF)
val LightAcaoSuave = Color(0xFFD5EEE6)
val LightOuro = Color(0xFF9A6700)
val LightOuroSuave = Color(0xFFF6E7C1)
val LightPoder = Color(0xFFB45309)
val LightPoderSuave = Color(0xFFFBE4D0)
val LightFoco = Color(0xFF005991)
val LightSucesso = Color(0xFF245F3C)
val LightAlerta = Color(0xFF804700)
val LightErro = Color(0xFF9C352B)
val LightInformacao = Color(0xFF205B7C)

// Official DESIGN.md v2.0 Dark Palette
val DarkFundo = Color(0xFF102328)
val DarkSuperficie = Color(0xFF183238)
val DarkSuperficieElevada = Color(0xFF1F3E46)
val DarkRebaixo = Color(0xFF0C2025)
val DarkTinta = Color(0xFFFFF6E4)
val DarkTintaSecundaria = Color(0xFFD1E0D9)
val DarkTintaMuted = Color(0xFFA8BFBB)
val DarkLinha = Color(0xFF39545A)
val DarkLinhaForte = Color(0xFF88A6A2)
val DarkAcao = Color(0xFF82DDC5)
val DarkAcaoTexto = Color(0xFF102328)
val DarkAcaoSuave = Color(0xFF214B48)
val DarkOuro = Color(0xFFFFD166)
val DarkOuroSuave = Color(0xFF3D3219)
val DarkPoder = Color(0xFFFDBA74)
val DarkPoderSuave = Color(0xFF422916)
val DarkFoco = Color(0xFFA4D6FF)
val DarkSucesso = Color(0xFFA1E5B0)
val DarkAlerta = Color(0xFFFFD18B)
val DarkErro = Color(0xFFFFB4A7)
val DarkInformacao = Color(0xFFA8D8FF)

// Diorama World Palette (docs/07-arte.md)
object WorldPalette {
    val DeepWater = Color(0xFF28636D)
    val MidWater = Color(0xFF397F89)
    val ShallowWater = Color(0xFF78B8AA)
    val Foam = Color(0xFFF4F9F8)
    val Floodplain = Color(0xFF6F9954)
    val Meadow = Color(0xFF9EBA72)
    val DenseForest = Color(0xFF3E7755)
    val Orchard = Color(0xFF588B48)
    val RockyHighland = Color(0xFFA59985)
    val OreVein = Color(0xFFC87D4B)
    val Marsh = Color(0xFF567D6B)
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
    val tinta: Color,
    val tintaSecundaria: Color,
    val tintaMuted: Color,
    val linha: Color,
    val linhaForte: Color,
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
    val informacao: Color,
    val isDark: Boolean
)

val LightMilMargensColors = MilMargensColors(
    fundo = LightFundo,
    superficie = LightSuperficie,
    superficieElevada = LightSuperficieElevada,
    rebaixo = LightRebaixo,
    tinta = LightTinta,
    tintaSecundaria = LightTintaSecundaria,
    tintaMuted = LightTintaMuted,
    linha = LightLinha,
    linhaForte = LightLinhaForte,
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
    informacao = LightInformacao,
    isDark = false
)

val DarkMilMargensColors = MilMargensColors(
    fundo = DarkFundo,
    superficie = DarkSuperficie,
    superficieElevada = DarkSuperficieElevada,
    rebaixo = DarkRebaixo,
    tinta = DarkTinta,
    tintaSecundaria = DarkTintaSecundaria,
    tintaMuted = DarkTintaMuted,
    linha = DarkLinha,
    linhaForte = DarkLinhaForte,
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
    informacao = DarkInformacao,
    isDark = true
)

val LocalMilMargensColors = staticCompositionLocalOf { LightMilMargensColors }
