package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.roundToInt

internal object CivilizationEngine {
    private val syllables = listOf(
        listOf("Mar", "Ria", "Lia", "Jun", "Pira", "Vár", "Ita"),
        listOf("Ard", "Ser", "Vel", "Gran", "Roc", "Dorn", "Alt"),
        listOf("Baz", "Tar", "Nav", "Zal", "Mir", "Dara", "Oro"),
        listOf("Nor", "Vik", "Sol", "Ura", "Pin", "Fen", "Val")
    )
    private val endings = listOf("amar", "ava", "alto", "ena", "ia", "ela", "essa")

    fun takeControl(world: WorldSnapshot, cityId: Int): WorldSnapshot {
        if (world.mode == GameMode.STORY) return world
        if (cityId == 0) return world.copy(isObserving = false)
        val chosen = world.neighbors.firstOrNull { it.id == cityId } ?: return world
        fun swap(id: Int): Int = when (id) { 0 -> cityId; cityId -> 0; else -> id }
        fun remap(profile: CivilizationProfile): CivilizationProfile =
            profile.copy(diplomacy = profile.diplomacy.mapKeys { swap(it.key) },
                protectorCityId = profile.protectorCityId?.let(::swap), rebelOriginId = profile.rebelOriginId?.let(::swap))

        val previousProfile = remap(world.profile.copy(
            government = world.regime, laws = world.laws, taxRate = world.craftTaxRate,
            stock = CityStock(world.foodFree, world.wood, world.metal, world.tools),
            diplomacy = world.profile.diplomacy + world.neighbors.associate { it.id to it.relation }
        ))
        val hasCapital = world.residents.isNotEmpty() || world.structures.any { it.ownerCityId == 0 }
        val previous = if (hasCapital) listOf(NeighborCity(
            cityId, world.cityName, world.plazaX, world.plazaY, world.era, world.livingResidents().size,
            world.playerTerritoryRadius, relation = chosen.relation, hasTradeRoute = chosen.hasTradeRoute,
            hasDispute = chosen.hasDispute, isAllied = chosen.isAllied, treasury = world.treasury,
            bannerColorHex = previousProfile.style.bannerHex, profile = previousProfile,
            households = world.households, residents = world.residents,
            administration = CityAdministration(world.foodReserve, world.waterSupply, world.stone, world.herbs,
                world.comfortGoods, world.trust, world.marketTariffRate, world.propertyTax, world.exemptVocation,
                world.budget, world.constitution, world.inventions, world.knowledgePoints, world.specializationMarks)
        )) else emptyList()
        val remaining = world.neighbors.filterNot { it.id == cityId }.map { city ->
            val relation = chosen.profile.diplomacy[city.id] ?: city.profile.diplomacy[cityId] ?: 0
            city.copy(profile = remap(city.profile), relation = relation, isAllied = relation > 55,
                hasDispute = relation < -55, isEmbargoed = relation < -35, hasTradeRoute = relation >= 0)
        }
        val activeProfile = remap(chosen.profile)
        val stock = activeProfile.stock
        val administration = chosen.administration
        return world.copy(
            cityName = chosen.name, plazaX = chosen.x, plazaY = chosen.y, era = chosen.era, isObserving = false,
            playerTerritoryRadius = chosen.territoryRadius, neighbors = (remaining + previous).sortedBy { it.id },
            treasury = chosen.treasury, residents = chosen.residents, households = chosen.households,
            profile = activeProfile, regime = activeProfile.government, laws = activeProfile.laws, craftTaxRate = activeProfile.taxRate,
            foodFree = stock.food, wood = stock.wood, metal = stock.ore, tools = stock.tools,
            foodReserve = administration.reserves, waterSupply = administration.water, stone = administration.stone,
            herbs = administration.herbs, comfortGoods = administration.comfort, trust = administration.trust,
            marketTariffRate = administration.tariff, propertyTax = administration.propertyTax,
            budget = administration.budget, constitution = administration.constitution,
            exemptVocation = administration.exemptVocation, inventions = administration.inventions,
            knowledgePoints = administration.knowledge, specializationMarks = administration.specialization,
            structures = world.structures.map { it.copy(ownerCityId = swap(it.ownerCityId)) },
            squads = world.squads.map { it.copy(ownerCityId = swap(it.ownerCityId), targetCityId = swap(it.targetCityId)) },
            convoys = world.convoys.map { it.copy(fromCityId = swap(it.fromCityId), toCityId = swap(it.toCityId)) },
            caravans = world.caravans.map { it.copy(fromCityId = swap(it.fromCityId), toCityId = swap(it.toCityId)) },
            faunaGroups = world.faunaGroups.map { it.copy(ownerCityId = it.ownerCityId?.let(::swap)) },
            terrainRevision = world.terrainRevision + 1
        )
    }

