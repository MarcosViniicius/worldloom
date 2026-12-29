package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.milmargens.sim.*
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.WorldPalette
import com.milmargens.ui.theme.tr
import kotlin.random.Random

@Composable
fun WorldGeneratorDialog(
    onDismiss: () -> Unit,
    onCreateWorld: (String, String, GameMode, TerrainGenParams, WorldStartType, CustomFamilyDraft?) -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    var worldName by remember { mutableStateOf("Arquipélago das Mil Margens") }
    var cityName by remember { mutableStateOf("Figueira") }
    var mode by remember { mutableStateOf(GameMode.FREE_SANDBOX) }
    var format by remember { mutableStateOf(GeoFormat.ARCHIPELAGO) }
    var startType by remember { mutableStateOf(WorldStartType.CONTESTED_BASIN) }
    var seed by remember { mutableLongStateOf(4106L) }
    var water by remember { mutableFloatStateOf(0.42f) }
    var relief by remember { mutableFloatStateOf(0.55f) }
    var moisture by remember { mutableFloatStateOf(0.60f) }
    var minerals by remember { mutableFloatStateOf(0.60f) }

    var familyTab by remember { mutableStateOf(false) }
    var householdName by remember { mutableStateOf("Casa da Amendoeira") }
    var founder1Name by remember { mutableStateOf("Lia Moura") }
    var founder2Name by remember { mutableStateOf("Nara Luz") }
    var childName by remember { mutableStateOf("Ivo Luz") }

    val params = remember(seed, format, water, relief, moisture, minerals) {
        TerrainGenParams(seed, format, water, relief, moisture, minerals)
    }
    val preview = remember(params) { TerrainGenerator.generate(params) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val isLandscape = maxWidth > maxHeight
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = c.superficie,
                border = BorderStroke(1.dp, c.linha),
                modifier = Modifier
                    .fillMaxWidth(if (isLandscape) 0.94f else 0.95f)
                    .widthIn(max = if (isLandscape) 780.dp else 560.dp)
                    .fillMaxHeight(if (isLandscape) 0.92f else 0.88f)
                    .testTag("world_generator_dialog")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr(lang, "Gerador de Mundo & Família", "World & Family Creator"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(selected = !familyTab, onClick = { familyTab = false }, label = { Text(tr(lang, "1. Mapa", "1. Map")) })
                            FilterChip(selected = familyTab, onClick = { familyTab = true }, label = { Text(tr(lang, "2. Família", "2. Family")) })
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                            }
                        }
                    }

                    val minimapBox: @Composable (Modifier) -> Unit = { mod ->
                        Box(
                            modifier = mod
                                .clip(RoundedCornerShape(16.dp))
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val step = 2
                                val cellW = size.width / (WORLD_SIZE / step)
                                val cellH = size.height / (WORLD_SIZE / step)
                                var py = 0
                                while (py < WORLD_SIZE) {
                                    var px = 0
                                    while (px < WORLD_SIZE) {
                                        val i = py * WORLD_SIZE + px
                                        val e = preview.elevation[i]
                                        val eW = if (px > 0) preview.elevation[i - 1] else e
                                        val b = Biome.fromId(preview.biomeIds[i])
                                        val baseCol = when {
                                            e == 0 -> WorldPalette.DeepWater
                                            e == 1 -> WorldPalette.ShallowWater
                                            b == Biome.FLOODPLAIN -> WorldPalette.Floodplain
                                            b == Biome.DENSE_FOREST -> WorldPalette.DenseForest
                                            b == Biome.ORCHARD -> WorldPalette.Orchard
                                            b == Biome.ROCKY_HIGHLAND -> WorldPalette.RockyHighland
                                            b == Biome.MARSH -> WorldPalette.Marsh
                                            b == Biome.ARID_STEPPE -> WorldPalette.AridSteppe
                                            else -> WorldPalette.Meadow
                                        }
                                        val shade = ((e - eW) * 0.12f + (e - 2) * 0.05f).coerceIn(-0.22f, 0.22f)
                                        val col = Color(
                                            (baseCol.red + shade).coerceIn(0f, 1f),
                                            (baseCol.green + shade).coerceIn(0f, 1f),
                                            (baseCol.blue + shade).coerceIn(0f, 1f),
                                            1f
                                        )
                                        drawRect(col, Offset((px / step) * cellW, (py / step) * cellH), Size(cellW + 0.7f, cellH + 0.7f))
                                        if (preview.oreRichness[i] >= 2) {
                                            drawCircle(WorldPalette.OreVein, radius = cellW * 0.44f, center = Offset((px / step + 0.5f) * cellW, (py / step + 0.5f) * cellH))
                                        }
                                        px += step
                                    }
                                    py += step
                                }
                                drawCircle(
                                    Color(0xFF00E5C3),
                                    radius = 7f,
                                    center = Offset((preview.suggestedPlazaX / step.toFloat()) * cellW, (preview.suggestedPlazaY / step.toFloat()) * cellH)
                                )
                                if (startType == WorldStartType.CONTESTED_BASIN) {
                                    preview.neighborSites.forEachIndexed { idx, site ->
                                        drawCircle(
                                            if (idx == 0) Color(0xFFFFB300) else Color(0xFFEF4444),
                                            radius = 6f,
                                            center = Offset((site.first / step.toFloat()) * cellW, (site.second / step.toFloat()) * cellH)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = c.superficie.copy(alpha = 0.9f),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                                    Text("${tr(lang, "Semente", "Seed")}: $seed", style = MaterialTheme.typography.labelSmall, color = c.tinta)
                                    IconButton(onClick = { seed = Random.nextLong(1000, 99999) }) {
                                        Icon(Icons.Rounded.Casino, contentDescription = tr(lang, "Sortear semente", "Randomize seed"), tint = c.acao)
                                    }
                                }
                            }
                        }
                    }

                    val presetsBar: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilledTonalButton(onClick = {
                                format = GeoFormat.ARCHIPELAGO; water = 0.44f; relief = 0.60f; moisture = 0.62f; minerals = 0.62f; seed = Random.nextLong(1000, 99999)
                            }) { Text(tr(lang, "Ilhas Tropicais", "Tropical Isles"), style = MaterialTheme.typography.labelSmall) }
                            FilledTonalButton(onClick = {
                                format = GeoFormat.VALLEY; water = 0.32f; relief = 0.65f; moisture = 0.70f; minerals = 0.55f; seed = Random.nextLong(1000, 99999)
                            }) { Text(tr(lang, "Vale dos Rios", "River Valley"), style = MaterialTheme.typography.labelSmall) }
                            FilledTonalButton(onClick = {
                                format = GeoFormat.PLATEAU; water = 0.25f; relief = 0.80f; moisture = 0.42f; minerals = 0.88f; seed = Random.nextLong(1000, 99999)
                            }) { Text(tr(lang, "Planalto Rico", "Mineral Plateau"), style = MaterialTheme.typography.labelSmall) }
                            FilledTonalButton(onClick = {
                                format = GeoFormat.DELTA; water = 0.48f; relief = 0.42f; moisture = 0.82f; minerals = 0.45f; seed = Random.nextLong(1000, 99999)
                            }) { Text(tr(lang, "Delta Comercial", "Trade Delta"), style = MaterialTheme.typography.labelSmall) }
                        }
                    }

                    val foundButton: @Composable () -> Unit = {
                        Button(
                            onClick = {
                                val draft = CustomFamilyDraft(
                                    householdName = householdName.ifBlank { "Casa da Amendoeira" },
                                    members = listOf(
                                        CustomMemberDraft(founder1Name.ifBlank { "Lia Moura" }, 32, Vocation.BOATER, ResidentTrait.DEDICATED, ResidentTrait.BRAVE, 0xFF00685FL),
                                        CustomMemberDraft(founder2Name.ifBlank { "Nara Luz" }, 34, Vocation.GROWER, ResidentTrait.SUPPORTIVE, ResidentTrait.PRUDENT, 0xFF3E7755L),
                                        CustomMemberDraft(childName.ifBlank { "Ivo Luz" }, 9, Vocation.NONE, ResidentTrait.CURIOUS, ResidentTrait.SOCIABLE, 0xFF9A6700L)
                                    )
                                )
                                onCreateWorld(worldName, cityName, mode, params, startType, draft)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("generator_found_button")
                        ) {
                            Icon(Icons.Rounded.Explore, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr(lang, "Fundar Mundo Vivo", "Found Living World"), style = MaterialTheme.typography.titleMedium)
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (isLandscape && !familyTab) {
                            Column(
                                modifier = Modifier.weight(0.45f).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                presetsBar()
                                minimapBox(Modifier.fillMaxWidth().weight(1f))
                                foundButton()
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!familyTab) {
                                if (!isLandscape) {
                                    presetsBar()
                                    minimapBox(Modifier.fillMaxWidth().height(150.dp))
                                }

                        // Mode selector (Free Sandbox vs Journey)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = mode == GameMode.FREE_SANDBOX,
                                onClick = { mode = GameMode.FREE_SANDBOX },
                                label = { Text(tr(lang, "Modo Livre (Caixa de Areia)", "Free Sandbox")) }
                            )
                            FilterChip(
                                selected = mode == GameMode.JOURNEY,
                                onClick = { mode = GameMode.JOURNEY },
                                label = { Text(tr(lang, "Jornada (6 Eras)", "Journey (6 Eras)")) }
                            )
                        }

                        // 4 Geographic Formats
                        Text(tr(lang, "Formato Geográfico", "Geographic Format"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GeoFormat.entries.forEach { gf ->
                                FilterChip(
                                    selected = format == gf,
                                    onClick = { format = gf },
                                    label = { Text(tr(lang, gf.titlePt, gf.titleEn)) }
                                )
                            }
                        }

                        // Start Type
                        Text(tr(lang, "Início do Mundo", "World Start"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WorldStartType.entries.forEach { st ->
                                FilterChip(
                                    selected = startType == st,
                                    onClick = { startType = st },
                                    label = { Text(tr(lang, st.titlePt, st.titleEn)) }
                                )
                            }
                        }

                        // Names
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = worldName,
                                onValueChange = { worldName = it },
                                label = { Text(tr(lang, "Nome do Mundo", "World Name")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cityName,
                                onValueChange = { cityName = it },
                                label = { Text(tr(lang, "Cidade Inicial", "First City")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // World Sliders
                        GenSlider(tr(lang, "Água", "Water"), water, 0.2f..0.65f) { water = it }
                        GenSlider(tr(lang, "Relevo", "Relief"), relief, 0.2f..0.9f) { relief = it }
                        GenSlider(tr(lang, "Umidade / Clima", "Moisture"), moisture, 0.15f..0.9f) { moisture = it }
                        GenSlider(tr(lang, "Minérios (Cobre/Ferro)", "Minerals"), minerals, 0.2f..0.9f) { minerals = it }
                    } else {
                        // Founding Family Creator
                        Text(
                            text = tr(lang, "Personalize o lar fundador que abrirá a dinastia da cidade:", "Customize the founding household starting your city's dynasty:"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.tintaSecundaria
                        )
                        OutlinedTextField(
                            value = householdName,
                            onValueChange = { householdName = it },
                            label = { Text(tr(lang, "Nome da Casa", "Household Name")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = founder1Name,
                            onValueChange = { founder1Name = it },
                            label = { Text(tr(lang, "Fundador(a) 1 · Barqueiro", "Founder 1 · Boater")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = founder2Name,
                            onValueChange = { founder2Name = it },
                            label = { Text(tr(lang, "Parceiro(a) 2 · Agricultura", "Partner 2 · Grower")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = childName,
                            onValueChange = { childName = it },
                            label = { Text(tr(lang, "Filho(a) · Próxima Geração", "Child · Next Generation")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                        }
                    }

                    if (!isLandscape || familyTab) {
                        foundButton()
                    }
                }
            }
        }
    }
}

@Composable
private fun GenSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val c = MilTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.tintaSecundaria, modifier = Modifier.width(120.dp))
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.weight(1f))
    }
}
