package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.roundToInt

internal object EconomyEngine {
    data class Ledger(
        val treasury: Int,
        val profile: CivilizationProfile,
        val residents: List<Resident>,
        val households: List<Household>
    )

    fun gini(wealth: List<Int>): Float {
        if (wealth.isEmpty()) return 0f
        val sorted = wealth.sorted()
        val sum = sorted.sumOf { it.toDouble() }
        if (sum <= 0) return 0f
        val n = sorted.size
        val weighted = sorted.withIndex().sumOf { (i, value) -> (i + 1) * value.toDouble() }
        return ((2.0 * weighted / (n * sum)) - (n + 1.0) / n).toFloat().coerceIn(0f, 1f)
    }

    fun settleLabor(day: Int, cityCash: Int, profile: CivilizationProfile, residents: List<Resident>,
        households: List<Household>, guardPosts: Int): Ledger {
        val people = residents.count { it.isAlive }
        if (people == 0) return Ledger(cityCash, profile, residents, households)
        val contracts = (cityCash / 5).coerceAtMost(people * 2)
        var treasury = cityCash - contracts
        var firms = profile.firmsCash + contracts
        var food = profile.stock.food
        var newCrimes = 0
        var wages = 0
        val meals = HashMap<Int, Int>()
        val wallets = households.associate { it.id to it.coins }.toMutableMap()
        val paid = residents.map { person ->
            if (!person.isAlive) return@map person
            val adult = person.age >= 16 && person.vocation != Vocation.NONE
            val work = person.workTicksToday.coerceAtMost(30)
            val offered = if (adult && work > 0) 1 + work / 5 + (person.skills[person.vocation] ?: person.masteryXp) / 40 else 0
            val wage = offered.coerceAtMost(firms)
            val tax = (wage * profile.taxRate + 50) / 100
            firms -= wage
            treasury += tax
            wages += wage
            var coins = person.personalCoins + wage - tax
            if (food > 0 && person.food < 68) {
                val price = (profile.priceIndex * CargoGood.FOOD.price).roundToInt().coerceIn(1, 28)
                val household = wallets[person.householdId] ?: 0
                if (coins + household >= price) {
                    val privatePayment = minOf(coins, price)
                    coins -= privatePayment
                    wallets[person.householdId] = household - (price - privatePayment)
                    val tariff = price * profile.taxRate / 100
                    firms += price - tariff
                    treasury += tariff
                    food--
                    meals[person.id] = 26
                }
            } else if (adult) {
                val upkeep = (profile.priceIndex * 1.5f).roundToInt().coerceIn(1, 14)
                if (coins >= upkeep + 2) {
                    coins -= upkeep
                    val tariff = (upkeep * profile.taxRate + 50) / 100
                    firms += upkeep - tariff
                    treasury += tariff
                }
            }
            val crime = person.criminalRecord - person.settledOffenses
            if (crime > 0) {
                newCrimes += crime
                if (guardPosts > 0) {
                    val fine = minOf(coins, crime * 2)
                    coins -= fine
                    treasury += fine
                }
            }
            person.copy(personalCoins = coins, dailyWage = wage, workTicksToday = 0, settledOffenses = person.criminalRecord,
                food = (person.food + (meals[person.id] ?: 0)).coerceAtMost(100))
        }
        val updatedHomes = households.map { it.copy(coins = wallets.getValue(it.id)) }
        val householdWealth = HashMap<Int, Int>()
        for (person in paid) {
            if (person.isAlive) householdWealth[person.householdId] = (householdWealth[person.householdId] ?: 0) + person.personalCoins
        }
        val inequality = gini(updatedHomes.map { it.coins + (householdWealth[it.id] ?: 0) + it.houseLevel * 8 })
        val money = treasury + firms + paid.sumOf { it.personalCoins } + updatedHomes.sumOf { it.coins }
        val goods = food + profile.stock.wood * 2 + profile.stock.ore * 3 + profile.stock.tools * 4
        val targetPrice = ((money + people * 4f) / (goods + people * 3f)).coerceIn(0.35f, 8f)
        val price = profile.priceIndex * 0.70f + targetPrice * 0.30f
        val inflation = (price - profile.priceIndex) / profile.priceIndex.coerceAtLeast(0.10f)
        val crimeRate = profile.crimeRate * 0.55f + (newCrimes.toFloat() / people).coerceAtMost(1f) * 0.45f
        val deprivation = paid.count { it.isAlive && (it.food < 45 || it.health < 35) }.toFloat() / people
        val pressure = deprivation * 0.48f + inequality * 0.25f + inflation.coerceIn(0f, 1f) * 0.22f +
            profile.taxRate / 100f * 0.36f + crimeRate * 0.30f
        val unrest = (profile.unrest * 0.65f + pressure * 0.35f).coerceIn(0f, 1f)
        val rebellion = ((unrest - 0.25f) * 1.70f + inequality * 0.36f - guardPosts * 0.045f).coerceIn(0f, 1f)
        val average = wages.toFloat() / people
        val point = EconomicSample(day, price, inflation, inequality, average, people, treasury, newCrimes)
        return Ledger(treasury, profile.copy(
            stock = profile.stock.copy(food = food), firmsCash = firms, priceIndex = price, inflationRate = inflation,
            giniIndex = inequality, averageWage = average, crimeRate = crimeRate, unrest = unrest, rebellionRisk = rebellion,
            history = (profile.history + point).takeLast(60)
        ), paid, updatedHomes)
    }

