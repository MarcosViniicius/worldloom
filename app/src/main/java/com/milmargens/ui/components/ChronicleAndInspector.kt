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
import androidx.compose.ui.graphics.Color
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

/**
 * Refined Atlas Citizen Inspector Card with brass tunic medallion, 3 visual VitalBarRows
 * (no cryptic abbreviations), and clear icon-labeled quick actions.
 */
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

    AtlasPanel(
        cornerRadius = 16.dp,
        drawCorners = false,
        accentBorder = c.latao,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .padding(horizontal = 8.dp)
            .testTag("resident_inspector_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(resident.outfitHex))
                    .border(2.dp, c.latao, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = resident.name.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = Color(0xFFFFFBF2)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (resident.title.isNotBlank()) "${resident.name} · ${resident.title}" else resident.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily, fontWeight = FontWeight.Bold),
                    color = c.tinta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${resident.age}${tr(lang, "a", "y")} · ${tr(lang, resident.masteryRankPt(), resident.masteryRankEn())} ${tr(lang, resident.vocation.namePt, resident.vocation.nameEn)} · ${tr(lang, resident.statusPt, resident.statusEn)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.tintaSecundaria,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { onAction("favorite") }, modifier = Modifier.testTag("resident_favorite_btn")) {
                Icon(
                    if (resident.favorited) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = tr(lang, "Favoritar", "Favorite"),
                    tint = c.latao
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
            }
        }

        // 3 clear labeled vital bars (Food, Health, Mood)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VitalBarRow(
                icon = Icons.Rounded.BakeryDining,
                label = tr(lang, "Comida", "Food"),
                percent = resident.food,
                barColor = c.sucesso,
                modifier = Modifier.weight(1f)
            )
            VitalBarRow(
                icon = Icons.Rounded.Favorite,
                label = tr(lang, "Saúde", "Health"),
                percent = resident.health,
                barColor = c.acao,
                modifier = Modifier.weight(1f)
            )
            VitalBarRow(
                icon = Icons.Rounded.SentimentSatisfied,
                label = tr(lang, "Humor", "Mood"),
                percent = resident.mood,
                barColor = c.ouro,
                modifier = Modifier.weight(1f)
            )
        }

        // Icon-driven tactile action strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InspectorActionPill(
                icon = if (isFollowing) Icons.Rounded.GpsFixed else Icons.Rounded.MyLocation,
                label = if (isFollowing) tr(lang, "Seguindo", "Following") else tr(lang, "Seguir", "Follow"),
                accent = if (isFollowing) c.acao else c.tintaSecundaria,
                active = isFollowing,
                tag = "resident_follow_btn",
                onClick = onFollow
            )
            InspectorActionPill(
                icon = Icons.Rounded.PinDrop,
                label = tr(lang, "Enviar", "Order"),
                accent = c.acao,
                tag = "resident_direct_order_btn",
                onClick = onDirectOrder
            )
            InspectorActionPill(
                icon = Icons.Rounded.AutoAwesome,
                label = tr(lang, "Inspirar", "Inspire"),
                accent = c.latao,
                tag = "resident_inspire_btn",
                onClick = { onAction("inspire") }
            )
            InspectorActionPill(
                icon = Icons.Rounded.Healing,
                label = tr(lang, "Curar", "Heal"),
                accent = c.sucesso,
                tag = "resident_heal_btn",
                onClick = { onAction("heal") }
            )
            InspectorActionPill(
                icon = Icons.Rounded.MonetizationOn,
                label = tr(lang, "Doar", "Grant"),
                accent = c.ouro,
                tag = "resident_grant_btn",
                onClick = { onAction("grant") }
            )
            InspectorActionPill(
                icon = Icons.Rounded.Edit,
                label = tr(lang, "Editar", "Edit"),
                accent = c.tintaSecundaria,
                tag = "resident_edit_btn",
                onClick = onEditResident
            )
            InspectorActionPill(
                icon = Icons.Rounded.AccountTree,
                label = household?.name?.substringAfter("Casa ") ?: tr(lang, "Casa", "House"),
                accent = c.latao,
                tag = "resident_tree_btn",
                onClick = onOpenDynastyTree
            )
        }
    }
}

@Composable
private fun InspectorActionPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    active: Boolean = false,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) c.acaoSuave else c.rebaixo,
        border = BorderStroke(1.dp, if (active) accent else c.linha),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = c.tinta)
        }
    }
}

