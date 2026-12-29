package com.milmargens.ui.gl

import android.opengl.GLES30
import com.milmargens.sim.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.*

internal const val WATER_LEVEL_Y = 0.72f

/**
 * Continuous height function shared by terrain meshes, instanced buildings/trees/citizens,
 * and the 3D raycaster so every object sits flush on sculpted hills, beaches, and cliffs.
 */
internal fun sampleTerrainHeight(world: WorldSnapshot, wx: Float, wz: Float): Float {
    val fx = wx.coerceIn(0f, (WORLD_SIZE - 1).toFloat())
    val fz = wz.coerceIn(0f, (WORLD_SIZE - 1).toFloat())
    val x0 = floor(fx).toInt().coerceIn(0, WORLD_SIZE - 1)
    val z0 = floor(fz).toInt().coerceIn(0, WORLD_SIZE - 1)
    val x1 = (x0 + 1).coerceAtMost(WORLD_SIZE - 1)
    val z1 = (z0 + 1).coerceAtMost(WORLD_SIZE - 1)
    val tx = fx - x0
    val tz = fz - z0

    val h00 = cellElevationHeight(world, x0, z0)
    val h10 = cellElevationHeight(world, x1, z0)
    val h01 = cellElevationHeight(world, x0, z1)
    val h11 = cellElevationHeight(world, x1, z1)
    val hx0 = h00 + (h10 - h00) * tx
    val hx1 = h01 + (h11 - h01) * tx
    return hx0 + (hx1 - hx0) * tz
}

internal fun cellElevationHeight(world: WorldSnapshot, x: Int, z: Int): Float {
    val i = z * WORLD_SIZE + x
    val e = world.elevation[i]
    val macro = sin(x * 0.21f) * cos(z * 0.19f) * 0.16f
    return when {
        e <= 0 -> -0.65f
        e == 1 -> 0.18f
        e == 2 -> 1.15f + macro * 0.5f
        e == 3 -> 2.35f + macro
        e == 4 -> 3.85f + macro * 1.4f
        else -> 5.60f + macro * 1.6f
    }
}

/**
 * Manages a single merged 3D Terrain VBO/IBO (1 draw call instead of 36!) +
 * a lightweight 32x32 continuous animated Ocean/River Water Mesh.
 * Rebuilds GPU buffers only on terrainRevision, season, lens, or border changes,
 * and cleans up all enabled vertex attribute arrays after each draw pass.
 */
internal class GlTerrainManager {
    private var terrainVbo = 0
    private var terrainIbo = 0
    private var terrainIndexCount = 0

    private var waterVbo = 0
    private var waterIbo = 0
    private var waterIndexCount = 0

    private var builtWorldId = ""
    private var builtTerrainRev = -1
    private var builtSeason = Season.WATERS
    private var builtLens = DataLens.NORMAL
    private var builtBorderKey = -1

    // Reusable buffers to avoid GC spikes during terraforming
    private var terrainFloatBuf: FloatBuffer? = null
    private var terrainIntBuf: IntBuffer? = null
    private var waterFloatBuf: FloatBuffer? = null
    private var waterIntBuf: IntBuffer? = null
    private val heights = FloatArray(WORLD_SIZE * WORLD_SIZE)
    private val ownerMap = IntArray(WORLD_SIZE * WORLD_SIZE)
    private val terrainFloats = FloatArray(WORLD_SIZE * WORLD_SIZE * 14)

    fun resetForNewContext() {
        // Old GL buffer handles belong to a destroyed context; clear without deleting
        terrainVbo = 0
        terrainIbo = 0
        terrainIndexCount = 0
        waterVbo = 0
        waterIbo = 0
        waterIndexCount = 0
        builtWorldId = ""
        builtTerrainRev = -1
        builtBorderKey = -1
    }