    fun initialize(world: WorldSnapshot, genesis: Boolean): WorldSnapshot {
        val n = world.gridSize
        var id = world.nextEntityId
        val rng = DeterministicRng(world.seed + 3907L)
        val originProfile = culture(world.seed, ArchitecturalStyle.RIVERINE)
        val cities = world.neighbors.mapIndexed { i, city ->
            if (city.residents.isNotEmpty()) return@mapIndexed city
            val style = ArchitecturalStyle.entries[1 + i % 3]
            val profile = culture(world.seed + city.id, style)
            val homes = world.structures.filter { it.ownerCityId == city.id && it.type == StructureType.HOUSE }
            val households = List((city.population + 3) / 4) { number ->
                val house = homes.getOrNull(number)
                Household(id++, name(profile, number), house?.x ?: city.x, house?.y ?: city.y, coins = 7, houseLevel = house?.level ?: 0)
            }
            val residents = List(city.population) { index ->
                newResident(id++, households[index % households.size], profile, rng)
            }
            city.copy(households = households, residents = residents, profile = profile.copy(leaderId = residents.firstOrNull()?.id),
                hasTradeRoute = city.hasTradeRoute)
        }
        if (!genesis) return world.copy(neighbors = cities, profile = originProfile.copy(
            leaderId = world.residents.firstOrNull()?.id, stock = CityStock(world.foodFree, world.wood, world.metal, world.tools)
        ), nextEntityId = id)

        val count = if (n == LARGE_GRID_SIZE) 8 else 6
        val sites = mutableListOf<Pair<Int, Int>>()
        val nomads = List(count) { index ->
            val style = ArchitecturalStyle.entries[index % ArchitecturalStyle.entries.size]
            val profile = culture(world.seed + index * 109L, style)
            val origin = chooseSite(world, rng, sites) ?: (world.plazaX to world.plazaY)
            sites += origin
            val households = List(2) { Household(id++, name(profile, it), origin.first, origin.second, coins = 10, houseLevel = 0) }
            val residents = List(8) { person -> newResident(id++, households[person / 4], profile, rng) }
            NomadBand(id++, origin.first, origin.second, 0, 27, profile, households, residents)
        }
        return world.copy(nomads = nomads, isSpontaneous = true, isObserving = true, nextEntityId = id,
            profile = originProfile, neighbors = emptyList(), foodFree = 0, foodReserve = 0,
            treasury = 0, coinsEmitted = nomads.sumOf { band -> band.households.sumOf { it.coins } })
    }