/**
 * Ledger-style Atlas Chronicle, Citizens & Inventions Drawer with compact header actions
 * that free nearly double the vertical reading area in portrait!
 */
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
    var tab by remember { mutableIntStateOf(0) } // 0=Crônica, 1=Povo, 2=Invenções

    val showGlobalPeople = world.isObserving || world.residents.isEmpty()
    val visiblePeople = remember(world.residents, world.neighbors, world.nomads, showGlobalPeople) {
        if (!showGlobalPeople) world.livingResidents()
        else buildList {
            addAll(world.livingResidents())
            for (city in world.neighbors) addAll(city.residents.filter { it.isAlive })
            for (band in world.nomads) addAll(band.residents.filter { it.isAlive })
        }
    }
    val homeOriginByHousehold = remember(world.households, world.neighbors, world.nomads, lang, showGlobalPeople) {
        buildMap {
            for (h in world.households) put(h.id, h.name)
            if (showGlobalPeople) {
                for (city in world.neighbors) for (h in city.households) put(h.id, "${h.name} · ${city.name}")
                val nomadLabel = tr(lang, "Nômade", "Nomad")
                for (band in world.nomads) for (h in band.households) put(h.id, "${h.name} · $nomadLabel")
            }
        }
    }

    val tabItems = remember(lang, world.chronicle.size, visiblePeople.size, world.inventions.size) {
        listOf(
            AtlasSegmentItem(0, "${tr(lang, "Crônica", "Log")} (${world.chronicle.size})", Icons.Rounded.HistoryEdu),
            AtlasSegmentItem(1, "${tr(lang, "Povo", "People")} (${visiblePeople.size})", Icons.Rounded.Groups),
            AtlasSegmentItem(2, "${tr(lang, "Saber", "Tech")} (${world.inventions.size})", Icons.Rounded.Lightbulb)
        )
    }

    AtlasPanel(
        accentBorder = c.latao,
        modifier = modifier
            .fillMaxWidth()
            .testTag("chronicle_sheet")
    ) {
        // Header + Compact Tactical Action Medallions (Branch, A/B, +Family, Dynasty)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(lang, "Crônica & Linhagens", "Chronicle & Lore"),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = c.tinta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tr(lang, "Saber", "Lore")} ${world.knowledgePoints} · ${world.inventions.size}/${InventionCatalog.all.size}",
                    style = MilTheme.mono(sizeSp = 10.5f, bold = true),
                    color = c.latao
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onCreateBranch, modifier = Modifier.testTag("create_branch_button")) {
                    Icon(Icons.Rounded.AccountTree, contentDescription = tr(lang, "Outro Futuro", "Branch Timeline"), tint = c.poder, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenComparator, modifier = Modifier.testTag("open_comparator_button")) {
                    Icon(Icons.Rounded.CompareArrows, contentDescription = tr(lang, "Comparar A/B", "A/B Compare"), tint = c.acao, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenFamilyCreator, modifier = Modifier.testTag("open_family_creator_button")) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = tr(lang, "Criar Família", "Create Family"), tint = c.latao, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenDynastyTree, modifier = Modifier.testTag("open_dynasty_tree_button")) {
                    Icon(Icons.Rounded.Diversity3, contentDescription = tr(lang, "Árvore Genealógica", "Dynasty Tree"), tint = c.latao, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }
        }

        AtlasSegmentedBar(
            items = tabItems,
            selected = tab,
            onSelect = { tab = it },
            accentColor = c.latao,
            scrollable = false
        )

        when (tab) {
            0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(world.chronicle, key = { it.id }) { entry ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onJumpToCell(entry.focusX, entry.focusY) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "ERA ${romanEra(entry.era)} · ${tr(lang, "DIA", "DAY")} ${entry.day} · ${tr(lang, entry.season.namePt, entry.season.nameEn).uppercase()}",
                                    style = MilTheme.mono(sizeSp = 9.5f, bold = true),
                                    color = c.latao
                                )
                                Text(
                                    text = tr(lang, entry.textPt, entry.textEn),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tinta
                                )
                            }
                            Icon(Icons.Rounded.Place, contentDescription = null, tint = c.acao.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(visiblePeople, key = { it.id }) { r ->
                    val homeLabel = homeOriginByHousehold[r.householdId] ?: ""
                    val statusText = if (world.mode == GameMode.STORY) tr(lang, r.statusPt, r.statusEn)
                        else tr(lang, r.action.pt, r.action.en)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, if (r.favorited) c.latao else c.linha),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectResident(r.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(r.outfitHex))
                                    .border(1.5.dp, if (r.favorited) c.latao else c.lataoFilete, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(r.name.take(1).uppercase(), style = MaterialTheme.typography.labelLarge, color = Color(0xFFFFFBF2))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${r.name} (${r.age}${tr(lang, "a", "y")})", style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                    if (r.favorited) Icon(Icons.Rounded.Star, contentDescription = null, tint = c.latao, modifier = Modifier.size(13.dp))
                                }
                                Text(
                                    text = "${tr(lang, r.masteryRankPt(), r.masteryRankEn())} ${tr(lang, r.vocation.namePt, r.vocation.nameEn)} · $homeLabel",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tintaMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(statusText, style = MaterialTheme.typography.labelSmall, color = c.acao, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text("${r.mood}%", style = MilTheme.mono(sizeSp = 12f, bold = true), color = if (r.mood < 40) c.erro else c.acao)
                        }
                    }
                }
            }

            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(InventionCatalog.all, key = { it.id }) { inv ->
                    val rec = world.inventions.find { it.inventionId == inv.id }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (rec != null) c.ouroSuave else c.rebaixo.copy(alpha = 0.72f),
                        border = BorderStroke(1.dp, if (rec != null) c.latao else c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${if (rec != null) "✦ " else ""}Era ${romanEra(inv.era)} · ${tr(lang, inv.namePt, inv.nameEn)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (rec != null) c.tinta else c.tintaMuted,
                                    modifier = Modifier.weight(1f)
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
                                    color = c.latao,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Parchment Plaza Audience Decree (replaces generic Material AlertDialog).
 */
@Composable
fun AudienceDialog(
    audience: AudienceEvent,
    onResolve: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AtlasDialogFrame(
        title = tr(lang, audience.titlePt, audience.titleEn),
        subtitle = "${audience.speakerName} · ${tr(lang, audience.speakerRolePt, audience.speakerRoleEn)}",
        headerIcon = Icons.Rounded.Gavel,
        accentColor = c.latao,
        onDismiss = onDismiss,
        widthFraction = 0.92f,
        heightFraction = 0f,
        maxWidth = 460.dp,
        tag = "audience_dialog"
    ) {
        Text(
            text = tr(lang, audience.descPt, audience.descEn),
            style = MaterialTheme.typography.bodyMedium,
            color = c.tintaSecundaria
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            audience.options.forEach { opt ->
                Surface(
                    onClick = { onResolve(opt.id) },
                    shape = RoundedCornerShape(12.dp),
                    color = c.superficieElevada,
                    border = BorderStroke(1.2.dp, c.acao),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr(lang, opt.labelPt, opt.labelEn), style = MaterialTheme.typography.titleSmall, color = c.acao, modifier = Modifier.weight(1f))
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.acao, modifier = Modifier.size(18.dp))
                        }
                        Text(tr(lang, opt.effectPt, opt.effectEn), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                    }
                }
            }
        }
        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
            Text(tr(lang, "Decidir depois", "Decide later"), color = c.tintaSecundaria)
        }
    }
}

