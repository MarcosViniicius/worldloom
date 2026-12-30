package com.milmargens.sim

import java.util.UUID

data class CustomFamilyDraft(
    val householdName: String = "Casa da Amendoeira",
    val members: List<CustomMemberDraft> = listOf(
        CustomMemberDraft("Lia Moura", 32, Vocation.BOATER, ResidentTrait.DEDICATED, ResidentTrait.PRUDENT, 0xFF00685FL),
        CustomMemberDraft("Nara Luz", 34, Vocation.GROWER, ResidentTrait.SUPPORTIVE, ResidentTrait.PRUDENT, 0xFFB8583FL),
        CustomMemberDraft("Ivo Luz", 8, Vocation.NONE, ResidentTrait.CURIOUS, ResidentTrait.SOCIABLE, 0xFF3E7755L),
        CustomMemberDraft("Dália Moura", 63, Vocation.SCHOLAR, ResidentTrait.FRUGAL, ResidentTrait.SUPPORTIVE, 0xFF9A6700L)
    )
)

data class CustomMemberDraft(
    val name: String,
    val age: Int,
    val vocation: Vocation,
    val trait1: ResidentTrait,
    val trait2: ResidentTrait,
    val outfitHex: Long
)

object WorldFactory {

    private val FIRST_NAMES = listOf(
        "Lia", "Nara", "Ivo", "Dália", "Caio", "Bia", "Rui", "Tom", "Eva", "Sol", "Noa", "Gil",
        "Clara", "Mateus", "Helena", "Pedro", "Maya", "Lucas", "Íris", "Davi", "Sofia", "Bento",
        "Aurora", "Tiago", "Tainá", "Kauã", "Marina", "Rafael"
    )
    private val LAST_NAMES = listOf(
        "Moura", "Luz", "Reis", "Vale", "Amora", "Ribeiro", "Costa", "Alves", "Várzea", "Ponte", "Serra", "Maré"
    )
    private val OUTFITS = listOf(0xFF00685FL, 0xFFB8583FL, 0xFF9A6700L, 0xFF205B7CL, 0xFF3E7755L, 0xFF7B4B94L)

    /**
     * Default sandbox: large 128×128 archipelago with three kingdoms.
     * running live so the player immediately sees boats, borders, expanding towns, and clear goals!
     */
    fun createDefaultSandbox(): WorldSnapshot = createNewWorld(
        worldName = "Arquipélago das Mil Margens",
        cityName = "Figueira",
        mode = GameMode.FREE_SANDBOX,
        params = TerrainGenParams(seed = 4106L, format = GeoFormat.ARCHIPELAGO),
        startType = WorldStartType.CONTESTED_BASIN,
        customFamily = null
    )

