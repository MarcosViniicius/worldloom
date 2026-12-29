package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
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

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("powers_sheet")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header + Radius Chips (0, 1, 3, 5, 9)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = c.poder, modifier = Modifier.size(20.dp))
                    Text(tr(lang, "Poderes do Criador", "Creator Powers"), style = MaterialTheme.typography.titleMedium, color = c.tinta)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(1, 3, 5, 8).forEach { r ->
                        val active = radius == r
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) c.poderSuave else c.rebaixo,
                            border = BorderStroke(1.dp, if (active) c.poder else c.linha),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectRadius(r) }
                        ) {
                            Text(
                                text = "$r",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) c.poder else c.tintaSecundaria,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                    }
                }
            }

            // Journey mode sandbox unlock notice
            if (worldMode == GameMode.JOURNEY) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.poderSuave,
                    border = BorderStroke(1.dp, c.poder.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr(lang, "Modo Jornada: poderes divinos preservam a conquista.", "Journey Mode: divine powers are locked."),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.tinta,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onSwitchSandboxCopy) {
                            Text(tr(lang, "Cópia Livre", "Free Copy"), color = c.poder)
                        }
                    }
                }
            }

            // 5 Category Tabs (covering all 7 drawers alongside Build & Gov)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PowerCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(tr(lang, cat.namePt, cat.nameEn), style = MaterialTheme.typography.labelMedium) }
                    )
                }
            }

            // Power Cards Grid
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(tools, key = { it.name }) { tool ->
                    val active = selectedPower == tool
                    val locked = worldMode == GameMode.JOURNEY && tool.isDivineSandboxOnly
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            active -> c.poderSuave
                            locked -> c.rebaixo.copy(alpha = 0.6f)
                            else -> c.superficieElevada
                        },
                        border = BorderStroke(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) c.poder else if (tool.isCatastrophe) c.erro.copy(alpha = 0.5f) else c.linha
                        ),
                        modifier = Modifier
                            .heightIn(min = 66.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectPower(if (active) null else tool) }
                            .testTag("power_${tool.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = powerIcon(tool),
                                    contentDescription = null,
                                    tint = if (tool.isCatastrophe) c.erro else c.poder,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (locked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.tintaMuted, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                text = tr(lang, tool.namePt, tool.nameEn),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = c.tinta,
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
}

private fun powerIcon(tool: PowerTool): ImageVector = when (tool) {
    PowerTool.RAISE_TERRAIN -> Icons.Rounded.Terrain
    PowerTool.LOWER_TERRAIN -> Icons.Rounded.South
    PowerTool.FLATTEN_TERRACE -> Icons.Rounded.HorizontalRule
    PowerTool.DIG_CANAL, PowerTool.OPEN_SPRING -> Icons.Rounded.Water
    PowerTool.BUILD_LEVEE_BRUSH -> Icons.Rounded.Shield
    PowerTool.BIOME_FOREST, PowerTool.BIOME_ORCHARD -> Icons.Rounded.Forest
    PowerTool.BIOME_HIGHLAND -> Icons.Rounded.Landscape
    PowerTool.SPAWN_FISH, PowerTool.SPAWN_POLLINATORS, PowerTool.SPAWN_BOARS -> Icons.Rounded.Pets
    PowerTool.FERTILE_RAIN -> Icons.Rounded.WaterDrop
    PowerTool.GOLDEN_SUN -> Icons.Rounded.WbSunny
    PowerTool.PURE_SPRING, PowerTool.HEAL_VIGOR -> Icons.Rounded.Favorite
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
    else -> Icons.Rounded.Spa
}
