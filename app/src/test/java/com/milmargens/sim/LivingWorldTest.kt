package com.milmargens.sim

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.*
import org.junit.Test

class LivingWorldTest {
    @Test
    fun newMapsAndCanonicalStoryHaveIndependentStrides() {
        val large = WorldFactory.createDefaultSandbox()
        val classic = sandbox(grid = CLASSIC_GRID_SIZE)
        val canonical = WorldFactory.createStory("first_flood")
        assertEquals(128 * 128 - 1, large.idx(127, 127))
        assertEquals(128 * 128, large.elevation.size)
        assertEquals(96 * 96 - 1, classic.idx(95, 95))
        assertEquals(6, canonical.floodTimer[canonical.idx(44, 48)])
        assertFalse(canonical.inBounds(96, 95))
        assertEquals("Lia Moura", canonical.residents.first().name)
        for (story in LaunchStoryCatalog.stories) {
            val world = WorldFactory.createStory(story.id)
            assertEquals(CLASSIC_GRID_SIZE, world.gridSize)
            assertEquals(story.id, world.storyId)
        }
    }

    @Test
    fun missingVersionFourFieldsDeserializeAsAClassicMapAtTheSavedTurn() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val current = sandbox(grid = CLASSIC_GRID_SIZE).copy(schemaVersion = 3, turnPhase = TurnPhase.DISTRIBUTION)
        val encoded = json.encodeToJsonElement(WorldSnapshot.serializer(), current) as JsonObject
        val legacy = JsonObject(encoded.filterKeys {
            it !in setOf("gridSize", "solarMillis", "forestDensity", "soilErosion", "volcanoSites", "profile")
        })
        val decoded = json.decodeFromJsonElement(WorldSnapshot.serializer(), legacy)
        assertEquals(CLASSIC_GRID_SIZE, decoded.gridSize)
        assertEquals(12 * 60, SolarClock.minuteOfDay(decoded))
        assertArrayEquals(current.elevation, decoded.elevation)
        assertTrue(decoded.volcanoSites.isEmpty())
        assertTrue(decoded.soilErosion.isEmpty())
    }

    @Test
    fun clockCrossesFourCheckpointsWithTheSameSimulationAtAnyCadence() {
        val initial = sandbox(grid = CLASSIC_GRID_SIZE)
        val full = SolarClock.advance(initial, SolarClock.MILLIS_PER_DAY.toLong(), 0).snapshot
        var fragmented = initial
        repeat(125) {
            fragmented = SolarClock.advance(fragmented, (7200).toLong(), 0).snapshot
        }
        assertEquals(2, full.day)
        assertEquals(0, full.solarMillis)
        assertEquals(TurnPhase.DAWN, full.turnPhase)
        assertEquals(full.residents, fragmented.residents)
        assertEquals(full.neighbors, fragmented.neighbors)
        assertEquals(full.faunaGroups, fragmented.faunaGroups)
        assertArrayEquals(full.moisture, fragmented.moisture)
        assertEquals(full.treasury, fragmented.treasury)
        assertEquals(full.caravans, fragmented.caravans)
        val paused = initial.copy(paused = true)
        assertSame(paused, SolarClock.advance(paused, 900_000, 0).snapshot)
        assertTrue(SolarClock.advance(paused, 900_000, 0, manual = true).snapshot.paused)
    }

    @Test
    fun nomadsFoundCitiesAndTakingControlPreservesBothCommunities() {
        var world = sandbox(start = WorldStartType.SPONTANEOUS)
        assertTrue(world.isObserving)
        assertTrue(world.structures.isEmpty())
        assertTrue(world.nomads.size >= 6)
        repeat(7) { world = SolarClock.advance(world, 900_000, 0).snapshot }
        assertTrue(world.neighbors.size >= 2)
        val first = world.neighbors.first()
        val second = world.neighbors.last()
        val capital = CivilizationEngine.takeControl(world, first.id)
        assertFalse(capital.isObserving)
        assertEquals(first.name, capital.cityName)
        assertEquals(first.residents, capital.residents)
        assertTrue(capital.structures.any { it.ownerCityId == 0 && it.type == StructureType.PLAZA })
        val switched = CivilizationEngine.takeControl(capital, second.id)
        assertEquals(second.name, switched.cityName)
        assertEquals(first.residents, switched.neighbors.first { it.name == first.name }.residents)
    }

    @Test
    fun closedLedgerPaysWagesAndConservesMoney() {
        val people = listOf(Resident(2, "Lia", age = 31, householdId = 1, vocation = Vocation.GROWER,
            workTicksToday = 24, personalCoins = 20, food = 39))
        val households = listOf(Household(1, "Casa", 44, 45, coins = 12))
        val profile = CivilizationProfile(firmsCash = 15)
        val result = EconomyEngine.settleLabor(2, 30, profile, people, households, 0)
        assertTrue(result.residents.single().dailyWage > 0)
        assertEquals(77, result.treasury + result.profile.firmsCash + result.residents.single().personalCoins + result.households.single().coins)
        assertEquals(0f, EconomyEngine.gini(listOf(10, 10, 10)), 0.001f)
        assertEquals(0.5f, EconomyEngine.gini(listOf(0, 20)), 0.001f)
    }

    @Test
    fun economicAtlasSeparatesHouseholdAssetsFromSupplyShortages() {
        val base = sandbox()
        val homes = listOf(
            Household(201, "Casa do vale", 18, 18, coins = 2, houseLevel = 1, foodShortfallToday = 2),
            Household(202, "Casa do porto", 61, 18, coins = 60, houseLevel = 3, foodReceivedToday = 2)
        )
        val wealthyResident = Resident(301, "Lia", age = 31, householdId = 202, vocation = Vocation.GROWER,
            personalCoins = 40)
        val world = base.copy(households = homes, residents = listOf(wealthyResident),
            foodFree = 20, foodReserve = 0, wood = 30, metal = 20, tools = 10)
        val atlas = EconomicAtlas(world)
        assertTrue(atlas.wealthAt(0, 61, 18) > atlas.wealthAt(0, 18, 18))
        assertEquals(1f, atlas.shortageAt(0, 18, 18), 0.001f)
        assertEquals(0f, atlas.shortageAt(0, 61, 18), 0.001f)
        val inflation = EconomicAtlas(world.copy(profile = world.profile.copy(priceIndex = 2f)))
        assertTrue(inflation.wealthAt(0, 61, 18) < atlas.wealthAt(0, 61, 18))
    }

    @Test
    fun eruptionStartsLiveLavaAndAshAndCanCoolToFertileBasalt() {
        var world = sandbox().copy(weather = WeatherFront())
        val x = world.plazaX
        val y = world.plazaY
        world = WorldSimulation.applyPower(world, PowerTool.VOLCANIC_ERUPTION, x, y, 1, 0).snapshot
        assertTrue(world.volcanoSites.single().erupting)
        val i = world.idx(x, y)
        assertEquals(100, world.lava[i])
        assertTrue(world.ashUntilDay > world.day)
        repeat(12) { world = WorldSimulation.advanceTurn(world, 0).snapshot }
        assertTrue(world.basalt[i] > 0)
        assertTrue(world.elevation[i] >= 4)
    }

    @Test
    fun forestClearingRaisesDownstreamFloodRiskAndErodesSoil() {
        val base = sandbox()
        val n = base.gridSize
        val size = n * n
        val y = 52
        val start = 40
        val hill = base.idx(start, y)
        val lowland = base.idx(start + 3, y)
        val elevation = IntArray(size) { 5 }
        for (dx in 0..4) elevation[base.idx(start + dx, y)] = 5 - dx
        val moisture = IntArray(size)
        for (dx in 0..3) moisture[base.idx(start + dx, y)] = 64
        val forest = IntArray(size) { 96 }
        val storm = WeatherFront(WeatherKind.STORM, start + 2 - 7, y, 3)
        val basin = base.copy(elevation = elevation, moisture = moisture, forestDensity = forest,
            turnPhase = TurnPhase.DISTRIBUTION, weather = storm, structures = emptyList(), faunaGroups = emptyList())
        val cleared = basin.copy(forestDensity = forest.copyOf().also { canopy ->
            for (dx in 0..2) canopy[base.idx(start + dx, y)] = 0
        })

        val protected = EcosystemEngine.update(basin, 0).snapshot
        val eroded = EcosystemEngine.update(cleared, 0).snapshot
        assertEquals(0, protected.floodTimer[lowland])
        assertTrue(eroded.floodTimer[lowland] > 0)
        assertTrue(eroded.soilErosion[hill] > 0)
        val recoveredWeather = eroded.copy(moisture = cleared.moisture, floodTimer = cleared.floodTimer)
        assertTrue(CivilizationEngine.cropYield(recoveredWeather, start, y) < CivilizationEngine.cropYield(cleared, start, y))
        assertEquals(0, EcosystemEngine.update(cleared.copy(structures = listOf(
            Structure(9901, StructureType.LEVEE, start + 3, y)
        )), 0).snapshot.floodTimer[lowland])
    }

    @Test
    fun wildfireSpreadsFromThePreviousCheckpointAndRainQuenchesIt() {
        val base = sandbox()
        val size = base.gridSize * base.gridSize
        val x = 58
        val y = 32
        val fire = IntArray(size).also { it[base.idx(x, y)] = 3 }
        val dryWoods = base.copy(elevation = IntArray(size) { 2 }, moisture = IntArray(size),
            forestDensity = IntArray(size) { 95 }, fireTimer = fire, structures = emptyList(), faunaGroups = emptyList(),
            season = Season.SUN, turnPhase = TurnPhase.DISTRIBUTION, solarMillis = SolarClock.MILLIS_PER_DAY / 2,
            weather = WeatherFront(WeatherKind.DROUGHT, x - 7, y, 8))
        val burned = EcosystemEngine.update(dryWoods, 0).snapshot
        val downwind = base.idx(x + 1, y)
        assertTrue(burned.fireTimer[downwind] > 0)
        assertTrue(burned.forestDensity[downwind] < dryWoods.forestDensity[downwind])
        assertEquals(0, burned.fireTimer[base.idx(x + 2, y)])
        assertEquals(0, dryWoods.fireTimer[downwind])
        val soaked = EcosystemEngine.update(dryWoods.copy(weather = dryWoods.weather.copy(kind = WeatherKind.RAIN)), 0).snapshot
        assertEquals(0, soaked.fireTimer[base.idx(x, y)])
        assertEquals(0, soaked.fireTimer[downwind])
    }

    @Test
    fun reducedBiomassLowersActualResourceProduction() {
        val base = sandbox()
        val x = base.plazaX
        val y = base.plazaY
        val cells = base.gridSize * base.gridSize
        val camp = Structure(9901, StructureType.FOREST_CAMP, x, y)
        val fishery = Structure(9902, StructureType.FISHERY, x + 1, y)
        val corral = Structure(9903, StructureType.CORRAL, x + 2, y)
        val healthy = base.copy(elevation = IntArray(cells) { 2 }, forestDensity = IntArray(cells) { 90 },
            structures = listOf(camp, fishery, corral), turnPhase = TurnPhase.WORK, wood = 0, foodFree = 0,
            faunaGroups = listOf(
                FaunaGroup(9904, FaunaSpecies.FISH_SHOAL, 18, fishery.x.toFloat(), y.toFloat(), fishery.x, y),
                FaunaGroup(9905, FaunaSpecies.CATTLE, 10, corral.x.toFloat(), y.toFloat(), corral.x, y, ownerCityId = 0)
            ))
        val depleted = healthy.copy(forestDensity = IntArray(cells), faunaGroups = emptyList())
        val richOutput = WorldSimulation.advanceTurn(healthy, 0).snapshot
        val poorOutput = WorldSimulation.advanceTurn(depleted, 0).snapshot
        assertEquals(5, richOutput.wood)
        assertTrue(richOutput.foodFree > poorOutput.foodFree)
        assertEquals(0, poorOutput.wood)
        assertTrue(richOutput.forestDensity[base.idx(x, y)] < healthy.forestDensity[base.idx(x, y)])
    }

    @Test
    fun openingTheGranaryStillCompletesTheCanonicalFirstFlood() {
        val story = WorldFactory.createFirstFloodF01()
        val opened = WorldSimulation.decideFirstFlood(story, "open").snapshot
        val result = SolarClock.advance(opened, 6L * SolarClock.MILLIS_PER_DAY, 0)
        assertEquals(72, result.snapshot.firstFlood.totalDelivered)
        assertEquals(0, result.snapshot.firstFlood.totalShortfall)
        assertTrue(result.snapshot.paused)
        assertTrue(result.snapshot.storyCompleted)
        assertTrue("react_story_f01" in result.unlockedCodexIds)
    }

    @Test
    fun shipmentsReserveMoneyAndGoodsThenDeliverOnLandAndWater() {
        for (byWater in listOf(false, true)) {
            val base = sandbox()
            val y = 24
            val buyerX = 18
            val sellerX = 42
            val elevation = IntArray(base.gridSize * base.gridSize) { 2 }
            if (byWater) for (x in buyerX + 1 until sellerX) elevation[base.idx(x, y)] = 1
            val seller = base.neighbors.first().copy(x = sellerX, y = y, treasury = 20,
                profile = CivilizationProfile(stock = CityStock(food = 150, wood = 20, ore = 10, tools = 20)))
            val docks = if (byWater) listOf(
                Structure(9901, StructureType.DOCK, buyerX, y),
                Structure(9902, StructureType.DOCK, sellerX, y, ownerCityId = seller.id)
            ) else emptyList()
            val ready = base.copy(elevation = elevation, structures = docks, neighbors = listOf(seller), plazaX = buyerX, plazaY = y,
                treasury = 50, foodFree = 0, wood = 20, metal = 9, tools = 5)
            val dispatched = EconomyEngine.dispatch(ready)
            val shipment = dispatched.caravans.single()
            assertEquals(byWater, shipment.byWater)
            assertEquals(CargoGood.FOOD, shipment.cargo)
            assertEquals(seller.profile.stock.food - shipment.quantity, dispatched.neighbors.single().profile.stock.food)
            assertEquals(ready.treasury - shipment.payment, dispatched.treasury)
            var arrived = dispatched
            repeat(52) { arrived = EconomyEngine.transit(arrived) }
            assertTrue(arrived.caravans.isEmpty())
            assertEquals(shipment.quantity, arrived.foodFree)
            assertEquals(70, arrived.treasury + arrived.neighbors.single().treasury)
        }
    }

    @Test
    fun longHorizonArchipelagoAndSpontaneousWorldsSustainWagesPopulationAndTrade() {
        var archipelago = WorldFactory.createDefaultSandbox()
        val initialPop = archipelago.totalLivingPopulation() + archipelago.neighbors.sumOf { it.population }
        var totalTradeChronicles = 0
        var sawActiveCaravan = false
        repeat(75) {
            archipelago = SolarClock.advance(archipelago, SolarClock.MILLIS_PER_DAY.toLong(), 0).snapshot
            if (archipelago.caravans.isNotEmpty()) sawActiveCaravan = true
            totalTradeChronicles = maxOf(totalTradeChronicles, archipelago.chronicle.count { it.category == "trade" })
        }
        val day76Pop = archipelago.livingResidents().size + archipelago.neighbors.sumOf { city -> city.residents.count { it.isAlive } }
        assertTrue("Expected thriving population after Day 61 aging check, got $day76Pop vs initial $initialPop", day76Pop >= initialPop)
        assertTrue("Expected real maritime/land trade shipments across 128x128 archipelago", sawActiveCaravan || totalTradeChronicles > 0)
        assertTrue("Expected positive circulating wages in capital", archipelago.profile.averageWage > 0f)
        assertTrue("Expected positive circulating wages in neighbor cities", archipelago.neighbors.any { it.profile.averageWage > 0f })

        var spontaneous = sandbox(start = WorldStartType.SPONTANEOUS)
        var spontaneousTrade = false
        repeat(32) {
            spontaneous = SolarClock.advance(spontaneous, SolarClock.MILLIS_PER_DAY.toLong(), 0).snapshot
            if (spontaneous.caravans.isNotEmpty() || spontaneous.chronicle.any { it.category == "trade" }) {
                spontaneousTrade = true
            }
        }
        assertTrue("Expected multiple autonomous civilizations founded", spontaneous.neighbors.size >= 4)
        assertTrue("Expected autonomous cities to expand beyond initial buildings", spontaneous.structures.size >= 20)
        assertTrue("Expected autonomous civilizations to pay wages", spontaneous.neighbors.any { it.profile.averageWage > 0f })
        assertTrue("Expected autonomous civilizations to establish trade", spontaneousTrade || spontaneous.neighbors.any { it.treasury >= 15 })
    }

    private fun sandbox(grid: Int = LARGE_GRID_SIZE, start: WorldStartType = WorldStartType.CONTESTED_BASIN) =
        WorldFactory.createNewWorld("Teste", "Figueira", GameMode.FREE_SANDBOX,
            TerrainGenParams(seed = 4106, format = GeoFormat.VALLEY, gridSize = grid), start)
}