/**
 * Hydrological Crisis Decree for the First Flood (F01) with clear consequence tags.
 */
@Composable
fun FirstFloodDialog(
    onDecide: (String) -> Unit,
    onInspectGarden: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AtlasDialogFrame(
        title = tr(lang, "A Primeira Cheia", "The First Flood"),
        subtitle = tr(lang, "Déficit de 4 porções/dia na horta baixa", "4 portions/day deficit at the low garden"),
        headerIcon = Icons.Rounded.Water,
        accentColor = c.informacao,
        onDismiss = onDismiss,
        widthFraction = 0.92f,
        heightFraction = 0f,
        maxWidth = 460.dp,
        tag = "first_flood_dialog"
    ) {
        Text(
            text = tr(
                lang,
                "A horta baixa alagou por 6 dias (8 produzidas vs 12 necessárias). O celeiro guarda 24 porções de reserva.",
                "The low garden flooded for 6 days (8 produced vs 12 needed). The granary holds 24 reserve portions."
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = c.tintaSecundaria
        )
        BrassRibbonButton(
            text = tr(lang, "Abrir reserva do celeiro", "Open granary reserve"),
            subtitle = tr(lang, "▲ Garante refeições · Protege confiança", "▲ Feeds citizens · Protects trust"),
            onClick = { onDecide("open") },
            modifier = Modifier.fillMaxWidth().testTag("f01_open_reserve")
        )
        OutlinedButton(
            onClick = { onDecide("closed") },
            border = BorderStroke(1.dp, c.linhaForte),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("f01_keep_closed")
        ) {
            Text(tr(lang, "Manter reserva fechada", "Keep reserve closed"), color = c.tinta)
        }
        OutlinedButton(
            onClick = { onDecide("delegated") },
            border = BorderStroke(1.dp, c.latao),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("f01_delegate")
        ) {
            Text(tr(lang, "Delegar decisão ao conselho", "Delegate decision to council"), color = c.latao)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { onDismiss(); onInspectGarden() }, modifier = Modifier.testTag("f01_inspect_garden")) {
                Icon(Icons.Rounded.Place, contentDescription = null, tint = c.informacao, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(tr(lang, "Ver horta no mapa", "Inspect garden"), color = c.informacao)
            }
            TextButton(onClick = onDismiss) {
                Text(tr(lang, "Depois", "Later"), color = c.tintaSecundaria)
            }
        }
    }
}

/**
 * Cartographic Compass Goal Decree.
 */
@Composable
fun GoalTipDialog(
    goal: GuidedGoal,
    onGoToTab: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AtlasDialogFrame(
        title = tr(lang, goal.titlePt, goal.titleEn),
        subtitle = "${tr(lang, "Etapa", "Milestone")} ${romanEra(goal.step)}",
        headerIcon = Icons.Rounded.Explore,
        accentColor = c.acao,
        onDismiss = onDismiss,
        widthFraction = 0.88f,
        heightFraction = 0f,
        maxWidth = 420.dp,
        tag = "goal_tip_dialog"
    ) {
        Text(tr(lang, goal.hintPt, goal.hintEn), style = MaterialTheme.typography.bodyMedium, color = c.tintaSecundaria)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, c.linhaForte),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(tr(lang, "Fechar", "Close"), color = c.tinta)
            }
            BrassRibbonButton(
                text = tr(lang, "Ir agora", "Go now"),
                onClick = { onDismiss(); onGoToTab(goal.suggestedTab) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}