    fun advanceDay(world: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val rng = DeterministicRng(world.seed + world.day * 31271L)
        var id = world.nextEntityId
        val structures = world.structures.toMutableList()
        val occupied = structures.mapTo(HashSet()) { world.idx(it.x, it.y) }
        val cities = mutableListOf<NeighborCity>()
        val remaining = mutableListOf<NomadBand>()
        val chronicles = mutableListOf<ChronicleEntry>()
        val events = mutableListOf<VfxEvent>()
        val state = if (world.neighbors.any { it.residents.isEmpty() && it.population > 0 }) {
            initializeUnpopulated(world, rng)
        } else world
        id = maxOf(id, state.nextEntityId)

        fun chronicle(pt: String, en: String, x: Int, y: Int, category: String) {
            chronicles += ChronicleEntry(id++, state.day, state.season, state.era, category, pt, en, x, y)
        }

        fun build(kind: StructureType, cityId: Int, x: Int, y: Int, builder: String, complete: Boolean = true): Structure {
            val building = Structure(id++, kind, x, y, if (complete) kind.workDays else 0, kind.workDays,
                builderName = builder, builtDay = state.day, ownerCityId = cityId)
            occupied.add(world.idx(x, y))
            structures += building
            return building
        }

        var mintedCoins = 0
        for (band in state.nomads) {
            val i = state.idx(band.siteX, band.siteY)
            val danger = state.floodTimer[i] > 1 || state.fireTimer[i] > 0 || state.lava.getOrElse(i) { 0 } > 0
            val sustainable = state.moisture[i] > 29 && EcosystemEngine.pollutionAt(state, i) < 45 && !danger
            if (sustainable && band.daysSettled >= 1 + band.id.mod(3) && !occupied.contains(i)) {
                val cityId = id++
                val cityName = name(band.culture, cityId)
                build(StructureType.PLAZA, cityId, band.siteX, band.siteY, cityName)
                val homes = band.households.map { household ->
                    val spot = vacantLand(state, band.siteX, band.siteY, 5, occupied, rng)
                    if (spot == null) household
                    else {
                        build(StructureType.HOUSE, cityId, spot.first, spot.second, cityName)
                        household.copy(homeX = spot.first, homeY = spot.second, houseLevel = 1, coins = (household.coins - 3).coerceAtLeast(0))
                    }
                }
                vacantLand(state, band.siteX, band.siteY, 5, occupied, rng)?.let {
                    build(StructureType.GARDEN, cityId, it.first, it.second, cityName)
                }
                val civicEndowment = 28
                mintedCoins += civicEndowment
                val profile = band.culture.copy(leaderId = band.residents.maxByOrNull { it.intelligence }?.id,
                    firmsCash = 12,
                    stock = CityStock(food = maxOf(24, band.stock), wood = 14, ore = 4, tools = 3))
                mintedCoins += 12
                cities += NeighborCity(cityId, cityName, band.siteX, band.siteY, era = 1, population = band.residents.size,
                    territoryRadius = 6, bannerColorHex = profile.style.bannerHex,
                    treasury = civicEndowment + (band.households.sumOf { it.coins } - homes.sumOf { it.coins }),
                    profile = profile, households = homes, residents = band.residents)
                chronicle("$cityName foi fundada por famílias nômades.", "$cityName was founded by nomadic families.",
                    band.siteX, band.siteY, "world")
            } else if (!sustainable || occupied.contains(i)) {
                val avoid = state.neighbors.map { it.x to it.y } + remaining.map { it.siteX to it.siteY }
                val x = (band.siteX + rng.nextInt(-7, 7)).coerceIn(3, state.gridSize - 4)
                val y = (band.siteY + rng.nextInt(-7, 7)).coerceIn(3, state.gridSize - 4)
                val nearby = vacantLand(state, x, y, 7, occupied, rng)
                val site = nearby?.takeIf { target -> avoid.none { abs(target.first - it.first) + abs(target.second - it.second) < 10 } }
                    ?: (band.siteX to band.siteY)
                remaining += band.copy(siteX = site.first, siteY = site.second, daysSettled = 0, stock = (band.stock + 7).coerceAtMost(40),
                    households = band.households.map { it.copy(homeX = site.first, homeY = site.second) })
            } else remaining += band.copy(daysSettled = band.daysSettled + 1, stock = (band.stock + 10).coerceAtMost(40))
        }

        val owned = structures.groupBy { it.ownerCityId }
        for (city in state.neighbors) {
            val buildings = owned[city.id].orEmpty()
            var profile = city.profile
            var stock = profile.stock
            var households = city.households
            val residents = city.residents.toMutableList()
            var treasury = city.treasury
            val alive = residents.count { it.isAlive }
            val guardians = buildings.count { it.isComplete && (it.type == StructureType.GUARD_POST || it.type == StructureType.PALISADE) }
            val cropFactor = cropYield(state, city.x, city.y)
            val tradeSchools = buildings.count { it.type == StructureType.WORKSHOP || it.type == StructureType.MINE_FORGE }
            var farms = (10 * cropFactor).roundToInt() + EcosystemEngine.fisheryYield(state, city.x, city.y, 4)
            var timber = EcosystemEngine.timberYield(state, city.x, city.y, 4)
            for (building in buildings) {
                if (!building.isComplete || building.damaged) continue
                when (building.type) {
                    StructureType.GARDEN -> farms += (12 * cropYield(state, building.x, building.y)).roundToInt()
                    StructureType.FISHERY -> farms += EcosystemEngine.fisheryYield(state, building.x, building.y, 5)
                    StructureType.CORRAL -> farms += EcosystemEngine.corralYield(state, building)
                    StructureType.FOREST_CAMP -> timber += EcosystemEngine.timberYield(state, building.x, building.y, 5)
                    else -> Unit
                }
            }
            val oreProducers = buildings.count {
                it.isComplete && !it.damaged && (it.type == StructureType.QUARRY || it.type == StructureType.MINE_FORGE)
            }
            stock = CityStock((stock.food + farms).coerceAtMost(360),
                (stock.wood + timber).coerceAtMost(240),
                (stock.ore + oreProducers * 3).coerceAtMost(180),
                (stock.tools + tradeSchools).coerceAtMost(160))

            val expansions = state.day % 3 == city.id.mod(3) && stock.wood >= 4 && buildings.size < 58
            val era = (1 + alive / 12 + (buildings.size / 11)).coerceIn(city.era, 6)
            if (expansions) {
                val hasCoast = hasWater(state, city.x, city.y, city.territoryRadius + 3)
                val next = when {
                    stock.food < (alive * 2).coerceAtLeast(12) ->
                        if (hasCoast && buildings.none { it.type == StructureType.FISHERY }) StructureType.FISHERY else StructureType.GARDEN
                    buildings.none { it.type == StructureType.WELL } -> StructureType.WELL
                    era >= 2 && hasCoast && buildings.none { it.type == StructureType.DOCK } -> StructureType.DOCK
                    households.size * 5 <= alive -> StructureType.HOUSE
                    profile.crimeRate > 0.09f && guardians == 0 -> if (era >= 4) StructureType.GUARD_POST else StructureType.PALISADE
                    era >= 4 && buildings.none { it.type == StructureType.CLINIC } && residents.any { it.isAlive && it.health < 75 } -> StructureType.CLINIC
                    stock.ore < 10 && buildings.none { it.type == StructureType.QUARRY } -> StructureType.QUARRY
                    stock.wood < 16 && buildings.none { it.type == StructureType.FOREST_CAMP } -> StructureType.FOREST_CAMP
                    era >= 2 && buildings.none { it.type == StructureType.WORKSHOP } -> StructureType.WORKSHOP
                    era >= 3 && buildings.none { it.type == StructureType.MARKET } -> StructureType.MARKET
                    era >= 3 && buildings.none { it.type == StructureType.SCHOOL } -> StructureType.SCHOOL
                    era >= 4 && buildings.none { it.type == StructureType.MINE_FORGE } -> StructureType.MINE_FORGE
                    else -> StructureType.HOUSE
                }
                val spot = if (next == StructureType.DOCK || next == StructureType.FISHERY) {
                    vacantLand(state, city.x, city.y, city.territoryRadius + 3, occupied, rng, nearWater = true)
                } else vacantLand(state, city.x, city.y, city.territoryRadius, occupied, rng)
                if (spot != null && stock.wood >= next.wood) {
                    build(next, city.id, spot.first, spot.second, city.name)
                    stock = stock.copy(wood = stock.wood - next.wood)
                    if (next == StructureType.HOUSE) {
                        households = households + Household(id++, name(city.profile, households.size), spot.first, spot.second, coins = 0)
                    }
                }
            }
            if (stock.food > alive && residents.size < 75 && households.isNotEmpty()) {
                val couples = residents.filter { it.isAlive && it.partnerId == null && it.age >= 18 &&
                    it.episodicMemories.any { memory -> memory.kind == MemoryKind.COURTSHIP && state.day - memory.day <= 2 } }
                for (a in couples) {
                    val ai = residents.indexOfFirst { it.id == a.id }
                    val proposal = a.episodicMemories.firstOrNull { it.kind == MemoryKind.COURTSHIP }
                    val bi = residents.indexOfFirst { it.id == proposal?.subjectId && it.age >= 18 && it.isAlive && it.partnerId == null }
                    if (ai == bi || bi < 0 || residents[ai].partnerId != null || rng.nextInt(3) != 0) continue
                    val b = residents[bi]
                    residents[ai] = a.copy(partnerId = b.id)
                    residents[bi] = b.copy(partnerId = a.id)
                    break
                }
                val home = households.minByOrNull { house -> residents.count { it.isAlive && it.householdId == house.id } }
                if (home != null && residents.count { it.isAlive && it.householdId == home.id } < 5 && state.day % 4 == city.id.mod(4)) {
                    val parent = residents.firstOrNull { it.isAlive && it.householdId == home.id && it.partnerId != null && it.age in 19..55 }
                    val person = newResident(id++, home, profile, rng)
                    residents += if (parent != null) person.copy(age = 0, vocation = Vocation.NONE, parentId = parent.id)
                        else person
                    if (parent != null) chronicle("${person.name} nasceu em ${city.name}.", "${person.name} was born in ${city.name}.",
                        home.homeX, home.homeY, "birth")
                    stock = stock.copy(food = stock.food - 3)
                }
            }
            if (state.constitution.agingEnabled && (state.day - 1) % 60 == 0 && state.day > 1) {
                for (i in residents.indices) {
                    val resident = residents[i]
                    if (!resident.isAlive) continue
                    val age = resident.age + 1
                    val survivesHealth = state.constitution.peacefulNeeds || resident.health > 5
                    residents[i] = resident.copy(age = age, isAlive = age < 88 && survivesHealth,
                        vocation = if (age == 16 && resident.vocation == Vocation.NONE) Vocation.GROWER else resident.vocation)
                }
            }

            val budget = EconomyEngine.settleLabor(state.day, treasury, profile.copy(stock = stock), residents, households, guardians)
            profile = budget.profile
            treasury = budget.treasury
            if (state.day % 8 == city.id.mod(8)) {
                val foodPolicy = if (profile.stock.food < alive) 1 else 0
                val guardPolicy = if (profile.crimeRate > 0.11f) 2 else 0
                val taxes = (profile.taxRate + if (profile.unrest > 0.48f) -3 else if (treasury < 7) 2 else 0).coerceIn(4, 34)
                profile = profile.copy(taxRate = taxes, laws = profile.laws + (MunicipalLaw.GRANARY_RESERVE.name to foodPolicy) +
                    (MunicipalLaw.GUARD_SERVICE.name to guardPolicy))
            }
            val leader = chooseLeader(profile, budget.residents, state.day)
            var nextCity = city.copy(era = era, population = budget.residents.count { it.isAlive },
                territoryRadius = (6 + buildings.size / 3).coerceAtMost(24), treasury = treasury,
                profile = profile.copy(leaderId = leader), households = budget.households, residents = budget.residents,
                hasTradeRoute = !city.isEmbargoed && !city.hasDispute && (city.hasTradeRoute || buildings.size >= 4))
            if (leader != city.profile.leaderId && leader != null) {
                val leaderName = budget.residents.first { it.id == leader }.name
                chronicle("$leaderName assumiu a liderança de ${city.name}.", "$leaderName took leadership of ${city.name}.", city.x, city.y, "politics")
            }
            if (profile.rebellionRisk > 0.72f && alive >= 16 && state.day % 4 == city.id.mod(4)) {
                val claimed = vacantLand(state, city.x, city.y, 18, occupied, rng)
                if (claimed != null && abs(claimed.first - city.x) + abs(claimed.second - city.y) >= 5) {
                    val rebels = budget.residents.filter { it.isAlive }.sortedBy { it.mood }.take(6)
                    val rebelIds = rebels.mapTo(HashSet()) { it.id }
                    val newId = id++
                    val newProfile = culture(state.seed + newId, profile.style).copy(leaderId = rebels.first().id,
                        government = GovernmentRegime.ASSEMBLY, stock = CityStock(21, 8, 0, 1), diplomacy = mapOf(city.id to -55),
                        rebelOriginId = city.id)
                    val newName = name(newProfile, newId)
                    val hut = Household(id++, newName, claimed.first, claimed.second, coins = 0, houseLevel = 0)
                    build(StructureType.PLAZA, newId, claimed.first, claimed.second, newName)
                    val migrated = rebels.map { person ->
                        person.copy(householdId = hut.id, targetX = claimed.first.toFloat(), targetY = claimed.second.toFloat(),
                            episodicMemories = (listOf(EpisodicMemory(state.day, 0, MemoryKind.MIGRATION)) + person.episodicMemories).take(18))
                    }
                    cities += NeighborCity(newId, newName, claimed.first, claimed.second, era = 1, population = migrated.size,
                        territoryRadius = 6, relation = -25, treasury = 0, bannerColorHex = newProfile.style.bannerHex,
                        profile = newProfile, households = listOf(hut), residents = migrated)
                    nextCity = nextCity.copy(profile = profile.copy(leaderId = leader?.takeUnless { it in rebelIds },
                        unrest = profile.unrest * 0.55f, rebellionRisk = profile.rebellionRisk * 0.45f,
                        diplomacy = profile.diplomacy + (newId to -55)),
                        population = nextCity.population - migrated.size, residents = nextCity.residents.filterNot { it.id in rebelIds })
                    events += VfxEvent(id++, "protest", claimed.first.toFloat(), claimed.second.toFloat(), 5f, nowMs, 4200L)
                    chronicle("$newName proclamou independência de ${city.name}.", "$newName declared independence from ${city.name}.",
                        claimed.first, claimed.second, "politics")
                }
            }
            cities += nextCity
        }
        val network = diplomacy(state, cities.sortedBy { it.id }).toMutableList()
        if (state.day % 3 == 0) {
            val originIndex = network.indexOfFirst { it.population >= 10 && (it.profile.unrest > 0.46f ||
                it.profile.stock.food < it.population / 2 || state.day < state.ashUntilDay && it.profile.stock.food < it.population) }
            if (originIndex >= 0) {
                val origin = network[originIndex]
                val receiverIndex = network.indices.filter { it != originIndex }.filter { index ->
                    val city = network[index]
                    city.profile.stock.food > city.population * 2 && city.profile.unrest < 0.38f &&
                        city.profile.laws[MunicipalLaw.MIGRATION.name] != 1 &&
                        (city.profile.diplomacy[origin.id] ?: 0) >= -35 && city.households.isNotEmpty()
                }.minByOrNull { abs(network[it].x - origin.x) + abs(network[it].y - origin.y) }
                val person = origin.residents.filter { it.isAlive && it.age in 18..62 && it.id != origin.profile.leaderId &&
                    it.partnerId == null }.minByOrNull { it.food + it.health }
                if (receiverIndex != null && person != null) {
                    val receiver = network[receiverIndex]
                    val home = receiver.households.minBy { household -> receiver.residents.count { it.isAlive && it.householdId == household.id } }
                    val traveler = person.copy(householdId = home.id, activeOrder = "migrate", orderTargetX = home.homeX, orderTargetY = home.homeY,
                        episodicMemories = (listOf(EpisodicMemory(state.day, 0, MemoryKind.MIGRATION)) + person.episodicMemories).take(18))
                    network[originIndex] = origin.copy(population = origin.population - 1, residents = origin.residents.filterNot { it.id == person.id })
                    network[receiverIndex] = receiver.copy(population = receiver.population + 1, residents = receiver.residents + traveler)
                    chronicle("${person.name} saiu de ${origin.name} em direção a ${receiver.name}.",
                        "${person.name} left ${origin.name} for ${receiver.name}.", origin.x, origin.y, "migration")
                }
            }
        }
        val updated = state.copy(neighbors = network, nomads = remaining, structures = structures,
            coinsEmitted = state.coinsEmitted + mintedCoins,
            chronicle = (chronicles.asReversed() + state.chronicle).take(80), nextEntityId = id)
        val announcement = chronicles.lastOrNull()
        return SimulationStepResult(updated, events, bannerPt = announcement?.textPt, bannerEn = announcement?.textEn,
            soundCue = if (events.isNotEmpty()) "festival" else if (announcement != null) "build" else null)
    }