    fun settleCapital(world: WorldSnapshot): WorldSnapshot {
        if (world.residents.isEmpty()) return world
        val guards = world.structures.count { it.ownerCityId == 0 && it.isComplete &&
            (it.type == StructureType.GUARD_POST || it.type == StructureType.PALISADE) }
        val capital = world.profile.copy(government = world.regime, taxRate = world.craftTaxRate,
            laws = world.laws, stock = CityStock(world.foodFree, world.wood, world.metal, world.tools))
        val ledger = settleLabor(world.day, world.treasury, capital, world.residents, world.households, guards)
        val leader = CivilizationEngine.chooseLeader(ledger.profile, ledger.residents, world.day)
        return world.copy(profile = ledger.profile.copy(leaderId = leader), treasury = ledger.treasury, residents = ledger.residents,
            households = ledger.households, foodFree = ledger.profile.stock.food,
            protestActive = world.protestActive || ledger.profile.unrest >= 0.66f)
    }

    private data class Town(
        val id: Int,
        val x: Int,
        val y: Int,
        var money: Int,
        var stock: CityStock,
        val profile: CivilizationProfile,
        val embargo: Boolean,
        val atWar: Boolean,
        val population: Int
    )

    fun dispatch(world: WorldSnapshot): WorldSnapshot {
        if (world.neighbors.isEmpty() || world.caravans.size >= 18) return world
        val towns = towns(world)
        val caravans = world.caravans.toMutableList()
        val docksByCity = world.structures.filter {
            (it.type == StructureType.DOCK || it.type == StructureType.CUSTOMS_FERRY) && it.isComplete
        }.groupBy { it.ownerCityId }
        var id = world.nextEntityId
        val ordered = towns.values.sortedBy { (it.id + world.day).mod(17) }
        var departures = 0
        for (buyer in ordered) {
            if (buyer.embargo || buyer.atWar || buyer.money < 4 || departures >= 3) continue
            val desiredGoods = buildList {
                if (buyer.stock.food < buyer.population * 2) add(CargoGood.FOOD)
                if (buyer.stock.wood < 12) add(CargoGood.WOOD)
                if (buyer.stock.ore < 5) add(CargoGood.ORE)
                if (buyer.stock.tools < 5) add(CargoGood.TOOLS)
            }
            if (desiredGoods.isEmpty()) continue
            var shippedForBuyer = false
            for (good in desiredGoods) {
                if (shippedForBuyer) break
                val candidates = ordered.asSequence().filter { it.id != buyer.id && !it.atWar && !it.embargo &&
                    (buyer.profile.diplomacy[it.id] ?: 0) >= -25 &&
                    it.stock.quantity(good) > surplusFloor(it, good) + 2 &&
                    caravans.none { shipment -> shipment.fromCityId == it.id && shipment.toCityId == buyer.id && shipment.cargo == good }
                }.sortedBy { abs(it.x - buyer.x) + abs(it.y - buyer.y) }.take(3)
                for (seller in candidates) {
                    val sellerDocks = docksByCity[seller.id].orEmpty()
                    val buyerDocks = docksByCity[buyer.id].orEmpty()
                    val sea = if (sellerDocks.isNotEmpty() && buyerDocks.isNotEmpty()) {
                        waterRoute(world, sellerDocks, buyerDocks)
                    } else emptyList()
                    val path = sea.ifEmpty { route(world, world.idx(seller.x, seller.y), world.idx(buyer.x, buyer.y), byWater = false) }
                    if (path.size < 2) continue
                    val price = (good.price * seller.profile.priceIndex).roundToInt().coerceIn(1, 24)
                    val quantity = minOf(10, buyer.money / price, seller.stock.quantity(good) - surplusFloor(seller, good))
                    if (quantity <= 0) continue
                    val payment = quantity * price
                    seller.stock = seller.stock.add(good, -quantity)
                    buyer.money -= payment
                    caravans += TradeCaravan(id++, seller.id, buyer.id, good, quantity, payment, sea.isNotEmpty(), path)
                    departures++
                    shippedForBuyer = true
                    break
                }
            }
        }
        return applyTowns(world, towns).copy(caravans = caravans, nextEntityId = id)
    }