    fun createNewWorld(
        worldName: String,
        cityName: String,
        mode: GameMode,
        params: TerrainGenParams,
        startType: WorldStartType = WorldStartType.CONTESTED_BASIN,
        customFamily: CustomFamilyDraft? = null
    ): WorldSnapshot {
        val terrain = TerrainGenerator.generate(params)
        val n = params.gridSize
        val total = n * n
        val px = terrain.suggestedPlazaX
        val py = terrain.suggestedPlazaY

        val structures = mutableListOf<Structure>()
        val households = mutableListOf<Household>()
        val residents = mutableListOf<Resident>()
        val neighbors = mutableListOf<NeighborCity>()
        var nextId = 100

        fun drySpotNear(cx: Int, cy: Int, dx: Int, dy: Int): Pair<Int, Int> {
            val baseX = (cx + dx).coerceIn(2, n - 3)
            val baseY = (cy + dy).coerceIn(2, n - 3)
            if (terrain.elevation[baseY * n + baseX] >= 2 && structures.none { it.x == baseX && it.y == baseY }) {
                return baseX to baseY
            }
            for (r in 1..6) {
                for (oy in -r..r) {
                    for (ox in -r..r) {
                        val tx = (baseX + ox).coerceIn(2, n - 3)
                        val ty = (baseY + oy).coerceIn(2, n - 3)
                        if (terrain.elevation[ty * n + tx] >= 2 && structures.none { it.x == tx && it.y == ty }) {
                            return tx to ty
                        }
                    }
                }
            }
            return cx to cy
        }

        fun coastSpotNear(cx: Int, cy: Int, maxR: Int = 7): Pair<Int, Int>? {
            for (r in 1..maxR) {
                for (oy in -r..r) {
                    for (ox in -r..r) {
                        val tx = (cx + ox).coerceIn(2, n - 3)
                        val ty = (cy + oy).coerceIn(2, n - 3)
                        if (terrain.elevation[ty * n + tx] in 2..3 && structures.none { it.x == tx && it.y == ty }) {
                            val touchesWater = (-1..1).any { dy ->
                                (-1..1).any { dx ->
                                    val wx = tx + dx; val wy = ty + dy
                                    wx in 0 until n && wy in 0 until n && terrain.elevation[wy * n + wx] <= 1
                                }
                            }
                            if (touchesWater) return tx to ty
                        }
                    }
                }
            }
            return null
        }

        if (startType != WorldStartType.VIRGIN_LAND && startType != WorldStartType.SPONTANEOUS) {
            structures += Structure(nextId++, StructureType.PLAZA, px, py, 1, 1, builderName = cityName)
            val wellSpot = drySpotNear(px, py, 0, -2)
            val granarySpot = drySpotNear(px, py, 3, -1)
            val marketSpot = drySpotNear(px, py, 2, 2)
            val garden1 = drySpotNear(px, py, -3, -2)
            val garden2 = drySpotNear(px, py, -3, 2)

            structures += Structure(nextId++, StructureType.WELL, wellSpot.first, wellSpot.second, 2, 2, builderName = cityName)
            structures += Structure(nextId++, StructureType.GARDEN, garden1.first, garden1.second, 2, 2, builderName = cityName)
            structures += Structure(nextId++, StructureType.GARDEN, garden2.first, garden2.second, 2, 2, builderName = cityName)
            structures += Structure(nextId++, StructureType.GRANARY, granarySpot.first, granarySpot.second, 4, 4, builderName = cityName)
            if (mode == GameMode.FREE_SANDBOX) {
                structures += Structure(nextId++, StructureType.MARKET, marketSpot.first, marketSpot.second, 6, 6, builderName = cityName)
                coastSpotNear(px, py, 8)?.let { dockSpot ->
                    structures += Structure(nextId++, StructureType.DOCK, dockSpot.first, dockSpot.second, 4, 4, builderName = cityName)
                }
            }

            val homeNames = listOf(
                customFamily?.householdName ?: "Casa da Amendoeira",
                "Casa do Forno",
                "Casa do Junco",
                "Casa do Cais"
            )
            val homeOffsets = listOf(-2 to 0, -2 to 2, 2 to -2, 0 to 3)
            homeOffsets.forEachIndexed { idx, (ox, oy) ->
                val spot = drySpotNear(px, py, ox, oy)
                val lvl = if (idx == 0 && mode == GameMode.FREE_SANDBOX) 2 else 1
                structures += Structure(nextId++, StructureType.HOUSE, spot.first, spot.second, 2, 2, level = lvl, builderName = cityName)
                households += Household(id = idx + 1, name = homeNames[idx], homeX = spot.first, homeY = spot.second, coins = 16, houseLevel = lvl)
            }

            if (customFamily != null) {
                customFamily.members.forEachIndexed { idx, m ->
                    val h = households[0]
                    residents += Resident(
                        id = idx + 1, name = m.name, age = m.age, householdId = h.id, vocation = m.vocation,
                        masteryXp = if (m.age >= 25) 34 else 4, trait1 = m.trait1, trait2 = m.trait2,
                        partnerId = if (idx == 0 && customFamily.members.size > 1) 2 else if (idx == 1) 1 else null,
                        parentId = if (m.age < 18) 1 else null, outfitHex = m.outfitHex,
                        worldX = h.homeX.toFloat(), worldY = h.homeY.toFloat(), targetX = px.toFloat(), targetY = py.toFloat()
                    )
                }
                val defaults = defaultFigueiraResidents(households).filter { it.householdId != 1 }
                var rid = residents.size + 1
                defaults.forEach { r -> residents += r.copy(id = rid++) }
            } else {
                residents += defaultFigueiraResidents(households)
            }
        }

        if (startType == WorldStartType.CONTESTED_BASIN) {
            val s1 = terrain.neighborSites.getOrNull(0) ?: (66 to 34)
            val c1Id = nextId++
            neighbors += NeighborCity(
                id = c1Id, name = "Porto Pedra", x = s1.first, y = s1.second, era = 2, population = 18,
                territoryRadius = 11, relation = 32, hasTradeRoute = true, bannerColorHex = 0xFFD97706L,
                specialtyPt = "Pedra & Cobre", specialtyEn = "Stone & Copper"
            )
            // Give Porto Pedra real buildings on the map!
            structures += Structure(nextId++, StructureType.PLAZA, s1.first, s1.second, 1, 1, builderName = "Porto Pedra", ownerCityId = c1Id)
            listOf(-2 to 1, 2 to -1, 1 to 2).forEach { (dx, dy) ->
                val p = drySpotNear(s1.first, s1.second, dx, dy)
                structures += Structure(nextId++, StructureType.HOUSE, p.first, p.second, 2, 2, level = 2, builderName = "Porto Pedra", ownerCityId = c1Id)
            }
            val g1 = drySpotNear(s1.first, s1.second, -2, -2)
            structures += Structure(nextId++, StructureType.GARDEN, g1.first, g1.second, 2, 2, builderName = "Porto Pedra", ownerCityId = c1Id)
            val q1 = drySpotNear(s1.first, s1.second, 2, 2)
            structures += Structure(nextId++, StructureType.QUARRY, q1.first, q1.second, 3, 3, builderName = "Porto Pedra", ownerCityId = c1Id)
            coastSpotNear(s1.first, s1.second, 8)?.let { dock1 ->
                structures += Structure(nextId++, StructureType.DOCK, dock1.first, dock1.second, 4, 4, builderName = "Porto Pedra", ownerCityId = c1Id)
            }

            val s2 = terrain.neighborSites.getOrNull(1) ?: (50 to 70)
            val c2Id = nextId++
            neighbors += NeighborCity(
                id = c2Id, name = "Serra Alta", x = s2.first, y = s2.second, era = 2, population = 15,
                territoryRadius = 10, relation = -12, bannerColorHex = 0xFFC0392BL,
                specialtyPt = "Ferro & Madeira", specialtyEn = "Iron & Timber"
            )
            structures += Structure(nextId++, StructureType.PLAZA, s2.first, s2.second, 1, 1, builderName = "Serra Alta", ownerCityId = c2Id)
            listOf(-2 to -1, 2 to 1, -1 to 2).forEach { (dx, dy) ->
                val p = drySpotNear(s2.first, s2.second, dx, dy)
                structures += Structure(nextId++, StructureType.HOUSE, p.first, p.second, 2, 2, level = 1, builderName = "Serra Alta", ownerCityId = c2Id)
            }
            val f2 = drySpotNear(s2.first, s2.second, 2, -2)
            structures += Structure(nextId++, StructureType.MINE_FORGE, f2.first, f2.second, 6, 6, builderName = "Serra Alta", ownerCityId = c2Id)
            coastSpotNear(s2.first, s2.second, 8)?.let { dock2 ->
                structures += Structure(nextId++, StructureType.DOCK, dock2.first, dock2.second, 4, 4, builderName = "Serra Alta", ownerCityId = c2Id)
            }
        }

        val startEra = if (mode == GameMode.FREE_SANDBOX) 3 else 1
        val startTreasury = if (mode == GameMode.FREE_SANDBOX) 90 else 28
        val householdCoins = households.sumOf { it.coins }

        val world = WorldSnapshot(
            worldId = UUID.randomUUID().toString().take(8),
            worldName = worldName.ifBlank { "Arquipélago das Mil Margens" },
            cityName = cityName.ifBlank { "Figueira" },
            mode = mode,
            geoFormat = params.format,
            seed = params.seed,
            gridSize = n,
            era = startEra,
            paused = false,
            elevation = terrain.elevation,
            biomeIds = terrain.biomeIds,
            moisture = terrain.moisture,
            oreRichness = terrain.oreRichness,
            fireTimer = IntArray(total),
            floodTimer = IntArray(total),
            frostTimer = IntArray(total),
            faunaKind = terrain.faunaKind,
            foodFree = 48,
            foodReserve = 24,
            waterSupply = 40,
            wood = if (mode == GameMode.FREE_SANDBOX) 60 else 28,
            stone = if (mode == GameMode.FREE_SANDBOX) 44 else 16,
            herbs = 8,
            metal = if (mode == GameMode.FREE_SANDBOX) 12 else 0,
            tools = if (mode == GameMode.FREE_SANDBOX) 6 else 2,
            comfortGoods = 6,
            treasury = startTreasury,
            coinsEmitted = startTreasury + householdCoins,
            plazaX = px,
            plazaY = py,
            households = households,
            residents = residents,
            structures = structures,
            neighbors = neighbors,
            constitution = WorldConstitution(permanentPeace = startType != WorldStartType.CONTESTED_BASIN &&
                startType != WorldStartType.SPONTANEOUS),
            chronicle = listOf(
                ChronicleEntry(
                    id = 1, day = 1, season = Season.WATERS, era = startEra, category = "world",
                    textPt = if (startType == WorldStartType.SPONTANEOUS) "Famílias nômades buscam margens férteis para se estabelecer."
                        else "O grande mapa ${params.format.titlePt} ganhou vida! $cityName e reinos vizinhos começaram a crescer.",
                    textEn = if (startType == WorldStartType.SPONTANEOUS) "Nomadic families are searching for fertile shores to settle."
                        else "The grand ${params.format.titleEn} world came alive! $cityName and rival kingdoms began growing.",
                    focusX = px, focusY = py
                )
            ),
            nextEntityId = nextId + 20
        )
        if (mode == GameMode.STORY) return world
        val civilization = CivilizationEngine.initialize(world, startType == WorldStartType.SPONTANEOUS)
        return EcosystemEngine.populate(civilization, params.volcanicChain, params.faunaDensity)
    }

