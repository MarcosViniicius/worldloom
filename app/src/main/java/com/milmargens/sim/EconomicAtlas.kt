package com.milmargens.sim

internal class EconomicAtlas(world: WorldSnapshot) {
    private class Districts(
        val assets: FloatArray,
        val shortage: FloatArray,
        val cityShortage: Float
    )

    private val width = (world.gridSize + DISTRICT_SIZE - 1) / DISTRICT_SIZE
    private val regions: Map<Int, Districts> = buildMap {
        put(0, collect(world, world.households, world.residents, world.profile.priceIndex,
            CityStock(world.foodFree + world.foodReserve, world.wood, world.metal, world.tools)))
        for (city in world.neighbors) {
            put(city.id, collect(world, city.households, city.residents, city.profile.priceIndex, city.profile.stock))
        }
    }

    fun wealthAt(cityId: Int, x: Int, y: Int): Float =
        regions[cityId]?.assets?.get(district(x, y)) ?: 0f

    fun shortageAt(cityId: Int, x: Int, y: Int): Float {
        val analysis = regions[cityId] ?: return 0f
        return maxOf(analysis.cityShortage, analysis.shortage[district(x, y)])
    }

    private fun district(x: Int, y: Int): Int = y / DISTRICT_SIZE * width + x / DISTRICT_SIZE

    private fun collect(
        world: WorldSnapshot, households: List<Household>, residents: List<Resident>,
        priceIndex: Float, stock: CityStock
    ): Districts {
        val assets = FloatArray(width * width)
        val shortage = FloatArray(assets.size)
        val housingCount = IntArray(assets.size)
        var population = 0
        val wallets = HashMap<Int, Int>()
        for (resident in residents) {
            if (!resident.isAlive) continue
            population++
            wallets[resident.householdId] = (wallets[resident.householdId] ?: 0) + resident.personalCoins
        }
        for (house in households) {
            if (!world.inBounds(house.homeX, house.homeY)) continue
            val i = district(house.homeX, house.homeY)
            val wealth = house.coins + (wallets[house.id] ?: 0) + house.houseLevel * 8
            housingCount[i]++
            assets[i] += wealth
            val rationDemand = house.foodReceivedToday + house.foodShortfallToday
            if (rationDemand > 0) shortage[i] += house.foodShortfallToday.toFloat() / rationDemand
        }
        for (i in assets.indices) {
            if (housingCount[i] == 0) continue
            val perHouse = assets[i] / housingCount[i] / priceIndex.coerceAtLeast(0.35f)
            assets[i] = (perHouse / (perHouse + 42f)).coerceIn(0f, 1f)
            shortage[i] /= housingCount[i]
        }
        if (population == 0) return Districts(assets, shortage, 0f)
        val foodReserve = (stock.food.toFloat() / population).coerceIn(0f, 1f)
        val inputs = minOf(stock.wood / 12f, stock.ore / 6f, stock.tools / 5f).coerceIn(0f, 1f)
        return Districts(assets, shortage, maxOf(1f - foodReserve, (1f - inputs) * 0.65f))
    }

    private companion object {
        const val DISTRICT_SIZE = 8
    }
}
