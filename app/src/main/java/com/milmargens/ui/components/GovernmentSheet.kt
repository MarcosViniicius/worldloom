package com.milmargens.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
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
    onFoundNeighbor: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    var subTab by remember { mutableIntStateOf(0) } // 0=Impostos/Festas, 1=Leis/Regime, 2=Diplomacia, 3=Constituição
    val taxPreview = remember(world.craftTaxRate, world.marketTariffRate, world.propertyTax, world.residents.size, world.households.size) {
        WorldSimulation.computeTaxPreview(world)
    }

    Surface(
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("government_sheet")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("${tr(lang, "Governo de", "Government of")} ${world.cityName}", style = MaterialTheme.typography.titleMedium, color = c.tinta)
                    Text(
                        text = "${tr(lang, "Cofre", "Treasury")}: $${world.treasury} · ${tr(lang, "Confiança", "Trust")}: ${world.trust}% · ${tr(lang, world.regime.namePt, world.regime.nameEn)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tintaMuted
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar", "Close"), tint = c.tintaSecundaria)
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text(tr(lang, "Impostos & Festas", "Taxes & Festivals")) })
                FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text(tr(lang, "Regime & 11 Leis", "Regime & 11 Laws")) })
                FilterChip(selected = subTab == 2, onClick = { subTab = 2 }, label = { Text(tr(lang, "Diplomacia", "Diplomacy")) })
                FilterChip(selected = subTab == 3, onClick = { subTab = 3 }, label = { Text(tr(lang, "Constituição", "Constitution")) })
            }

            when (subTab) {
                0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    // Live Tax Projection Banner (DESIGN.md)
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (taxPreview.isWarning) c.poderSuave else c.acaoSuave,
                            border = BorderStroke(1.dp, if (taxPreview.isWarning) c.erro else c.acao),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        text = "${tr(lang, "Prévia", "Preview")}: +$${taxPreview.estimatedSeasonRevenue}/${tr(lang, "est", "ssn")}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = c.ouro,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${tr(lang, "Conf.", "Trust")} ${if (taxPreview.estimatedTrustDelta >= 0) "+" else ""}${taxPreview.estimatedTrustDelta}",
                                        style = MaterialTheme.typography.titleSmall,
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

                    // Craft Tax Slider (0..40% step 5%) + accessible -5% / +5% buttons
                    item {
                        TaxSliderCard(
                            title = tr(lang, "Imposto de Renda / Ofício", "Craft Income Tax"),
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

                    // Market & Customs Tariff Slider (0..30% step 5%)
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

                    // Estate Property Tax + Sector Exemption
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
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
                                    Text(tr(lang, "Tributo de Sobrados (Nv.2+)", "Estate Tax (Lv.2+)"), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onPropertyTaxChange(world.propertyTax - 1) }) {
                                            Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Decrease", tint = c.acao)
                                        }
                                        Text("$${world.propertyTax}", style = MaterialTheme.typography.titleMedium, color = c.ouro)
                                        IconButton(onClick = { onPropertyTaxChange(world.propertyTax + 1) }) {
                                            Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Increase", tint = c.acao)
                                        }
                                    }
                                }
                                Text(tr(lang, "Isentar ofício:", "Exempt craft:"), style = MaterialTheme.typography.labelSmall, color = c.tintaMuted)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = world.exemptVocation == null, onClick = { onExemptVocation(null) }, label = { Text(tr(lang, "Nenhum", "None")) })
                                    listOf(Vocation.GROWER, Vocation.BOATER, Vocation.BUILDER, Vocation.MINER_SMITH).forEach { voc ->
                                        FilterChip(
                                            selected = world.exemptVocation == voc,
                                            onClick = { onExemptVocation(voc) },
                                            label = { Text(tr(lang, voc.namePt, voc.nameEn)) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Budget quick toggles
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.superficieElevada,
                            border = BorderStroke(1.dp, c.linha),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(tr(lang, "Prioridades de Orçamento", "Budget Priorities"), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                    FilterChip(
                                        selected = world.budget.foodSubsidy >= 30,
                                        onClick = { onBudgetChange(world.budget.copy(foodSubsidy = if (world.budget.foodSubsidy >= 30) 15 else 35)) },
                                        label = { Text(tr(lang, "Subsídio Comida", "Food Subsidy")) }
                                    )
                                    FilterChip(
                                        selected = world.budget.publicWorks >= 30,
                                        onClick = { onBudgetChange(world.budget.copy(publicWorks = if (world.budget.publicWorks >= 30) 20 else 35)) },
                                        label = { Text(tr(lang, "Acelerar Obras", "Boost Works")) }
                                    )
                                    FilterChip(
                                        selected = world.budget.healthEducation >= 30,
                                        onClick = { onBudgetChange(world.budget.copy(healthEducation = if (world.budget.healthEducation >= 30) 15 else 35)) },
                                        label = { Text(tr(lang, "Saúde & Ensino", "Health & School")) }
                                    )
                                    FilterChip(
                                        selected = world.budget.guardDefense >= 25,
                                        onClick = { onBudgetChange(world.budget.copy(guardDefense = if (world.budget.guardDefense >= 25) 15 else 30)) },
                                        label = { Text(tr(lang, "Soldo Guarda", "Guard Pay")) }
                                    )
                                    FilterChip(
                                        selected = world.budget.festivals >= 30,
                                        onClick = { onBudgetChange(world.budget.copy(festivals = if (world.budget.festivals >= 30) 15 else 35)) },
                                        label = { Text(tr(lang, "Cultura & Festa", "Festivals")) }
                                    )
                                }
                            }
                        }
                    }

                    // Celebrar Festivais (Waters Festival & Grand Harvest Fair)
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onHoldFestival("waters") },
                                colors = ButtonDefaults.buttonColors(containerColor = c.ouro, contentColor = c.acaoTexto),
                                modifier = Modifier.weight(1f).testTag("festival_waters_button")
                            ) {
                                Text(tr(lang, "Festival das Águas (15$)", "Waters Festival (15$)"), style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { onHoldFestival("harvest") },
                                border = BorderStroke(1.dp, c.ouro),
                                modifier = Modifier.weight(1f).testTag("festival_harvest_button")
                            ) {
                                Text(tr(lang, "Feira Colheita (20$)", "Harvest Fair (20$)"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                            }
                        }
                    }
                }

                1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    // 4 Government Regimes
                    item {
                        Text(tr(lang, "Forma de Governo", "Government Regime"), style = MaterialTheme.typography.titleSmall, color = c.tinta)
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            GovernmentRegime.entries.forEach { reg ->
                                FilterChip(
                                    selected = world.regime == reg,
                                    onClick = { onRegimeChange(reg) },
                                    label = { Text(tr(lang, reg.namePt, reg.nameEn)) }
                                )
                            }
                        }
                    }
                    // All 11 Municipal Laws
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
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    law.optionsPt.indices.forEach { idx ->
                                        FilterChip(
                                            selected = currentOpt == idx,
                                            onClick = { onLawChange(law, idx) },
                                            label = { Text(tr(lang, law.optionsPt[idx], law.optionsEn[idx]), style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    if (world.neighbors.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.superficieElevada,
                                border = BorderStroke(1.dp, c.linha),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(tr(lang, "Nenhuma cidade vizinha ainda nesta bacia.", "No neighbor cities in this basin yet."), style = MaterialTheme.typography.bodyMedium, color = c.tinta)
                                    Button(onClick = onFoundNeighbor, colors = ButtonDefaults.buttonColors(containerColor = c.acao)) {
                                        Text(tr(lang, "Fundar Cidade Vizinha", "Found Neighbor City"))
                                    }
                                }
                            }
                        }
                    } else {
                        items(world.neighbors, key = { it.id }) { city ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = c.superficieElevada,
                                border = BorderStroke(1.dp, if (city.hasDispute) c.erro else if (city.isAllied) c.sucesso else c.linha),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(city.name, style = MaterialTheme.typography.titleSmall, color = c.tinta)
                                        Text(
                                            text = "${tr(lang, "Relação", "Relation")}: ${if (city.relation >= 0) "+" else ""}${city.relation}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (city.relation >= 20) c.sucesso else if (city.relation < 0) c.erro else c.ouro
                                        )
                                    }
                                    Text(
                                        text = "Era ${city.era} · ${city.population} ${tr(lang, "hab", "pop")} · $${city.treasury} · ${tr(lang, city.specialtyPt, city.specialtyEn)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.tintaMuted
                                    )
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(onClick = { onDiplomacyAction(city.id, "trade") }) {
                                            Text(if (city.hasTradeRoute) tr(lang, "Encerrar Frota", "End Fleet") else tr(lang, "Frota Comercial", "Trade Fleet"))
                                        }
                                        FilledTonalButton(onClick = { onDiplomacyAction(city.id, "alliance") }) {
                                            Text(if (city.isAllied) tr(lang, "Aliados ★", "Allied ★") else tr(lang, "Aliança", "Alliance"))
                                        }
                                        FilledTonalButton(onClick = { onDiplomacyAction(city.id, "marriage") }) {
                                            Text(if (city.dynasticTie) tr(lang, "União ✓", "United ✓") else tr(lang, "Casamento", "Marriage"))
                                        }
                                        if (!city.jointBridgeBuilt) {
                                            FilledTonalButton(onClick = { onDiplomacyAction(city.id, "joint_bridge") }) {
                                                Text(tr(lang, "Ponte Conjunta", "Joint Bridge"))
                                            }
                                        }
                                        if (city.isAllied && !city.federationMember) {
                                            Button(onClick = { onDiplomacyAction(city.id, "federation") }, colors = ButtonDefaults.buttonColors(containerColor = c.acao)) {
                                                Text(tr(lang, "Federação (E5)", "Federation (E5)"))
                                            }
                                        }
                                        if (city.hasDispute) {
                                            Button(onClick = { onDiplomacyAction(city.id, "truce") }, colors = ButtonDefaults.buttonColors(containerColor = c.ouro)) {
                                                Text(tr(lang, "Assinar Trégua", "Sign Truce"))
                                            }
                                        } else {
                                            OutlinedButton(onClick = { onDiplomacyAction(city.id, "embargo") }) {
                                                Text(if (city.isEmbargoed) tr(lang, "Fim Embargo", "Lift Embargo") else tr(lang, "Embargo", "Embargo"))
                                            }
                                            if (!world.constitution.permanentPeace) {
                                                OutlinedButton(
                                                    onClick = { onDiplomacyAction(city.id, "dispute") },
                                                    border = BorderStroke(1.dp, c.erro)
                                                ) {
                                                    Text(tr(lang, "Disputa", "War"), color = c.erro)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            OutlinedButton(onClick = onFoundNeighbor, modifier = Modifier.fillMaxWidth()) {
                                Text(tr(lang, "+ Fundar nova colônia na bacia", "+ Found new colony in basin"))
                            }
                        }
                    }
                }

                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        val co = world.constitution
                        ConstitutionToggle(
                            title = tr(lang, "Cidades Vivas (expansão automática de reinos)", "Living Kingdoms (auto-build & expand)"),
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
                    }
                }
            }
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
        shape = RoundedCornerShape(14.dp),
        color = c.superficieElevada,
        border = BorderStroke(1.dp, c.linha),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.labelLarge, color = c.tinta)
                Text(valueLabel, style = MaterialTheme.typography.titleMedium, color = c.ouro, fontWeight = FontWeight.Bold)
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
                    colors = SliderDefaults.colors(thumbColor = c.ouro, activeTrackColor = c.acao),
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
