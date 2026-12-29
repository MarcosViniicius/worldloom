package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

@Composable
fun PowersSheet(
    worldMode: GameMode,
    selectedPower: PowerTool?,
    radius: Int,
    onSelectPower: (PowerTool?) -> Unit,
    onSelectRadius: (Int) -> Unit,
    onSwitchSandboxCopy: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var category by remember { mutableStateOf(PowerCategory.CLIMATE) }
    val tools = remember(category) { PowerTool.entries.filter { it.category == category } }

    val categoryItems = remember(lang) {
        PowerCategory.entries.map { cat ->
            AtlasSegmentItem(
                value = cat,
                label = tr(lang, cat.namePt, cat.nameEn),
                icon = categoryIcon(cat)
            )
        }
    }

    val panelAccent = if (selectedPower?.isCatastrophe == true) c.erro else c.poder

    AtlasPanel(
        accentBorder = panelAccent,
        modifier = modifier
            .fillMaxWidth()
            .testTag("powers_sheet")
    ) {
        // Header with integrated concentric BrushRadiusDial (frees an entire vertical row!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = c.poder, modifier = Modifier.size(18.dp))
                Text(
                    text = tr(lang, "Poderes do Atlas", "Atlas Powers"),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = c.tinta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                BrushRadiusDial(
                    radius = radius,
                    onSelectRadius = onSelectRadius,
                    accent = panelAccent
                )
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }
        }

        if (worldMode == GameMode.JOURNEY) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = c.poderSuave,
                border = BorderStroke(1.dp, c.poder.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr(lang, "Jornada: poderes divinos preservam a conquista.", "Journey: divine powers are sealed."),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.tinta,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onSwitchSandboxCopy) {
                        Text(tr(lang, "Cópia Livre", "Free Copy"), color = c.poder, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        AtlasSegmentedBar(
            items = categoryItems,
            selected = category,
            onSelect = { category = it },
            accentColor = panelAccent,
            scrollable = true
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 106.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(tools, key = { it.name }) { tool ->
                val active = selectedPower == tool
                val locked = worldMode == GameMode.JOURNEY && tool.isDivineSandboxOnly
                val accent = if (tool.isCatastrophe) c.erro else c.poder

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = when {
                        active -> if (tool.isCatastrophe) c.seloLacreSuave else c.poderSuave
                        locked -> c.rebaixo.copy(alpha = 0.7f)
                        else -> c.superficieElevada
                    },
                    border = BorderStroke(
                        width = if (active) 1.8.dp else 1.dp,
                        color = when {
                            active -> accent
                            tool.isCatastrophe -> c.erro.copy(alpha = 0.55f)
                            else -> c.linha
                        }
                    ),
                    modifier = Modifier
                        .heightIn(min = 70.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectPower(if (active) null else tool) }
                        .testTag("power_${tool.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(1.dp, accent.copy(alpha = 0.4f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = powerIcon(tool),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            if (locked) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.tintaMuted, modifier = Modifier.size(14.dp))
                            } else if (tool.isCatastrophe) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = c.erro, modifier = Modifier.size(14.dp))
                            } else if (active) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
                            }
                        }
                        Text(
                            text = tr(lang, tool.namePt, tool.nameEn),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (locked) c.tintaMuted else c.tinta,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tr(lang, tool.descPt, tool.descEn),
                            style = MaterialTheme.typography.labelSmall,
                            color = c.tintaMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun categoryIcon(cat: PowerCategory): ImageVector = when (cat) {
    PowerCategory.TERRAIN -> Icons.Rounded.Terrain
    PowerCategory.BIOMES -> Icons.Rounded.Forest
    PowerCategory.CLIMATE -> Icons.Rounded.Cloud
    PowerCategory.PEOPLE -> Icons.Rounded.AutoAwesome
    PowerCategory.DIPLOMACY -> Icons.Rounded.Public
}

private fun powerIcon(tool: PowerTool): ImageVector = when (tool) {
    PowerTool.RAISE_TERRAIN -> Icons.Rounded.Terrain
    PowerTool.LOWER_TERRAIN -> Icons.Rounded.South
    PowerTool.FLATTEN_TERRACE -> Icons.Rounded.HorizontalRule
    PowerTool.DIG_CANAL -> Icons.Rounded.Waves
    PowerTool.OPEN_SPRING -> Icons.Rounded.WaterDrop
    PowerTool.BUILD_LEVEE_BRUSH -> Icons.Rounded.Shield
    PowerTool.BIOME_FOREST -> Icons.Rounded.Forest
    PowerTool.BIOME_ORCHARD -> Icons.Rounded.Park
    PowerTool.BIOME_HIGHLAND -> Icons.Rounded.Landscape
    PowerTool.SPAWN_FISH -> Icons.Rounded.SetMeal
    PowerTool.SPAWN_POLLINATORS -> Icons.Rounded.EmojiNature
    PowerTool.SPAWN_BOARS -> Icons.Rounded.Pets
    PowerTool.FERTILE_RAIN -> Icons.Rounded.Grain
    PowerTool.GOLDEN_SUN -> Icons.Rounded.WbSunny
    PowerTool.PURE_SPRING -> Icons.Rounded.Spa
    PowerTool.HEAL_VIGOR -> Icons.Rounded.Favorite
    PowerTool.DROUGHT -> Icons.Rounded.Whatshot
    PowerTool.MONSOON_FLOOD -> Icons.Rounded.Flood
    PowerTool.LIGHTNING -> Icons.Rounded.Bolt
    PowerTool.FROST -> Icons.Rounded.AcUnit
    PowerTool.EARTHQUAKE -> Icons.Rounded.Vibration
    PowerTool.ORE_METEORITE -> Icons.Rounded.Public
    PowerTool.FOUND_KINGDOM -> Icons.Rounded.Flag
    PowerTool.SPAWN_RESIDENT -> Icons.Rounded.PersonAdd
    PowerTool.INSPIRE_IDEA -> Icons.Rounded.AutoAwesome
    PowerTool.BOND_FRIENDSHIP -> Icons.Rounded.Handshake
    PowerTool.SPARK_DISPUTE -> Icons.Rounded.LocalFireDepartment
    PowerTool.GOLDEN_PEACE -> Icons.Rounded.VolunteerActivism
    else -> Icons.Rounded.AutoFixHigh
}
