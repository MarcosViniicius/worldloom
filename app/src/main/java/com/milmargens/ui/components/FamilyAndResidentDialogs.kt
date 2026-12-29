package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

private data class TunicSwatch(val hex: Long, val namePt: String, val nameEn: String)

private val TUNIC_SWATCHES = listOf(
    TunicSwatch(0xFF0A5E56L, "Verde-Rio", "River Teal"),
    TunicSwatch(0xFF9E6B18L, "Ocre Real", "Royal Ochre"),
    TunicSwatch(0xFF2563EBL, "Anil", "Azure Indigo"),
    TunicSwatch(0xFFC2410CL, "Terracota", "Terracotta"),
    TunicSwatch(0xFF1F7A4CL, "Esmeralda", "Emerald"),
    TunicSwatch(0xFF7C3AEDL, "Ametista", "Royal Plum"),
    TunicSwatch(0xFFB91C1CL, "Carmim", "Crimson"),
    TunicSwatch(0xFF475569L, "Ardósia", "Slate Stone")
)

/**
 * Interactive Atlas Family Creator Dialog (1–8 members) with accessible named tunic swatches.
 */
@Composable
fun FamilyCreatorDialog(
    onCreateFamily: (String, List<FamilyMemberInput>) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var familyName by remember { mutableStateOf("Casa Solis") }
    var members by remember {
        mutableStateOf(
            listOf(
                FamilyMemberInput("Helena Solis", 32, Vocation.BUILDER, ResidentTrait.CURIOUS, ResidentTrait.DEDICATED, TUNIC_SWATCHES[0].hex, "founder"),
                FamilyMemberInput("Mateus Solis", 31, Vocation.BOATER, ResidentTrait.SUPPORTIVE, ResidentTrait.BRAVE, TUNIC_SWATCHES[1].hex, "partner"),
                FamilyMemberInput("Clara Solis", 9, Vocation.NONE, ResidentTrait.CURIOUS, ResidentTrait.SOCIABLE, TUNIC_SWATCHES[2].hex, "child")
            )
        )
    }

    val founderAge = members.firstOrNull()?.age ?: 30
    val validationError: String? = remember(familyName, members) {
        when {
            familyName.trim().isBlank() -> tr(lang, "Informe o nome da família.", "Enter a family name.")
            members.any { it.name.trim().isBlank() } -> tr(lang, "Todos os integrantes precisam de nome.", "All members require a name.")
            members.any { it.relationRole == "partner" && it.age < 18 } -> tr(lang, "Parceiro(a) deve ter 18 anos ou mais.", "Partner must be 18 or older.")
            members.any { it.relationRole == "child" && founderAge - it.age < 16 } -> tr(lang, "Filho(a) precisa ser ao menos 16 anos mais novo que o fundador.", "Child must be at least 16 years younger than founder.")
            else -> null
        }
    }

    AtlasDialogFrame(
        title = tr(lang, "Fundar Nova Família", "Found New Family"),
        subtitle = tr(lang, "Linhagem de 1 a 8 integrantes com ofícios e túnicas", "Lineage of 1–8 members with crafts & tunics"),
        headerIcon = Icons.Rounded.GroupAdd,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 560.dp,
        heightFraction = 0.87f,
        tag = "family_creator_dialog"
    ) {
        OutlinedTextField(
            value = familyName,
            onValueChange = { familyName = it },
            label = { Text(tr(lang, "Nome da Família / Casa", "Family / House Name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            itemsIndexed(members) { idx, m ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = c.superficieElevada,
                    border = BorderStroke(1.dp, c.linha),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (idx == 0) tr(lang, "Fundador(a) #1", "Founder #1")
                                else "${tr(lang, "Integrante", "Member")} #${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.acao
                            )
                            if (idx > 0) {
                                IconButton(onClick = { members = members.filterIndexed { i, _ -> i != idx } }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = tr(lang, "Remover", "Remove"), tint = c.erro)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = m.name,
                                onValueChange = { txt ->
                                    members = members.mapIndexed { i, item -> if (i == idx) item.copy(name = txt) else item }
                                },
                                label = { Text(tr(lang, "Nome", "Name")) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    members = members.mapIndexed { i, item ->
                                        if (i == idx) item.copy(age = (item.age - 1).coerceAtLeast(1)) else item
                                    }
                                }) { Icon(Icons.Rounded.Remove, contentDescription = "-1", tint = c.acao) }
                                Text("${m.age}${tr(lang, "a", "y")}", style = MilTheme.mono(sizeSp = 12.5f, bold = true), color = c.tinta)
                                IconButton(onClick = {
                                    members = members.mapIndexed { i, item ->
                                        if (i == idx) item.copy(age = (item.age + 1).coerceAtMost(78)) else item
                                    }
                                }) { Icon(Icons.Rounded.Add, contentDescription = "+1", tint = c.acao) }
                            }
                        }

                        if (idx > 0) {
                            AtlasSegmentedBar(
                                items = listOf(
                                    AtlasSegmentItem("partner", tr(lang, "Parceiro(a)", "Partner")),
                                    AtlasSegmentItem("child", tr(lang, "Filho(a)", "Child")),
                                    AtlasSegmentItem("elder", tr(lang, "Ancião", "Elder"))
                                ),
                                selected = m.relationRole,
                                onSelect = { roleId ->
                                    val suggestedAge = when (roleId) {
                                        "partner" -> m.age.coerceAtLeast(20)
                                        "child" -> m.age.coerceAtMost((founderAge - 16).coerceAtLeast(2))
                                        else -> m.age.coerceAtLeast(52)
                                    }
                                    members = members.mapIndexed { i, item ->
                                        if (i == idx) item.copy(relationRole = roleId, age = suggestedAge) else item
                                    }
                                },
                                accentColor = c.latao,
                                scrollable = false
                            )
                        }

                        AtlasSegmentedBar(
                            items = listOf(
                                Vocation.GROWER, Vocation.BUILDER, Vocation.BOATER,
                                Vocation.MINER_SMITH, Vocation.SCHOLAR, Vocation.HEALER,
                                Vocation.MERCHANT, Vocation.GUARD
                            ).map { voc -> AtlasSegmentItem(voc, tr(lang, voc.namePt, voc.nameEn)) },
                            selected = m.vocation,
                            onSelect = { voc ->
                                members = members.mapIndexed { i, item -> if (i == idx) item.copy(vocation = voc) else item }
                            },
                            accentColor = c.acao,
                            scrollable = true
                        )

                        TunicSwatchRow(
                            selectedHex = m.outfitHex,
                            onSelect = { hex ->
                                members = members.mapIndexed { i, item -> if (i == idx) item.copy(outfitHex = hex) else item }
                            }
                        )
                    }
                }
            }
            if (members.size < 8) {
                item {
                    OutlinedButton(
                        onClick = {
                            val nextIdx = members.size + 1
                            members = members + FamilyMemberInput(
                                name = "Morador $nextIdx",
                                age = 24,
                                vocation = Vocation.GROWER,
                                outfitHex = TUNIC_SWATCHES[nextIdx % TUNIC_SWATCHES.size].hex,
                                relationRole = "elder"
                            )
                        },
                        border = BorderStroke(1.dp, c.latao),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, tint = c.latao)
                        Spacer(Modifier.width(6.dp))
                        Text(tr(lang, "Adicionar Integrante (${members.size}/8)", "Add Member (${members.size}/8)"), color = c.tinta)
                    }
                }
            }
        }

        if (validationError != null) {
            Text(validationError, style = MaterialTheme.typography.labelMedium, color = c.erro)
        }

        BrassRibbonButton(
            text = tr(lang, "Fundar Família na Cidade", "Found Family in City"),
            enabled = validationError == null,
            onClick = {
                if (validationError == null) {
                    onCreateFamily(familyName, members)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("confirm_create_family_btn")
        )
    }
}

