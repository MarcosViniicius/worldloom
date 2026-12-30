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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import kotlin.math.roundToInt

@Composable
fun GovernmentSheet(
    world: WorldSnapshot,
    onCraftTaxChange: (Int) -> Unit,
    onMarketTariffChange: (Int) -> Unit,
    onPropertyTaxChange: (Int) -> Unit,
    onExemptVocation: (Vocation?) -> Unit,
    onBudgetChange: (BudgetAllocation) -> Unit,
    onRegimeChange: (GovernmentRegime) -> Unit,
    onLawChange: (MunicipalLaw, Int) -> Unit,
    onConstitutionChange: (WorldConstitution) -> Unit,
    onHoldFestival: (String) -> Unit,
    onDiplomacyAction: (Int, String) -> Unit,
    onManageCity: (Int) -> Unit = {},
    onObserveOnly: () -> Unit = {},
    onFoundNeighbor: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var subTab by remember { mutableIntStateOf(0) } // 0=Finanças, 1=Leis, 2=Diplomacia, 3=Regras
    var warConfirmCity by remember { mutableStateOf<NeighborCity?>(null) }

    val taxPreview = remember(world.craftTaxRate, world.marketTariffRate, world.propertyTax, world.residents.size, world.households.size) {
        WorldSimulation.computeTaxPreview(world)
    }

    val tabItems = remember(lang) {
        listOf(
            AtlasSegmentItem(0, tr(lang, "Finanças", "Treasury"), Icons.Rounded.MonetizationOn),
            AtlasSegmentItem(1, tr(lang, "Leis", "Laws"), Icons.Rounded.Gavel),
            AtlasSegmentItem(2, tr(lang, "Diplomacia", "Diplomacy"), Icons.Rounded.Handshake),
            AtlasSegmentItem(3, tr(lang, "Regras", "Charter"), Icons.Rounded.MenuBook)
        )
    }

    AtlasPanel(
        accentBorder = c.latao,
        modifier = modifier
            .fillMaxWidth()
            .testTag("government_sheet")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${tr(lang, "Conselho de", "Council of")} ${world.cityName}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily),
                    color = c.tinta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${tr(lang, "Cofre", "Gold")} ${world.treasury} · ${tr(lang, "Conf.", "Trust")} ${world.trust}% · ${tr(lang, world.regime.namePt, world.regime.nameEn)}",
                    style = MilTheme.mono(sizeSp = 10.5f, bold = false),
                    color = c.tintaMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
            }
        }

        AtlasSegmentedBar(
            items = tabItems,
            selected = subTab,
            onSelect = { subTab = it },
            accentColor = c.latao,
            scrollable = true
        )

        when (subTab) {
            0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
                // Live Fiscal Forecast Plaque
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (taxPreview.isWarning) c.seloLacreSuave else c.acaoSuave,
                        border = BorderStroke(1.2.dp, if (taxPreview.isWarning) c.erro else c.acao),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${tr(lang, "Prévia", "Forecast")}: +${taxPreview.estimatedSeasonRevenue} ${tr(lang, "ouro/est.", "gold/ssn")}",
                                    style = MilTheme.mono(sizeSp = 12f, bold = true),
                                    color = c.ouro
                                )
                                Text(
                                    text = "${tr(lang, "Conf.", "Trust")} ${if (taxPreview.estimatedTrustDelta >= 0) "▲+" else "▼"}${taxPreview.estimatedTrustDelta}",
                                    style = MilTheme.mono(sizeSp = 12f, bold = true),
                                    color = if (taxPreview.estimatedTrustDelta >= 0) c.sucesso else c.erro
                                )
                            }
                            Text(
                                text = tr(lang, taxPreview.riskLabelPt, taxPreview.riskLabelEn),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.tinta
                            )
                        }
                    }
                }

                item {
                    TaxSliderCard(
                        title = tr(lang, "Imposto de Ofício", "Craft Income Tax"),
                        valueLabel = "${world.craftTaxRate}%",
                        value = world.craftTaxRate.toFloat(),
                        range = 0f..40f,
                        steps = 7,
                        onStepDown = { onCraftTaxChange((world.craftTaxRate - 5).coerceAtLeast(0)) },
                        onStepUp = { onCraftTaxChange((world.craftTaxRate + 5).coerceAtMost(40)) },
                        onChange = { onCraftTaxChange(it.roundToInt()) },
                        tag = "slider_craft_tax"
                    )
                }

                item {
                    TaxSliderCard(
                        title = tr(lang, "Tarifa de Mercado & Alfândega", "Market & Customs Tariff"),
                        valueLabel = "${world.marketTariffRate}%",
                        value = world.marketTariffRate.toFloat(),
                        range = 0f..30f,
                        steps = 5,
                        onStepDown = { onMarketTariffChange((world.marketTariffRate - 5).coerceAtLeast(0)) },
                        onStepUp = { onMarketTariffChange((world.marketTariffRate + 5).coerceAtMost(30)) },
                        onChange = { onMarketTariffChange(it.roundToInt()) },
                        tag = "slider_market_tariff"
                    )
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr(lang, "Tributo de Sobrados (Nv.II+)", "Estate Tax (Lv.II+)"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { onPropertyTaxChange(world.propertyTax - 1) }) {
                                        Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Decrease", tint = c.acao)
                                    }
                                    Text("${world.propertyTax}", style = MilTheme.mono(sizeSp = 14f, bold = true), color = c.ouro)
                                    IconButton(onClick = { onPropertyTaxChange(world.propertyTax + 1) }) {
                                        Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Increase", tint = c.acao)
                                    }
                                }
                            }
                            Text(tr(lang, "Isentar ofício da tributação:", "Tax-exempt craft:"), style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
                            AtlasSegmentedBar(
                                items = listOf(AtlasSegmentItem<Vocation?>(null, tr(lang, "Nenhum", "None"))) +
                                    listOf(Vocation.GROWER, Vocation.BOATER, Vocation.BUILDER, Vocation.MINER_SMITH).map { voc ->
                                        AtlasSegmentItem<Vocation?>(voc, tr(lang, voc.namePt, voc.nameEn))
                                    },
                                selected = world.exemptVocation,
                                onSelect = onExemptVocation,
                                accentColor = c.acao,
                                scrollable = true
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(tr(lang, "Prioridades de Orçamento", "Budget Priorities"), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                BudgetToggleChip(tr(lang, "Subsídio Comida", "Food Subsidy"), world.budget.foodSubsidy >= 30) {
                                    onBudgetChange(world.budget.copy(foodSubsidy = if (world.budget.foodSubsidy >= 30) 15 else 35))
                                }
                                BudgetToggleChip(tr(lang, "Acelerar Obras", "Boost Works"), world.budget.publicWorks >= 30) {
                                    onBudgetChange(world.budget.copy(publicWorks = if (world.budget.publicWorks >= 30) 20 else 35))
                                }
                                BudgetToggleChip(tr(lang, "Saúde & Ensino", "Health & School"), world.budget.healthEducation >= 30) {
                                    onBudgetChange(world.budget.copy(healthEducation = if (world.budget.healthEducation >= 30) 15 else 35))
                                }
                                BudgetToggleChip(tr(lang, "Soldo Guarda", "Guard Pay"), world.budget.guardDefense >= 25) {
                                    onBudgetChange(world.budget.copy(guardDefense = if (world.budget.guardDefense >= 25) 15 else 30))
                                }
                                BudgetToggleChip(tr(lang, "Cultura & Festa", "Festivals"), world.budget.festivals >= 30) {
                                    onBudgetChange(world.budget.copy(festivals = if (world.budget.festivals >= 30) 15 else 35))
                                }
                            }
                        }
                    }
                }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BrassRibbonButton(
                            text = tr(lang, "Festival Águas", "Waters Fest"),
                            subtitle = "15 ${tr(lang, "ouro", "gold")}",
                            onClick = { onHoldFestival("waters") },
                            containerColor = c.latao,
                            contentColor = Color(0xFFFFFBF2),
                            modifier = Modifier.weight(1f).testTag("festival_waters_button")
                        )
                        BrassRibbonButton(
                            text = tr(lang, "Feira Colheita", "Harvest Fair"),
                            subtitle = "20 ${tr(lang, "ouro", "gold")}",
                            onClick = { onHoldFestival("harvest") },
                            containerColor = c.acao,
                            contentColor = Color(0xFFFFFBF2),
                            modifier = Modifier.weight(1f).testTag("festival_harvest_button")
                        )
                    }
                }
            }

            1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                item {
                    Text(tr(lang, "Forma de Governo", "Government Regime"), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                    Spacer(Modifier.height(4.dp))
                    AtlasSegmentedBar(
                        items = GovernmentRegime.entries.map { AtlasSegmentItem(it, tr(lang, it.namePt, it.nameEn)) },
                        selected = world.regime,
                        onSelect = onRegimeChange,
                        accentColor = c.latao,
                        scrollable = true
                    )
                }
                // All 11 Municipal Laws using non-conflicting segmented selectors (no nested horizontal scroll friction!)
                items(MunicipalLaw.entries, key = { it.name }) { law ->
                    val currentOpt = world.lawOption(law)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = c.superficieElevada,
                        border = BorderStroke(1.dp, c.linha),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(tr(lang, law.titlePt, law.titleEn), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                            AtlasSegmentedBar(
                                items = law.optionsPt.indices.map { idx ->
                                    AtlasSegmentItem(idx, tr(lang, law.optionsPt[idx], law.optionsEn[idx]))
                                },
                                selected = currentOpt,
                                onSelect = { onLawChange(law, it) },
                                accentColor = c.acao,
                                scrollable = law.optionsPt.size > 3
                            )
                        }
                    }
                }
            }

            2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                if (world.neighbors.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(tr(lang, "Nenhuma cidade vizinha ainda nesta bacia.", "No neighbor cities in this basin yet."), style = MaterialTheme.typography.bodyMedium, color = c.tinta)
                                BrassRibbonButton(
                                    text = tr(lang, "Fundar Cidade Vizinha", "Found Neighbor City"),
                                    icon = Icons.Rounded.Flag,
                                    onClick = onFoundNeighbor,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    items(world.neighbors, key = { it.id }) { city ->
                        val statusColor = when {
                            city.hasDispute -> c.erro
                            city.isAllied -> c.sucesso
                            else -> c.latao
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.2.dp, if (city.hasDispute) c.erro else if (city.isAllied) c.sucesso else c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${if (city.hasDispute) "⚔ " else if (city.isAllied) "✦ " else ""}${city.name}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily),
                                        color = c.tinta
                                    )
                                    Text(
                                        text = "${if (city.relation >= 0) "▲+" else "▼"}${city.relation}",
                                        style = MilTheme.mono(sizeSp = 12f, bold = true),
                                        color = statusColor
                                    )
                                }
                                Text(
                                    text = "Era ${romanEra(city.era)} · ${city.population} ${tr(lang, "hab", "pop")} · ${city.treasury} ${tr(lang, "ouro", "gold")} · ${tr(lang, city.specialtyPt, city.specialtyEn)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tintaMuted
                                )
                                // Peaceful Treaties & Commerce
                                Text(tr(lang, "TRATADOS & COMÉRCIO", "TREATIES & TRADE"), style = MaterialTheme.typography.labelSmall, color = c.acao, fontWeight = FontWeight.Bold)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (world.mode != GameMode.STORY) {
                                        DiplomacyChip(tr(lang, "Assumir Cidade", "Govern City"), Icons.Rounded.SwapHoriz, c.latao) {
                                            onManageCity(city.id)
                                        }
                                    }
                                    DiplomacyChip(if (city.hasTradeRoute) tr(lang, "Encerrar Frota", "End Fleet") else tr(lang, "Frota Comercial", "Trade Fleet"), Icons.Rounded.DirectionsBoat, c.acao) {
                                        onDiplomacyAction(city.id, "trade")
                                    }
                                    DiplomacyChip(if (city.isAllied) tr(lang, "Aliados ✦", "Allied ✦") else tr(lang, "Aliança", "Alliance"), Icons.Rounded.Handshake, c.sucesso) {
                                        onDiplomacyAction(city.id, "alliance")
                                    }
                                    DiplomacyChip(if (city.dynasticTie) tr(lang, "União ✓", "United ✓") else tr(lang, "Casamento", "Marriage"), Icons.Rounded.Favorite, c.latao) {
                                        onDiplomacyAction(city.id, "marriage")
                                    }
                                    if (!city.jointBridgeBuilt) {
                                        DiplomacyChip(tr(lang, "Ponte Conjunta", "Joint Bridge"), Icons.Rounded.Architecture, c.informacao) {
                                            onDiplomacyAction(city.id, "joint_bridge")
                                        }
                                    }
                                    if (city.isAllied && !city.federationMember) {
                                        DiplomacyChip(tr(lang, "Federação (E.V)", "Federation (E.V)"), Icons.Rounded.AccountBalance, c.acao) {
                                            onDiplomacyAction(city.id, "federation")
                                        }
                                    }
                                }
                                // Sanction & Conflict Zone (clearly separated visually!)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (city.hasDispute) {
                                        DiplomacyChip(tr(lang, "Assinar Trégua", "Sign Truce"), Icons.Rounded.VolunteerActivism, c.ouro) {
                                            onDiplomacyAction(city.id, "truce")
                                        }
                                    } else {
                                        DiplomacyChip(if (city.isEmbargoed) tr(lang, "Fim Embargo", "Lift Embargo") else tr(lang, "Embargo", "Embargo"), Icons.Rounded.Block, c.alerta) {
                                            onDiplomacyAction(city.id, "embargo")
                                        }
                                        if (!world.constitution.permanentPeace) {
                                            DiplomacyChip(tr(lang, "Declarar Disputa", "Declare War"), Icons.Rounded.WarningAmber, c.erro) {
                                                warConfirmCity = city
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        OutlinedButton(
                            onClick = onFoundNeighbor,
                            border = BorderStroke(1.dp, c.latao),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = c.latao, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(lang, "Fundar nova colônia na bacia", "Found new colony in basin"), color = c.tinta)
                        }
                    }
                }
            }

            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                item {
                    val co = world.constitution
                    ConstitutionToggle(
                        title = tr(lang, "Reinos Vivos (expansão autônoma)", "Living Kingdoms (auto-build & expand)"),
                        checked = co.autonomousCities,
                        onChecked = { onConstitutionChange(co.copy(autonomousCities = it)) }
                    )
                    ConstitutionToggle(
                        title = tr(lang, "Paz Permanente (sem disputas armadas)", "Permanent Peace (no armed disputes)"),
                        checked = co.permanentPeace,
                        onChecked = { onConstitutionChange(co.copy(permanentPeace = it)) }
                    )
                    ConstitutionToggle(
                        title = tr(lang, "Envelhecimento e Gerações", "Aging & Generations"),
                        checked = co.agingEnabled,
                        onChecked = { onConstitutionChange(co.copy(agingEnabled = it)) }
                    )
                    ConstitutionToggle(
                        title = tr(lang, "Modo Tranquilo (sem mortes por fome)", "Peaceful Needs (no starvation deaths)"),
                        checked = co.peacefulNeeds,
                        onChecked = { onConstitutionChange(co.copy(peacefulNeeds = it)) }
                    )
                    ConstitutionToggle(
                        title = tr(lang, "Perigos Naturais Sazonais", "Seasonal Natural Hazards"),
                        checked = co.naturalHazardsLevel > 0,
                        onChecked = { onConstitutionChange(co.copy(naturalHazardsLevel = if (it) 1 else 0)) }
                    )
                    if (world.mode != GameMode.STORY && !world.isObserving) {
                        Spacer(Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = onObserveOnly,
                            border = BorderStroke(1.dp, c.latao),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = c.latao, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr(lang, "Ativar Modo Observador (Atlas Vivo)", "Enter Observer Mode (Living Atlas)"), color = c.tinta)
                        }
                    }
                }
            }
        }
    }

    warConfirmCity?.let { target ->
        ConfirmSealDialog(
            title = tr(lang, "Declarar disputa contra ${target.name}?", "Declare war on ${target.name}?"),
            message = tr(
                lang,
                "Rotas comerciais serão suspensas e tropas poderão marchar entre as margens até que uma trégua seja assinada.",
                "Trade routes will halt and armed patrols may clash until a truce is signed."
            ),
            confirmLabel = tr(lang, "Declarar Disputa", "Declare War"),
            isDestructive = true,
            onConfirm = {
                onDiplomacyAction(target.id, "dispute")
                warConfirmCity = null
            },
            onDismiss = { warConfirmCity = null }
        )
    }
}