    fun createStory(storyId: String): WorldSnapshot {
        return when (storyId) {
            "first_flood" -> createFirstFloodF01()
            "two_wells" -> {
                val base = createNewWorld("Ilha dos Dois Poços", "Figueira", GameMode.STORY, TerrainGenParams(104L, GeoFormat.ARCHIPELAGO, climateMoisture = 0.25f, gridSize = CLASSIC_GRID_SIZE), WorldStartType.FIRST_VILLAGE)
                val dryMoist = IntArray(base.moisture.size) { i -> (base.moisture[i] - 35).coerceAtLeast(10) }
                base.copy(
                    storyId = "two_wells", era = 2, season = Season.SUN, wood = 26, stone = 8, moisture = dryMoist,
                    chronicle = base.chronicle + ChronicleEntry(2, 1, Season.SUN, 2, "world", "Seca na ilha! Construa mais um poço ou cisterna até o Dia 31.", "Drought hits the island! Build a second well or cistern through Day 31.", base.plazaX, base.plazaY)
                )
            }
            "two_cities_bridge" -> {
                val base = createNewWorld("Delta das Pontes", "Figueira", GameMode.STORY, TerrainGenParams(208L, GeoFormat.DELTA, gridSize = CLASSIC_GRID_SIZE), WorldStartType.CONTESTED_BASIN)
                base.copy(
                    storyId = "two_cities_bridge", era = 3, wood = 48, stone = 18, treasury = 50,
                    coinsEmitted = 50 + base.households.sumOf { it.coins },
                    constitution = base.constitution.copy(permanentPeace = true),
                    neighbors = base.neighbors.take(1).map { it.copy(name = "Porto Pedra", relation = 44, hasDispute = false) },
                    chronicle = base.chronicle + ChronicleEntry(2, 1, Season.WATERS, 3, "diplomacy", "Paz obrigatória no Delta. Erga uma ponte e mantenha rota comercial com Porto Pedra!", "Mandatory peace in the Delta. Build a bridge and keep trade open with Porto Pedra!", base.plazaX, base.plazaY)
                )
            }
            "tariff_revolt" -> {
                val base = createNewWorld("Vale da Tarifa", "Figueira", GameMode.STORY, TerrainGenParams(315L, GeoFormat.VALLEY, gridSize = CLASSIC_GRID_SIZE), WorldStartType.FIRST_VILLAGE)
                base.copy(
                    storyId = "tariff_revolt", era = 3, treasury = 18, coinsEmitted = 18 + base.households.sumOf { it.coins },
                    craftTaxRate = 35, marketTariffRate = 25, trust = 38, protestActive = true,
                    residents = base.residents.map { it.copy(mood = 40) },
                    chronicle = base.chronicle + ChronicleEntry(2, 1, Season.WATERS, 3, "fiscal", "Revolta na praça! O imposto de 35% derrubou a confiança para 38. Recupere Confiança ≥ 70.", "Unrest in plaza! The 35% tax sank trust to 38. Restore Trust ≥ 70.", base.plazaX, base.plazaY)
                )
            }
            "copper_star" -> {
                val base = createNewWorld("Planalto Estrelado", "Figueira", GameMode.STORY, TerrainGenParams(422L, GeoFormat.PLATEAU, mineralRichness = 0.85f, gridSize = CLASSIC_GRID_SIZE), WorldStartType.CONTESTED_BASIN)
                val oreMut = base.oreRichness.copyOf()
                val tx0 = (base.plazaX + 6).coerceIn(3, base.gridSize - 4)
                val ty0 = (base.plazaY + 4).coerceIn(3, base.gridSize - 4)
                for (dy in -2..2) for (dx in -2..2) oreMut[base.idx(tx0 + dx, ty0 + dy)] = 3
                base.copy(
                    storyId = "copper_star", era = 3, stone = 24, wood = 36, metal = 6, treasury = 50,
                    coinsEmitted = 50 + base.households.sumOf { it.coins }, oreRichness = oreMut,
                    chronicle = base.chronicle + ChronicleEntry(2, 1, Season.WATERS, 3, "world", "Um meteorito de cobre caiu na serra! Construa uma Mina e Forja e alcance a Era 4.", "A copper meteorite struck! Build a Mine & Forge and reach Era 4.", tx0, ty0)
                )
            }
            else -> createFirstFloodF01()
        }
    }

