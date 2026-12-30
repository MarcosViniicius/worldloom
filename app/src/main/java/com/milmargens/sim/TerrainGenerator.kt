package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class DeterministicRng(seed: Long) {
    private var state: Long = seed xor -0x61C8864680B583EBL

    fun nextLong(): Long {
        state += -0x61C8864680B583EBL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextFloat(): Float = ((nextLong() ushr 40).toInt() and 0xFFFFFF) / 16777216f
    fun nextInt(bound: Int): Int = if (bound <= 0) 0 else abs((nextLong() ushr 1) % bound).toInt()
    fun nextInt(min: Int, maxInclusive: Int): Int = min + nextInt(maxInclusive - min + 1)
}

data class TerrainGenParams(
    val seed: Long = 4106L,
    val format: GeoFormat = GeoFormat.ARCHIPELAGO,
    val waterCoverage: Float = 0.36f,
    val relief: Float = 0.55f,
    val climateMoisture: Float = 0.58f,
    val mineralRichness: Float = 0.60f,
    val gridSize: Int = LARGE_GRID_SIZE,
    val volcanicChain: Boolean = false,
    val faunaDensity: Float = 1f
)

data class GeneratedTerrain(
    val elevation: IntArray,
    val biomeIds: IntArray,
    val moisture: IntArray,
    val oreRichness: IntArray,
    val faunaKind: IntArray,
    val suggestedPlazaX: Int,
    val suggestedPlazaY: Int,
    val neighborSites: List<Pair<Int, Int>>
)

object TerrainGenerator {

    private fun hash2D(x: Int, y: Int, seed: Long): Float {
        var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return ((h and 0xFFFFL).toFloat() / 65535f)
    }

    private fun smoothNoise(fx: Float, fy: Float, seed: Long): Float {
        val x0 = kotlin.math.floor(fx).toInt()
        val y0 = kotlin.math.floor(fy).toInt()
        val tx = fx - x0
        val ty = fy - y0
        val u = tx * tx * (3f - 2f * tx)
        val v = ty * ty * (3f - 2f * ty)
        val a = hash2D(x0, y0, seed)
        val b = hash2D(x0 + 1, y0, seed)
        val c = hash2D(x0, y0 + 1, seed)
        val d = hash2D(x0 + 1, y0 + 1, seed)
        return (a * (1f - u) + b * u) * (1f - v) + (c * (1f - u) + d * u) * v
    }

    private fun fbm(x: Int, y: Int, seed: Long): Float {
        val n1 = smoothNoise(x * 0.055f, y * 0.055f, seed)
        val n2 = smoothNoise(x * 0.12f, y * 0.12f, seed + 101L) * 0.5f
        val n3 = smoothNoise(x * 0.26f, y * 0.26f, seed + 307L) * 0.25f
        return (n1 + n2 + n3) / 1.75f
    }

    fun generate(params: TerrainGenParams): GeneratedTerrain {
        val n = params.gridSize
        require(n == CLASSIC_GRID_SIZE || n == LARGE_GRID_SIZE)
        val total = n * n
        val elev = IntArray(total)
        val biomes = IntArray(total)
        val moist = IntArray(total)
        val ore = IntArray(total)
        val fauna = IntArray(total)
        val rng = DeterministicRng(params.seed)

        val phase = (params.seed % 1000L) * 0.01f
        val waterBias = (params.waterCoverage - 0.36f) * 0.42f

        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                val nx = x.toFloat() / n
                val ny = y.toFloat() / n
                val baseNoise = fbm(x, y, params.seed)
                val edgeDist = minOf(nx, 1f - nx, ny, 1f - ny)
                val oceanFrame = if (edgeDist < 0.08f) (0.08f - edgeDist) * 4.5f else 0f

                val hFloat = when (params.format) {
                    GeoFormat.VALLEY -> {
                        val riverCenter = n * 0.50f + sin(nx * 6.5f + phase) * 11f
                        val tribut = n * 0.28f + cos(ny * 5.2f + phase) * 9f
                        val d1 = abs(y - riverCenter)
                        val d2 = if (y < riverCenter) abs(x - tribut) else 99f
                        val dRiver = minOf(d1, d2)
                        val valleyWall = (d1 / (n * 0.45f)).coerceIn(0f, 1.3f)
                        val riverCut = when {
                            dRiver < 2.2f -> -0.62f
                            dRiver < 3.8f -> -0.26f
                            else -> 0f
                        }
                        0.32f + valleyWall * (0.40f + params.relief * 0.32f) + (baseNoise - 0.46f) * 0.44f + riverCut - waterBias - oceanFrame * 0.7f
                    }
                    GeoFormat.ARCHIPELAGO -> {
                        val c1 = 1f - hypot(nx - 0.30f, ny - 0.34f) * 2.55f
                        val c2 = 1f - hypot(nx - 0.70f, ny - 0.32f) * 2.75f
                        val c3 = 1f - hypot(nx - 0.52f, ny - 0.68f) * 2.55f
                        val c4 = 1f - hypot(nx - 0.22f, ny - 0.74f) * 3.1f
                        val c5 = 1f - hypot(nx - 0.80f, ny - 0.72f) * 3.1f
                        val island = maxOf(c1, c2, c3, c4, c5).coerceAtLeast(-0.45f)
                        0.28f + island * 0.62f + (baseNoise - 0.45f) * (0.46f + params.relief * 0.28f) - waterBias - oceanFrame
                    }
                    GeoFormat.PLATEAU -> {
                        val distCenter = hypot(nx - 0.5f, ny - 0.5f)
                        val gorge = abs((x - y * 0.9f) - 4f + sin(ny * 6f + phase) * 8f)
                        val gorgeCut = if (gorge < 2.8f) -0.58f else if (gorge < 4.5f) -0.22f else 0f
                        val terrace = if (distCenter < 0.34f) 0.66f else if (distCenter < 0.44f) 0.46f else 0.16f
                        terrace + (baseNoise - 0.48f) * (0.38f + params.relief * 0.32f) + gorgeCut - waterBias - oceanFrame
                    }
                    GeoFormat.DELTA -> {
                        val mainCh = abs(y - (n * 0.48f + sin(nx * 5.4f + phase) * 8f))
                        val b1 = abs(y - (n * 0.48f + (nx - 0.30f).coerceAtLeast(0f) * 34f + cos(nx * 7f) * 4f))
                        val b2 = abs(y - (n * 0.48f - (nx - 0.35f).coerceAtLeast(0f) * 32f))
                        val d = minOf(mainCh, b1, b2)
                        val cut = if (d < 2.1f) -0.58f else if (d < 3.5f) -0.24f else 0f
                        val coastFade = ((1f - nx) * 0.28f + 0.32f)
                        coastFade + (baseNoise - 0.46f) * 0.36f + cut - waterBias - oceanFrame * 0.8f
                    }
                }

                elev[i] = when {
                    hFloat < 0.14f -> 0
                    hFloat < 0.27f -> 1
                    hFloat < 0.54f -> 2
                    hFloat < 0.72f -> 3
                    hFloat < 0.86f -> 4
                    else -> 5
                }
            }
        }

        // Fast 2-pass distance-to-water moisture computation (O(N^2), instant on 96x96!)
        val waterDist = IntArray(total) { i -> if (elev[i] <= 1) 0 else 12 }
        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                if (x > 0) waterDist[i] = minOf(waterDist[i], waterDist[i - 1] + 1)
                if (y > 0) waterDist[i] = minOf(waterDist[i], waterDist[i - n] + 1)
            }
        }
        for (y in n - 1 downTo 0) {
            for (x in n - 1 downTo 0) {
                val i = y * n + x
                if (x < n - 1) waterDist[i] = minOf(waterDist[i], waterDist[i + 1] + 1)
                if (y < n - 1) waterDist[i] = minOf(waterDist[i], waterDist[i + n] + 1)
            }
        }

        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                val e = elev[i]
                val wd = waterDist[i]
                val noiseM = fbm(x + 31, y + 17, params.seed + 777L)
                val m = ((params.climateMoisture * 54f) +
                    (if (wd <= 2) 36f else if (wd <= 5) 20f else 0f) +
                    (noiseM - 0.5f) * 34f).toInt().coerceIn(8, 100)
                moist[i] = m

                val b = when {
                    e <= 1 -> Biome.COAST_MANGROVE
                    e >= 4 -> Biome.ROCKY_HIGHLAND
                    e == 2 && wd == 1 && noiseM < 0.48f -> Biome.COAST_MANGROVE // Golden beaches!
                    e == 2 && wd <= 3 && m >= 76 && noiseM > 0.56f -> Biome.MARSH
                    e == 2 && wd <= 4 && m >= 58 -> Biome.FLOODPLAIN
                    m < 32 -> Biome.ARID_STEPPE
                    e == 3 && m >= 56 && noiseM > 0.48f -> Biome.DENSE_FOREST
                    m >= 58 && noiseM > 0.62f -> Biome.ORCHARD
                    m >= 52 && noiseM < 0.40f -> Biome.DENSE_FOREST
                    else -> Biome.MEADOW
                }
                biomes[i] = b.id

                if (e >= 4 && rng.nextFloat() < (0.24f + params.mineralRichness * 0.40f)) {
                    ore[i] = rng.nextInt(1, 3)
                } else if (e == 3 && rng.nextFloat() < params.mineralRichness * 0.10f) {
                    ore[i] = 1
                }

                if (e == 1 && rng.nextFloat() < 0.05f) fauna[i] = 1
                else if ((b == Biome.ORCHARD || b == Biome.FLOODPLAIN) && rng.nextFloat() < 0.04f) fauna[i] = 2
            }
        }

        val plaza = findBestCitySite(n, elev, biomes, (n * 0.34f).toInt(), (n * 0.38f).toInt(), emptyList())
        val n1 = findBestCitySite(n, elev, biomes, (n * 0.68f).toInt(), (n * 0.34f).toInt(), listOf(plaza))
        val n2 = findBestCitySite(n, elev, biomes, (n * 0.52f).toInt(), (n * 0.70f).toInt(), listOf(plaza, n1))

        return GeneratedTerrain(
            elevation = elev,
            biomeIds = biomes,
            moisture = moist,
            oreRichness = ore,
            faunaKind = fauna,
            suggestedPlazaX = plaza.first,
            suggestedPlazaY = plaza.second,
            neighborSites = listOf(n1, n2)
        )
    }

    fun generateCanonicalF01(): GeneratedTerrain {
        val n = CLASSIC_GRID_SIZE
        val total = n * n
        val elev = IntArray(total) { 2 }
        val biomes = IntArray(total) { Biome.MEADOW.id }
        val moist = IntArray(total) { 64 }
        val ore = IntArray(total) { 0 }
        val fauna = IntArray(total) { 0 }

        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                val riverY = 52f + sin(x * 0.08f) * 3.5f
                val d = abs(y - riverY)
                when {
                    d < 2.2f -> {
                        elev[i] = 0; biomes[i] = Biome.COAST_MANGROVE.id; moist[i] = 100
                        if (x % 7 == 0) fauna[i] = 1
                    }
                    d < 3.6f -> {
                        elev[i] = 1; biomes[i] = Biome.COAST_MANGROVE.id; moist[i] = 95
                    }
                    d < 8.5f -> {
                        elev[i] = 2; biomes[i] = Biome.FLOODPLAIN.id; moist[i] = 84
                    }
                    y < 20 || y > 78 -> {
                        elev[i] = if (y < 12 || y > 84) 4 else 3
                        biomes[i] = if (elev[i] == 4) Biome.ROCKY_HIGHLAND.id else Biome.DENSE_FOREST.id
                        moist[i] = 58
                        if (elev[i] == 4 && (x + y) % 5 == 0) ore[i] = 2
                    }
                    (x < 24 || x > 72) && y in 20..78 -> {
                        elev[i] = 3
                        biomes[i] = if ((x + y) % 3 == 0) Biome.ORCHARD.id else Biome.DENSE_FOREST.id
                        moist[i] = 68
                    }
                    else -> {
                        elev[i] = 2; biomes[i] = Biome.MEADOW.id; moist[i] = 66
                    }
                }
            }
        }
        return GeneratedTerrain(
            elevation = elev,
            biomeIds = biomes,
            moisture = moist,
            oreRichness = ore,
            faunaKind = fauna,
            suggestedPlazaX = 48,
            suggestedPlazaY = 44,
            neighborSites = listOf(72 to 66, 22 to 68)
        )
    }

    private fun findBestCitySite(
        n: Int,
        elev: IntArray,
        biomes: IntArray,
        prefX: Int,
        prefY: Int,
        avoid: List<Pair<Int, Int>>
    ): Pair<Int, Int> {
        var bestX = prefX.coerceIn(10, n - 11)
        var bestY = prefY.coerceIn(10, n - 11)
        var bestScore = Int.MIN_VALUE

        for (y in 10 until n - 10 step 2) {
            for (x in 10 until n - 10 step 2) {
                val e = elev[y * n + x]
                if (e !in 2..3) continue
                if (avoid.any { hypot((x - it.first).toFloat(), (y - it.second).toFloat()) < 26f }) continue

                var landCount = 0
                var waterNear = false
                for (dy in -3..3) {
                    for (dx in -3..3) {
                        val ne = elev[(y + dy) * n + (x + dx)]
                        if (ne in 2..3) landCount++
                        if (ne <= 1) waterNear = true
                    }
                }
                val distPref = abs(x - prefX) + abs(y - prefY)
                val b = biomes[y * n + x]
                val fertileBonus = if (b == Biome.FLOODPLAIN.id || b == Biome.MEADOW.id) 20 else 0
                val score = landCount * 3 + (if (waterNear) 28 else 0) + fertileBonus - distPref
                if (score > bestScore) {
                    bestScore = score
                    bestX = x
                    bestY = y
                }
            }
        }
        return bestX to bestY
    }

    private fun hypot(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)
}