@Composable
private fun BudgetToggleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) c.acaoSuave else c.rebaixo,
        border = BorderStroke(1.dp, if (selected) c.acao else c.linha),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = c.acao, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) c.acao else c.tintaSecundaria)
        }
    }
}

@Composable
private fun DiplomacyChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f)),
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = c.tinta)
        }
    }
}

@Composable
private fun TaxSliderCard(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onStepDown: () -> Unit,
    onStepUp: () -> Unit,
    onChange: (Float) -> Unit,
    tag: String
) {
    val c = MilTheme.colors
    var dragVal by remember(value) { mutableFloatStateOf(value) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.superficieElevada,
        border = BorderStroke(1.dp, c.linha),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = c.tinta)
                Text(valueLabel, style = MilTheme.mono(sizeSp = 14f, bold = true), color = c.ouro)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onStepDown) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-5%", tint = c.acao)
                }
                Slider(
                    value = dragVal,
                    onValueChange = {
                        dragVal = it
                        onChange(it)
                    },
                    valueRange = range,
                    steps = steps,
                    colors = SliderDefaults.colors(thumbColor = c.latao, activeTrackColor = c.acao),
                    modifier = Modifier.weight(1f).testTag(tag)
                )
                IconButton(onClick = onStepUp) {
                    Icon(Icons.Rounded.Add, contentDescription = "+5%", tint = c.acao)
                }
            }
        }
    }
}

@Composable
private fun ConstitutionToggle(title: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.superficieElevada,
        border = BorderStroke(1.dp, c.linha),
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = c.tinta, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChecked)
        }
    }
}