    fun createFirstFloodF01(): WorldSnapshot {
        val terrain = TerrainGenerator.generateCanonicalF01()
        val total = CLASSIC_GRID_SIZE * CLASSIC_GRID_SIZE
        val flood = IntArray(total)
        for (dy in -2..2) for (dx in -2..2) flood[(48 + dy) * CLASSIC_GRID_SIZE + (44 + dx)] = 6

        val px = 48
        val py = 44
        val households = listOf(
            Household(1, "Casa da Amendoeira", 46, 44, coins = 18, houseLevel = 2),
            Household(2, "Casa do Forno", 46, 45, coins = 12, houseLevel = 1),
            Household(3, "Casa do Junco", 46, 46, coins = 10, houseLevel = 1)
        )
        val residents = defaultFigueiraResidents(households)

        val structures = listOf(
            Structure(100, StructureType.PLAZA, px, py, 1, 1, builderName = "Figueira"),
            Structure(101, StructureType.GARDEN, 43, 41, 2, 2, builderName = "Nara Luz"),
            Structure(102, StructureType.GARDEN, 44, 48, 2, 2, damaged = true, builderName = "Caio Moura"),
            Structure(103, StructureType.WELL, 48, 41, 2, 2, builderName = "Figueira"),
            Structure(104, StructureType.GRANARY, 51, 44, 4, 4, builderName = "Eva Vale"),
            Structure(105, StructureType.HOUSE, 46, 44, 2, 2, level = 2, builderName = "Lia Moura"),
            Structure(106, StructureType.HOUSE, 46, 45, 2, 2, level = 1, builderName = "Caio Moura"),
            Structure(107, StructureType.HOUSE, 46, 46, 2, 2, level = 1, builderName = "Eva Vale"),
            Structure(108, StructureType.BRIDGE, 49, 50, 2, 2, builderName = "Lia Moura"),
            Structure(109, StructureType.BRIDGE, 49, 51, 2, 2, builderName = "Lia Moura"),
            Structure(110, StructureType.BRIDGE, 49, 52, 2, 2, builderName = "Lia Moura"),
            Structure(114, StructureType.DOCK, 51, 48, 4, 4, builderName = "Lia Moura")
        )

        return WorldSnapshot(
            worldId = "f01-${UUID.randomUUID().toString().take(4)}",
            worldName = "Vale da Amora",
            cityName = "Figueira",
            mode = GameMode.STORY,
            storyId = "first_flood",
            geoFormat = GeoFormat.VALLEY,
            seed = 4106L,
            day = 1,
            turnPhase = TurnPhase.DAWN,
            season = Season.WATERS,
            era = 2,
            paused = true,
            elevation = terrain.elevation,
            biomeIds = terrain.biomeIds,
            moisture = terrain.moisture,
            oreRichness = terrain.oreRichness,
            fireTimer = IntArray(total),
            floodTimer = flood,
            frostTimer = IntArray(total),
            faunaKind = terrain.faunaKind,
            foodFree = 12,
            foodReserve = 24,
            waterSupply = 24,
            wood = 18,
            stone = 10,
            herbs = 6,
            treasury = 20,
            coinsEmitted = 60,
            lastDailyFoodProduced = 8,
            lastDailyFoodConsumed = 12,
            laws = mapOf(MunicipalLaw.GRANARY_RESERVE.name to 0),
            plazaX = px,
            plazaY = py,
            households = households,
            residents = residents,
            structures = structures,
            firstFlood = FirstFloodState(active = true, decision = "pending", lowGardenFlooded = true),
            chronicle = listOf(
                ChronicleEntry(
                    id = 1, day = 1, season = Season.WATERS, era = 2, category = "world",
                    textPt = "Amanhecer do Dia 1: a cheia cobriu a horta baixa! Faltam 4 porções/dia. Decida sobre a reserva do celeiro.",
                    textEn = "Dawn of Day 1: the flood covered the low garden! 4 portions/day short. Decide the granary reserve policy.",
                    focusX = 44, focusY = 48
                )
            ),
            nextEntityId = 150
        )
    }