    private fun diplomacy(world: WorldSnapshot, cities: List<NeighborCity>): List<NeighborCity> {
        val proximity = cities.associateBy { it.id }
        return cities.map { city ->
            val relations = city.profile.diplomacy.filterKeys { it == 0 || it in proximity }.toMutableMap()
            if (world.residents.isNotEmpty()) relations[0] = city.relation
            for (other in cities) {
                if (other.id == city.id) continue
                val distance = abs(city.x - other.x) + abs(city.y - other.y)
                if (distance > 62 && other.id !in relations) continue
                val trade = world.caravans.any { (it.fromCityId == city.id && it.toCityId == other.id) ||
                    (it.fromCityId == other.id && it.toCityId == city.id) }
                val sharedCulture = city.profile.style == other.profile.style
                val overlap = distance < city.territoryRadius + other.territoryRadius
                val shift = when {
                    trade -> 3
                    overlap && !world.constitution.permanentPeace -> -2
                    sharedCulture -> 1
                    (world.day + other.id + city.id) % 5 == 0 -> 1
                    else -> 0
                }
                relations[other.id] = ((relations[other.id] ?: 0) + shift).coerceIn(-100, 100)
            }
            val protector = if (city.population < 14 && city.profile.crimeRate > 0.12f) {
                relations.entries.firstOrNull { (id, relation) -> relation > 45 && (proximity[id]?.population ?: 0) >= 25 }?.key
            } else city.profile.protectorCityId?.takeIf { (relations[it] ?: 0) >= 15 }
            city.copy(profile = city.profile.copy(diplomacy = relations, protectorCityId = protector))
        }
    }

