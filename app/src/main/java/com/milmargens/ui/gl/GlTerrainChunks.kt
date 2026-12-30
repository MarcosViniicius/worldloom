package com.milmargens.ui.gl

import android.opengl.GLES30
import com.milmargens.sim.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.*

private const val CHUNK_SIZE = 32
private const val MAX_CHUNKS_PER_SIDE = LARGE_GRID_SIZE / CHUNK_SIZE

internal const val WATER_LEVEL_Y = 0.72f

/**
 * Exact smoothed height function shared by terrain VBOs, 3D raycaster, and Compose nameplates.
 * Uses the exact same 5-point kernel as the terrain mesh so every building, tree, and villager
 * sits 100% flush on the rendered terrain with zero sinking or floating!
 */
internal fun smoothedCellHeight(world: WorldSnapshot, x: Int, z: Int): Float {
    val n = world.gridSize
    val cx = x.coerceIn(0, n - 1)
    val cz = z.coerceIn(0, n - 1)
    var sum = cellElevationHeight(world, cx, cz) * 2.4f
    var weight = 2.4f
    if (cx > 0) { sum += cellElevationHeight(world, cx - 1, cz); weight += 1f }
    if (cx < n - 1) { sum += cellElevationHeight(world, cx + 1, cz); weight += 1f }
    if (cz > 0) { sum += cellElevationHeight(world, cx, cz - 1); weight += 1f }
    if (cz < n - 1) { sum += cellElevationHeight(world, cx, cz + 1); weight += 1f }
    return sum / weight
}

internal fun sampleTerrainHeight(world: WorldSnapshot, wx: Float, wz: Float): Float {
    val fx = wx.coerceIn(0f, (world.gridSize - 1).toFloat())
    val fz = wz.coerceIn(0f, (world.gridSize - 1).toFloat())
    val x0 = floor(fx).toInt().coerceIn(0, world.gridSize - 1)
    val z0 = floor(fz).toInt().coerceIn(0, world.gridSize - 1)
    val x1 = (x0 + 1).coerceAtMost(world.gridSize - 1)
    val z1 = (z0 + 1).coerceAtMost(world.gridSize - 1)
    val tx = fx - x0
    val tz = fz - z0

    val h00 = smoothedCellHeight(world, x0, z0)
    val h10 = smoothedCellHeight(world, x1, z0)
    val h01 = smoothedCellHeight(world, x0, z1)
    val h11 = smoothedCellHeight(world, x1, z1)
    val hx0 = h00 + (h10 - h00) * tx
    val hx1 = h01 + (h11 - h01) * tx
    return hx0 + (hx1 - hx0) * tz
}

internal fun cellElevationHeight(world: WorldSnapshot, x: Int, z: Int): Float {
    val i = z * world.gridSize + x
    val e = world.elevation[i]
    val macro = sin(x * 0.21f) * cos(z * 0.19f) * 0.14f
    return when {
        e <= 0 -> -0.60f
        e == 1 -> 0.22f
        e == 2 -> 1.18f + macro * 0.45f
        e == 3 -> 2.18f + macro * 0.85f
        e == 4 -> 3.45f + macro * 1.15f
        else -> 4.95f + macro * 1.35f
    }
}

/** Streams changed 32-cell sectors while keeping shared edge vertices seamless. */
internal class GlTerrainManager {
    private class Chunk {
        var vbo = 0
        var ibo = 0
        var columns = 0
        var rows = 0
        var indexCount = 0
    }

