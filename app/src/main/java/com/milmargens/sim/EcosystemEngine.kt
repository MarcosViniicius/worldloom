package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.roundToInt

internal object EcosystemEngine {
    fun populate(world: WorldSnapshot, volcanicChain: Boolean, density: Float): WorldSnapshot {
        val rng = DeterministicRng(world.seed xor 0x45c0_2026L)
        val groups = mutableListOf<FaunaGroup>()
        val volcanoes = mutableListOf<VolcanoSite>()
        val n = world.gridSize
        var id = world.nextEntityId
        val species = FaunaSpecies.entries
        for (attempt in 0 until (density.coerceIn(0f, 2f) * n * 1.5f).toInt()) {
            val x = rng.nextInt(3, n - 4)
            val y = rng.nextInt(3, n - 4)
            val i = world.idx(x, y)
            val type = if (world.elevation[i] <= 1) FaunaSpecies.FISH_SHOAL else species[rng.nextInt(species.size)]
            if (type.aquatic != (world.elevation[i] <= 1) || type == FaunaSpecies.CATTLE) continue
            if (groups.any { it.species == type && abs(it.x - x) + abs(it.y - y) < 12 }) continue
            val count = if (type.predator) rng.nextInt(2, 6) else rng.nextInt(8, 26)
            groups += FaunaGroup(id++, type, count, x.toFloat(), y.toFloat(), x, y)
        }
        if (volcanicChain) {
            val sites = world.elevation.indices.sortedByDescending { i ->
                world.elevation[i] * 100 + (i * 31L + world.seed).mod(37)
            }
            for (i in sites) {
                val x = i % n
                val y = i / n
                if (world.elevation[i] < 3 || x !in 7 until n - 7 || y !in 7 until n - 7) continue
                if (abs(x - world.plazaX) + abs(y - world.plazaY) < 15) continue
                if (volcanoes.any { abs(x - it.x) + abs(y - it.y) < 24 }) continue
                volcanoes += VolcanoSite(x, y, rng.nextInt(48, 91))
                if (volcanoes.size == 3) break
            }
        }
        return world.copy(
            forestDensity = IntArray(n * n) { i -> treeCover(world, i) },
            faunaGroups = groups,
            volcanoSites = volcanoes,
            nextEntityId = id
        )
    }

    fun treeCover(world: WorldSnapshot, i: Int): Int =
        if (world.forestDensity.isNotEmpty()) world.forestDensity[i] else when (Biome.fromId(world.biomeIds[i])) {
            Biome.DENSE_FOREST -> 86
            Biome.ORCHARD -> 62
            Biome.COAST_MANGROVE -> if (world.elevation[i] > 1) 30 else 0
            Biome.MEADOW, Biome.FLOODPLAIN -> 16
            else -> 6
        }

    fun floodRisk(world: WorldSnapshot, i: Int): Int {
        if (world.elevation[i] != 2) return 0
        return ((world.moisture[i] - 40) * 2 + (55 - treeCover(world, i)) / 2 +
            world.soilErosion.getOrElse(i) { 0 } / 4).coerceIn(0, 100)
    }

    fun pollutionAt(world: WorldSnapshot, i: Int): Int = maxOf(
        world.airPollution.getOrElse(i) { 0 }, world.waterPollution.getOrElse(i) { 0 }
    )

    fun timberYield(world: WorldSnapshot, x: Int, y: Int, capacity: Int): Int {
        var canopy = 0
        var tileCount = 0
        for (dy in -2..2) for (dx in -2..2) {
            if (!world.inBounds(x + dx, y + dy)) continue
            val i = world.idx(x + dx, y + dy)
            if (world.elevation[i] < 2) continue
            canopy += treeCover(world, i)
            tileCount++
        }
        val fullYield = (tileCount * 45).coerceAtLeast(1)
        return ((capacity * canopy + fullYield / 2) / fullYield).coerceAtMost(capacity)
    }

