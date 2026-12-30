package com.milmargens.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.AppLanguage
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.InspectionKind
import com.milmargens.viewmodel.MapInspection
import com.milmargens.viewmodel.MilMargensUiState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LivingResidentDialog(
    world: WorldSnapshot,
    person: Resident,
    following: Boolean,
    onClose: () -> Unit,
    onFollow: () -> Unit,
    onFamily: (Int) -> Unit,
    onAction: (String) -> Unit,
    onOrder: () -> Unit,
    onEdit: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val colors = MilTheme.colors
    val household = householdWithId(world, person.householdId)
    val canManage = world.residents.any { it.id == person.id } && !world.isObserving
    var tab by remember(person.id) { mutableIntStateOf(0) }
    val city = world.neighbors.find { neighbor -> neighbor.residents.any { it.id == person.id } }
    val homeland = city?.name ?: if (world.nomads.any { band -> band.residents.any { it.id == person.id } }) {
        tr(lang, "Família nômade", "Nomadic family")
    } else world.cityName
    AtlasDialogFrame(
        title = person.name,
        subtitle = "$homeland · ${person.age} ${tr(lang, "anos", "years")} · ${tr(lang, person.action.pt, person.action.en)}",
        headerIcon = Icons.Rounded.Person,
        onDismiss = onClose,
        tag = "living_resident_dialog"
    ) {
        AtlasSegmentedBar(
            listOf(
                AtlasSegmentItem(0, tr(lang, "Vitais", "Vitals")),
                AtlasSegmentItem(1, tr(lang, "Mente", "Mind")),
                AtlasSegmentItem(2, tr(lang, "Laços", "Bonds")),
                AtlasSegmentItem(3, tr(lang, "Patrimônio", "Assets"))
            ), tab, { tab = it }, accentColor = colors.acao, scrollable = true
        )
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (tab) {
                0 -> {
                    VitalBarRow(Icons.Rounded.BakeryDining, tr(lang, "Saciedade", "Satiety"), person.food, colors.ouro)
                    VitalBarRow(Icons.Rounded.Bedtime, tr(lang, "Sono", "Rest"), person.rest, colors.poder)
                    VitalBarRow(Icons.Rounded.Favorite, tr(lang, "Saúde", "Health"), person.health, colors.sucesso)
                    VitalBarRow(Icons.Rounded.People, tr(lang, "Social", "Social"), person.social, colors.acao)
                    VitalBarRow(Icons.Rounded.WaterDrop, tr(lang, "Hidratação", "Hydration"), person.water, colors.acao)
                    AtlasDatum(tr(lang, "Emoção", "Emotion"), tr(lang, person.emotion.pt, person.emotion.en))
                }
                1 -> {
                    AtlasDatum(tr(lang, "Personalidade", "Personality"),
                        tr(lang, person.trait1.namePt, person.trait1.nameEn) + " · " + tr(lang, person.trait2.namePt, person.trait2.nameEn))
                    AtlasDatum(tr(lang, "Meta", "Goal"), person.lifeGoal?.let { tr(lang, it.pt, it.en) } ?: "—")
                    for ((skill, xp) in person.skills.entries.sortedByDescending { it.value }) {
                        AtlasDatum(tr(lang, skill.namePt, skill.nameEn), "${1 + xp / 30} · $xp XP")
                    }
                    Text(tr(lang, "Memórias episódicas", "Episodic memories"), style = MaterialTheme.typography.titleSmall, color = colors.tinta)
                    for (memory in person.episodicMemories) {
                        val hour = (memory.minute / 60).toString().padStart(2, '0')
                        val minute = (memory.minute % 60).toString().padStart(2, '0')
                        AtlasDatum("D${memory.day} · $hour:$minute", tr(lang, memory.kind.pt, memory.kind.en))
                    }
                    val older = if (lang == AppLanguage.PT_BR) person.memoriesPt else person.memoriesEn
                    older.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.tintaSecundaria) }
                }
                2 -> {
                    AtlasDatum(tr(lang, "Cônjuge", "Partner"), person.partnerId?.let(world::residentWithId)?.name ?: "—")
                    val related = familyMembers(world, person.householdId)
                    AtlasDatum(tr(lang, "Filhos e filhas", "Children"), related.filter { it.parentId == person.id }.joinToString { it.name }.ifBlank { "—" })
                    val inherited = person.episodicMemories.firstOrNull { it.kind == MemoryKind.APPRENTICESHIP }
                    inherited?.subjectId?.let(world::residentWithId)?.let { parent ->
                        AtlasDatum(tr(lang, "Saber aprendido com", "Learned from"), parent.name)
                    }
                    person.bonds.forEach { bond ->
                        val label = when (bond.kind) {
                            "friend" -> tr(lang, "Amizade", "Friendship")
                            "mentor" -> tr(lang, "Mentoria", "Mentorship")
                            "partner" -> tr(lang, "Cônjuge", "Partner")
                            else -> tr(lang, "Rivalidade", "Rivalry")
                        }
                        AtlasDatum("$label · ${bond.affinity}", bond.otherName)
                    }
                    household?.let { TextButton(onClick = { onFamily(it.id) }, modifier = Modifier.heightIn(min = 48.dp).testTag("living_open_family")) { Text(it.name) } }
                }
                3 -> {
                    AtlasDatum(tr(lang, "Moedas pessoais", "Personal coins"), person.personalCoins.toString())
                    AtlasDatum(tr(lang, "Salário diário", "Daily wage"), person.dailyWage.toString())
                    AtlasDatum(tr(lang, "Profissão", "Profession"), tr(lang, person.vocation.namePt, person.vocation.nameEn))
                    AtlasDatum(tr(lang, "Moradia", "Home"), household?.takeIf { it.houseLevel > 0 }?.name ?: tr(lang, "Sem propriedade", "No property"))
                    AtlasDatum(tr(lang, "Infrações registradas", "Recorded offenses"), person.criminalRecord.toString())
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onFollow, modifier = Modifier.heightIn(min = 48.dp).testTag("living_follow_resident")) {
                Text(if (following) tr(lang, "Parar de seguir", "Stop following") else tr(lang, "Seguir", "Follow"))
            }
            if (canManage) {
                TextButton(onClick = onOrder, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr(lang, "Enviar", "Order")) }
                TextButton(onClick = onEdit, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr(lang, "Editar", "Edit")) }
                TextButton(onClick = { onAction("favorite") }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (person.favorited) tr(lang, "Desfavoritar", "Unfavorite") else tr(lang, "Favoritar", "Favorite"))
                }
                for ((action, label) in listOf("heal" to tr(lang, "Curar", "Heal"), "inspire" to tr(lang, "Inspirar", "Inspire"),
                    "grant" to tr(lang, "Doar", "Grant"))) {
                    TextButton(onClick = { onAction(action) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(label) }
                }
            }
        }
    }
}