    fun cropYield(world: WorldSnapshot, x: Int, y: Int): Float {
        val i = world.idx(x, y)
        val temperature = RegionalClimate.baseline(world, i)
        val thermal = if (temperature < 6 || temperature > 34) 0.6f else 1f
        val fertility = (0.66f + world.moisture[i] * 0.006f + world.basalt.getOrElse(i) { 0 } * 0.002f) *
            (1f - world.soilErosion.getOrElse(i) { 0 } * 0.006f)
        val hazard = if (world.floodTimer[i] > 1 || world.lava.getOrElse(i) { 0 } > 0) 0.2f else 1f
        return thermal * fertility * hazard * (1f - EcosystemEngine.pollutionAt(world, i) * 0.007f)
    }

    fun initializeUnpopulated(world: WorldSnapshot, rng: DeterministicRng = DeterministicRng(world.seed + 3907L)): WorldSnapshot {
        var id = world.nextEntityId
        var minted = 0
        val neighbors = world.neighbors.map { city ->
            if (city.residents.isNotEmpty() || city.population == 0) city else {
                val profile = culture(world.seed + city.id, ArchitecturalStyle.entries[city.id.mod(4)])
                val houseBuildings = world.structures.filter { it.ownerCityId == city.id && it.type == StructureType.HOUSE }
                val homeCount = ((city.population + 3) / 4).coerceAtLeast(1)
                val households = List(homeCount) { number ->
                    val house = houseBuildings.getOrNull(number)
                    minted += 7
                    Household(id++, name(profile, number), house?.x ?: city.x, house?.y ?: city.y, coins = 7, houseLevel = house?.level ?: 1)
                }
                val population = List(city.population.coerceAtMost(40)) { index ->
                    newResident(id++, households[index % households.size], profile, rng)
                }
                city.copy(
                    bannerColorHex = profile.style.bannerHex,
                    profile = profile.copy(leaderId = population.firstOrNull()?.id, firmsCash = 10),
                    households = households,
                    residents = population
                ).also { minted += 10 }
            }
        }
        return world.copy(neighbors = neighbors, coinsEmitted = world.coinsEmitted + minted, nextEntityId = id)
    }