    fun fisheryYield(world: WorldSnapshot, x: Int, y: Int, capacity: Int): Int =
        (world.faunaGroups.sumOf {
            if (it.species.aquatic && abs(it.x - x) + abs(it.y - y) <= 6) it.count else 0
        } / 3).coerceAtMost(capacity)

    fun corralYield(world: WorldSnapshot, pen: Structure): Int =
        (world.faunaGroups.sumOf {
            if (it.species == FaunaSpecies.CATTLE && it.ownerCityId == pen.ownerCityId &&
                abs(it.x - pen.x) + abs(it.y - pen.y) <= 4) it.count else 0
        } / 2).coerceAtMost(5)

    fun update(world: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val n = world.gridSize
        val total = n * n
        val quarter = world.turnPhase.ordinal
        val rng = DeterministicRng(world.seed + world.day * 1999L + quarter * 167L)
        val fireRng = DeterministicRng(world.seed xor (world.day * 9973L + quarter * 191L))
        val freshAir = world.airPollution.isEmpty()
        val air = if (freshAir) IntArray(total) else IntArray(total) { world.airPollution[it] * 7 / 8 }
        val water = if (world.waterPollution.isEmpty()) IntArray(total) else IntArray(total) { world.waterPollution[it] * 15 / 16 }
        val forest = IntArray(total) { treeCover(world, it) }
        val builtTiles = world.structures.asSequence().filter {
            it.isComplete && it.type in clearedLandStructures
        }.mapTo(HashSet()) { world.idx(it.x, it.y) }
        val ash = world.day < world.ashUntilDay
        val front = weather(world, rng, ash)
        val moisture = world.moisture.copyOf()
        val elevation = world.elevation.copyOf()
        val fire = world.fireTimer.copyOf()
        val flood = world.floodTimer.copyOf()
        val frost = world.frostTimer.copyOf()
        val basalt = if (world.basalt.isEmpty()) IntArray(total) else world.basalt.copyOf()
        val erosion = if (world.soilErosion.isEmpty()) IntArray(total) else world.soilErosion.copyOf()
        val lava = if (world.lava.isEmpty()) IntArray(total) else IntArray(total) { (world.lava[it] - 24).coerceAtLeast(0) }
        val events = mutableListOf<VfxEvent>()
        val chronicles = mutableListOf<ChronicleEntry>()
        var nextId = world.nextEntityId
        var ashUntil = world.ashUntilDay

        for (structure in world.structures) {
            if (!structure.isComplete || !world.inBounds(structure.x, structure.y)) continue
            val i = world.idx(structure.x, structure.y)
            when (structure.type) {
                StructureType.FOREST_CAMP -> {
                    val harvestQuarter = if (structure.ownerCityId == 0) TurnPhase.DISTRIBUTION else TurnPhase.DAWN
                    if (structure.damaged || world.turnPhase != harvestQuarter) continue
                    val policy = if (structure.ownerCityId == 0) world.lawOption(MunicipalLaw.ENVIRONMENT) else {
                        world.neighbors.firstOrNull { it.id == structure.ownerCityId }?.profile?.laws?.get(MunicipalLaw.ENVIRONMENT.name) ?: 0
                    }
                    val clearing = when (policy) { 0 -> 12; 2 -> 4; else -> 8 }
                    for (y in (structure.y - 2).coerceAtLeast(0)..(structure.y + 2).coerceAtMost(n - 1)) {
                        for (x in (structure.x - 2).coerceAtLeast(0)..(structure.x + 2).coerceAtMost(n - 1)) {
                            val cell = world.idx(x, y)
                            forest[cell] = (forest[cell] - clearing).coerceAtLeast(0)
                        }
                    }
                }
                StructureType.MINE_FORGE, StructureType.WORKSHOP -> {
                    val emission = if (structure.type == StructureType.MINE_FORGE) 32 else 12
                    air[i] = (air[i] + emission).coerceAtMost(100)
                    water[i] = (water[i] + emission / 2).coerceAtMost(100)
                }
                StructureType.ROAD, StructureType.HOUSE, StructureType.PLAZA -> forest[i] = 0
                else -> Unit
            }
        }
        val volcanoes = world.volcanoSites.map { site ->
            val pressure = (site.pressure + rng.nextInt(0, if (site.erupting) 0 else 5)).coerceAtMost(100)
            if (site.erupting || pressure >= 100) {
                val i = world.idx(site.x, site.y)
                lava[i] = 100
                if (!site.erupting) {
                    ashUntil = maxOf(ashUntil, world.day + 14)
                    events += VfxEvent(nextId++, "lava", site.x.toFloat(), site.y.toFloat(), 8f, nowMs, 8000L)
                    chronicles += ChronicleEntry(nextId++, world.day, world.season, world.era, "ecology",
                        "Uma erupção lançou lava e cinzas. As colheitas vão esfriar.",
                        "An eruption released lava and ash. Croplands will cool.", site.x, site.y)
                    elevation[i] = maxOf(4, elevation[i] - 1)
                }
                val remaining = pressure - 28
                site.copy(pressure = remaining.coerceAtLeast(0), erupting = remaining > 0)
            } else site.copy(pressure = pressure)
        }
        val ashGrowing = ashUntil > world.ashUntilDay
        val runoff = WatershedEngine.rainfall(world, front, forest, erosion)
        val wetFront = front.kind == WeatherKind.RAIN || front.kind == WeatherKind.STORM
        val floodgate = runoff != null && world.structures.any { it.type == StructureType.MONUMENT_FLOODGATE && it.isComplete }
        val levees = if (runoff != null && !floodgate) {
            world.structures.filter { it.type == StructureType.LEVEE && it.isComplete }
        } else emptyList()
        val hourlyTemperature = RegionalClimate.hourlyOffset(world.timeOfDay)
        var floodFocus = -1
        var fireFocus = -1
        for (i in 0 until total) {
            val x = i % n
            val y = i / n
            if (world.airPollution.isNotEmpty() && world.airPollution[i] >= 8 && x + front.directionX in 0 until n) {
                val downwind = i + front.directionX
                air[downwind] = (air[downwind] + world.airPollution[i] / 6).coerceAtMost(100)
            }
            if (world.waterPollution.isNotEmpty() && world.waterPollution[i] >= 8) {
                val lower = WatershedEngine.downhillNeighbor(world, i, allowFlat = world.elevation[i] <= 2)
                if (lower != i) water[lower] = (water[lower] + world.waterPollution[i] / 3).coerceAtMost(100)
            }
            if (world.lava.isNotEmpty()) {
                if (world.lava[i] >= 48) {
                    val lower = WatershedEngine.downhillNeighbor(world, i, allowFlat = world.lava[i] >= 72)
                    if (lower != i && world.lava[lower] < world.lava[i] - 22) {
                        lava[lower] = maxOf(lava[lower], world.lava[i] - 34)
                    }
                }
            }
            val inside = insideFront(front, x, y)
            val temperature = RegionalClimate.baseline(world, i) + hourlyTemperature
            if (inside) when (front.kind) {
                WeatherKind.RAIN, WeatherKind.STORM -> {
                    moisture[i] = (moisture[i] + if (front.kind == WeatherKind.STORM) 10 else 4).coerceAtMost(100)
                    fire[i] = 0
                }
                WeatherKind.SNOW -> if (elevation[i] > 1 && temperature < 4) {
                    frost[i] = maxOf(2, frost[i])
                    fire[i] = 0
                }
                WeatherKind.DROUGHT -> moisture[i] = (moisture[i] - 8).coerceAtLeast(0)
                WeatherKind.CLEAR, WeatherKind.ASH -> Unit
            }
            if (runoff != null && elevation[i] == 2 && !floodgate && !world.firstFlood.active) {
                val risk = floodRisk(world, i) + runoff[i] / 2
                if (risk >= 75 && runoff[i] >= 25 && levees.none { abs(it.x - x) + abs(it.y - y) <= 1 }) {
                    if (world.floodTimer[i] == 0) floodFocus = i
                    flood[i] = maxOf(flood[i], if (risk >= 92) 3 else 2)
                    moisture[i] = (moisture[i] + runoff[i] / 12).coerceAtMost(100)
                    fire[i] = 0
                    erosion[i] = (erosion[i] + if (forest[i] < 40) 3 else 1).coerceAtMost(100)
                }
            }
            if (fire[i] == 0 && world.fireTimer[i] == 0 && (!inside || !wetFront) &&
                elevation[i] >= 2 && forest[i] >= 28 && moisture[i] < 52 && frost[i] == 0 && flood[i] == 0 &&
                i !in builtTiles &&
                catchesFire(world, front, x, y, forest[i], moisture[i], temperature, fireRng)) {
                fire[i] = 2
                fireFocus = i
            }
            if (lava[i] > 0 || fire[i] > 0) {
                forest[i] = (forest[i] - if (lava[i] > 0) 35 else 16).coerceAtLeast(0)
            } else if (elevation[i] in 2..4 && moisture[i] >= 48 && temperature in 4f..33f && frost[i] == 0 && air[i] < 55 &&
                forest[i] < 94 && (i + world.day + quarter) % 5 == 0 && i !in builtTiles) {
                val seedNearby = (x > 0 && treeCover(world, i - 1) > 40) || (x < n - 1 && treeCover(world, i + 1) > 40) ||
                    (y > 0 && treeCover(world, i - n) > 40) || (y < n - 1 && treeCover(world, i + n) > 40)
                if (forest[i] > 0 || seedNearby) {
                    forest[i]++
                    if (forest[i] >= 45 && erosion[i] > 0) erosion[i]--
                }
            }
        }
        if (world.lava.isNotEmpty()) for (i in 0 until total) {
            if (world.lava[i] > 0 && lava[i] == 0) {
                basalt[i] = 100
                erosion[i] = 0
                elevation[i] = (elevation[i] + 1).coerceIn(2, 5)
                moisture[i] = (moisture[i] + 10).coerceAtMost(100)
            }
        }
        if (floodFocus >= 0) {
            val x = floodFocus % n
            val y = floodFocus / n
            events += VfxEvent(nextId++, "flood", x.toFloat(), y.toFloat(), 4f, nowMs, 4000L)
            chronicles += ChronicleEntry(nextId++, world.day, world.season, world.era, "ecology",
                "A água das encostas inundou a várzea.", "Runoff from the hills flooded the lowlands.", x, y)
        }
        if (fireFocus >= 0) {
            val x = fireFocus % n
            val y = fireFocus / n
            events += VfxEvent(nextId++, "fire", x.toFloat(), y.toFloat(), 3f, nowMs, 4000L)
            chronicles += ChronicleEntry(nextId++, world.day, world.season, world.era, "ecology",
                "O fogo se espalhou pela mata seca.", "Fire spread through the dry woods.", x, y)
        }
        val groups = stepFauna(world, forest, fire, flood, lava, rng)
        for (corral in world.structures) {
            if (corral.type != StructureType.CORRAL || !corral.isComplete) continue
            if (groups.none { it.ownerCityId == corral.ownerCityId && abs(it.x - corral.x) + abs(it.y - corral.y) < 5 }) {
                groups += FaunaGroup(nextId++, FaunaSpecies.CATTLE, 9, corral.x.toFloat(), corral.y.toFloat(), corral.x, corral.y,
                    ownerCityId = corral.ownerCityId)
            }
        }
        val state = world.copy(
            weather = if (ashGrowing) WeatherFront(WeatherKind.ASH, n / 2, n / 2, n, front.directionX) else front,
            elevation = elevation.reuse(world.elevation), forestDensity = forest.reuse(world.forestDensity),
            soilErosion = if (world.soilErosion.isEmpty() && erosion.all { it == 0 }) world.soilErosion else erosion.reuse(world.soilErosion),
            moisture = moisture.reuse(world.moisture), fireTimer = fire.reuse(world.fireTimer),
            floodTimer = flood.reuse(world.floodTimer), frostTimer = frost.reuse(world.frostTimer),
            airPollution = air.reuse(world.airPollution), waterPollution = water.reuse(world.waterPollution),
            lava = lava.reuse(world.lava), basalt = basalt.reuse(world.basalt), volcanoSites = volcanoes,
            ashUntilDay = ashUntil, faunaGroups = groups, nextEntityId = nextId,
            chronicle = (chronicles + world.chronicle).take(80),
            terrainRevision = world.terrainRevision + if (!elevation.contentEquals(world.elevation) ||
                !forest.contentEquals(world.forestDensity) || !moisture.contentEquals(world.moisture) ||
                !flood.contentEquals(world.floodTimer) || !fire.contentEquals(world.fireTimer) ||
                !frost.contentEquals(world.frostTimer)) 1 else 0
        )
        val announcement = chronicles.firstOrNull()
        return SimulationStepResult(state, events, bannerPt = announcement?.textPt, bannerEn = announcement?.textEn,
            soundCue = when {
                ashGrowing -> "eruption"
                floodFocus >= 0 || fireFocus >= 0 -> "storm"
                else -> null
            })
    }