@Composable
fun LivingMapDialog(
    state: MilMargensUiState,
    inspection: MapInspection,
    onClose: () -> Unit,
    onManageCity: (Int) -> Unit,
    onObserve: () -> Unit,
    onFollow: (MapInspection) -> Unit,
    onResident: (Int) -> Unit
) {
    val lang = LocalAppLanguage.current
    val colors = MilTheme.colors
    val world = state.world
    val id = inspection.id
    when (inspection.kind) {
        InspectionKind.CITY -> {
            val neighbor = world.neighbors.firstOrNull { it.id == id }
            if (id != 0 && neighbor == null) return
            val cityName = neighbor?.name ?: world.cityName
            val profile = neighbor?.profile ?: world.profile
            val stock = neighbor?.profile?.stock ?: CityStock(world.foodFree, world.wood, world.metal, world.tools)
            val population = neighbor?.population ?: world.livingResidents().size
            val citiesById = world.neighbors.associate { it.id to it.name } + (0 to world.cityName)
            val leader = profile.leaderId?.let(world::residentWithId)
            AtlasDialogFrame(cityName, tr(lang, "Ficha da civilização", "Civilization dossier"), Icons.Rounded.LocationCity,
                onDismiss = onClose, tag = "civilization_dialog") {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AtlasDatum(tr(lang, "Cultura e arquitetura", "Culture and architecture"), tr(lang, profile.style.pt, profile.style.en))
                    AtlasDatum(tr(lang, "Prefixo linguístico", "Language prefix"), profile.languagePrefix)
                    for (tradition in profile.traditions) {
                        val text = when (tradition) {
                            "river_festival" -> tr(lang, "Festival das águas", "River festival")
                            "stone_masonry" -> tr(lang, "Alvenaria da serra", "Highland masonry")
                            "market_day" -> tr(lang, "Dia de feira", "Market day")
                            else -> tr(lang, "Histórias à fogueira", "Hearth tales")
                        }
                        AtlasDatum(tr(lang, "Tradição", "Tradition"), text)
                    }
                    val regime = neighbor?.profile?.government ?: world.regime
                    AtlasDatum(tr(lang, "Regime", "Government"), tr(lang, regime.namePt, regime.nameEn))
                    AtlasDatum(tr(lang, "Liderança", "Leadership"), leader?.name ?: "—")
                    AtlasDatum(tr(lang, "População", "Population"), population.toString())
                    AtlasDatum(tr(lang, "Caixa", "Treasury"), (neighbor?.treasury ?: world.treasury).toString())
                    AtlasDatum(
                        tr(lang, "Estoques da cidade", "City stockpiles"),
                        "${tr(lang, "Comida", "Food")} ${stock.food} · ${tr(lang, "Madeira", "Wood")} ${stock.wood} · ${tr(lang, "Minério", "Ore")} ${stock.ore} · ${tr(lang, "Ferramentas", "Tools")} ${stock.tools}"
                    )
                    AtlasDatum(tr(lang, "Índice de preços e inflação", "Price index & inflation"),
                        "${String.format(Locale.US, "%.2f", profile.priceIndex)}× · ${percent(profile.inflationRate)}")
                    AtlasDatum(tr(lang, "Desigualdade (Gini)", "Inequality (Gini)"), percent(profile.giniIndex))
                    AtlasDatum(tr(lang, "Salário médio", "Average wage"), String.format(Locale.US, "%.1f", profile.averageWage))
                    AtlasDatum(tr(lang, "Crime e risco de revolta", "Crime and revolt risk"), "${percent(profile.crimeRate)} · ${percent(profile.rebellionRisk)}")
                    for ((other, relation) in profile.diplomacy) {
                        citiesById[other]?.let { AtlasDatum("${tr(lang, "Diplomacia", "Diplomacy")} · $it", relation.toString()) }
                    }
                    profile.protectorCityId?.let(citiesById::get)?.let { AtlasDatum(tr(lang, "Sob proteção de", "Protected by"), it) }
                    profile.rebelOriginId?.let(citiesById::get)?.let { AtlasDatum(tr(lang, "Independente de", "Independent from"), it) }
                    if (neighbor != null && (neighbor.hasDispute || neighbor.isEmbargoed || neighbor.isAllied)) {
                        val relation = when {
                            neighbor.hasDispute -> tr(lang, "Em disputa", "In conflict")
                            neighbor.isEmbargoed -> tr(lang, "Embargo", "Embargo")
                            else -> tr(lang, "Aliança", "Alliance")
                        }
                        AtlasDatum(world.cityName, relation)
                    }
                    EconomyHistory(profile.history)
                }
                if (world.mode != GameMode.STORY) {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (id != 0 || world.isObserving) {
                            Button(onClick = { onManageCity(id) }, modifier = Modifier.heightIn(min = 48.dp).testTag("city_take_control")) {
                                Text(tr(lang, "Assumir", "Take control"))
                            }
                        }
                        TextButton(onClick = onObserve, modifier = Modifier.heightIn(min = 48.dp).testTag("city_observe")) {
                            Text(tr(lang, "Apenas observar", "Observe only"))
                        }
                    }
                }
            }
        }
        InspectionKind.FAMILY -> {
            val household = householdWithId(world, id) ?: return
            AtlasDialogFrame(household.name, tr(lang, "Laços e patrimônio", "Family ties and assets"), Icons.Rounded.AccountTree,
                onDismiss = onClose, tag = "living_family_dialog") {
                Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    AtlasDatum(tr(lang, "Caixa da família", "Household wealth"), household.coins.toString())
                    for (person in familyMembers(world, id)) {
                        if (person.isAlive) {
                            TextButton(onClick = { onResident(person.id) }, modifier = Modifier.heightIn(min = 48.dp).testTag("family_person_${person.id}")) {
                                Text("${person.name} · ${person.age} ${tr(lang, "anos", "years")}")
                            }
                        } else AtlasDatum(person.name, tr(lang, "Falecido", "Deceased"))
                    }
                }
            }
        }
        InspectionKind.FAUNA -> {
            val group = world.faunaGroups.firstOrNull { it.id == id } ?: return
            AtlasDialogFrame(tr(lang, group.species.pt, group.species.en), tr(lang, "Ficha ecológica", "Ecological dossier"), Icons.Rounded.Pets,
                onDismiss = onClose, heightFraction = 0f, tag = "fauna_dialog") {
                AtlasDatum(tr(lang, "Indivíduos", "Individuals"), group.count.toString())
                val role = when {
                    group.ownerCityId != null -> tr(lang, "Rebanho doméstico", "Domestic herd")
                    group.species.predator -> tr(lang, "Predador", "Predator")
                    group.species.aquatic -> tr(lang, "Fauna aquática", "Aquatic fauna")
                    else -> tr(lang, "Presa terrestre", "Land prey")
                }
                AtlasDatum(tr(lang, "Cadeia alimentar", "Food chain"), role)
                AtlasDatum(tr(lang, "Estado", "Activity"), tr(lang, group.state.pt, group.state.en))
                AtlasDatum(tr(lang, "Fome", "Hunger"), "${group.hunger}%")
                AtlasDatum(tr(lang, "Rota", "Route"), "${group.x.roundToInt()}, ${group.y.roundToInt()} → ${group.targetX}, ${group.targetY}")
            }
        }
        InspectionKind.CARAVAN, InspectionKind.BOAT -> {
            val caravan = world.caravans.firstOrNull { it.id == id }.takeIf { inspection.kind == InspectionKind.CARAVAN }
            val boat = state.boats.firstOrNull { it.id == id }.takeIf { inspection.kind == InspectionKind.BOAT }
            if (caravan == null && boat == null) return
            val isFollowingThis = state.followingVessel == inspection
            val title = if (caravan != null && !caravan.byWater) tr(lang, "Caravana Mercante", "Trade Caravan")
                else if (caravan != null) tr(lang, "Frota Mercante", "Merchant Vessel")
                else if (boat?.isTradeBarge == true) tr(lang, "Barca Ribeirinha", "River Barge")
                else tr(lang, "Barco Ribeirinho", "River Boat")
            AtlasDialogFrame(title, tr(lang, "Transporte ativo", "Active transport"), Icons.Rounded.DirectionsBoat,
                onDismiss = onClose, heightFraction = 0f, tag = "vessel_dialog") {
                if (caravan != null) {
                    fun name(cityId: Int): String = if (cityId == 0) world.cityName else world.neighbors.find { it.id == cityId }?.name ?: "—"
                    AtlasDatum(tr(lang, "Rota", "Route"), "${name(caravan.fromCityId)} → ${name(caravan.toCityId)}")
                    AtlasDatum(tr(lang, "Carga", "Cargo"), "${caravan.quantity} × ${tr(lang, caravan.cargo.pt, caravan.cargo.en)} (${caravan.payment} ${tr(lang, "ouro", "gold")})")
                    AtlasDatum(tr(lang, "Progresso", "Progress"), percent(caravan.progress / caravan.route.lastIndex.coerceAtLeast(1)))
                } else if (boat != null) {
                    AtlasDatum(tr(lang, "Posição na bacia", "Basin coordinates"), "${boat.x.roundToInt()}, ${boat.y.roundToInt()}")
                    AtlasDatum(tr(lang, "Função", "Role"), if (boat.isTradeBarge) tr(lang, "Patrulha e escambo fluvial", "River barter & patrol") else tr(lang, "Navegação costeira", "Coastal navigation"))
                }
                Button(onClick = { onFollow(inspection) }, modifier = Modifier.heightIn(min = 48.dp).testTag("vessel_follow")) {
                    Text(if (isFollowingThis) tr(lang, "Parar de seguir", "Stop following") else tr(lang, "Seguir", "Follow"))
                }
            }
        }
        InspectionKind.VOLCANO -> {
            val site = world.volcanoSites.getOrNull(id) ?: return
            val status = when {
                site.erupting -> tr(lang, "Em erupção ativa (lava e cinzas)", "Actively erupting (lava & ash)")
                site.pressure >= 75 -> tr(lang, "Pressão crítica — erupção iminente", "Critical pressure — eruption imminent")
                site.pressure >= 45 -> tr(lang, "Fumarolas ativas", "Active fumaroles")
                else -> tr(lang, "Adormecido", "Dormant")
            }
            AtlasDialogFrame(
                title = tr(lang, "Câmara Vulcânica", "Volcanic Chamber"),
                subtitle = "${site.x}, ${site.y}",
                headerIcon = Icons.Rounded.Terrain,
                accentColor = colors.erro,
                onDismiss = onClose,
                heightFraction = 0f,
                tag = "volcano_dialog"
            ) {
                VitalBarRow(Icons.Rounded.Whatshot, tr(lang, "Pressão magmática", "Magma pressure"), site.pressure, colors.erro)
                AtlasDatum(tr(lang, "Estado geológico", "Geological state"), status)
                if (world.day < world.ashUntilDay) {
                    AtlasDatum(
                        tr(lang, "Inverno de cinzas", "Volcanic ash cooling"),
                        "${world.ashUntilDay - world.day} ${tr(lang, "dias restantes (−9 °C)", "days left (−9 °C)")}"
                    )
                }
            }
        }
    }
}