    fun transit(world: WorldSnapshot): WorldSnapshot {
        if (world.caravans.isEmpty()) return world
        val towns = towns(world)
        val active = mutableListOf<TradeCaravan>()
        val chronicles = mutableListOf<ChronicleEntry>()
        var nextId = world.nextEntityId
        val minute = SolarClock.minuteOfDay(world)
        for (shipment in world.caravans) {
            val source = towns[shipment.fromCityId]
            val destination = towns[shipment.toCityId]
            if (shipment.route.isEmpty()) {
                destination?.money = (destination?.money ?: 0) + shipment.payment
                if (source != null) source.stock = source.stock.add(shipment.cargo, shipment.quantity)
                continue
            }
            val i = shipment.route[shipment.progress.toInt().coerceIn(shipment.route.indices)]
            val x = i % world.gridSize
            val y = i / world.gridSize
            val storm = world.weather.kind == WeatherKind.STORM && abs(world.weather.x - x) + abs(world.weather.y - y) < world.weather.radius
            val increment = if (shipment.byWater && storm) 0.15f else if (shipment.byWater) 1.65f else 1.15f
            val progress = (shipment.progress + increment).coerceAtMost(shipment.route.lastIndex.toFloat())
            val nextTile = shipment.route[progress.toInt()]
            val blocked = world.lava.getOrElse(nextTile) { 0 } > 0 || (shipment.byWater && world.elevation[nextTile] > 1)
            val raid = world.squads.any { it.isClashing && abs(it.x - x) + abs(it.y - y) < 4 }
            val danger = world.neighbors.any { city -> city.id != shipment.fromCityId && city.id != shipment.toCityId &&
                city.profile.crimeRate > 0.25f && abs(city.x - x) + abs(city.y - y) < 6
            }
            val seed = world.seed + world.day * 1013L + minute * 173L + shipment.id * 797L
            if (blocked || raid || danger && DeterministicRng(seed).nextInt(24) == 0) {
                destination?.money = (destination?.money ?: 0) + shipment.payment
                if (blocked && source != null) source.stock = source.stock.add(shipment.cargo, shipment.quantity)
                val pt = if (blocked) "Carga voltou ao depósito após o bloqueio da rota." else "Um carregamento foi saqueado na rota."
                val en = if (blocked) "Cargo returned to storage after its route was blocked." else "A shipment was raided along its route."
                chronicles += ChronicleEntry(nextId++, world.day, world.season, world.era, "trade", pt, en, x, y)
            } else if (progress < shipment.route.lastIndex) active += shipment.copy(progress = progress)
            else if (destination != null) {
                destination.stock = destination.stock.add(shipment.cargo, shipment.quantity)
                val duty = shipment.payment * destination.profile.taxRate.coerceIn(0, 35) / 100
                destination.money += duty
                if (source != null) source.money += shipment.payment - duty
                else destination.money += shipment.payment - duty
                chronicles += ChronicleEntry(nextId++, world.day, world.season, world.era, "trade",
                    "${shipment.quantity} × ${shipment.cargo.pt} chegaram ao depósito.", "${shipment.quantity} × ${shipment.cargo.en} reached the warehouse.", x, y)
            } else if (source != null) {
                source.stock = source.stock.add(shipment.cargo, shipment.quantity)
                source.money += shipment.payment
            }
        }
        return applyTowns(world, towns).copy(caravans = active, nextEntityId = nextId,
            chronicle = if (chronicles.isEmpty()) world.chronicle else (chronicles + world.chronicle).take(80))
    }

    private fun surplusFloor(town: Town, good: CargoGood): Int =
        if (good == CargoGood.FOOD) town.population * 2 else if (good == CargoGood.WOOD) 15 else 7

