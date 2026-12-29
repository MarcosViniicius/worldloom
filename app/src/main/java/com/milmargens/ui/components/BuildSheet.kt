package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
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
    var subTab by remember { mutableIntStateOf(0) } // 0 = Obras, 1 = Ramos de Maestria
    var eraFilter by remember { mutableIntStateOf(0) } // 0 = All, 1..6

    val buildable = remember(eraFilter) {
        StructureType.entries.filter { it != StructureType.PLAZA && (eraFilter == 0 || it.era == eraFilter) }
    }

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("build_sheet")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(tr(lang, "Obras & Monumentos", "Structures & Monuments"), style = MaterialTheme.typography.titleMedium, color = c.tinta)
                    Text(
                        text = "${tr(lang, "Mad", "Wood")}:${world.wood} · ${tr(lang, "Ped", "Stn")}:${world.stone} · Fe:${world.metal} · F:${world.tools} · $${world.treasury}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tintaMuted
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = subTab == 0,
                    onClick = { subTab = 0 },
                    label = { Text(tr(lang, "Catálogo (Eras 1–6)", "Catalog (Eras 1–6)")) }
                )
                FilterChip(
                    selected = subTab == 1,
                    onClick = { subTab = 1 },
                    label = { Text(tr(lang, "6 Ramos da Cidade", "6 Mastery Branches")) }
                )
            }

            if (subTab == 0) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = eraFilter == 0,
                        onClick = { eraFilter = 0 },
                        label = { Text(tr(lang, "Todas", "All")) }
                    )
                    (1..6).forEach { era ->
                        FilterChip(
                            selected = eraFilter == era,
                            onClick = { eraFilter = era },
                            label = { Text("Era $era${if (era == 6) " ★" else ""}") }
                        )
                    }
                }

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(buildable, key = { it.name }) { type ->
                        val active = selectedBuild == type
                        val unlocked = world.mode == GameMode.FREE_SANDBOX || type.era <= world.era
                        val affordable = world.mode == GameMode.FREE_SANDBOX ||
                            (world.wood >= type.wood && world.stone >= type.stone && world.metal >= type.metal && world.tools >= type.tools && world.treasury >= type.coins)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) c.acaoSuave else c.superficieElevada,
                            border = BorderStroke(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) c.acao else if (type.isMonument) c.ouro else c.linha
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = unlocked) { onSelectBuild(if (active) null else type) }
                                .testTag("build_${type.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = tr(lang, type.namePt, type.nameEn),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (unlocked) c.tinta else c.tintaMuted
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (type.isMonument) c.ouroSuave else c.rebaixo
                                        ) {
                                            Text(
                                                text = "E${type.era}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (type.isMonument) c.ouro else c.tintaSecundaria,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = tr(lang, type.descPt, type.descEn),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.tintaSecundaria
                                    )
                                    val costText = buildList {
                                        if (type.wood > 0) add("${type.wood}M")
                                        if (type.stone > 0) add("${type.stone}P")
                                        if (type.metal > 0) add("${type.metal}Fe")
                                        if (type.tools > 0) add("${type.tools}F")
                                        if (type.coins > 0) add("$${type.coins}")
                                    }.joinToString(" · ")
                                    Text(
                                        text = if (world.mode == GameMode.FREE_SANDBOX) tr(lang, "Modo Livre (grátis)", "Free Sandbox") else costText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (affordable) c.sucesso else c.erro,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                if (!unlocked) {
                                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = c.tintaMuted)
                                } else if (active) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = c.acao)
                                }
                            }
                        }
                    }
                }
            } else {
                // 6 Collective Specialization Branches (docs/01-experiencia.md)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(SpecializationBranch.entries, key = { it.name }) { branch ->
                        val marks = world.specializationMarks[branch.name] ?: 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, if (marks >= 5) c.ouro else c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(tr(lang, branch.namePt, branch.nameEn), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                    Text("$marks / 5 ★", style = MaterialTheme.typography.labelLarge, color = if (marks >= 2) c.ouro else c.tintaMuted)
                                }
                                LinearProgressIndicator(
                                    progress = { marks / 5f },
                                    color = if (marks >= 5) c.ouro else c.acao,
                                    trackColor = c.rebaixo,
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                                )
                                Text(
                                    text = "Nv.1 (2★): ${tr(lang, branch.tier1Pt, branch.tier1En)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (marks >= 2) c.sucesso else c.tintaMuted
                                )
                                Text(
                                    text = "Nv.2 (5★): ${tr(lang, branch.tier2Pt, branch.tier2En)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (marks >= 5) c.ouro else c.tintaMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