@Composable
private fun EconomyHistory(samples: List<EconomicSample>) {
    if (samples.size < 2) return
    val colors = MilTheme.colors
    val lang = LocalAppLanguage.current
    var metric by remember { mutableIntStateOf(0) }
    AtlasSegmentedBar(
        listOf(AtlasSegmentItem(0, tr(lang, "Preços", "Prices")), AtlasSegmentItem(1, tr(lang, "População", "Population")),
            AtlasSegmentItem(2, tr(lang, "Desigualdade", "Inequality")), AtlasSegmentItem(3, tr(lang, "Crime", "Crime"))),
        metric, { metric = it }, accentColor = colors.acao, scrollable = true
    )
    val values = remember(samples, metric) {
        samples.map {
            when (metric) {
                0 -> it.priceIndex * 100
                1 -> it.population.toFloat()
                2 -> it.giniIndex * 100
                else -> it.crimes.toFloat()
            }
        }
    }
    val min = values.min()
    val max = values.max()
    val first = samples.first()
    val last = samples.last()
    Canvas(Modifier.fillMaxWidth().height(72.dp)) {
        val span = (max - min).coerceAtLeast(1f)
        fun point(i: Int): Offset = Offset(size.width * i / samples.lastIndex,
            size.height * (0.9f - 0.8f * (values[i] - min) / span))
        for (i in 1..samples.lastIndex) drawLine(colors.acao, point(i - 1), point(i), strokeWidth = 2.dp.toPx())
    }
    val unit = if (metric == 0 || metric == 2) "%" else ""
    AtlasDatum("D${first.day} → D${last.day}", "${values.first().roundToInt()}$unit → ${values.last().roundToInt()}$unit")
}

@Composable
private fun AtlasDatum(label: String, value: String) {
    val colors = MilTheme.colors
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.tintaSecundaria)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = colors.tinta)
    }
}

private fun percent(rate: Float): String = "${(rate * 100).roundToInt()}%"

private fun householdWithId(world: WorldSnapshot, id: Int): Household? = world.households.firstOrNull { it.id == id }
    ?: world.neighbors.firstNotNullOfOrNull { city -> city.households.firstOrNull { it.id == id } }
    ?: world.nomads.firstNotNullOfOrNull { band -> band.households.firstOrNull { it.id == id } }

private fun familyMembers(world: WorldSnapshot, householdId: Int): List<Resident> = sequenceOf(world.residents.asSequence(),
    world.neighbors.asSequence().flatMap { it.residents.asSequence() },
    world.nomads.asSequence().flatMap { it.residents.asSequence() }).flatten().filter { it.householdId == householdId }.toList()