    fun defaultFigueiraResidents(households: List<Household>): List<Resident> {
        val h1 = households.getOrElse(0) { Household(1, "Casa da Amendoeira", 46, 44) }
        val h2 = households.getOrElse(1) { Household(2, "Casa do Forno", 46, 45) }
        val h3 = households.getOrElse(2) { Household(3, "Casa do Junco", 46, 46) }

        return listOf(
            Resident(1, "Lia Moura", "Barqueira", 32, h1.id, Vocation.BOATER, 46, intelligence = 74, trait1 = ResidentTrait.DEDICATED, trait2 = ResidentTrait.BRAVE, favorited = true, partnerId = 2, parentId = 4, outfitHex = 0xFF00685FL, activityCode = "work", carriedGood = "fish", statusPt = "Navegando e mapeando canais", statusEn = "Navigating & mapping channels", worldX = h1.homeX + 2f, worldY = h1.homeY + 1f, targetX = h1.homeX + 3f, targetY = h1.homeY + 2f),
            Resident(2, "Nara Luz", "", 34, h1.id, Vocation.GROWER, 40, intelligence = 64, trait1 = ResidentTrait.SUPPORTIVE, trait2 = ResidentTrait.PRUDENT, partnerId = 1, outfitHex = 0xFF3E7755L, activityCode = "work", carriedGood = "food", statusPt = "Cultivando a horta alta", statusEn = "Tending the high garden", worldX = h1.homeX - 1f, worldY = h1.homeY - 1f, targetX = h1.homeX - 2f, targetY = h1.homeY - 2f),
            Resident(3, "Ivo Luz", "", 8, h1.id, Vocation.NONE, 6, intelligence = 78, trait1 = ResidentTrait.CURIOUS, trait2 = ResidentTrait.SOCIABLE, parentId = 1, outfitHex = 0xFF9A6700L, activityCode = "study", carriedGood = "scroll", statusPt = "Observando estrelas e rios", statusEn = "Studying stars & rivers", worldX = h1.homeX + 1f, worldY = h1.homeY.toFloat(), targetX = h1.homeX + 2f, targetY = h1.homeY.toFloat()),
            Resident(4, "Dália Moura", "Anciã", 63, h1.id, Vocation.SCHOLAR, 124, intelligence = 91, inventionsCount = 1, trait1 = ResidentTrait.PRUDENT, trait2 = ResidentTrait.FRUGAL, outfitHex = 0xFF7B4B94L, activityCode = "invent", carriedGood = "scroll", statusPt = "Pesquisando técnicas fluviais", statusEn = "Researching river crafts", worldX = h1.homeX.toFloat(), worldY = h1.homeY.toFloat(), targetX = h1.homeX + 1f, targetY = h1.homeY.toFloat()),
            Resident(5, "Caio Moura", "", 29, h2.id, Vocation.GROWER, 32, intelligence = 68, trait1 = ResidentTrait.ARTISAN, trait2 = ResidentTrait.DEDICATED, partnerId = 6, parentId = 4, outfitHex = 0xFFB8583FL, activityCode = "work", carriedGood = "food", statusPt = "Irrigando a várzea", statusEn = "Irrigating the floodplain", worldX = h2.homeX - 1f, worldY = h2.homeY + 1f, targetX = h2.homeX - 2f, targetY = h2.homeY + 2f),
            Resident(6, "Bia Reis", "", 30, h2.id, Vocation.HEALER, 35, intelligence = 76, trait1 = ResidentTrait.SUPPORTIVE, trait2 = ResidentTrait.SOCIABLE, partnerId = 5, outfitHex = 0xFF205B7CL, activityCode = "heal", statusPt = "Preparando ervas medicinais", statusEn = "Brewing herbal remedies", worldX = h2.homeX.toFloat(), worldY = h2.homeY.toFloat(), targetX = h2.homeX + 1f, targetY = h2.homeY.toFloat()),
            Resident(7, "Rui Reis", "", 6, h2.id, Vocation.NONE, 2, intelligence = 58, trait1 = ResidentTrait.CURIOUS, trait2 = ResidentTrait.BRAVE, parentId = 5, outfitHex = 0xFF00685FL, activityCode = "social", statusPt = "Brincando junto ao poço", statusEn = "Playing by the well", worldX = h2.homeX + 1f, worldY = h2.homeY - 1f, targetX = h2.homeX + 2f, targetY = h2.homeY - 1f),
            Resident(8, "Tom Reis", "", 3, h2.id, Vocation.NONE, 0, intelligence = 52, trait1 = ResidentTrait.SOCIABLE, trait2 = ResidentTrait.CURIOUS, parentId = 5, outfitHex = 0xFFE7B84CL, activityCode = "social", statusPt = "Explorando o quintal", statusEn = "Exploring courtyard", worldX = h2.homeX.toFloat(), worldY = h2.homeY.toFloat(), targetX = h2.homeX.toFloat(), targetY = h2.homeY.toFloat()),
            Resident(9, "Eva Vale", "Guardiã", 45, h3.id, Vocation.MERCHANT, 68, intelligence = 72, trait1 = ResidentTrait.PRUDENT, trait2 = ResidentTrait.AMBITIOUS, parentId = 12, outfitHex = 0xFF9A6700L, activityCode = "craft", carriedGood = "food", statusPt = "Balanceando trocas no mercado", statusEn = "Balancing market trade", worldX = h3.homeX + 3f, worldY = h3.homeY - 1f, targetX = h3.homeX + 4f, targetY = h3.homeY - 2f),
            Resident(10, "Sol Vale", "", 19, h3.id, Vocation.BUILDER, 22, intelligence = 82, trait1 = ResidentTrait.REBEL, trait2 = ResidentTrait.ARTISAN, parentId = 9, outfitHex = 0xFFB8583FL, activityCode = "build", carriedGood = "wood", statusPt = "Projetando novas moradias", statusEn = "Designing new homes", worldX = h3.homeX + 1f, worldY = h3.homeY.toFloat(), targetX = h3.homeX + 2f, targetY = h3.homeY + 1f),
            Resident(11, "Noa Vale", "", 13, h3.id, Vocation.BUILDER, 10, intelligence = 66, trait1 = ResidentTrait.CURIOUS, trait2 = ResidentTrait.DEDICATED, parentId = 9, outfitHex = 0xFF3E7755L, activityCode = "study", carriedGood = "wood", statusPt = "Aprendendo arquitetura", statusEn = "Learning carpentry", worldX = h3.homeX.toFloat(), worldY = h3.homeY + 1f, targetX = h3.homeX + 1f, targetY = h3.homeY.toFloat()),
            Resident(12, "Gil Vale", "Ancião", 70, h3.id, Vocation.FISHER, 130, intelligence = 69, trait1 = ResidentTrait.FRUGAL, trait2 = ResidentTrait.SUPPORTIVE, outfitHex = 0xFF205B7CL, activityCode = "work", carriedGood = "fish", statusPt = "Tecendo redes na margem", statusEn = "Mending nets on shore", worldX = h3.homeX + 2f, worldY = h3.homeY + 1f, targetX = h3.homeX + 3f, targetY = h3.homeY + 1f)
        )
    }