    private fun weather(world: WorldSnapshot, rng: DeterministicRng, ash: Boolean): WeatherFront {
        val n = world.gridSize
        val old = world.weather
        if (ash) return WeatherFront(WeatherKind.ASH, n / 2, n / 2, n, old.directionX)
        if (world.turnPhase != TurnPhase.DAWN && old.kind != WeatherKind.ASH) {
            return old.copy(x = (old.x + old.directionX * 7).coerceIn(0, n - 1))
        }
        val y = rng.nextInt(0, n - 1)
        val x = rng.nextInt(0, n - 1)
        val current = RegionalClimate.temperatureAt(world, x, y)
        val chance = rng.nextInt(100)
        val kind = when {
            current < 3 && chance < 65 -> WeatherKind.SNOW
            world.season == Season.WATERS && chance < 26 -> WeatherKind.STORM
            world.season == Season.WATERS && chance < 75 || chance < 17 -> WeatherKind.RAIN
            world.season == Season.SUN && chance < 60 -> WeatherKind.DROUGHT
            else -> WeatherKind.CLEAR
        }
        return WeatherFront(kind, x, y, n / 5, if (rng.nextInt(2) == 0) -1 else 1)
    }

    private fun catchesFire(world: WorldSnapshot, front: WeatherFront, x: Int, y: Int,
        fuel: Int, moisture: Int, temperature: Float, rng: DeterministicRng): Boolean {
        val wind = front.directionX
        val precipitation = front.kind == WeatherKind.RAIN || front.kind == WeatherKind.STORM || front.kind == WeatherKind.SNOW
        fun sourceAt(sx: Int, sy: Int): Boolean = world.inBounds(sx, sy) &&
            world.fireTimer[world.idx(sx, sy)] > 0 && !(precipitation && insideFront(front, sx, sy))
        val heat = when {
            sourceAt(x - wind, y) -> 32
            sourceAt(x + wind, y) || sourceAt(x, y - 1) || sourceAt(x, y + 1) -> 8
            else -> return false
        }
        return rng.nextInt(100) < fuel / 3 + (52 - moisture) + temperature.roundToInt() - 18 + heat
    }

