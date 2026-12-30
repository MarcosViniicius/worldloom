package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

/**
 * Visual Dynasty Lineage Tree with brass generational connectors & household coats.
 */
@Composable
fun DynastyTreeDialog(world: WorldSnapshot, onSelectResident: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val showGlobal = world.isObserving || world.households.isEmpty()
    val allEntries = remember(world.households, world.residents, world.neighbors, world.nomads, showGlobal, lang) {
        if (!showGlobal) {
            world.households.map { hh -> Triple(hh, world.cityName, world.residents.filter { it.householdId == hh.id }) }
        } else buildList {
            for (hh in world.households) add(Triple(hh, world.cityName, world.residents.filter { it.householdId == hh.id }))
            for (city in world.neighbors) {
                for (hh in city.households) add(Triple(hh, city.name, city.residents.filter { it.householdId == hh.id }))
            }
            val nomadTag = tr(lang, "Nômade", "Nomad")
            for (band in world.nomads) {
                for (hh in band.households) add(Triple(hh, nomadTag, band.residents.filter { it.householdId == hh.id }))
            }
        }
    }
    val livingCount = remember(allEntries) { allEntries.sumOf { (_, _, members) -> members.count { it.isAlive } } }
    AtlasDialogFrame(
        title = tr(lang, "Linhagens & Casas", "Dynasties & Houses"),
        subtitle = "${allEntries.size} ${tr(lang, "lares", "households")} · $livingCount ${tr(lang, "vivos", "living")}",
        headerIcon = Icons.Rounded.Diversity3,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        tag = "dynasty_tree_dialog"
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
            items(allEntries, key = { (hh, origin, _) -> "${origin}_${hh.id}" }) { (hh, origin, members) ->
                val founders = members.filter { it.parentId == null }
                val descendants = members.filter { it.parentId != null }
                val ordered = founders + descendants
                val brassLine = c.lataoFilete
                val levelRoman = romanEra(hh.houseLevel.coerceAtLeast(1))
                val houseTitle = if (showGlobal) "${hh.name} ($origin) · Nv.$levelRoman" else "${hh.name} · Nv.$levelRoman"

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.superficieElevada,
                    border = BorderStroke(1.dp, c.linha),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(houseTitle, style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily), color = c.acao)
                            ResourceBadge(Icons.Rounded.MonetizationOn, "${hh.coins}", c.ouro)
                        }
                        ordered.forEach { m ->
                            val isDescendant = m.parentId != null
                            val parentName = m.parentId?.let { pid -> world.residentWithId(pid)?.name }
                            val partnerName = m.partnerId?.let { pid -> world.residentWithId(pid)?.name }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectResident(m.id); onDismiss() }
                                    .drawBehind {
                                        if (isDescendant) {
                                            val lx = 10.dp.toPx()
                                            val cy = size.height * 0.5f
                                            drawLine(brassLine, Offset(lx, 0f), Offset(lx, cy), strokeWidth = 1.6.dp.toPx())
                                            drawLine(brassLine, Offset(lx, cy), Offset(22.dp.toPx(), cy), strokeWidth = 1.6.dp.toPx())
                                        }
                                    }
                                    .padding(start = if (isDescendant) 26.dp else 4.dp, top = 5.dp, bottom = 5.dp, end = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(m.outfitHex))
                                            .border(1.dp, c.latao, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(m.name.take(1), style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFFBF2))
                                    }
                                    Column {
                                        Text(
                                            text = "${if (!m.isAlive) "† " else ""}${m.name} (${m.age}${tr(lang, "a", "y")})",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (m.isAlive) c.tinta else c.tintaMuted
                                        )
                                        val ties = buildList {
                                            if (partnerName != null) add("♥ $partnerName")
                                            if (parentName != null) add("↳ $parentName")
                                        }.joinToString(" · ")
                                        if (ties.isNotEmpty()) {
                                            Text(ties, style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
                                        }
                                    }
                                }
                                Text(tr(lang, m.masteryRankPt(), m.masteryRankEn()), style = MaterialTheme.typography.labelSmall, color = c.latao, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Side-by-Side A/B Futures Comparator highlighting the leading timeline on every metric.
 */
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

    AtlasDialogFrame(
        title = tr(lang, "Comparador A/B de Futuros", "A/B Futures Comparator"),
        subtitle = tr(lang, "Compare escolhas e destinos entre linhas do tempo", "Compare choices & fates across alternate timelines"),
        headerIcon = Icons.Rounded.CompareArrows,
        accentColor = c.acao,
        onDismiss = onDismiss,
        maxWidth = 580.dp,
        tag = "branch_comparator_dialog"
    ) {
        if (branches.isEmpty()) {
            Text(
                tr(lang, "Crie uma ramificação na Crônica ou na Pausa para comparar duas linhas do tempo lado a lado.", "Create a branch in Chronicle or Pause to compare two timelines side by side."),
                style = MaterialTheme.typography.bodyMedium,
                color = c.tintaSecundaria
            )
        } else {
            if (branches.size >= 2) {
                val a = branches[leftIdx.coerceIn(branches.indices)]
                val b = branches[rightIdx.coerceIn(branches.indices)]
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.superficieElevada,
                    border = BorderStroke(1.2.dp, c.acao),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Spacer(Modifier.weight(0.95f))
                            Text("A: ${a.label}", style = MaterialTheme.typography.labelLarge, color = c.acao, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("B: ${b.label}", style = MaterialTheme.typography.labelLarge, color = c.latao, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        CompareMetricRow(tr(lang, "Era & Dia", "Era & Day"), "Era ${romanEra(a.era)} · D${a.currentDay}", "Era ${romanEra(b.era)} · D${b.currentDay}", a.era - b.era)
                        CompareMetricRow(tr(lang, "População", "Population"), "${a.population}", "${b.population}", a.population - b.population)
                        CompareMetricRow(tr(lang, "Tesouro", "Treasury"), "${a.treasury} (${a.craftTaxRate}%)", "${b.treasury} (${b.craftTaxRate}%)", a.treasury - b.treasury)
                        CompareMetricRow(tr(lang, "Confiança", "Trust"), "${a.trust}%", "${b.trust}%", a.trust - b.trust)
                        CompareMetricRow(tr(lang, "Invenções", "Inventions"), "${a.inventionsCount}", "${b.inventionsCount}", a.inventionsCount - b.inventionsCount)
                        CompareMetricRow(tr(lang, "Monumentos", "Monuments"), "${a.monumentCount}", "${b.monumentCount}", a.monumentCount - b.monumentCount)
                        CompassDivider(tint = c.linha)
                        Text("${tr(lang, "Destino de", "Fate of")} ${a.featuredResidentName}:", style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("A: ${tr(lang, a.featuredResidentFatePt, a.featuredResidentFateEn)}", style = MaterialTheme.typography.labelSmall, color = c.acao, modifier = Modifier.weight(1f))
                            Text("B: ${tr(lang, b.featuredResidentFatePt, b.featuredResidentFateEn)}", style = MaterialTheme.typography.labelSmall, color = c.latao, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(1f)) {
                items(branches.indices.toList(), key = { branches[it].id }) { idx ->
                    val b = branches[idx]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.2.dp, if (idx == leftIdx) c.acao else if (idx == rightIdx) c.latao else c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(b.label, style = MaterialTheme.typography.titleSmall, color = c.tinta, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (branches.size >= 2) {
                                        SlotPill("A", idx == leftIdx, c.acao) { leftIdx = idx }
                                        SlotPill("B", idx == rightIdx, c.latao) { rightIdx = idx }
                                    }
                                    TextButton(onClick = { onLoadBranch(b.id); onDismiss() }) {
                                        Text(tr(lang, "Abrir", "Open"), color = c.acao, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Text(
                                text = "Era ${romanEra(b.era)} · D${b.currentDay} · ${b.population} ${tr(lang, "hab", "pop")} · ${b.treasury} ${tr(lang, "ouro", "gold")} · ${b.trust}%",
                                style = MilTheme.mono(sizeSp = 10.5f, bold = false),
                                color = c.tintaSecundaria
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotPill(label: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) color else c.rebaixo,
        border = BorderStroke(1.dp, if (selected) c.lataoFilete else c.linha),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            label,
            style = MilTheme.mono(sizeSp = 11f, bold = true),
            color = if (selected) c.acaoTexto else c.tintaSecundaria,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun CompareMetricRow(label: String, aVal: String, bVal: String, diffAminusB: Int) {
    val c = MilTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.tintaMuted, modifier = Modifier.weight(0.95f))
        Text(
            text = if (diffAminusB > 0) "▲ $aVal" else aVal,
            style = MilTheme.mono(sizeSp = 11f, bold = diffAminusB >= 0),
            color = if (diffAminusB > 0) c.acao else c.tinta,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = if (diffAminusB < 0) "▲ $bVal" else bVal,
            style = MilTheme.mono(sizeSp = 11f, bold = diffAminusB <= 0),
            color = if (diffAminusB < 0) c.latao else c.tinta,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Curated Stories Picker ("Crônicas do Arquipélago" — removes developer jargon "5 Histórias de Lançamento").
 */
@Composable
fun StoriesPickerDialog(onSelectStory: (String) -> Unit, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    AtlasDialogFrame(
        title = tr(lang, "Crônicas do Arquipélago", "Chronicles of the Archipelago"),
        subtitle = tr(lang, "Cenários autorais com desafios e segredos únicos", "Handcrafted worlds with unique trials and lore"),
        headerIcon = Icons.Rounded.AutoStories,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        tag = "stories_picker_dialog"
    ) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(LaunchStoryCatalog.stories.indices.toList(), key = { LaunchStoryCatalog.stories[it].id }) { idx ->
                val story = LaunchStoryCatalog.stories[idx]
                Surface(
                    onClick = { onSelectStory(story.id) },
                    shape = RoundedCornerShape(14.dp),
                    color = c.superficieElevada,
                    border = BorderStroke(1.dp, c.linha),
                    modifier = Modifier.fillMaxWidth().testTag("story_${story.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c.ouroSuave)
                                .border(1.2.dp, c.latao, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(romanEra(idx + 1), style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily), color = c.latao)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(tr(lang, story.titlePt, story.titleEn), style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily), color = c.acao)
                            Text(tr(lang, story.subtitlePt, story.subtitleEn), style = MaterialTheme.typography.bodySmall, color = c.tinta)
                            Text("${tr(lang, "Meta", "Goal")}: ${tr(lang, story.goalPt, story.goalEn)}", style = MaterialTheme.typography.labelSmall, color = c.latao, fontWeight = FontWeight.SemiBold)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = c.acao)
                    }
                }
            }
        }
    }
}

/**
 * Illuminated Codex of Discoveries with progress bar & brass seals.
 */
@Composable
fun CodexDialog(unlockedIds: Set<String>, onDismiss: () -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val total = CodexCatalog.entries.size.coerceAtLeast(1)
    val progress = unlockedIds.size.toFloat() / total.toFloat()

    AtlasDialogFrame(
        title = tr(lang, "Códice das Margens", "Codex of the Banks"),
        subtitle = "${unlockedIds.size} / $total ${tr(lang, "descobertas registradas", "discoveries recorded")}",
        headerIcon = Icons.Rounded.MenuBook,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        tag = "codex_dialog"
    ) {
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = c.latao,
            trackColor = c.rebaixo,
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(CodexCatalog.entries, key = { it.id }) { entry ->
                val found = unlockedIds.contains(entry.id)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (found) c.ouroSuave else c.rebaixo.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, if (found) c.latao else c.linha),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(if (found) c.latao else c.linha.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (found) Icons.Rounded.Verified else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (found) Color(0xFFFFFBF2) else c.tintaMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr(lang, entry.titlePt, entry.titleEn), style = MaterialTheme.typography.titleSmall, color = if (found) c.tinta else c.tintaMuted)
                            Text(tr(lang, entry.hintPt, entry.hintEn), style = MaterialTheme.typography.bodySmall, color = c.tintaSecundaria)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Saved Worlds Vault with destructive ConfirmSealDialog protection before deleting any world!
 */
@Composable
fun SavedWorldsDialog(
    worlds: List<SavedWorldSummary>,
    onLoad: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var pendingDelete by remember { mutableStateOf<SavedWorldSummary?>(null) }

    AtlasDialogFrame(
        title = tr(lang, "Meus Mundos Salvos", "Saved Worlds"),
        subtitle = tr(lang, "Toque num atlas para retomar a civilização", "Tap any atlas to resume its civilization"),
        headerIcon = Icons.Rounded.Inventory2,
        accentColor = c.acao,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        tag = "saved_worlds_dialog"
    ) {
        if (worlds.isEmpty()) {
            Text(
                tr(lang, "Nenhum mundo salvo ainda. Funde um novo arquipélago ou inicie uma Crônica!", "No saved worlds yet. Found a new archipelago or start a Chronicle!"),
                style = MaterialTheme.typography.bodyMedium,
                color = c.tintaSecundaria
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(worlds, key = { it.worldId }) { w ->
                    Surface(
                        onClick = { onLoad(w.worldId) },
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(c.acaoSuave)
                                    .border(1.dp, c.acao, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(romanEra(w.era), style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily), color = c.acao)
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${w.worldName} · ${w.cityName}", style = MaterialTheme.typography.titleSmall, color = c.tinta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${tr(lang, "Dia", "Day")} ${w.day} · ${w.population} ${tr(lang, "hab", "pop")} · ${w.treasury} ${tr(lang, "ouro", "gold")}",
                                    style = MilTheme.mono(sizeSp = 10.5f, bold = false),
                                    color = c.tintaMuted
                                )
                            }
                            IconButton(onClick = { pendingDelete = w }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(lang, "Apagar mundo", "Delete world"), tint = c.erro)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        ConfirmSealDialog(
            title = tr(lang, "Apagar ${target.worldName}?", "Delete ${target.worldName}?"),
            message = tr(
                lang,
                "A cidade de ${target.cityName} (Era ${romanEra(target.era)}, Dia ${target.day}) será removida permanentemente deste aparelho.",
                "The city of ${target.cityName} (Era ${romanEra(target.era)}, Day ${target.day}) will be permanently removed from this device."
            ),
            confirmLabel = tr(lang, "Apagar", "Delete"),
            isDestructive = true,
            onConfirm = {
                onDelete(target.worldId)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

/**
 * Organized 4-Tab Settings & Accessibility Studio:
 * Visual & Audio · Controls & Gestures · Accessibility (Colorblind + High Contrast + Scale) · Save Code.
 */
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
    var tab by remember { mutableIntStateOf(0) } // 0=Visual, 1=Controles, 2=Acessibilidade, 3=Arquivo
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf(false) }
    var copiedBanner by remember { mutableStateOf(false) }

    val tabItems = remember(lang) {
        listOf(
            AtlasSegmentItem(0, tr(lang, "Visual", "Visual"), Icons.Rounded.Palette),
            AtlasSegmentItem(1, tr(lang, "Controles", "Controls"), Icons.Rounded.TouchApp),
            AtlasSegmentItem(2, tr(lang, "Acessib.", "Access"), Icons.Rounded.AccessibilityNew),
            AtlasSegmentItem(3, tr(lang, "Arquivo", "Save"), Icons.Rounded.SaveAlt)
        )
    }

    AtlasDialogFrame(
        title = tr(lang, "Opções do Atlas", "Atlas Settings"),
        headerIcon = Icons.Rounded.Tune,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 540.dp,
        heightFraction = 0.86f,
        tag = "settings_dialog"
    ) {
        AtlasSegmentedBar(
            items = tabItems,
            selected = tab,
            onSelect = { tab = it },
            accentColor = c.latao,
            scrollable = true
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            when (tab) {
                0 -> {
                    SettingSwitch(tr(lang, "Atlas Noturno (Obsidiana & Latão)", "Night Atlas (Obsidian & Brass)"), prefs.darkTheme) {
                        onUpdatePrefs { p -> p.copy(darkTheme = it) }
                    }
                    SettingSwitch(tr(lang, "Idioma Português (desligar = Inglês)", "Portuguese (off = English)"), prefs.languagePt) {
                        onUpdatePrefs { p -> p.copy(languagePt = it) }
                    }
                    SettingSwitch(tr(lang, "Trilha Adaptativa & Sons do Mundo", "Adaptive Soundtrack & World Audio"), prefs.audioEnabled) {
                        onUpdatePrefs { p -> p.copy(audioEnabled = it) }
                    }
                    if (prefs.audioEnabled) {
                        VolumeSliderRow(tr(lang, "Música", "Music"), prefs.musicVolume) { v -> onUpdatePrefs { it.copy(musicVolume = v) } }
                        VolumeSliderRow(tr(lang, "Ambiente", "Ambience"), prefs.ambienceVolume) { v -> onUpdatePrefs { it.copy(ambienceVolume = v) } }
                        VolumeSliderRow(tr(lang, "Efeitos", "SFX"), prefs.sfxVolume) { v -> onUpdatePrefs { it.copy(sfxVolume = v) } }
                    }
                    Text(tr(lang, "Qualidade Visual 3D", "3D Visual Quality"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                    AtlasSegmentedBar(
                        items = GraphicsQuality.entries.map { AtlasSegmentItem(it, tr(lang, it.namePt, it.nameEn)) },
                        selected = prefs.graphicsQuality,
                        onSelect = { q -> onUpdatePrefs { it.copy(graphicsQuality = q) } },
                        accentColor = c.acao,
                        scrollable = false
                    )
                    Text(tr(lang, "Iluminação do Planeta", "Planet Lighting"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                    AtlasSegmentedBar(
                        items = LightMode.entries.map { AtlasSegmentItem(it, tr(lang, it.namePt, it.nameEn)) },
                        selected = prefs.lightMode,
                        onSelect = { lm -> onUpdatePrefs { it.copy(lightMode = lm) } },
                        accentColor = c.latao,
                        scrollable = true
                    )
                }

                1 -> {
                    SettingSwitch(tr(lang, "Resposta Tátil (Vibração)", "Haptic Feedback"), prefs.hapticsEnabled) {
                        onUpdatePrefs { p -> p.copy(hapticsEnabled = it) }
                    }
                    SettingSwitch(tr(lang, "Inverter Arraste da Câmera", "Invert Camera Pan"), prefs.invertCameraPan) {
                        onUpdatePrefs { p -> p.copy(invertCameraPan = it) }
                    }
                    SettingSwitch(tr(lang, "Pintar Só com Toque (arrastar move câmera)", "Tap-Only Paint (drag always pans)"), prefs.tapOnlyPaint) {
                        onUpdatePrefs { p -> p.copy(tapOnlyPaint = it) }
                    }
                    SettingSwitch(tr(lang, "Ergonomia Canhota (Retrato)", "Left-Handed Top Bar (Portrait)"), prefs.leftHandedPortrait) {
                        onUpdatePrefs { p -> p.copy(leftHandedPortrait = it) }
                    }
                    SettingSwitch(tr(lang, "Trilho Canhoto (Horizontal)", "Left-Handed Rail (Landscape)"), prefs.leftHandedLandscape) {
                        onUpdatePrefs { p -> p.copy(leftHandedLandscape = it) }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tr(lang, "Sensibilidade da Câmera", "Camera Sensitivity"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                                Text("${(prefs.cameraSensitivity * 100).toInt()}%", style = MilTheme.mono(sizeSp = 12f, bold = true), color = c.acao)
                            }
                            Slider(
                                value = prefs.cameraSensitivity,
                                onValueChange = { v -> onUpdatePrefs { it.copy(cameraSensitivity = v) } },
                                valueRange = 0.6f..1.6f,
                                colors = SliderDefaults.colors(thumbColor = c.latao, activeTrackColor = c.acao)
                            )
                        }
                    }
                }

                2 -> {
                    Text(tr(lang, "Perfil para Daltonismo (Paleta Okabe-Ito)", "Colorblind Profile (Okabe-Ito)"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                    AtlasSegmentedBar(
                        items = listOf(
                            AtlasSegmentItem("STANDARD", tr(lang, "Padrão", "Standard")),
                            AtlasSegmentItem("DEUTERANOPIA", tr(lang, "Deuter.", "Deuter.")),
                            AtlasSegmentItem("PROTANOPIA", tr(lang, "Protan.", "Protan.")),
                            AtlasSegmentItem("TRITANOPIA", tr(lang, "Tritan.", "Tritan."))
                        ),
                        selected = prefs.colorblindProfile,
                        onSelect = { cb -> onUpdatePrefs { it.copy(colorblindProfile = cb) } },
                        accentColor = c.acao,
                        scrollable = true
                    )
                    SettingSwitch(tr(lang, "Alto Contraste Cartográfico", "High Contrast Cartography"), prefs.highContrast) {
                        onUpdatePrefs { p -> p.copy(highContrast = it) }
                    }
                    SettingSwitch(tr(lang, "Reduzir Movimento & Órbita", "Reduce Motion & Orbit"), prefs.reduceMotion) {
                        onUpdatePrefs { p -> p.copy(reduceMotion = it) }
                    }
                    Text("${tr(lang, "Escala de Texto", "Text Scale")}: ${(prefs.textScale * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = c.tinta)
                    AtlasSegmentedBar(
                        items = listOf(1.0f, 1.15f, 1.3f, 1.45f).map { sc -> AtlasSegmentItem(sc, "${(sc * 100).toInt()}%") },
                        selected = prefs.textScale,
                        onSelect = { sc -> onUpdatePrefs { it.copy(textScale = sc) } },
                        accentColor = c.latao,
                        scrollable = false
                    )
                }

                else -> {
                    Text(
                        text = tr(
                            lang,
                            "Exporte um código completo da sua civilização para guardar fora do aparelho ou restaurar outro atlas.",
                            "Export a complete save code of your civilization to store off-device or restore another atlas."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.tintaSecundaria
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onExportJson(); copiedBanner = false },
                            border = BorderStroke(1.dp, c.latao),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(tr(lang, "Gerar Código", "Generate Code"), color = c.tinta)
                        }
                        if (exportedJson != null) {
                            BrassRibbonButton(
                                text = if (copiedBanner) tr(lang, "Copiado ✓", "Copied ✓") else tr(lang, "Copiar", "Copy"),
                                onClick = {
                                    clipboard.setText(AnnotatedString(exportedJson))
                                    copiedBanner = true
                                },
                                containerColor = c.latao,
                                contentColor = Color(0xFFFFFBF2),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (exportedJson != null) {
                        OutlinedTextField(
                            value = exportedJson.take(120) + "…",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(tr(lang, "Código pronto para cópia", "Code ready to copy")) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importError = false },
                        label = { Text(tr(lang, "Colar código para restaurar mundo", "Paste save code to restore world")) },
                        singleLine = true,
                        isError = importError,
                        supportingText = if (importError) {
                            { Text(tr(lang, "Código inválido ou incompatível.", "Invalid or incompatible save code.")) }
                        } else null,
                        trailingIcon = {
                            IconButton(onClick = { if (!onImportJson(importText)) importError = true }) {
                                Icon(Icons.Rounded.DownloadDone, contentDescription = "Restore", tint = c.acao)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        BrassRibbonButton(
            text = tr(lang, "Concluir", "Done"),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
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
        Text(label, style = MaterialTheme.typography.labelMedium, color = c.tintaSecundaria, modifier = Modifier.width(82.dp))
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(thumbColor = c.latao, activeTrackColor = c.acao),
            modifier = Modifier.weight(1f)
        )
        Text("${(value * 100).toInt()}%", style = MilTheme.mono(sizeSp = 11f, bold = true), color = c.tinta, modifier = Modifier.width(38.dp))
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
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = c.tinta, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }
}
