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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.milmargens.sim.*
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

private val TUNIC_SWATCHES = listOf(
    0xFF00685FL, // River Teal
    0xFFB7791FL, // Warm Ochre
    0xFF2563EBL, // Azure Indigo
    0xFFC2410CL, // Terracotta
    0xFF059669L, // Emerald Forest
    0xFF7C3AEDL, // Royal Plum
    0xFFDC2626L, // Crimson Guard
    0xFF475569L  // Slate Stone
)

/**
 * Full interactive Family Creator Dialog (1–8 members) with atomic inline validation:
 * - Founder, optional Partner (>= 18y), Children (>= 16y younger than founder), Elders.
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
                FamilyMemberInput("Helena Solis", 32, Vocation.BUILDER, ResidentTrait.CURIOUS, ResidentTrait.DEDICATED, TUNIC_SWATCHES[0], "founder"),
                FamilyMemberInput("Mateus Solis", 31, Vocation.BOATER, ResidentTrait.SUPPORTIVE, ResidentTrait.BRAVE, TUNIC_SWATCHES[1], "partner"),
                FamilyMemberInput("Clara Solis", 9, Vocation.NONE, ResidentTrait.CURIOUS, ResidentTrait.SOCIABLE, TUNIC_SWATCHES[2], "child")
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.86f)
                .widthIn(max = 560.dp)
                .testTag("family_creator_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(tr(lang, "Criador de Famílias (1–8)", "Family Creator (1–8)"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                        Text(tr(lang, "Personalize linhagem, idades, ofícios e cores", "Customize lineage, ages, crafts & tunics"), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                    }
                }

                OutlinedTextField(
                    value = familyName,
                    onValueChange = { familyName = it },
                    label = { Text(tr(lang, "Nome da Família / Lar", "Family / Household Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(members) { idx, m ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    // Age stepper
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = {
                                            members = members.mapIndexed { i, item ->
                                                if (i == idx) item.copy(age = (item.age - 1).coerceAtLeast(1)) else item
                                            }
                                        }) { Icon(Icons.Rounded.Remove, contentDescription = "-1", tint = c.acao) }
                                        Text("${m.age}${tr(lang, "a", "y")}", style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                        IconButton(onClick = {
                                            members = members.mapIndexed { i, item ->
                                                if (i == idx) item.copy(age = (item.age + 1).coerceAtMost(78)) else item
                                            }
                                        }) { Icon(Icons.Rounded.Add, contentDescription = "+1", tint = c.acao) }
                                    }
                                }

                                if (idx > 0) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(
                                            "partner" to tr(lang, "Parceiro(a)", "Partner"),
                                            "child" to tr(lang, "Filho(a)", "Child"),
                                            "elder" to tr(lang, "Ancião", "Elder")
                                        ).forEach { (roleId, roleLabel) ->
                                            FilterChip(
                                                selected = m.relationRole == roleId,
                                                onClick = {
                                                    val suggestedAge = when (roleId) {
                                                        "partner" -> m.age.coerceAtLeast(20)
                                                        "child" -> m.age.coerceAtMost((founderAge - 16).coerceAtLeast(2))
                                                        else -> m.age.coerceAtLeast(52)
                                                    }
                                                    members = members.mapIndexed { i, item ->
                                                        if (i == idx) item.copy(relationRole = roleId, age = suggestedAge) else item
                                                    }
                                                },
                                                label = { Text(roleLabel, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }

                                // Vocation strip
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        Vocation.GROWER, Vocation.BUILDER, Vocation.BOATER,
                                        Vocation.MINER_SMITH, Vocation.SCHOLAR, Vocation.HEALER,
                                        Vocation.MERCHANT, Vocation.GUARD
                                    ).forEach { voc ->
                                        FilterChip(
                                            selected = m.vocation == voc,
                                            onClick = {
                                                members = members.mapIndexed { i, item -> if (i == idx) item.copy(vocation = voc) else item }
                                            },
                                            label = { Text(tr(lang, voc.namePt, voc.nameEn), style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }

                                // Tunic color swatches
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TUNIC_SWATCHES.forEach { hex ->
                                        val selected = m.outfitHex == hex
                                        Box(
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color(hex))
                                                .border(if (selected) 2.5.dp else 1.dp, if (selected) c.ouro else c.linha, CircleShape)
                                                .clickable {
                                                    members = members.mapIndexed { i, item -> if (i == idx) item.copy(outfitHex = hex) else item }
                                                }
                                        )
                                    }
                                }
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
                                        outfitHex = TUNIC_SWATCHES[nextIdx % TUNIC_SWATCHES.size],
                                        relationRole = "elder"
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(tr(lang, "Adicionar Integrante (${members.size}/8)", "Add Member (${members.size}/8)"))
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(validationError, style = MaterialTheme.typography.labelMedium, color = c.erro)
                }

                Button(
                    onClick = {
                        if (validationError == null) {
                            onCreateFamily(familyName, members)
                            onDismiss()
                        }
                    },
                    enabled = validationError == null,
                    colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("confirm_create_family_btn")
                ) {
                    Text(tr(lang, "Fundar Família na Cidade", "Found Family in City"))
                }
            }
        }
    }
}

/**
 * Resident Identity & Wardrobe Customization + Social Bonds & Memories Viewer.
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

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = c.superficie,
            border = BorderStroke(1.dp, c.linha),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 500.dp)
                .fillMaxHeight(0.80f)
                .testTag("resident_customize_dialog")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr(lang, "Personalizar & Memórias", "Customize & Memories"), style = MaterialTheme.typography.titleLarge, color = c.tinta)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                }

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

                    Text(tr(lang, "Cor da Túnica 3D", "3D Tunic Color"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TUNIC_SWATCHES.forEach { hex ->
                            val selected = outfitHex == hex
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (selected) 3.dp else 1.dp, if (selected) c.ouro else c.linha, CircleShape)
                                    .clickable { outfitHex = hex }
                            )
                        }
                    }

                    HorizontalDivider(color = c.linha)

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
                                    "${if (b.affinity >= 0) "+" else ""}${b.affinity}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (b.affinity >= 0) c.sucesso else c.erro,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = c.linha)
                    val mems = if (lang == com.milmargens.ui.theme.AppLanguage.PT_BR) resident.memoriesPt else resident.memoriesEn
                    Text(tr(lang, "Memórias de Vida (${mems.size})", "Life Memories (${mems.size})"), style = MaterialTheme.typography.titleSmall, color = c.ouro)
                    if (mems.isEmpty()) {
                        Text(tr(lang, "Nenhuma memória marcante registrada ainda.", "No milestone memories recorded yet."), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                    } else {
                        mems.forEach { m ->
                            Text("• $m", style = MaterialTheme.typography.bodySmall, color = c.tintaSecundaria)
                        }
                    }
                }

                Button(
                    onClick = {
                        if (name.trim().isNotBlank()) {
                            onSave(name.trim(), title.trim(), outfitHex)
                            onDismiss()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.acao, contentColor = c.acaoTexto),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(tr(lang, "Salvar Alterações", "Save Changes"))
                }
            }
        }
    }
}
