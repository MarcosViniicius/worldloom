package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.milmargens.sim.*
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

@Composable
fun ResidentInspectorCard(
    resident: Resident,
    household: Household?,
    isFollowing: Boolean,
    onFollow: () -> Unit,
    onAction: (String) -> Unit,
    onDirectOrder: () -> Unit,
    onEditResident: () -> Unit,
    onOpenDynastyTree: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, c.acao),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(horizontal = 8.dp)
            .testTag("resident_inspector_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(resident.outfitHex)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resident.name.take(1),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (resident.title.isNotBlank()) "${resident.name} · ${resident.title}" else resident.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = c.tinta,
                            maxLines = 1
                        )
                        Text("· ${resident.age}${tr(lang, "a", "y")} · ${tr(lang, resident.masteryRankPt(), resident.masteryRankEn())}", style = MaterialTheme.typography.labelSmall, color = c.ouro, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = "${tr(lang, resident.statusPt, resident.statusEn)} · Int ${resident.intelligence} · ${tr(lang, "Inv", "Inv")} ${resident.inventionsCount} · ${tr(lang, "Laços", "Bonds")} ${resident.bonds.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tintaSecundaria,
                        maxLines = 1
                    )
                    Text(
                        text = "${tr(lang, resident.vocation.namePt, resident.vocation.nameEn)} · ${tr(lang, "Com", "Food")} ${resident.food}% · ${tr(lang, "Saú", "Hlth")} ${resident.health}% · ${tr(lang, "Hum", "Mood")} ${resident.mood}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tintaMuted,
                        maxLines = 1
                    )
                }
                IconButton(onClick = { onAction("favorite") }, modifier = Modifier.testTag("resident_favorite_btn")) {
                    Icon(
                        if (resident.favorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = tr(lang, "Favoritar", "Favorite"),
                        tint = c.ouro
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }

            // 1-Tap Quick Action Pills (Single compact scrollable strip)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(onClick = onFollow, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_follow_btn")) {
                    Text(if (isFollowing) tr(lang, "Seguindo ✓", "Following ✓") else tr(lang, "Seguir", "Follow"), style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(onClick = onDirectOrder, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_direct_order_btn")) {
                    Text(tr(lang, "Enviar Mapa", "Map Order"), style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(onClick = { onAction("inspire") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_inspire_btn")) {
                    Text(tr(lang, "Inspirar", "Inspire"), style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(onClick = { onAction("heal") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_heal_btn")) {
                    Text(tr(lang, "Curar", "Heal"), style = MaterialTheme.typography.labelSmall)
                }
                FilledTonalButton(onClick = { onAction("grant") }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_grant_btn")) {
                    Text(tr(lang, "Doar $", "Grant $"), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onEditResident, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.testTag("resident_edit_btn")) {
                    Text(tr(lang, "Editar & Laços", "Edit & Bonds"), style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = onOpenDynastyTree, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("${tr(lang, "Árvore", "Tree")} (${household?.name?.substringAfter("Casa ") ?: ""})", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun MiniStatPill(label: String, value: String, color: Color, modifier: Modifier) {
    val c = MilTheme.colors
    Surface(shape = RoundedCornerShape(10.dp), color = c.rebaixo, modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
            Text(value, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun ChronicleSheet(
    world: WorldSnapshot,
    onJumpToCell: (Int, Int) -> Unit,
    onSelectResident: (Int) -> Unit,
    onCreateBranch: () -> Unit,
    onOpenComparator: () -> Unit,
    onOpenDynastyTree: () -> Unit,
    onOpenFamilyCreator: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var tab by remember { mutableIntStateOf(0) } // 0=Crônica, 1=Moradores, 2=Invenções

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chronicle_sheet")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(tr(lang, "Crônica, Saber & Futuros", "Chronicle, Lore & Futures"), style = MaterialTheme.typography.titleMedium, color = c.tinta)
                    Text(
                        text = "${tr(lang, "Saber", "Lore")}: ${world.knowledgePoints} · ${tr(lang, "Invenções", "Inventions")}: ${world.inventions.size}/${InventionCatalog.all.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.ouro
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }

            // Timeline Multiverse & Family Action Bar
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    onClick = onCreateBranch,
                    colors = ButtonDefaults.buttonColors(containerColor = c.poder, contentColor = c.acaoTexto),
                    modifier = Modifier.testTag("create_branch_button")
                ) {
                    Icon(Icons.Rounded.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr(lang, "Outro Futuro", "Branch"), style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(onClick = onOpenComparator, modifier = Modifier.testTag("open_comparator_button")) {
                    Text(tr(lang, "Comparar A/B", "A/B Compare"))
                }
                FilledTonalButton(onClick = onOpenFamilyCreator, modifier = Modifier.testTag("open_family_creator_button")) {
                    Text(tr(lang, "+ Família", "+ Family"))
                }
                FilledTonalButton(onClick = onOpenDynastyTree, modifier = Modifier.testTag("open_dynasty_tree_button")) {
                    Text(tr(lang, "Árvore", "Dynasty"))
                }
            }

            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(tr(lang, "Eventos (${world.chronicle.size})", "Events (${world.chronicle.size})")) })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(tr(lang, "Povo (${world.livingResidents().size})", "People (${world.livingResidents().size})")) })
                FilterChip(selected = tab == 2, onClick = { tab = 2 }, label = { Text(tr(lang, "Invenções (${world.inventions.size})", "Tech (${world.inventions.size})")) })
            }

            when (tab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(world.chronicle, key = { it.id }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onJumpToCell(entry.focusX, entry.focusY) }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${tr(lang, "Dia", "Day")} ${entry.day} · ${tr(lang, entry.season.namePt, entry.season.nameEn)} · Era ${entry.era}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.acao
                                )
                                Text(
                                    text = tr(lang, entry.textPt, entry.textEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tinta
                                )
                            }
                        }
                    }
                }
                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(world.livingResidents(), key = { it.id }) { r ->
                        val hh = world.households.find { it.id == r.householdId }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, if (r.favorited) c.ouro else c.linha),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectResident(r.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${r.name} (${r.age}${tr(lang, "a", "y")})", style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                    Text("${tr(lang, r.masteryRankPt(), r.masteryRankEn())} ${tr(lang, r.vocation.namePt, r.vocation.nameEn)} · Int ${r.intelligence} · ${hh?.name ?: ""}", style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                                    Text(tr(lang, r.statusPt, r.statusEn), style = MaterialTheme.typography.labelSmall, color = c.acao, maxLines = 1)
                                }
                                Text("${r.mood}%", style = MaterialTheme.typography.labelLarge, color = c.acao)
                            }
                        }
                    }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    items(InventionCatalog.all, key = { it.id }) { inv ->
                        val rec = world.inventions.find { it.inventionId == inv.id }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (rec != null) c.ouroSuave else c.rebaixo.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, if (rec != null) c.ouro else c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "${if (rec != null) "★ " else ""}Era ${inv.era} · ${tr(lang, inv.namePt, inv.nameEn)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (rec != null) c.tinta else c.tintaMuted
                                    )
                                    Text(
                                        text = tr(lang, inv.vocation.namePt, inv.vocation.nameEn),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.acao
                                    )
                                }
                                Text(tr(lang, inv.effectPt, inv.effectEn), style = MaterialTheme.typography.bodySmall, color = c.tintaSecundaria)
                                if (rec != null) {
                                    Text(
                                        text = "${tr(lang, "Descoberto por", "Invented by")} ${rec.inventorName} (${tr(lang, "Dia", "Day")} ${rec.dayDiscovered})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.ouro,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudienceDialog(
    audience: AudienceEvent,
    onResolve: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.superficie,
        title = {
            Column {
                Text("${audience.speakerName} · ${tr(lang, audience.speakerRolePt, audience.speakerRoleEn)}", style = MaterialTheme.typography.labelMedium, color = c.ouro)
                Text(tr(lang, audience.titlePt, audience.titleEn), style = MaterialTheme.typography.titleLarge, color = c.tinta)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr(lang, audience.descPt, audience.descEn), style = MaterialTheme.typography.bodyMedium, color = c.tintaSecundaria)
                audience.options.forEach { opt ->
                    Surface(
                        onClick = { onResolve(opt.id) },
                        shape = RoundedCornerShape(14.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.acao),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(tr(lang, opt.labelPt, opt.labelEn), style = MaterialTheme.typography.titleSmall, color = c.acao)
                            Text(tr(lang, opt.effectPt, opt.effectEn), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr(lang, "Decidir depois", "Decide later")) }
        }
    )
}

@Composable
fun FirstFloodDialog(
    onDecide: (String) -> Unit,
    onInspectGarden: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.superficie,
        icon = { Icon(Icons.Rounded.Water, contentDescription = null, tint = c.informacao) },
        title = {
            Text(tr(lang, "A Primeira Cheia · Faltam 4 porções/dia", "The First Flood · 4 portions/day short"), color = c.tinta)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = tr(
                        lang,
                        "A horta baixa alagou por 6 dias (8 produzidas vs 12 de demanda). Livre: 12 · Reserva do celeiro: 24.",
                        "The low garden flooded for 6 days (8 produced vs 12 needed). Free: 12 · Granary reserve: 24."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.tintaSecundaria
                )
                Button(
                    onClick = { onDecide("open") },
                    colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                    modifier = Modifier.fillMaxWidth().testTag("f01_open_reserve")
                ) {
                    Text(tr(lang, "Abrir reserva do celeiro", "Open granary reserve"))
                }
                OutlinedButton(
                    onClick = { onDecide("closed") },
                    border = BorderStroke(1.dp, c.linhaForte),
                    modifier = Modifier.fillMaxWidth().testTag("f01_keep_closed")
                ) {
                    Text(tr(lang, "Manter reserva fechada", "Keep reserve closed"), color = c.tinta)
                }
                OutlinedButton(
                    onClick = { onDecide("delegated") },
                    border = BorderStroke(1.dp, c.ouro),
                    modifier = Modifier.fillMaxWidth().testTag("f01_delegate")
                ) {
                    Text(tr(lang, "Delegar ao conselho", "Delegate to council"), color = c.ouro)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onInspectGarden() }, modifier = Modifier.testTag("f01_inspect_garden")) {
                Text(tr(lang, "Ver horta alagada", "Inspect garden"), color = c.informacao)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(lang, "Depois", "Later")) }
        }
    )
}

@Composable
fun GoalTipDialog(
    goal: GuidedGoal,
    onGoToTab: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.superficie,
        icon = { Icon(Icons.Rounded.Explore, contentDescription = null, tint = c.acao) },
        title = {
            Text("${tr(lang, "Objetivo", "Goal")} ${goal.step}: ${tr(lang, goal.titlePt, goal.titleEn)}", color = c.tinta)
        },
        text = {
            Text(tr(lang, goal.hintPt, goal.hintEn), style = MaterialTheme.typography.bodyMedium, color = c.tintaSecundaria)
        },
        confirmButton = {
            Button(
                onClick = { onDismiss(); onGoToTab(goal.suggestedTab) },
                colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto)
            ) {
                Text(tr(lang, "Ir agora", "Go now"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr(lang, "Fechar", "Close")) }
        }
    )
}

@Composable
fun DynastyTreeDialog(world: WorldSnapshot, onSelectResident: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.78f).widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Árvore Genealógica & Lares", "Dynasty Tree & Households"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    items(world.households, key = { it.id }) { hh ->
                        val members = world.residents.filter { it.householdId == hh.id }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${hh.name} · Nv.${hh.houseLevel}", style = MaterialTheme.typography.titleSmall, color = c.acao)
                                    Text("$${hh.coins}", style = MaterialTheme.typography.labelLarge, color = c.ouro)
                                }
                                members.forEach { m ->
                                    val parentName = m.parentId?.let { pid -> world.residents.find { it.id == pid }?.name }
                                    val partnerName = m.partnerId?.let { pid -> world.residents.find { it.id == pid }?.name }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { onSelectResident(m.id); onDismiss() }
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "${if (!m.isAlive) "† " else ""}${m.name} (${m.age}${tr(lang, "a", "y")})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = if (m.isAlive) c.tinta else c.tintaMuted
                                            )
                                            val ties = buildList {
                                                if (partnerName != null) add("${tr(lang, "Parceiro(a)", "Partner")}: $partnerName")
                                                if (parentName != null) add("${tr(lang, "Desc. de", "Child of")}: $parentName")
                                            }.joinToString(" · ")
                                            if (ties.isNotEmpty()) {
                                                Text(ties, style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
                                            }
                                        }
                                        Text(tr(lang, m.masteryRankPt(), m.masteryRankEn()), style = MaterialTheme.typography.labelSmall, color = c.ouro)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BranchComparatorDialog(
    branches: List<BranchComparisonSummary>,
    onLoadBranch: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var leftIdx by remember(branches) { mutableIntStateOf(0) }
    var rightIdx by remember(branches) { mutableIntStateOf(if (branches.size > 1) 1 else 0) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.84f).widthIn(max = 580.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Comparador A/B de Futuros", "A/B Futures Comparator"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                if (branches.isEmpty()) {
                    Text(tr(lang, "Use 'Outro Futuro' na Crônica para ramificar e comparar duas linhas do tempo lado a lado.", "Use 'Branch' in Chronicle to fork and compare two timelines side by side."), style = MaterialTheme.typography.bodyMedium, color = c.tintaSecundaria)
                } else {
                    if (branches.size >= 2) {
                        val a = branches[leftIdx.coerceIn(branches.indices)]
                        val b = branches[rightIdx.coerceIn(branches.indices)]
                        // Side-by-Side A vs B Comparison Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.2.dp, c.acao),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("A: ${a.label}", style = MaterialTheme.typography.labelLarge, color = c.acao, modifier = Modifier.weight(1f), maxLines = 1)
                                    Text("B: ${b.label}", style = MaterialTheme.typography.labelLarge, color = c.ouro, modifier = Modifier.weight(1f), maxLines = 1)
                                }
                                CompareMetricRow(tr(lang, "Era / Dia", "Era / Day"), "E${a.era} · D${a.currentDay}", "E${b.era} · D${b.currentDay}")
                                CompareMetricRow(tr(lang, "População", "Population"), "${a.population}", "${b.population}")
                                CompareMetricRow(tr(lang, "Cofre / Imp.", "Coins / Tax"), "$${a.treasury} (${a.craftTaxRate}%)", "$${b.treasury} (${b.craftTaxRate}%)")
                                CompareMetricRow(tr(lang, "Conf. / Humor", "Trust / Mood"), "${a.trust}% / ${a.avgMood}%", "${b.trust}% / ${b.avgMood}%")
                                CompareMetricRow(tr(lang, "Invenções", "Inventions"), "${a.inventionsCount}", "${b.inventionsCount}")
                                CompareMetricRow(tr(lang, "Sobr. / Mon.", "Est. / Mon."), "${a.sobradoCount} / ${a.monumentCount}", "${b.sobradoCount} / ${b.monumentCount}")
                                HorizontalDivider(color = c.linha)
                                Text(
                                    text = "${tr(lang, "Destino de", "Fate of")} ${a.featuredResidentName}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.tintaMuted
                                )
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("A: ${tr(lang, a.featuredResidentFatePt, a.featuredResidentFateEn)}", style = MaterialTheme.typography.labelSmall, color = c.acao, modifier = Modifier.weight(1f))
                                    Text("B: ${tr(lang, b.featuredResidentFatePt, b.featuredResidentFateEn)}", style = MaterialTheme.typography.labelSmall, color = c.ouro, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Text(tr(lang, "Linhas do Tempo Salvas (toque A / B ou Abrir)", "Saved Timelines (pick A / B or Open)"), style = MaterialTheme.typography.labelMedium, color = c.tintaMuted)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(branches.indices.toList(), key = { branches[it].id }) { idx ->
                            val b = branches[idx]
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.superficieElevada,
                                border = BorderStroke(1.dp, if (idx == leftIdx) c.acao else if (idx == rightIdx) c.ouro else c.linha),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(b.label, style = MaterialTheme.typography.titleSmall, color = c.tinta, modifier = Modifier.weight(1f))
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            if (branches.size >= 2) {
                                                FilterChip(selected = idx == leftIdx, onClick = { leftIdx = idx }, label = { Text("A", style = MaterialTheme.typography.labelSmall) })
                                                FilterChip(selected = idx == rightIdx, onClick = { rightIdx = idx }, label = { Text("B", style = MaterialTheme.typography.labelSmall) })
                                            }
                                            TextButton(onClick = { onLoadBranch(b.id); onDismiss() }) {
                                                Text(tr(lang, "Abrir", "Open"), color = c.acao)
                                            }
                                        }
                                    }
                                    Text(
                                        text = "Era ${b.era} · D${b.currentDay} · ${b.population} ${tr(lang, "hab", "pop")} · $${b.treasury} · ${tr(lang, "Inv", "Tech")} ${b.inventionsCount} · ${tr(lang, "Conf.", "Trust")} ${b.trust}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.tintaSecundaria
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareMetricRow(label: String, aVal: String, bVal: String) {
    val c = MilTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.tintaMuted, modifier = Modifier.weight(0.95f))
        Text(aVal, style = MaterialTheme.typography.labelMedium, color = c.tinta, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(bVal, style = MaterialTheme.typography.labelMedium, color = c.tinta, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}

@Composable
fun StoriesPickerDialog(onSelectStory: (String) -> Unit, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.82f).widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "5 Histórias de Lançamento", "5 Launch Stories"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(LaunchStoryCatalog.stories, key = { it.id }) { story ->
                        Surface(
                            onClick = { onSelectStory(story.id) },
                            shape = RoundedCornerShape(16.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier.fillMaxWidth().testTag("story_${story.id}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(tr(lang, story.titlePt, story.titleEn), style = MaterialTheme.typography.titleMedium, color = c.acao)
                                Text(tr(lang, story.subtitlePt, story.subtitleEn), style = MaterialTheme.typography.bodySmall, color = c.tinta)
                                Text("${tr(lang, "Meta", "Goal")}: ${tr(lang, story.goalPt, story.goalEn)}", style = MaterialTheme.typography.labelSmall, color = c.ouro)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CodexDialog(unlockedIds: Set<String>, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.82f).widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text(tr(lang, "Códice das Margens", "Codex of the Banks"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                        Text("${unlockedIds.size} / ${CodexCatalog.entries.size} ${tr(lang, "descobertas permanentes", "permanent discoveries")}", style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                    }
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    items(CodexCatalog.entries, key = { it.id }) { entry ->
                        val found = unlockedIds.contains(entry.id)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (found) c.ouroSuave else c.rebaixo.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, if (found) c.ouro else c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(
                                    if (found) Icons.Rounded.Verified else Icons.Rounded.HelpOutline,
                                    contentDescription = null,
                                    tint = if (found) c.ouro else c.tintaMuted
                                )
                                Column {
                                    Text(tr(lang, entry.titlePt, entry.titleEn), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                    Text(tr(lang, entry.hintPt, entry.hintEn), style = MaterialTheme.typography.bodySmall, color = c.tintaSecundaria)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SavedWorldsDialog(
    worlds: List<SavedWorldSummary>,
    onLoad: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.78f).widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(tr(lang, "Meus Mundos Salvos", "Saved Worlds"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }
                if (worlds.isEmpty()) {
                    Text(tr(lang, "Nenhum mundo salvo ainda. Crie um novo mundo ou inicie uma História!", "No saved worlds yet. Create a new world or launch a Story!"), style = MaterialTheme.typography.bodyMedium, color = c.tintaSecundaria)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(worlds, key = { it.worldId }) { w ->
                            Surface(
                                onClick = { onLoad(w.worldId) },
                                shape = RoundedCornerShape(14.dp),
                                color = c.superficieElevada,
                                border = BorderStroke(1.dp, c.linha),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${w.worldName} · ${w.cityName}", style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                        Text("Era ${w.era} · ${tr(lang, "Dia", "Day")} ${w.day} · ${w.population} ${tr(lang, "hab", "pop")} · $${w.treasury}", style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                                    }
                                    IconButton(onClick = { onDelete(w.worldId) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(lang, "Apagar", "Delete"), tint = c.erro)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    prefs: AppPreferences,
    exportedJson: String?,
    onUpdatePrefs: ((AppPreferences) -> AppPreferences) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: (String) -> Boolean,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val clipboard = LocalClipboardManager.current
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .fillMaxHeight(0.86f)
                .testTag("settings_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        tr(lang, "Opções & Acessibilidade", "Settings & Accessibility"),
                        style = MaterialTheme.typography.titleLarge,
                        color = c.tinta
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SettingSwitch(tr(lang, "Tema Escuro", "Dark Theme"), prefs.darkTheme) {
                        onUpdatePrefs { p -> p.copy(darkTheme = it) }
                    }
                    SettingSwitch(tr(lang, "Idioma Português (desligar = EN)", "Portuguese (off = EN)"), prefs.languagePt) {
                        onUpdatePrefs { p -> p.copy(languagePt = it) }
                    }
                    SettingSwitch(tr(lang, "Áudio Procedural & Música Adaptativa", "Procedural Audio & Adaptive Music"), prefs.audioEnabled) {
                        onUpdatePrefs { p -> p.copy(audioEnabled = it) }
                    }
                    if (prefs.audioEnabled) {
                        VolumeSliderRow(tr(lang, "Música", "Music"), prefs.musicVolume) { v -> onUpdatePrefs { it.copy(musicVolume = v) } }
                        VolumeSliderRow(tr(lang, "Ambiente", "Ambience"), prefs.ambienceVolume) { v -> onUpdatePrefs { it.copy(ambienceVolume = v) } }
                        VolumeSliderRow(tr(lang, "Efeitos (SFX)", "SFX"), prefs.sfxVolume) { v -> onUpdatePrefs { it.copy(sfxVolume = v) } }
                    }
                    SettingSwitch(tr(lang, "Feedback Tátil (Háptica)", "Haptic Feedback"), prefs.hapticsEnabled) {
                        onUpdatePrefs { p -> p.copy(hapticsEnabled = it) }
                    }
                    SettingSwitch(tr(lang, "Modo Canhoto na Horizontal", "Left-Handed Landscape Rail"), prefs.leftHandedLandscape) {
                        onUpdatePrefs { p -> p.copy(leftHandedLandscape = it) }
                    }
                    SettingSwitch(tr(lang, "Reduzir Movimento (Acessibilidade)", "Reduce Motion (Accessibility)"), prefs.reduceMotion) {
                        onUpdatePrefs { p -> p.copy(reduceMotion = it) }
                    }

                    Text(tr(lang, "Qualidade Gráfica 3D (OpenGL ES 3.0)", "3D Graphics Quality (OpenGL ES 3.0)"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        GraphicsQuality.entries.forEach { q ->
                            FilterChip(
                                selected = prefs.graphicsQuality == q,
                                onClick = { onUpdatePrefs { it.copy(graphicsQuality = q) } },
                                label = { Text(tr(lang, q.namePt, q.nameEn)) }
                            )
                        }
                    }

                    Text(tr(lang, "Iluminação do Planeta 3D", "3D Globe Lighting"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LightMode.entries.forEach { lm ->
                            FilterChip(
                                selected = prefs.lightMode == lm,
                                onClick = { onUpdatePrefs { it.copy(lightMode = lm) } },
                                label = { Text(tr(lang, lm.namePt, lm.nameEn)) }
                            )
                        }
                    }

                    Text("${tr(lang, "Escala de Texto", "Text Scale")}: ${(prefs.textScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = c.tinta)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(1.0f, 1.15f, 1.3f, 1.45f).forEach { sc ->
                            FilterChip(
                                selected = prefs.textScale == sc,
                                onClick = { onUpdatePrefs { it.copy(textScale = sc) } },
                                label = { Text("${(sc * 100).toInt()}%") }
                            )
                        }
                    }

                    HorizontalDivider(color = c.linha, modifier = Modifier.padding(vertical = 4.dp))
                    Text(tr(lang, "Backup do Mundo (JSON)", "World Backup (JSON)"), style = MaterialTheme.typography.titleSmall, color = c.tinta)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onExportJson(); copiedBanner = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(tr(lang, "Gerar JSON", "Export JSON"), style = MaterialTheme.typography.labelMedium)
                        }
                        if (exportedJson != null) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(exportedJson))
                                    copiedBanner = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.acaoTexto),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (copiedBanner) tr(lang, "Copiado ✓", "Copied ✓") else tr(lang, "Copiar JSON", "Copy JSON"),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                    if (exportedJson != null) {
                        OutlinedTextField(
                            value = exportedJson.take(160) + "…",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(tr(lang, "Backup pronto (${exportedJson.length} chars)", "Backup ready (${exportedJson.length} chars)")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = false },
                        label = { Text(tr(lang, "Colar JSON para restaurar mundo", "Paste JSON to import world")) },
                        singleLine = true,
                        isError = importError,
                        supportingText = if (importError) {
                            { Text(tr(lang, "JSON inválido ou incompatível.", "Invalid or incompatible JSON.")) }
                        } else null,
                        trailingIcon = {
                            IconButton(onClick = { if (!onImportJson(importText)) importError = true }) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = "Import", tint = c.acao)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr(lang, "Concluir", "Done"))
                }
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(label: String, value: Float, onChange: (Float) -> Unit) {
    val c = MilTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.tintaSecundaria, modifier = Modifier.width(86.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = c.ouro, activeTrackColor = c.acao),
            modifier = Modifier.weight(1f)
        )
        Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = c.tinta, modifier = Modifier.width(36.dp))
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.superficieElevada,
        border = BorderStroke(1.dp, c.linha),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.tinta, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