    private fun towns(world: WorldSnapshot): Map<Int, Town> = buildMap {
        if (world.residents.isNotEmpty()) put(0, Town(0, world.plazaX, world.plazaY, world.treasury,
            CityStock(world.foodFree, world.wood, world.metal, world.tools), world.profile, false, false, world.livingResidents().size))
        for (city in world.neighbors) put(city.id, Town(city.id, city.x, city.y, city.treasury, city.profile.stock,
            city.profile, city.isEmbargoed, city.hasDispute, city.population))
    }

    private fun applyTowns(world: WorldSnapshot, towns: Map<Int, Town>): WorldSnapshot {
        val primary = towns[0]
        return world.copy(
            neighbors = world.neighbors.map { city ->
                val town = towns.getValue(city.id)
                city.copy(treasury = town.money, profile = city.profile.copy(stock = town.stock))
            },
            treasury = primary?.money ?: world.treasury, foodFree = primary?.stock?.food ?: world.foodFree,
            wood = primary?.stock?.wood ?: world.wood, metal = primary?.stock?.ore ?: world.metal,
            tools = primary?.stock?.tools ?: world.tools
        )
    }

    private fun adjacentWaterTiles(world: WorldSnapshot, docks: List<Structure>): Set<Int> = buildSet {
        for (dock in docks) {
            for (dy in -1..1) for (dx in -1..1) {
                val x = dock.x + dx
                val y = dock.y + dy
                if (world.inBounds(x, y) && world.elevation[world.idx(x, y)] <= 1) add(world.idx(x, y))
            }
        }
    }

    private fun waterRoute(world: WorldSnapshot, sellerDocks: List<Structure>, buyerDocks: List<Structure>): List<Int> {
        val starts = adjacentWaterTiles(world, sellerDocks)
        val goals = adjacentWaterTiles(world, buyerDocks)
        if (starts.isEmpty() || goals.isEmpty()) return emptyList()
        val n = world.gridSize
        val visited = IntArray(n * n) { -1 }
        val queue = IntArray(n * n)
        var tail = 0
        var head = 0
        for (s in starts) {
            if (s in goals) return listOf(s, s)
            visited[s] = s
            queue[tail++] = s
        }
        var hit = -1
        while (head < tail && hit < 0) {
            val i = queue[head++]
            val x = i % n
            val y = i / n
            for (direction in 0..3) {
                val dx = when (direction) { 0 -> 1; 1 -> -1; else -> 0 }
                val dy = when (direction) { 2 -> 1; 3 -> -1; else -> 0 }
                if (!world.inBounds(x + dx, y + dy)) continue
                val next = world.idx(x + dx, y + dy)
                if (visited[next] >= 0 || world.elevation[next] > 1 || world.lava.getOrElse(next) { 0 } > 0) continue
                visited[next] = i
                if (next in goals) {
                    hit = next
                    break
                }
                queue[tail++] = next
            }
        }
        if (hit < 0) return emptyList()
        val path = mutableListOf(hit)
        var cursor = hit
        while (visited[cursor] != cursor) {
            cursor = visited[cursor]
            path += cursor
        }
        return path.asReversed().toList()
    }

    private fun route(world: WorldSnapshot, start: Int, end: Int, byWater: Boolean): List<Int> {
        val n = world.gridSize
        val visited = IntArray(n * n) { -1 }
        val queue = IntArray(n * n)
        val bridges = if (byWater) emptySet() else world.structures.filter { it.isComplete &&
            (it.type == StructureType.BRIDGE || it.type == StructureType.MONUMENT_BRIDGE) }.mapTo(HashSet()) { world.idx(it.x, it.y) }
        var tail = 0
        var head = 0
        queue[tail++] = start
        visited[start] = start
        while (head < tail && visited[end] < 0) {
            val i = queue[head++]
            val x = i % n
            val y = i / n
            for (direction in 0..3) {
                val dx = when (direction) { 0 -> 1; 1 -> -1; else -> 0 }
                val dy = when (direction) { 2 -> 1; 3 -> -1; else -> 0 }
                if (!world.inBounds(x + dx, y + dy)) continue
                val next = world.idx(x + dx, y + dy)
                val water = world.elevation[next] <= 1
                if (visited[next] >= 0 || world.lava.getOrElse(next) { 0 } > 0 ||
                    water != byWater && next !in bridges) continue
                visited[next] = i
                queue[tail++] = next
            }
        }
        if (visited[end] < 0) return emptyList()
        val path = mutableListOf(end)
        var cursor = end
        while (cursor != start) {
            cursor = visited[cursor]
            path += cursor
        }
        return path.asReversed().toList()
    }
}
