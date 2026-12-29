package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
fun BuildSheet(
    world: WorldSnapshot,
    selectedBuild: StructureType?,
    onSelectBuild: (StructureType?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var subTab by remember { mutableIntStateOf(0) } // 0 = Catálogo, 1 = Ramos de Maestria
    var eraFilter by remember { mutableIntStateOf(0) } // 0 = All, 1..6

    val buildable = remember(eraFilter) {
        StructureType.entries.filter { it != StructureType.PLAZA && (eraFilter == 0 || it.era == eraFilter) }
    }

    val tabItems = remember(lang) {
        listOf(
            AtlasSegmentItem(0, tr(lang, "Catálogo de Obras", "Structure Catalog"), Icons.Rounded.Foundation),
            AtlasSegmentItem(1, tr(lang, "6 Ramos da Cidade", "6 Mastery Branches"), Icons.Rounded.MilitaryTech)
        )
    }

    AtlasPanel(
        accentBorder = c.acao,
        modifier = modifier
            .fillMaxWidth()
            .testTag("build_sheet")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Rounded.Foundation, contentDescription = null, tint = c.acao, modifier = Modifier.size(18.dp))
                Text(
                    text = tr(lang, "Obras & Monumentos", "Works & Monuments"),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = c.tinta
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
            }
        }

        // Visual Resource Inventory Strip with crisp icons & JetBrains Mono tabular figures
        ResourceStockStrip(
            wood = world.wood,
            stone = world.stone,
            metal = world.metal,
            tools = world.tools,
            treasury = world.treasury
        )

        AtlasSegmentedBar(
            items = tabItems,
            selected = subTab,
            onSelect = { subTab = it },
            accentColor = c.acao,
            scrollable = false
        )

        if (subTab == 0) {
            // Compact Roman-numeral Era Filter Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                EraRibbonChip(
                    label = tr(lang, "Todas", "All"),
                    selected = eraFilter == 0,
                    onClick = { eraFilter = 0 }
                )
                (1..6).forEach { era ->
                    EraRibbonChip(
                        label = if (era == 6) "Era VI ★" else "Era ${romanEra(era)}",
                        selected = eraFilter == era,
                        isGold = era == 6,
                        onClick = { eraFilter = era }
                    )
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(buildable, key = { it.name }) { type ->
                    val active = selectedBuild == type
                    val unlocked = world.mode == GameMode.FREE_SANDBOX || type.era <= world.era
                    val affordable = world.mode == GameMode.FREE_SANDBOX ||
                        (world.wood >= type.wood && world.stone >= type.stone && world.metal >= type.metal && world.tools >= type.tools && world.treasury >= type.coins)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            active -> c.acaoSuave
                            !unlocked -> c.rebaixo.copy(alpha = 0.7f)
                            else -> c.superficieElevada
                        },
                        border = BorderStroke(
                            width = if (active) 1.8.dp else 1.dp,
                            color = when {
                                active -> c.acao
                                type.isMonument -> c.latao
                                else -> c.linha
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectBuild(if (active) null else type) }
                            .testTag("build_${type.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background((if (type.isMonument) c.latao else c.acao).copy(alpha = 0.14f))
                                    .border(1.dp, (if (type.isMonument) c.latao else c.acao).copy(alpha = 0.45f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = structureIcon(type),
                                    contentDescription = null,
                                    tint = if (!unlocked) c.tintaMuted else if (type.isMonument) c.latao else c.acao,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = tr(lang, type.namePt, type.nameEn),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (unlocked) c.tinta else c.tintaMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (type.isMonument) c.ouroSuave else c.rebaixo,
                                        border = BorderStroke(0.8.dp, if (type.isMonument) c.latao else c.linha)
                                    ) {
                                        Text(
                                            text = "Era ${romanEra(type.era)}",
                                            style = MilTheme.mono(sizeSp = 9.5f, bold = true),
                                            color = if (type.isMonument) c.latao else c.tintaSecundaria,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = tr(lang, type.descPt, type.descEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tintaSecundaria,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Clear Resource Cost Badges with explicit deficit indicators!
                                if (!unlocked) {
                                    Text(
                                        text = tr(lang, "Requer Era ${romanEra(type.era)}", "Requires Era ${romanEra(type.era)}"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.alerta,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (world.mode == GameMode.FREE_SANDBOX) {
                                    Text(
                                        text = tr(lang, "Modo Livre · Sem custo", "Free Sandbox · No cost"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.sucesso,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (type.wood > 0) ResourceBadge(Icons.Rounded.Park, "${type.wood}", c.sucesso, isDeficit = world.wood < type.wood)
                                        if (type.stone > 0) ResourceBadge(Icons.Rounded.Landscape, "${type.stone}", c.tintaSecundaria, isDeficit = world.stone < type.stone)
                                        if (type.metal > 0) ResourceBadge(Icons.Rounded.Hardware, "${type.metal}", c.informacao, isDeficit = world.metal < type.metal)
                                        if (type.tools > 0) ResourceBadge(Icons.Rounded.Construction, "${type.tools}", c.poder, isDeficit = world.tools < type.tools)
                                        if (type.coins > 0) ResourceBadge(Icons.Rounded.MonetizationOn, "${type.coins}", c.ouro, isDeficit = world.treasury < type.coins)
                                    }
                                }
                            }

                            when {
                                !unlocked -> Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.tintaMuted, modifier = Modifier.size(18.dp))
                                active -> Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.acao, modifier = Modifier.size(20.dp))
                                !affordable -> Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, tint = c.erro.copy(alpha = 0.75f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else {
            // 6 Collective Mastery Branches with Brass Progress Track
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(SpecializationBranch.entries, key = { it.name }) { branch ->
                    val marks = world.specializationMarks[branch.name] ?: 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, if (marks >= 5) c.latao else c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(tr(lang, branch.namePt, branch.nameEn), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                Text("$marks / 5 ★", style = MilTheme.mono(sizeSp = 12f, bold = true), color = if (marks >= 2) c.latao else c.tintaMuted)
                            }
                            LinearProgressIndicator(
                                progress = { (marks / 5f).coerceIn(0f, 1f) },
                                color = if (marks >= 5) c.latao else c.acao,
                                trackColor = c.rebaixo,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                            Text(
                                text = "Nv.I (2★): ${tr(lang, branch.tier1Pt, branch.tier1En)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (marks >= 2) c.sucesso else c.tintaMuted
                            )
                            Text(
                                text = "Nv.II (5★): ${tr(lang, branch.tier2Pt, branch.tier2En)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (marks >= 5) c.latao else c.tintaMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EraRibbonChip(
    label: String,
    selected: Boolean,
    isGold: Boolean = false,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    val activeCol = if (isGold) c.latao else c.acao
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) activeCol else c.rebaixo,
        border = BorderStroke(1.dp, if (selected) c.lataoFilete else c.linha),
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) c.acaoTexto else c.tintaSecundaria
            )
        }
    }
}

private fun structureIcon(type: StructureType): ImageVector = when {
    type.isMonument -> Icons.Rounded.AccountBalance
    type == StructureType.HOUSE || type == StructureType.TAVERN -> Icons.Rounded.Home
    type == StructureType.GARDEN || type == StructureType.FOREST_CAMP || type == StructureType.CORRAL -> Icons.Rounded.Grass
    type == StructureType.GRANARY || type == StructureType.MARKET -> Icons.Rounded.Storefront
    type == StructureType.DOCK || type == StructureType.BRIDGE || type == StructureType.CUSTOMS_FERRY || type == StructureType.FISHERY -> Icons.Rounded.DirectionsBoat
    type == StructureType.ROAD -> Icons.Rounded.AltRoute
    type == StructureType.LEVEE || type == StructureType.WELL || type == StructureType.CISTERN -> Icons.Rounded.Shield
    type == StructureType.MINE_FORGE || type == StructureType.WORKSHOP || type == StructureType.QUARRY -> Icons.Rounded.Hardware
    type == StructureType.SCHOOL || type == StructureType.TRADE_SCHOOL || type == StructureType.LIBRARY -> Icons.Rounded.MenuBook
    type == StructureType.CLINIC -> Icons.Rounded.LocalHospital
    type == StructureType.PALISADE || type == StructureType.GUARD_POST -> Icons.Rounded.Security
    else -> Icons.Rounded.Foundation
}