/**
 * Resident Identity & Wardrobe Customization + Social Bonds & Memories Ledger.
 */
@Composable
fun ResidentCustomizeDialog(
    resident: Resident,
    onSave: (String, String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var name by remember(resident.id) { mutableStateOf(resident.name) }
    var title by remember(resident.id) { mutableStateOf(resident.title) }
    var outfitHex by remember(resident.id) { mutableStateOf(resident.outfitHex) }

    AtlasDialogFrame(
        title = tr(lang, "Identidade & Memórias", "Identity & Memories"),
        subtitle = "${resident.age}${tr(lang, "a", "y")} · ${tr(lang, resident.vocation.namePt, resident.vocation.nameEn)}",
        headerIcon = Icons.Rounded.Badge,
        accentColor = c.latao,
        onDismiss = onDismiss,
        maxWidth = 500.dp,
        heightFraction = 0.82f,
        tag = "resident_customize_dialog"
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(tr(lang, "Nome do Morador", "Resident Name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(tr(lang, "Título Honorário (ex: Mestre do Cais)", "Honorary Title (e.g. Harbor Master)")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            TunicSwatchRow(selectedHex = outfitHex, onSelect = { outfitHex = it })

            CompassDivider(tint = c.linha)

            Text(tr(lang, "Vínculos Sociais (${resident.bonds.size})", "Social Bonds (${resident.bonds.size})"), style = MaterialTheme.typography.titleSmall, color = c.acao)
            if (resident.bonds.isEmpty()) {
                Text(tr(lang, "Ainda construindo laços na praça e no trabalho.", "Still building friendships at the plaza and workplace."), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
            } else {
                resident.bonds.forEach { b ->
                    val label = when (b.kind) {
                        "partner" -> tr(lang, "Parceiro(a)", "Partner")
                        "mentor" -> tr(lang, "Mentor", "Mentor")
                        "rival" -> tr(lang, "Rival", "Rival")
                        else -> tr(lang, "Amigo(a)", "Friend")
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${b.otherName} · $label", style = MaterialTheme.typography.bodySmall, color = c.tinta)
                        Text(
                            "${if (b.affinity >= 0) "▲+" else "▼"}${b.affinity}",
                            style = MilTheme.mono(sizeSp = 11.5f, bold = true),
                            color = if (b.affinity >= 0) c.sucesso else c.erro
                        )
                    }
                }
            }

            CompassDivider(tint = c.linha)
            val mems = if (lang == com.milmargens.ui.theme.AppLanguage.PT_BR) resident.memoriesPt else resident.memoriesEn
            Text(tr(lang, "Memórias de Vida (${mems.size})", "Life Memories (${mems.size})"), style = MaterialTheme.typography.titleSmall, color = c.latao)
            if (mems.isEmpty()) {
                Text(tr(lang, "Nenhuma memória marcante registrada ainda.", "No milestone memories recorded yet."), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
            } else {
                mems.forEach { m ->
                    Text("✦ $m", style = MaterialTheme.typography.bodySmall, color = c.tintaSecundaria)
                }
            }
        }

        BrassRibbonButton(
            text = tr(lang, "Salvar Alterações", "Save Changes"),
            enabled = name.trim().isNotBlank(),
            onClick = {
                if (name.trim().isNotBlank()) {
                    onSave(name.trim(), title.trim(), outfitHex)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Accessible Colorblind-Friendly Tunic Color Selector: shows selected checkmark AND color name!
 */
@Composable
private fun TunicSwatchRow(selectedHex: Long, onSelect: (Long) -> Unit) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val activeSwatch = TUNIC_SWATCHES.find { it.hex == selectedHex }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(tr(lang, "Túnica 3D", "3D Tunic"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
            if (activeSwatch != null) {
                Text(tr(lang, activeSwatch.namePt, activeSwatch.nameEn), style = MaterialTheme.typography.labelSmall, color = c.latao, fontWeight = FontWeight.Bold)
            }
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TUNIC_SWATCHES.forEach { sw ->
                val selected = selectedHex == sw.hex
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(sw.hex))
                        .border(if (selected) 2.5.dp else 1.dp, if (selected) c.latao else c.linha, CircleShape)
                        .clickable { onSelect(sw.hex) }
                ) {
                    if (selected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = tr(lang, sw.namePt, sw.nameEn),
                            tint = Color(0xFFFFFBF2),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