    private val chunks = Array(MAX_CHUNKS_PER_SIDE * MAX_CHUNKS_PER_SIDE) { Chunk() }
    private val ids = IntArray(2)
    private val heights = FloatArray(LARGE_GRID_SIZE * LARGE_GRID_SIZE)
    private val shadowHeights = FloatArray(LARGE_GRID_SIZE * LARGE_GRID_SIZE)
    private val shadowBuffer = ByteBuffer.allocateDirect(LARGE_GRID_SIZE * LARGE_GRID_SIZE * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val population = IntArray(LARGE_GRID_SIZE * LARGE_GRID_SIZE)
    var shadowTexture: Int = 0
        private set
    private val terrainFloatBuf = ByteBuffer.allocateDirect((CHUNK_SIZE + 1) * (CHUNK_SIZE + 1) * 14 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val terrainIntBuf = ByteBuffer.allocateDirect(CHUNK_SIZE * CHUNK_SIZE * 6 * 4)
        .order(ByteOrder.nativeOrder()).asIntBuffer()
    private val rgbOut = FloatArray(3)
    private var gridSize = LARGE_GRID_SIZE
    private var builtWorld: WorldSnapshot? = null
    private var builtLens = DataLens.NORMAL
    private var builtBorderKey = 0
    private var economicAtlas: EconomicAtlas? = null

    private var waterVbo = 0
    private var waterIbo = 0
    private var waterIndexCount = 0
    private var waterFloatBuf: FloatBuffer? = null
    private var waterIntBuf: IntBuffer? = null

    fun resetForNewContext() {
        for (chunk in chunks) {
            chunk.vbo = 0
            chunk.ibo = 0
            chunk.indexCount = 0
        }
        waterVbo = 0
        waterIbo = 0
        waterIndexCount = 0
        shadowTexture = 0
        builtWorld = null
    }

    /**
     * Fast O(1) bilinear height lookup matching the exact rendered terrain mesh!
     */
    fun sampleSmoothedHeight(wx: Float, wz: Float): Float {
        val n = gridSize
        val fx = wx.coerceIn(0f, (n - 1).toFloat())
        val fz = wz.coerceIn(0f, (n - 1).toFloat())
        val x0 = fx.toInt().coerceIn(0, n - 1)
        val z0 = fz.toInt().coerceIn(0, n - 1)
        val x1 = (x0 + 1).coerceAtMost(n - 1)
        val z1 = (z0 + 1).coerceAtMost(n - 1)
        val tx = fx - x0
        val tz = fz - z0
        val h00 = heights[z0 * n + x0]
        val h10 = heights[z0 * n + x1]
        val h01 = heights[z1 * n + x0]
        val h11 = heights[z1 * n + x1]
        val hx0 = h00 + (h10 - h00) * tx
        val hx1 = h01 + (h11 - h01) * tx
        return hx0 + (hx1 - hx0) * tz
    }

    fun ensureUpToDate(world: WorldSnapshot, lens: DataLens) {
        val previous = builtWorld
        if (previous === world && builtLens == lens) return
        val n = world.gridSize
        val topologyChanged = previous == null || previous.worldId != world.worldId || gridSize != n
        val borderKey = world.neighbors.fold(world.playerTerritoryRadius * 31 + world.idx(world.plazaX, world.plazaY)) { acc, city ->
            acc * 31 + city.id + city.territoryRadius + city.x * 3 + city.y * 7 + city.profile.style.ordinal * 11
        }
        val newBorder = (lens == DataLens.BORDERS_ROUTES || lens == DataLens.WEALTH_TAX) && borderKey != builtBorderKey
        val updatedLensData = when (lens) {
            DataLens.WEALTH_TAX -> previous == null || previous.day != world.day || previous.turnPhase != world.turnPhase ||
                previous.households !== world.households
            DataLens.HAPPINESS -> previous?.trust != world.trust || previous?.turnPhase != world.turnPhase
            DataLens.SERVICES -> previous?.structures !== world.structures
            DataLens.POPULATION -> previous?.solarMillis?.div(SolarClock.MILLIS_PER_QUARTER) !=
                world.solarMillis / SolarClock.MILLIS_PER_QUARTER || previous?.day != world.day
            DataLens.CLIMATE -> previous?.weather != world.weather || previous?.ashUntilDay != world.ashUntilDay
            else -> false
        }
        val full = topologyChanged || previous?.season != world.season || lens != builtLens || newBorder || updatedLensData
        if (lens == DataLens.WEALTH_TAX && full) economicAtlas = EconomicAtlas(world)
        if (lens != DataLens.WEALTH_TAX && builtLens == DataLens.WEALTH_TAX) economicAtlas = null
        val heightChanged = topologyChanged || (previous?.elevation !== world.elevation &&
            !world.elevation.contentEquals(previous?.elevation))
        val mask = if (full) -1 else dirtyChunkMask(checkNotNull(previous), world)
        gridSize = n
        builtWorld = world
        builtLens = lens
        builtBorderKey = borderKey
        val shadowChanged = heightChanged || previous?.structures !== world.structures
        if (mask == 0) {
            if (shadowChanged) updateShadowTexture(world)
            return
        }

        if (heightChanged) {
            for (z in 0 until n) for (x in 0 until n) {
                val heightMask = chunkBit(x / CHUNK_SIZE, z / CHUNK_SIZE)
                if (mask and heightMask != 0) heights[world.idx(x, z)] = smoothedCellHeight(world, x, z)
            }
        }
        if (shadowChanged) updateShadowTexture(world)
        if (lens == DataLens.POPULATION) {
            population.fill(0)
            countPopulation(world, world.residents)
            for (city in world.neighbors) countPopulation(world, city.residents)
            for (band in world.nomads) countPopulation(world, band.residents)
        }

        val serviceCenters = if (lens == DataLens.SERVICES) {
            world.structures.filter {
                it.isComplete && it.type in setOf(StructureType.WELL, StructureType.CISTERN, StructureType.SCHOOL,
                    StructureType.CLINIC, StructureType.MARKET, StructureType.GUARD_POST)
            }.map { it.x to it.y }
        } else emptyList()
        val cityMood = if (lens == DataLens.HAPPINESS) ((world.trust + world.avgMood()) / 200f).coerceIn(0f, 1f) else 0f

        for (cz in 0 until MAX_CHUNKS_PER_SIDE) for (cx in 0 until MAX_CHUNKS_PER_SIDE) {
            val chunk = chunks[cz * MAX_CHUNKS_PER_SIDE + cx]
            val startX = cx * CHUNK_SIZE
            val startZ = cz * CHUNK_SIZE
            if (startX >= n - 1 || startZ >= n - 1) {
                chunk.indexCount = 0
            } else if (mask and chunkBit(cx, cz) != 0) {
                buildChunk(chunk, world, lens, serviceCenters, cityMood, startX, startZ)
            }
        }
        if (heightChanged) buildWaterMesh()
    }

    private fun dirtyChunkMask(previous: WorldSnapshot, world: WorldSnapshot): Int {
        if (previous.elevation === world.elevation && previous.biomeIds === world.biomeIds &&
            previous.moisture === world.moisture && previous.oreRichness === world.oreRichness &&
            previous.fireTimer === world.fireTimer && previous.floodTimer === world.floodTimer &&
            previous.frostTimer === world.frostTimer && previous.lava === world.lava &&
            previous.forestDensity === world.forestDensity && previous.airPollution === world.airPollution &&
            previous.waterPollution === world.waterPollution && previous.basalt === world.basalt &&
            previous.soilErosion === world.soilErosion) return 0

        var mask = 0
        val n = world.gridSize
        for (z in 0 until n) for (x in 0 until n) {
            val i = world.idx(x, z)
            val radius = if (previous.elevation[i] != world.elevation[i]) 2 else 0
            if (radius == 0 && previous.biomeIds[i] == world.biomeIds[i] && previous.moisture[i] == world.moisture[i] &&
                previous.oreRichness[i] == world.oreRichness[i] && (previous.fireTimer[i] > 0) == (world.fireTimer[i] > 0) &&
                (previous.floodTimer[i] > 0) == (world.floodTimer[i] > 0) &&
                (previous.frostTimer[i] > 0) == (world.frostTimer[i] > 0) &&
                previous.lava.getOrElse(i) { 0 } == world.lava.getOrElse(i) { 0 } &&
                previous.basalt.getOrElse(i) { 0 } == world.basalt.getOrElse(i) { 0 } &&
                (builtLens != DataLens.ECOLOGY || previous.forestDensity.getOrElse(i) { 0 } == world.forestDensity.getOrElse(i) { 0 } &&
                    previous.soilErosion.getOrElse(i) { 0 } == world.soilErosion.getOrElse(i) { 0 } &&
                    previous.airPollution.getOrElse(i) { 0 } == world.airPollution.getOrElse(i) { 0 } &&
                    previous.waterPollution.getOrElse(i) { 0 } == world.waterPollution.getOrElse(i) { 0 })) continue
            // Normals depend on adjacent smoothed heights. Edge vertices belong to both sectors.
            val left = (x - radius - 1).coerceAtLeast(0) / CHUNK_SIZE
            val top = (z - radius - 1).coerceAtLeast(0) / CHUNK_SIZE
            val right = (x + radius).coerceAtMost(n - 1) / CHUNK_SIZE
            val bottom = (z + radius).coerceAtMost(n - 1) / CHUNK_SIZE
            for (cz in top..bottom) for (cx in left..right) mask = mask or chunkBit(cx, cz)
        }
        return mask
    }

    private fun chunkBit(cx: Int, cz: Int): Int = 1 shl (cz * MAX_CHUNKS_PER_SIDE + cx)

    private fun ownerAt(world: WorldSnapshot, x: Int, z: Int): Int {
        if (world.elevation[world.idx(x, z)] < 2) return -1
        val dx = x - world.plazaX
        val dz = z - world.plazaY
        var bestDistance = Int.MAX_VALUE
        var owner = -1
        val primaryDistance = dx * dx + dz * dz
        if ((!world.isSpontaneous || world.residents.isNotEmpty()) && primaryDistance <= world.playerTerritoryRadius * world.playerTerritoryRadius) {
            bestDistance = primaryDistance
            owner = 0
        }
        for (city in world.neighbors) {
            val cx = x - city.x
            val cz = z - city.y
            val distance = cx * cx + cz * cz
            if (distance < bestDistance && distance <= city.territoryRadius * city.territoryRadius) {
                bestDistance = distance
                owner = city.id
            }
        }
        return owner
    }

    private fun countPopulation(world: WorldSnapshot, people: List<Resident>) {
        for (person in people) {
            if (!person.isAlive) continue
            val x = person.worldX.roundToInt()
            val y = person.worldY.roundToInt()
            for (dy in -4..4) for (dx in -4..4) {
                if (world.inBounds(x + dx, y + dy)) population[world.idx(x + dx, y + dy)] +=
                    (5 - abs(dx) - abs(dy)).coerceAtLeast(0)
            }
        }
    }

    private fun updateShadowTexture(world: WorldSnapshot) {
        val cells = gridSize * gridSize
        heights.copyInto(shadowHeights, endIndex = cells)
        for (building in world.structures) {
            if (!building.isComplete || !world.inBounds(building.x, building.y)) continue
            val rise = when (building.type) {
                StructureType.GARDEN, StructureType.ROAD -> 0f
                StructureType.HOUSE -> 1f + building.level * 0.46f
                StructureType.GUARD_POST, StructureType.PALISADE -> 3f
                else -> if (building.type.isMonument) 3.5f else 1.1f
            }
            shadowHeights[world.idx(building.x, building.y)] += rise
        }
        if (shadowTexture == 0) {
            GLES30.glGenTextures(1, ids, 0)
            shadowTexture = ids[0]
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowTexture)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        shadowBuffer.clear()
        shadowBuffer.put(shadowHeights, 0, cells).flip()
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R32F, gridSize, gridSize, 0,
            GLES30.GL_RED, GLES30.GL_FLOAT, shadowBuffer)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)
    }