    fun ensureUpToDate(world: WorldSnapshot, lens: DataLens) {
        val borderKey = world.neighbors.fold(world.playerTerritoryRadius) { acc, n ->
            acc * 31 + n.id * 17 + n.territoryRadius + n.x * 3 + n.y * 7 + (if (n.hasDispute) 1 else 0)
        }
        val needsFull = terrainVbo == 0 ||
            world.worldId != builtWorldId ||
            world.terrainRevision != builtTerrainRev ||
            world.season != builtSeason ||
            lens != builtLens ||
            borderKey != builtBorderKey

        if (!needsFull) return

        builtWorldId = world.worldId
        builtTerrainRev = world.terrainRevision
        builtSeason = world.season
        builtLens = lens
        builtBorderKey = borderKey

        val n = WORLD_SIZE
        for (z in 0 until n) {
            for (x in 0 until n) {
                var sum = cellElevationHeight(world, x, z) * 2.2f
                var weight = 2.2f
                if (x > 0) { sum += cellElevationHeight(world, x - 1, z); weight += 1f }
                if (x < n - 1) { sum += cellElevationHeight(world, x + 1, z); weight += 1f }
                if (z > 0) { sum += cellElevationHeight(world, x, z - 1); weight += 1f }
                if (z < n - 1) { sum += cellElevationHeight(world, x, z + 1); weight += 1f }
                heights[z * n + x] = sum / weight
            }
        }

        // Precompute territory owner map
        ownerMap.fill(-1)
        val pR2 = (world.playerTerritoryRadius * world.playerTerritoryRadius).toFloat()
        for (z in 0 until n) {
            for (x in 0 until n) {
                val i = z * n + x
                if (world.elevation[i] < 2) continue
                val dpx = (x - world.plazaX).toFloat()
                val dpz = (z - world.plazaY).toFloat()
                var bestOwner = -1
                var bestScore = Float.MAX_VALUE
                val pd2 = dpx * dpx + dpz * dpz
                if (pd2 <= pR2) {
                    bestOwner = 0
                    bestScore = pd2
                }
                for (nb in world.neighbors) {
                    val dnx = (x - nb.x).toFloat()
                    val dnz = (z - nb.y).toFloat()
                    val nd2 = dnx * dnx + dnz * dnz
                    val nr2 = (nb.territoryRadius * nb.territoryRadius).toFloat()
                    if (nd2 <= nr2 && nd2 < bestScore) {
                        bestScore = nd2
                        bestOwner = nb.id
                    }
                }
                ownerMap[i] = bestOwner
            }
        }

        val serviceCenters = if (lens == DataLens.SERVICES) {
            world.structures
                .filter { it.isComplete && (it.type == StructureType.WELL || it.type == StructureType.CISTERN || it.type == StructureType.SCHOOL || it.type == StructureType.CLINIC || it.type == StructureType.MARKET || it.type == StructureType.GUARD_POST) }
                .map { it.x to it.y }
        } else emptyList()

        buildMergedTerrainMesh(world, lens, serviceCenters)
        buildWaterMesh()
    }

    private fun buildMergedTerrainMesh(
        world: WorldSnapshot,
        lens: DataLens,
        serviceCenters: List<Pair<Int, Int>>
    ) {
        val n = WORLD_SIZE
        val nbColors = HashMap<Int, Long>(world.neighbors.size)
        world.neighbors.forEach { nbColors[it.id] = it.bannerColorHex }
        val rgbOut = FloatArray(3)
        var fi = 0

        for (z in 0 until n) {
            for (x in 0 until n) {
                val i = z * n + x
                val h = heights[i]

                val hL = heights[z * n + max(0, x - 1)]
                val hR = heights[z * n + min(n - 1, x + 1)]
                val hU = heights[max(0, z - 1) * n + x]
                val hD = heights[min(n - 1, z + 1) * n + x]
                var nx = hL - hR
                var ny = 1.95f
                var nz = hU - hD
                val nLen = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-4f)
                nx /= nLen; ny /= nLen; nz /= nLen

                val slope = 1f - ny
                computeTileRgb(world, x, z, h, slope, nbColors, rgbOut)

                val avgNeighborH = (hL + hR + hU + hD) * 0.25f
                val ao = (1f - (avgNeighborH - h).coerceIn(0f, 0.85f) * 0.36f).coerceIn(0.64f, 1f)

                val lensVal = computeLensScalar(world, lens, x, z, ownerMap[i], serviceCenters)
                val hazardCode = when {
                    world.fireTimer[i] > 0 -> 1f
                    world.floodTimer[i] > 0 -> 2f
                    world.frostTimer[i] > 0 -> 3f
                    else -> 0f
                }

                terrainFloats[fi++] = x.toFloat()
                terrainFloats[fi++] = h
                terrainFloats[fi++] = z.toFloat()
                terrainFloats[fi++] = nx
                terrainFloats[fi++] = ny
                terrainFloats[fi++] = nz
                terrainFloats[fi++] = rgbOut[0]
                terrainFloats[fi++] = rgbOut[1]
                terrainFloats[fi++] = rgbOut[2]
                terrainFloats[fi++] = ao
                terrainFloats[fi++] = lensVal
                terrainFloats[fi++] = hazardCode
                terrainFloats[fi++] = x.toFloat()
                terrainFloats[fi++] = z.toFloat()
            }
        }