    fun chooseLeader(profile: CivilizationProfile, residents: List<Resident>, day: Int): Int? {
        val living = residents.filter { it.isAlive && it.age >= 18 }
        val incumbent = living.firstOrNull { it.id == profile.leaderId }
        if (incumbent != null && (profile.government == GovernmentRegime.DYNASTY || day % 15 != 1)) return incumbent.id
        if (profile.government == GovernmentRegime.DYNASTY) {
            val heir = living.firstOrNull { it.parentId == profile.leaderId }
            if (heir != null) return heir.id
        }
        return living.maxByOrNull { it.intelligence + it.mood / 2 + it.bonds.sumOf { bond -> bond.affinity } / 10 }?.id
    }

    private fun culture(seed: Long, style: ArchitecturalStyle): CivilizationProfile {
        val rng = DeterministicRng(seed)
        return CivilizationProfile(style, seed, syllables[style.ordinal][rng.nextInt(syllables[style.ordinal].size)],
            traditions = listOf(when (style) {
                ArchitecturalStyle.RIVERINE -> "river_festival"
                ArchitecturalStyle.HIGHLAND -> "stone_masonry"
                ArchitecturalStyle.MERCANTILE -> "market_day"
                ArchitecturalStyle.BOREAL -> "hearth_tales"
            }),
            government = when (style) {
                ArchitecturalStyle.RIVERINE -> GovernmentRegime.ASSEMBLY
                ArchitecturalStyle.HIGHLAND -> GovernmentRegime.DYNASTY
                ArchitecturalStyle.MERCANTILE -> GovernmentRegime.ELECTED_COUNCIL
                ArchitecturalStyle.BOREAL -> GovernmentRegime.DIRECT_ADMIN
            },
            laws = mapOf(MunicipalLaw.PLAZA_LIFE.name to if (style == ArchitecturalStyle.MERCANTILE) 2 else 0,
                MunicipalLaw.SUCCESSION.name to if (style == ArchitecturalStyle.HIGHLAND) 1 else 0))
    }

