package com.milmargens.sim

internal object WatershedEngine {
    fun rainfall(world: WorldSnapshot, front: WeatherFront, forest: IntArray, erosion: IntArray): IntArray? {
        val rain = when (front.kind) {
            WeatherKind.RAIN -> 22
            WeatherKind.STORM -> 36
            else -> return null
        }
        val size = world.gridSize
        val runoff = IntArray(size * size)
        val radiusSquared = front.radius * front.radius
        for (y in (front.y - front.radius).coerceAtLeast(0)..(front.y + front.radius).coerceAtMost(size - 1)) {
            for (x in (front.x - front.radius).coerceAtLeast(0)..(front.x + front.radius).coerceAtMost(size - 1)) {
                val dx = x - front.x
                val dy = y - front.y
                val i = world.idx(x, y)
                if (dx * dx + dy * dy > radiusSquared || world.elevation[i] < 2) continue
                val infiltration = forest[i]
                runoff[i] = rain * (30 + world.moisture[i] + (100 - infiltration) * 2) / 180
            }
        }

        // The descending pass carries water through the entire slope in this checkpoint.
        // Strictly decreasing elevation keeps the drainage acyclic.
        for (height in 5 downTo 2) {
            for (i in runoff.indices) {
                if (world.elevation[i] != height || runoff[i] == 0) continue
                val lower = downhillNeighbor(world, i, allowFlat = false)
                if (lower == i) continue
                val drop = height - world.elevation[lower]
                val amount = runoff[i]
                val loss = ((amount - 24).coerceIn(0, 140) * (100 - forest[i]) * drop / 1700).coerceAtMost(14)
                erosion[i] = (erosion[i] + loss).coerceAtMost(100)
                runoff[lower] += amount * 2 / 3
            }
        }
        return runoff
    }

    fun downhillNeighbor(world: WorldSnapshot, from: Int, allowFlat: Boolean): Int {
        val x = from % world.gridSize
        val y = from / world.gridSize
        var target = from
        var lowest = world.elevation[from] + if (allowFlat) 1 else 0
        for (direction in 0..3) {
            val side = (direction + x + y) % 4
            val dx = when (side) { 0 -> 1; 1 -> -1; else -> 0 }
            val dy = when (side) { 2 -> 1; 3 -> -1; else -> 0 }
            if (!world.inBounds(x + dx, y + dy)) continue
            val candidate = world.idx(x + dx, y + dy)
            if (world.elevation[candidate] < lowest) {
                lowest = world.elevation[candidate]
                target = candidate
            }
        }
        return target
    }
}