        val firstInit = terrainVbo == 0
        if (firstInit) {
            val ids = IntArray(2)
            GLES30.glGenBuffers(2, ids, 0)
            terrainVbo = ids[0]
            terrainIbo = ids[1]

            // Static index buffer uploaded ONCE per GL context!
            val totalIndices = (n - 1) * (n - 1) * 6
            val indices = IntArray(totalIndices)
            var ii = 0
            for (z in 0 until n - 1) {
                for (x in 0 until n - 1) {
                    val tl = z * n + x
                    val tr = tl + 1
                    val bl = tl + n
                    val br = bl + 1
                    indices[ii++] = tl; indices[ii++] = bl; indices[ii++] = tr
                    indices[ii++] = tr; indices[ii++] = bl; indices[ii++] = br
                }
            }
            val iBuf = terrainIntBuf?.takeIf { it.capacity() >= totalIndices } ?: ByteBuffer
                .allocateDirect(totalIndices * 4)
                .order(ByteOrder.nativeOrder())
                .asIntBuffer()
                .also { terrainIntBuf = it }
            iBuf.clear()
            iBuf.put(indices)
            iBuf.position(0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, terrainIbo)
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, totalIndices * 4, iBuf, GLES30.GL_STATIC_DRAW)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
            terrainIndexCount = totalIndices
        }

        val fBuf = terrainFloatBuf?.takeIf { it.capacity() >= terrainFloats.size } ?: ByteBuffer
            .allocateDirect(terrainFloats.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .also { terrainFloatBuf = it }
        fBuf.clear()
        fBuf.put(terrainFloats)
        fBuf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, terrainVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, terrainFloats.size * 4, fBuf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun buildWaterMesh() {
        // Lightweight 34x34 subdivided water surface extending smoothly to the planet horizon
        val grid = 34
        val minCoord = -18f
        val maxCoord = (WORLD_SIZE + 17).toFloat()
        val span = maxCoord - minCoord
        val vertCount = (grid + 1) * (grid + 1) * 4
        val verts = FloatArray(vertCount)
        var vi = 0
        for (gz in 0..grid) {
            val wz = minCoord + (gz.toFloat() / grid) * span
            for (gx in 0..grid) {
                val wx = minCoord + (gx.toFloat() / grid) * span
                val depth = if (wx in 0f..(WORLD_SIZE - 1).toFloat() && wz in 0f..(WORLD_SIZE - 1).toFloat()) {
                    val ix = wx.toInt().coerceIn(0, WORLD_SIZE - 1)
                    val iz = wz.toInt().coerceIn(0, WORLD_SIZE - 1)
                    WATER_LEVEL_Y - heights[iz * WORLD_SIZE + ix]
                } else {
                    1.6f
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

    fun drawTerrain() {
        if (terrainIndexCount == 0 || terrainVbo == 0) return
        val stride = 14 * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, terrainVbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, terrainIbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, stride, 6 * 4)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, stride, 10 * 4)

        GLES30.glDrawElements(GLES30.GL_TRIANGLES, terrainIndexCount, GLES30.GL_UNSIGNED_INT, 0)

        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glDisableVertexAttribArray(3)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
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

    private fun computeTileRgb(
        w: WorldSnapshot,
        x: Int,
        z: Int,
        h: Float,
        slope: Float,
        nbColors: HashMap<Int, Long>,
        out: FloatArray
    ) {
        val i = z * WORLD_SIZE + x
        val e = w.elevation[i]
        val biome = Biome.fromId(w.biomeIds[i])

        var r: Float; var g: Float; var b: Float
        if (h < WATER_LEVEL_Y + 0.08f) {
            r = 0.72f; g = 0.67f; b = 0.48f
        } else if (e >= 5 || h >= 4.75f) {
            r = 0.90f; g = 0.94f; b = 0.97f
        } else if (slope > 0.24f) {
            val strata = if ((h * 3f).toInt() % 2 == 0) 0.94f else 1.04f
            r = 0.56f * strata; g = 0.52f * strata; b = 0.46f * strata
        } else {
            when (biome) {
                Biome.FLOODPLAIN -> { r = 0.38f; g = 0.64f; b = 0.29f }
                Biome.MEADOW -> { r = 0.54f; g = 0.74f; b = 0.34f }
                Biome.DENSE_FOREST -> { r = 0.24f; g = 0.52f; b = 0.30f }
                Biome.ORCHARD -> { r = 0.45f; g = 0.69f; b = 0.31f }
                Biome.ROCKY_HIGHLAND -> { r = 0.62f; g = 0.59f; b = 0.52f }
                Biome.MARSH -> { r = 0.31f; g = 0.54f; b = 0.43f }
                Biome.COAST_MANGROVE -> { r = 0.86f; g = 0.78f; b = 0.54f }
                Biome.ARID_STEPPE -> { r = 0.79f; g = 0.63f; b = 0.38f }
            }

            when (w.season) {
                Season.FLOWERS -> { g = min(1f, g + 0.04f); r = min(1f, r + 0.02f) }
                Season.SUN -> { r = min(1f, r + 0.05f); g = min(1f, g + 0.02f); b = max(0f, b - 0.03f) }
                Season.MIST -> { r = r * 0.90f + 0.08f; g = g * 0.92f + 0.09f; b = b * 0.95f + 0.12f }
                Season.WATERS -> { b = min(1f, b + 0.03f) }
            }

            if (h < WATER_LEVEL_Y + 0.35f) {
                r = r * 0.45f + 0.88f * 0.55f
                g = g * 0.45f + 0.79f * 0.55f
                b = b * 0.45f + 0.56f * 0.55f
            }

            if (w.oreRichness[i] > 0) {
                r = r * 0.52f + 0.86f * 0.48f
                g = g * 0.52f + 0.50f * 0.48f
                b = b * 0.52f + 0.22f * 0.48f
            }
        }

        val owner = ownerMap[i]
        if (owner >= 0 && x > 0 && x < WORLD_SIZE - 1 && z > 0 && z < WORLD_SIZE - 1) {
            val isEdge = ownerMap[i - 1] != owner || ownerMap[i + 1] != owner ||
                ownerMap[i - WORLD_SIZE] != owner || ownerMap[i + WORLD_SIZE] != owner
            if (isEdge) {
                val hex = if (owner == 0) 0xFF14D9B5L else (nbColors[owner] ?: 0xFFD97706L)
                val br = ((hex shr 16) and 0xFF) / 255f
                val bg = ((hex shr 8) and 0xFF) / 255f
                val bb = (hex and 0xFF) / 255f
                r = r * 0.28f + br * 0.72f
                g = g * 0.28f + bg * 0.72f
                b = b * 0.28f + bb * 0.72f
            }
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
        owner: Int,
        services: List<Pair<Int, Int>>
    ): Float {
        if (lens == DataLens.NORMAL) return 0f
        val i = z * WORLD_SIZE + x
        return when (lens) {
            DataLens.NORMAL -> 0f
            DataLens.WEALTH_TAX -> {
                val d = hypot((x - w.plazaX).toFloat(), (z - w.plazaY).toFloat())
                (1f - d / (w.playerTerritoryRadius + 4f)).coerceIn(0f, 1f) * (0.4f + (w.treasury.coerceIn(0, 200) / 200f) * 0.6f)
            }
            DataLens.FOOD_WATER -> (w.moisture[i] / 100f).coerceIn(0f, 1f)
            DataLens.HAPPINESS -> ((w.trust + w.avgMood()) / 200f).coerceIn(0f, 1f)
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
        }
    }
}