    private fun buildChunk(
        chunk: Chunk,
        world: WorldSnapshot,
        lens: DataLens,
        serviceCenters: List<Pair<Int, Int>>,
        cityMood: Float,
        startX: Int,
        startZ: Int
    ) {
        val n = world.gridSize
        val endX = (startX + CHUNK_SIZE).coerceAtMost(n - 1)
        val endZ = (startZ + CHUNK_SIZE).coerceAtMost(n - 1)
        val columns = endX - startX + 1
        val rows = endZ - startZ + 1
        terrainFloatBuf.clear()
        for (z in startZ..endZ) {
            for (x in startX..endX) {
                val i = world.idx(x, z)
                val h = heights[i]

                val hL = heights[z * n + max(0, x - 1)]
                val hR = heights[z * n + min(n - 1, x + 1)]
                val hU = heights[max(0, z - 1) * n + x]
                val hD = heights[min(n - 1, z + 1) * n + x]
                var nx = hL - hR
                var ny = 2.0f
                var nz = hU - hD
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                nx /= nLen; ny /= nLen; nz /= nLen

                computeBiomePaletteRgb(world, x, z, rgbOut)

                val avgNeighborH = (hL + hR + hU + hD) * 0.25f
                val ao = (1f - (avgNeighborH - h).coerceIn(0f, 0.85f) * 0.30f).coerceIn(0.68f, 1f)

                val owner = if (lens == DataLens.BORDERS_ROUTES || lens == DataLens.WEALTH_TAX) ownerAt(world, x, z) else -1
                if (lens == DataLens.BORDERS_ROUTES && owner >= 0) {
                    val hex = if (owner == 0) world.profile.style.bannerHex
                        else world.neighbors.firstOrNull { it.id == owner }?.profile?.style?.bannerHex ?: 0xFFE69F00L
                    for (channel in 0..2) rgbOut[channel] = (hex shr ((2 - channel) * 8) and 0xFF) / 255f
                }
                val lensVal = computeLensScalar(world, lens, x, z, serviceCenters, cityMood, owner)
                val hazardCode = when {
                    world.lava.getOrElse(i) { 0 } > 0 -> 4f
                    world.fireTimer[i] > 0 -> 1f
                    world.floodTimer[i] > 0 -> 2f
                    world.frostTimer[i] > 0 -> 3f
                    else -> 0f
                }
                val oreFlag = if (world.oreRichness[i] > 0) 1f else 0f

                terrainFloatBuf.put(x.toFloat())
                terrainFloatBuf.put(h)
                terrainFloatBuf.put(z.toFloat())
                terrainFloatBuf.put(nx)
                terrainFloatBuf.put(ny)
                terrainFloatBuf.put(nz)
                terrainFloatBuf.put(rgbOut[0])
                terrainFloatBuf.put(rgbOut[1])
                terrainFloatBuf.put(rgbOut[2])
                terrainFloatBuf.put(ao)
                terrainFloatBuf.put(lensVal)
                terrainFloatBuf.put(hazardCode)
                terrainFloatBuf.put(oreFlag)
                val secondary = when (lens) {
                    DataLens.WEALTH_TAX -> economicAtlas?.shortageAt(owner, x, z) ?: 0f
                    DataLens.CLIMATE -> climateDetail(world, i, x, z)
                    else -> world.basalt.getOrElse(i) { 0 } / 100f
                }
                terrainFloatBuf.put(secondary)
            }
        }

        if (chunk.vbo == 0) {
            GLES30.glGenBuffers(2, ids, 0)
            chunk.vbo = ids[0]
            chunk.ibo = ids[1]
        }
        if (chunk.indexCount == 0 || chunk.columns != columns || chunk.rows != rows) {
            terrainIntBuf.clear()
            for (z in 0 until rows - 1) for (x in 0 until columns - 1) {
                val tl = z * columns + x
                val tr = tl + 1
                val bl = tl + columns
                val br = bl + 1
                terrainIntBuf.put(tl).put(bl).put(tr).put(tr).put(bl).put(br)
            }
            chunk.columns = columns
            chunk.rows = rows
            chunk.indexCount = terrainIntBuf.position()
            terrainIntBuf.flip()
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, chunk.ibo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, chunk.indexCount * 4, terrainIntBuf, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
        }
        terrainFloatBuf.flip()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, chunk.vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, terrainFloatBuf.remaining() * 4, terrainFloatBuf, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun climateDetail(world: WorldSnapshot, index: Int, x: Int, z: Int): Float {
        val front = world.weather
        val dx = x - front.x
        val dz = z - front.y
        if (dx * dx + dz * dz < front.radius * front.radius) {
            when (front.kind) {
                WeatherKind.RAIN, WeatherKind.STORM, WeatherKind.SNOW -> return 1f
                WeatherKind.DROUGHT -> return -1f
                else -> Unit
            }
        }
        return world.moisture[index] * 0.0035f
    }

    fun drawTerrain() {
        val stride = 14 * Float.SIZE_BYTES
        for (chunk in chunks) {
            if (chunk.indexCount == 0) continue
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, chunk.vbo)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, chunk.ibo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 6 * 4)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, stride, 10 * 4)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, chunk.indexCount, GLES30.GL_UNSIGNED_INT, 0)
        }
        for (attribute in 0..3) GLES30.glDisableVertexAttribArray(attribute)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun buildWaterMesh() {
        val grid = 36
        val minCoord = -20f
        val maxCoord = (gridSize + 19).toFloat()
        val span = maxCoord - minCoord
        val vertCount = (grid + 1) * (grid + 1) * 4
        val verts = FloatArray(vertCount)
        var vi = 0
        for (gz in 0..grid) {
            val wz = minCoord + (gz.toFloat() / grid) * span
            for (gx in 0..grid) {
                val wx = minCoord + (gx.toFloat() / grid) * span
                val depth = if (wx in 0f..(gridSize - 1).toFloat() && wz in 0f..(gridSize - 1).toFloat()) {
                    WATER_LEVEL_Y - sampleSmoothedHeight(wx, wz)
                } else {
                    1.65f
                }
                verts[vi++] = wx
                verts[vi++] = WATER_LEVEL_Y
                verts[vi++] = wz
                verts[vi++] = depth
            }
        }

        val firstInit = waterVbo == 0
        if (firstInit) {
            val ids = IntArray(2)
            GLES30.glGenBuffers(2, ids, 0)
            waterVbo = ids[0]
            waterIbo = ids[1]

            val totalIndices = grid * grid * 6
            val indices = IntArray(totalIndices)
            var ii = 0
            val stride = grid + 1
            for (gz in 0 until grid) {
                for (gx in 0 until grid) {
                    val tl = gz * stride + gx
                    val tr = tl + 1
                    val bl = tl + stride
                    val br = bl + 1
                    indices[ii++] = tl; indices[ii++] = bl; indices[ii++] = tr
                    indices[ii++] = tr; indices[ii++] = bl; indices[ii++] = br
                }
            }
            val iBuf = waterIntBuf?.takeIf { it.capacity() >= totalIndices } ?: ByteBuffer
                .allocateDirect(totalIndices * 4)
                .order(ByteOrder.nativeOrder())
                .asIntBuffer()
                .also { waterIntBuf = it }
            iBuf.clear()
            iBuf.put(indices)
            iBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, waterIbo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, totalIndices * 4, iBuf, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
            waterIndexCount = totalIndices
        }

        val fBuf = waterFloatBuf?.takeIf { it.capacity() >= verts.size } ?: ByteBuffer
            .allocateDirect(verts.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .also { waterFloatBuf = it }
        fBuf.clear()
        fBuf.put(verts)
        fBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, waterVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, fBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }
    fun drawWater() {
        if (waterIndexCount == 0 || waterVbo == 0) return
        val stride = 4 * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, waterVbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, waterIbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 3 * 4)

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, waterIndexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    /**
     * Clean smooth biome base palette (sand, cliff strata, snowcaps, and territory borders are all
     * computed razor-sharp per-pixel in TERRAIN_FRAG so there is zero blurry vertex smudging!).
     */
    private fun computeBiomePaletteRgb(w: WorldSnapshot, x: Int, z: Int, out: FloatArray) {
        val i = w.idx(x, z)
        val biome = Biome.fromId(w.biomeIds[i])

        var r: Float; var g: Float; var b: Float
        when (biome) {
            Biome.FLOODPLAIN -> { r = 0.36f; g = 0.66f; b = 0.30f }
            Biome.MEADOW -> { r = 0.48f; g = 0.72f; b = 0.32f }
            Biome.DENSE_FOREST -> { r = 0.24f; g = 0.52f; b = 0.28f }
            Biome.ORCHARD -> { r = 0.44f; g = 0.68f; b = 0.30f }
            Biome.ROCKY_HIGHLAND -> { r = 0.54f; g = 0.56f; b = 0.46f }
            Biome.MARSH -> { r = 0.30f; g = 0.54f; b = 0.40f }
            Biome.COAST_MANGROVE -> { r = 0.78f; g = 0.74f; b = 0.46f }
            Biome.ARID_STEPPE -> { r = 0.76f; g = 0.64f; b = 0.38f }
        }

        when (w.season) {
            Season.FLOWERS -> { g = min(1f, g + 0.04f); r = min(1f, r + 0.02f) }
            Season.SUN -> { r = min(1f, r + 0.04f); g = min(1f, g + 0.02f); b = max(0f, b - 0.02f) }
            Season.MIST -> { r = r * 0.90f + 0.07f; g = g * 0.92f + 0.08f; b = b * 0.95f + 0.11f }
            Season.WATERS -> { b = min(1f, b + 0.03f) }
        }

        out[0] = r.coerceIn(0f, 1f)
        out[1] = g.coerceIn(0f, 1f)
        out[2] = b.coerceIn(0f, 1f)
    }

    private fun computeLensScalar(
        w: WorldSnapshot,
        lens: DataLens,
        x: Int,
        z: Int,
        services: List<Pair<Int, Int>>,
        cityMood: Float,
        owner: Int
    ): Float {
        if (lens == DataLens.NORMAL) return 0f
        val i = w.idx(x, z)
        return when (lens) {
            DataLens.NORMAL -> 0f
            DataLens.WEALTH_TAX -> economicAtlas?.wealthAt(owner, x, z) ?: 0f
            DataLens.FOOD_WATER -> (w.moisture[i] / 100f).coerceIn(0f, 1f)
            DataLens.HAPPINESS -> cityMood
            DataLens.SERVICES -> {
                var best = 0f
                for ((sx, sz) in services) {
                    val d = hypot((x - sx).toFloat(), (z - sz).toFloat())
                    if (d < 12f) best = max(best, 1f - d / 12f)
                }
                best
            }
            DataLens.BORDERS_ROUTES -> if (owner >= 0) 0.85f else 0.12f
            DataLens.HAZARD_RISK -> when {
                w.fireTimer[i] > 0 -> 1f
                w.floodTimer[i] > 0 -> 0.88f
                w.elevation[i] == 2 -> 0.45f
                w.moisture[i] < 25 -> 0.72f
                else -> 0.12f
            }
            DataLens.POPULATION -> (population[i] / 55f).coerceIn(0f, 1f)
            DataLens.CLIMATE -> (RegionalClimate.baseline(w, i) + 10f) / 55f
            DataLens.ECOLOGY -> maxOf(EcosystemEngine.pollutionAt(w, i) * 0.01f,
                maxOf(EcosystemEngine.floodRisk(w, i), w.soilErosion.getOrElse(i) { 0 }) * 0.007f,
                0.38f - EcosystemEngine.treeCover(w, i) * 0.0038f,
                if (w.lava.getOrElse(i) { 0 } > 0 || w.fireTimer[i] > 0) 1f else 0f)
        }
    }
}