    private fun insideFront(front: WeatherFront, x: Int, y: Int): Boolean =
        (x - front.x) * (x - front.x) + (y - front.y) * (y - front.y) <= front.radius * front.radius

    private fun stepFauna(world: WorldSnapshot, forest: IntArray, fire: IntArray, flood: IntArray,
        lava: IntArray, rng: DeterministicRng): MutableList<FaunaGroup> {
        val groups = world.faunaGroups.toMutableList()
        val hunters = world.residents.filter { it.isAlive && (it.action == AgentAction.FISH || it.action == AgentAction.HUNT) } +
            world.neighbors.flatMap { city -> city.residents.filter { it.isAlive && (it.action == AgentAction.FISH || it.action == AgentAction.HUNT) } }
        for (i in groups.indices) {
            val group = groups[i]
            if (group.count <= 0) continue
            val x = group.x.roundToInt()
            val y = group.y.roundToInt()
            val tile = world.idx(x, y)
            val threatened = lava[tile] > 0 || fire[tile] > 0 || flood[tile] > 2 || pollutionAt(world, tile) > 70
            var hunger = group.hunger + if (group.species.predator && world.turnPhase == TurnPhase.DAWN) 20 else 9
            var count = group.count
            var state = FaunaState.GRAZE
            val hunted = hunters.count { abs(group.x - it.worldX) + abs(group.y - it.worldY) < 4 &&
                (it.action == AgentAction.FISH) == group.species.aquatic }
            count -= hunted.coerceAtMost(count)
            if (threatened) {
                count--
                state = FaunaState.FLEE
            } else if (group.species.predator && hunger >= 45) {
                val prey = groups.indexOfFirst { other ->
                    !other.species.predator && (!other.species.aquatic || group.species == FaunaSpecies.EAGLE) &&
                        other.count > 0 && abs(other.x - x) + abs(other.y - y) <= 5
                }
                if (prey >= 0) {
                    val target = groups[prey]
                    groups[prey] = target.copy(count = (target.count - 2).coerceAtLeast(0), state = FaunaState.FLEE)
                    hunger -= 35
                    state = FaunaState.HUNT
                }
            } else if (group.species.aquatic || forest[tile] >= 8 || group.ownerCityId != null) {
                hunger -= 18
            }
            if (hunger > 88) count--
            val migrate = group.ownerCityId == null && (threatened || hunger >= 48 ||
                world.day % 15 in 0..2 && !group.species.predator)
            var tx = group.targetX
            var ty = group.targetY
            if (migrate && (threatened || x == tx && y == ty)) {
                val n = world.gridSize
                repeat(9) {
                    val candidateX = (x + rng.nextInt(-8, 8)).coerceIn(1, n - 2)
                    val candidateY = (y + rng.nextInt(-8, 8)).coerceIn(1, n - 2)
                    val target = world.idx(candidateX, candidateY)
                    if ((world.elevation[target] <= 1) == group.species.aquatic && lava[target] == 0 &&
                        (group.species.aquatic || group.species.predator || forest[target] >= 10)) {
                        tx = candidateX
                        ty = candidateY
                    }
                }
            }
            val nextX = x + (tx - x).coerceIn(-1, 1)
            val nextY = y + (ty - y).coerceIn(-1, 1)
            val moved = (world.elevation[world.idx(nextX, nextY)] <= 1) == group.species.aquatic &&
                (nextX != x || nextY != y)
            if (moved && state == FaunaState.GRAZE) state = FaunaState.MIGRATE
            if (hunger < 27 && count in 2..34 && world.turnPhase == TurnPhase.DAWN && world.day % 3 == i % 3) {
                count++
                state = FaunaState.REPRODUCE
            }
            groups[i] = group.copy(count = count.coerceAtLeast(0), x = if (moved) nextX.toFloat() else group.x,
                y = if (moved) nextY.toFloat() else group.y, targetX = if (moved) tx else x, targetY = if (moved) ty else y,
                hunger = hunger.coerceIn(0, 100), state = state)
        }
        groups.removeAll { it.count <= 0 }
        return groups
    }

    private fun IntArray.reuse(old: IntArray): IntArray = if (contentEquals(old)) old else this

    private val clearedLandStructures = setOf(StructureType.PLAZA, StructureType.HOUSE, StructureType.ROAD)
}