    fun randomResident(id: Int, household: Household, rng: DeterministicRng): Resident {
        val fn = FIRST_NAMES[rng.nextInt(FIRST_NAMES.size)]
        val ln = LAST_NAMES[rng.nextInt(LAST_NAMES.size)]
        val age = rng.nextInt(18, 46)
        val vocs = Vocation.entries.filter { it != Vocation.NONE }
        val traits = ResidentTrait.entries
        val t1 = traits[rng.nextInt(traits.size)]
        val t2 = traits[rng.nextInt(traits.size)]
        val baseInt = 42 + rng.nextInt(0, 38) +
            (if (t1 == ResidentTrait.CURIOUS || t1 == ResidentTrait.ARTISAN || t2 == ResidentTrait.CURIOUS) 15 else 0)
        return Resident(
            id = id, name = "$fn $ln", age = age, householdId = household.id,
            vocation = vocs[rng.nextInt(vocs.size)], masteryXp = rng.nextInt(0, 40),
            intelligence = baseInt.coerceIn(30, 96),
            trait1 = t1, trait2 = t2,
            outfitHex = OUTFITS[rng.nextInt(OUTFITS.size)],
            activityCode = "work",
            worldX = household.homeX.toFloat(), worldY = household.homeY.toFloat(),
            targetX = household.homeX.toFloat() + rng.nextInt(-3, 3), targetY = household.homeY.toFloat() + rng.nextInt(-3, 3)
        )
    }
}