    private fun name(profile: CivilizationProfile, salt: Int): String {
        val rng = DeterministicRng(profile.languageSeed + salt * 733L)
        return profile.languagePrefix + endings[rng.nextInt(endings.size)]
    }

    private fun newResident(id: Int, home: Household, profile: CivilizationProfile, rng: DeterministicRng): Resident {
        val base = WorldFactory.randomResident(id, home, rng)
        return base.copy(name = base.name.substringBefore(' ') + " " + name(profile, id),
            outfitHex = profile.style.bannerHex, skills = mapOf(base.vocation to base.masteryXp))
    }

    private fun chooseSite(world: WorldSnapshot, rng: DeterministicRng, avoid: List<Pair<Int, Int>>): Pair<Int, Int>? {
        var best: Pair<Int, Int>? = null
        var score = Int.MIN_VALUE
        repeat(130) {
            val x = rng.nextInt(5, world.gridSize - 6)
            val y = rng.nextInt(5, world.gridSize - 6)
            val i = world.idx(x, y)
            if (world.elevation[i] !in 2..3 || avoid.any { abs(x - it.first) + abs(y - it.second) < 16 }) return@repeat
            val value = world.moisture[i] + if (hasWater(world, x, y, 4)) 23 else 0
            if (value > score) {
                best = x to y
                score = value
            }
        }
        return best
    }

    private fun vacantLand(world: WorldSnapshot, x: Int, y: Int, radius: Int, occupied: Set<Int>,
        rng: DeterministicRng, nearWater: Boolean = false): Pair<Int, Int>? {
        repeat(75) {
            val tx = (x + rng.nextInt(-radius, radius)).coerceIn(2, world.gridSize - 3)
            val ty = (y + rng.nextInt(-radius, radius)).coerceIn(2, world.gridSize - 3)
            val i = world.idx(tx, ty)
            if (i !in occupied && world.elevation[i] in 2..3 && world.floodTimer[i] == 0 &&
                world.lava.getOrElse(i) { 0 } == 0 && (!nearWater || hasWater(world, tx, ty, 1))) return tx to ty
        }
        return null
    }

    private fun hasWater(world: WorldSnapshot, x: Int, y: Int, radius: Int): Boolean {
        for (dy in -radius..radius) for (dx in -radius..radius) {
            if (world.inBounds(x + dx, y + dy) && world.elevation[world.idx(x + dx, y + dy)] <= 1) return true
        }
        return false
    }
}
