package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

    var gridSize by remember { mutableIntStateOf(LARGE_GRID_SIZE) }
    var volcanoes by remember { mutableStateOf(false) }
    var faunaDensity by remember { mutableFloatStateOf(1f) }
    val params = remember(seed, format, water, relief, moisture, minerals, gridSize, volcanoes, faunaDensity) {
        TerrainGenParams(seed, format, water, relief, moisture, minerals, gridSize, volcanoes, faunaDensity)
    }
    val preview = remember(seed, format, water, relief, moisture, minerals, gridSize) { TerrainGenerator.generate(params) }

    val stepTabs = remember(lang) {
        listOf(
            AtlasSegmentItem(false, tr(lang, "1. Carta Náutica", "1. Nautical Chart"), Icons.Rounded.Public),
            AtlasSegmentItem(true, tr(lang, "2. Lar Fundador", "2. Founding House"), Icons.Rounded.Home)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight

        AtlasDialogFrame(
            title = tr(lang, "Forjar Novo Atlas", "Forge New Atlas"),
            subtitle = tr(lang, "Desenhe a geografia e a família fundadora", "Shape geography and your founding lineage"),
            headerIcon = Icons.Rounded.Explore,
            accentColor = c.latao,
            onDismiss = onDismiss,
            widthFraction = 0.95f,
            heightFraction = if (isLandscape) 0.92f else 0.89f,
            maxWidth = if (isLandscape) 780.dp else 560.dp,
            tag = "world_generator_dialog"
        ) {
            AtlasSegmentedBar(
                items = stepTabs,
                selected = familyTab,
                onSelect = { familyTab = it },
                accentColor = c.acao,
                scrollable = false
            )

            // Nautical Chart Minimap with Compass Rose, Brass Border & Clear Point Legend
            val minimapBox: @Composable (Modifier) -> Unit = { mod ->
                Column(modifier = mod, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, c.latao, RoundedCornerShape(14.dp))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val step = 2
                            val cellW = size.width / (params.gridSize / step)
                            val cellH = size.height / (params.gridSize / step)
                            var py = 0
                            while (py < params.gridSize) {
                                var px = 0
                                while (px < params.gridSize) {
                                    val i = py * params.gridSize + px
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
                            if (startType != WorldStartType.SPONTANEOUS && startType != WorldStartType.VIRGIN_LAND) {
                                drawCircle(
                                    Color(0xFF4CC5B5),
                                    radius = 7.5f,
                                    center = Offset((preview.suggestedPlazaX / step.toFloat()) * cellW, (preview.suggestedPlazaY / step.toFloat()) * cellH)
                                )
                            }
                            if (startType == WorldStartType.CONTESTED_BASIN || startType == WorldStartType.SPONTANEOUS) {
                                preview.neighborSites.forEachIndexed { idx, site ->
                                    drawCircle(
                                        if (idx == 0) Color(0xFFE5B85C) else Color(0xFFE86F72),
                                        radius = 6f,
                                        center = Offset((site.first / step.toFloat()) * cellW, (site.second / step.toFloat()) * cellH)
                                    )
                                }
                            }
                            if (volcanoes) {
                                var drawnVolcanoes = 0
                                for (vy in 10 until params.gridSize - 10 step 12) {
                                    for (vx in 10 until params.gridSize - 10 step 12) {
                                        if (drawnVolcanoes < 3 && preview.elevation[vy * params.gridSize + vx] >= 3) {
                                            drawCircle(
                                                Color(0xFFFF5722),
                                                radius = 6.5f,
                                                center = Offset((vx / step.toFloat()) * cellW, (vy / step.toFloat()) * cellH)
                                            )
                                            drawnVolcanoes++
                                        }
                                    }
                                }
                            }
                        }

                        // Compass North Badge (top-left)
                        Surface(
                            shape = CircleShape,
                            color = c.vidroHud,
                            border = BorderStroke(1.dp, c.latao),
                            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                        ) {
                            Text(
                                text = "N",
                                style = MilTheme.mono(sizeSp = 10f, bold = true),
                                color = c.latao,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }

                        // Seed & Randomize Pill (bottom-right)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = c.vidroHud,
                            border = BorderStroke(1.dp, c.lataoFilete),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp)) {
                                Text("#$seed", style = MilTheme.mono(sizeSp = 10.5f, bold = true), color = c.tinta)
                                IconButton(onClick = { seed = Random.nextLong(1000, 99999) }) {
                                    Icon(Icons.Rounded.Casino, contentDescription = tr(lang, "Sortear semente", "Randomize seed"), tint = c.acao, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    // Clear Nautical Legend
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (startType != WorldStartType.SPONTANEOUS) {
                            LegendDot(Color(0xFF4CC5B5), tr(lang, "Sua Cidade", "Your City"))
                        }
                        LegendDot(Color(0xFFE5B85C), if (startType == WorldStartType.SPONTANEOUS) tr(lang, "Nômades", "Nomads") else tr(lang, "Vizinhos", "Neighbors"))
                        LegendDot(WorldPalette.OreVein, tr(lang, "Minério", "Ore"))
                        if (volcanoes) {
                            LegendDot(Color(0xFFFF5722), tr(lang, "Vulcões", "Volcanoes"))
                        }
                    }
                }
            }

            val presetsBar: @Composable () -> Unit = {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PresetPill(tr(lang, "Ilhas Tropicais", "Tropical Isles")) {
                        format = GeoFormat.ARCHIPELAGO; water = 0.44f; relief = 0.60f; moisture = 0.62f; minerals = 0.62f; seed = Random.nextLong(1000, 99999)
                    }
                    PresetPill(tr(lang, "Vale dos Rios", "River Valley")) {
                        format = GeoFormat.VALLEY; water = 0.32f; relief = 0.65f; moisture = 0.70f; minerals = 0.55f; seed = Random.nextLong(1000, 99999)
                    }
                    PresetPill(tr(lang, "Planalto Rico", "Mineral Plateau")) {
                        format = GeoFormat.PLATEAU; water = 0.25f; relief = 0.80f; moisture = 0.42f; minerals = 0.88f; seed = Random.nextLong(1000, 99999)
                    }
                    PresetPill(tr(lang, "Delta Comercial", "Trade Delta")) {
                        format = GeoFormat.DELTA; water = 0.48f; relief = 0.42f; moisture = 0.82f; minerals = 0.45f; seed = Random.nextLong(1000, 99999)
                    }
                }
            }

            val foundButton: @Composable () -> Unit = {
                BrassRibbonButton(
                    text = tr(lang, "Fundar Mundo Vivo", "Found Living World"),
                    icon = Icons.Rounded.Explore,
                    onClick = {
                        val draft = CustomFamilyDraft(
                            householdName = householdName.ifBlank { "Casa da Amendoeira" },
                            members = listOf(
                                CustomMemberDraft(founder1Name.ifBlank { "Lia Moura" }, 32, Vocation.BOATER, ResidentTrait.DEDICATED, ResidentTrait.BRAVE, 0xFF0A5E56L),
                                CustomMemberDraft(founder2Name.ifBlank { "Nara Luz" }, 34, Vocation.GROWER, ResidentTrait.SUPPORTIVE, ResidentTrait.PRUDENT, 0xFF39704FL),
                                CustomMemberDraft(childName.ifBlank { "Ivo Luz" }, 9, Vocation.NONE, ResidentTrait.CURIOUS, ResidentTrait.SOCIABLE, 0xFF8F6214L)
                            )
                        )
                        onCreateWorld(worldName, cityName, mode, params, startType, draft)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("generator_found_button")
                )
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
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (!familyTab) {
                        if (!isLandscape) {
                            presetsBar()
                            minimapBox(Modifier.fillMaxWidth().height(172.dp))
                        }

                        AtlasSegmentedBar(
                            items = listOf(
                                AtlasSegmentItem(GameMode.FREE_SANDBOX, tr(lang, "Modo Livre", "Free Sandbox")),
                                AtlasSegmentItem(GameMode.JOURNEY, tr(lang, "Jornada (6 Eras)", "Journey (6 Eras)"))
                            ),
                            selected = mode,
                            onSelect = { mode = it },
                            accentColor = c.acao,
                            scrollable = false
                        )

                        Text(tr(lang, "Escala do mapa", "Map size"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                        AtlasSegmentedBar(
                            items = listOf(
                                AtlasSegmentItem(LARGE_GRID_SIZE, tr(lang, "Grande · 128×128", "Large · 128×128")),
                                AtlasSegmentItem(CLASSIC_GRID_SIZE, tr(lang, "Clássico · 96×96", "Classic · 96×96"))
                            ),
                            selected = gridSize,
                            onSelect = { gridSize = it },
                            accentColor = c.acao,
                            scrollable = true
                        )

                        GeneratorChoice(
                            label = tr(lang, "Formato geográfico", "Geographic format"),
                            tag = "generator_geography",
                            options = GeoFormat.entries,
                            selected = format,
                            onSelect = { format = it },
                            title = { tr(lang, it.titlePt, it.titleEn) }
                        )

                        GeneratorChoice(
                            label = tr(lang, "Início do mundo", "World start"),
                            tag = "generator_start_type",
                            options = listOf(WorldStartType.SPONTANEOUS, WorldStartType.CONTESTED_BASIN,
                                WorldStartType.FIRST_VILLAGE, WorldStartType.VIRGIN_LAND),
                            selected = startType,
                            onSelect = { startType = it },
                            title = { tr(lang, it.titlePt, it.titleEn) }
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(tr(lang, "Cadeia vulcânica", "Volcanic chain"), style = MaterialTheme.typography.labelLarge,
                                color = c.tinta, modifier = Modifier.weight(1f))
                            Switch(checked = volcanoes, onCheckedChange = { volcanoes = it },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("generator_volcanic_chain"))
                        }
                        Text("${tr(lang, "Densidade de fauna", "Wildlife density")} · ${(faunaDensity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge, color = c.tinta)
                        Slider(value = faunaDensity, onValueChange = { faunaDensity = it }, valueRange = 0f..2f,
                            steps = 7, modifier = Modifier.heightIn(min = 48.dp).testTag("generator_fauna_density"))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = worldName,
                                onValueChange = { worldName = it },
                                label = { Text(tr(lang, "Nome do Atlas", "Atlas Name")) },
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

                        GenSlider(tr(lang, "Água", "Water"), water, 0.2f..0.65f) { water = it }
                        GenSlider(tr(lang, "Relevo", "Relief"), relief, 0.2f..0.9f) { relief = it }
                        GenSlider(tr(lang, "Umidade", "Moisture"), moisture, 0.15f..0.9f) { moisture = it }
                        GenSlider(tr(lang, "Minérios", "Minerals"), minerals, 0.2f..0.9f) { minerals = it }
                    } else {
                        Text(
                            text = tr(lang, "Personalize o lar fundador que abrirá a dinastia da cidade:", "Customize the founding household starting your city's dynasty:"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.tintaSecundaria
                        )
                        OutlinedTextField(value = householdName, onValueChange = { householdName = it }, label = { Text(tr(lang, "Nome da Casa", "Household Name")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = founder1Name, onValueChange = { founder1Name = it }, label = { Text(tr(lang, "Fundador(a) 1 · Barqueiro", "Founder 1 · Boater")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = founder2Name, onValueChange = { founder2Name = it }, label = { Text(tr(lang, "Parceiro(a) 2 · Agricultura", "Partner 2 · Grower")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = childName, onValueChange = { childName = it }, label = { Text(tr(lang, "Filho(a) · Próxima Geração", "Child · Next Generation")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            if (!isLandscape || familyTab) {
                foundButton()
            }
        }
    }
}

@Composable
private fun <T> GeneratorChoice(label: String, tag: String, options: List<T>, selected: T,
    onSelect: (T) -> Unit, title: (T) -> String) {
    val colors = MilTheme.colors
    var expanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.tinta)
        Box {
            Surface(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag),
                shape = RoundedCornerShape(10.dp), color = colors.rebaixo, border = BorderStroke(1.dp, colors.linha)
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title(selected), style = MaterialTheme.typography.bodyMedium, color = colors.tinta, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, tint = colors.acao)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for (option in options) {
                    DropdownMenuItem(text = { Text(title(option)) }, onClick = {
                        expanded = false
                        onSelect(option)
                    }, modifier = Modifier.heightIn(min = 48.dp))
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MilTheme.colors.tintaSecundaria)
    }
}

@Composable
private fun PresetPill(label: String, onClick: () -> Unit) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = c.ouroSuave,
        border = BorderStroke(1.dp, c.lataoFilete),
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.tinta)
        }
    }
}

@Composable
private fun GenSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val c = MilTheme.colors
    val pct = (((value - range.start) / (range.endInclusive - range.start)) * 100f).toInt().coerceIn(0, 100)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.tintaSecundaria, modifier = Modifier.width(72.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = c.latao, activeTrackColor = c.acao),
            modifier = Modifier.weight(1f)
        )
        Text("$pct%", style = MilTheme.mono(sizeSp = 11f, bold = true), color = c.tinta, modifier = Modifier.width(36.dp))
    }
}
