package com.milmargens.ui.gl

import android.opengl.GLES30
import com.milmargens.sim.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import kotlin.math.*

internal const val WATER_LEVEL_Y = 0.72f
internal const val CHUNK_CELLS = 16
internal const val CHUNK_GRID = WORLD_SIZE / CHUNK_CELLS // 6 x 6 = 36 chunks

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
 * Manages the 36 (6x6) 3D Terrain Chunks + the continuous animated Ocean/River Water Mesh.
 * Rebuilds GPU buffers cleanly on terrainRevision or lens changes with zero frame hitching.
 */
internal class GlTerrainManager {
    private class ChunkGpu(
        var vbo: Int = 0,
        var ibo: Int = 0,
        var indexCount: Int = 0
    )

    private val chunks = Array(CHUNK_GRID * CHUNK_GRID) { ChunkGpu() }
    private var waterVbo = 0
    private var waterIbo = 0
    private var waterIndexCount = 0

    private var builtWorldId = ""
    private var builtTerrainRev = -1
    private var builtSeason = Season.WATERS
    private var builtLens = DataLens.NORMAL
    private var builtBorderKey = -1

    fun ensureUpToDate(world: WorldSnapshot, lens: DataLens) {
        val borderKey = world.neighbors.fold(world.playerTerritoryRadius) { acc, n ->
            acc * 31 + n.id * 17 + n.territoryRadius + n.x * 3 + n.y * 7 + (if (n.hasDispute) 1 else 0)
        }
        val needsFull = world.worldId != builtWorldId ||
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

        // Precompute smoothed heightmap once for all 36 chunks
        val n = WORLD_SIZE
        val heights = FloatArray(n * n)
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

        // Precompute territory owner array for crisp kingdom borders
        val ownerMap = IntArray(n * n) { -1 }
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

        val serviceCenters = world.structures
            .filter { it.isComplete && (it.type == StructureType.WELL || it.type == StructureType.CISTERN || it.type == StructureType.SCHOOL || it.type == StructureType.CLINIC || it.type == StructureType.MARKET || it.type == StructureType.GUARD_POST) }
            .map { it.x to it.y }

        // Rebuild all 36 chunks
        for (cz in 0 until CHUNK_GRID) {
            for (cx in 0 until CHUNK_GRID) {
                buildChunk(world, lens, heights, ownerMap, serviceCenters, cx, cz)
            }
        }
        buildWaterMesh(heights)
    }

    private fun buildChunk(
        world: WorldSnapshot,
        lens: DataLens,
        heights: FloatArray,
        ownerMap: IntArray,
        serviceCenters: List<Pair<Int, Int>>,
        cx: Int,
        cz: Int
    ) {
        val n = WORLD_SIZE
        val xStart = cx * CHUNK_CELLS
        val zStart = cz * CHUNK_CELLS
        val xEnd = min(n - 1, xStart + CHUNK_CELLS)
        val zEnd = min(n - 1, zStart + CHUNK_CELLS)
        val cols = xEnd - xStart + 1
        val rows = zEnd - zStart + 1

        // 14 floats per vertex: pos(3) + normal(3) + colorRGBA(4) + meta(4)
        val floats = FloatArray(cols * rows * 14)
        var fi = 0

        for (lz in 0 until rows) {
            val z = zStart + lz
            for (lx in 0 until cols) {
                val x = xStart + lx
                val i = z * n + x
                val h = heights[i]

                // Finite-difference surface normal for sculpted sunlit ridges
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
                val (r, g, b) = computeTileRgb(world, x, z, h, slope, ownerMap)

                // Soft concave valley AO
                val avgNeighborH = (hL + hR + hU + hD) * 0.25f
                val ao = (1f - (avgNeighborH - h).coerceIn(0f, 0.85f) * 0.36f).coerceIn(0.64f, 1f)

                val lensVal = computeLensScalar(world, lens, x, z, ownerMap[i], serviceCenters)
                val hazardCode = when {
                    world.fireTimer[i] > 0 -> 1f
                    world.floodTimer[i] > 0 -> 2f
                    world.frostTimer[i] > 0 -> 3f
                    else -> 0f
                }

                floats[fi++] = x.toFloat()
                floats[fi++] = h
                floats[fi++] = z.toFloat()
                floats[fi++] = nx
                floats[fi++] = ny
                floats[fi++] = nz
                floats[fi++] = r
                floats[fi++] = g
                floats[fi++] = b
                floats[fi++] = ao
                floats[fi++] = lensVal
                floats[fi++] = hazardCode
                floats[fi++] = x.toFloat()
                floats[fi++] = z.toFloat()
            }
        }

        val indices = IntArray((cols - 1) * (rows - 1) * 6)
        var ii = 0
        for (lz in 0 until rows - 1) {
            for (lx in 0 until cols - 1) {
                val tl = lz * cols + lx
                val tr = tl + 1
                val bl = tl + cols
                val br = bl + 1
                indices[ii++] = tl; indices[ii++] = bl; indices[ii++] = tr
                indices[ii++] = tr; indices[ii++] = bl; indices[ii++] = br
            }
        }

        val chunk = chunks[cz * CHUNK_GRID + cx]
        if (chunk.vbo == 0) {
            val ids = IntArray(2)
            GLES30.glGenBuffers(2, ids, 0)
            chunk.vbo = ids[0]
            chunk.ibo = ids[1]
        }
        uploadFloatVbo(chunk.vbo, floats)
        uploadIntIbo(chunk.ibo, indices)
        chunk.indexCount = indices.size
    }

    private fun buildWaterMesh(heights: FloatArray) {
        // Subdivided 48x48 water surface extending slightly beyond map bounds so ocean fades cleanly into planet sphere!
        val grid = 52
        val minCoord = -18f
        val maxCoord = (WORLD_SIZE + 17).toFloat()
        val span = maxCoord - minCoord
        val verts = FloatArray((grid + 1) * (grid + 1) * 4)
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
                    1.6f // Open planet ocean outside island
                }
                verts[vi++] = wx
                verts[vi++] = WATER_LEVEL_Y
                verts[vi++] = wz
                verts[vi++] = depth
            }
        }
        val indices = IntArray(grid * grid * 6)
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
        if (waterVbo == 0) {
            val ids = IntArray(2)
            GLES30.glGenBuffers(2, ids, 0)
            waterVbo = ids[0]
            waterIbo = ids[1]
        }
        uploadFloatVbo(waterVbo, verts)
        uploadIntIbo(waterIbo, indices)
        waterIndexCount = indices.size
    }

    fun drawTerrain(program: Int) {
        GLES30.glUseProgram(program)
        val stride = 14 * 4
        for (chunk in chunks) {
            if (chunk.indexCount == 0 || chunk.vbo == 0) continue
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
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun drawWater(program: Int) {
        if (waterIndexCount == 0 || waterVbo == 0) return
        GLES30.glUseProgram(program)
        val stride = 4 * 4
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, waterVbo)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, waterIbo)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 1, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, waterIndexCount, GLES30.GL_UNSIGNED_INT, 0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    fun release() {
        val ids = mutableListOf<Int>()
        for (c in chunks) {
            if (c.vbo != 0) ids += c.vbo
            if (c.ibo != 0) ids += c.ibo
            c.vbo = 0; c.ibo = 0; c.indexCount = 0
        }
        if (waterVbo != 0) { ids += waterVbo; waterVbo = 0 }
        if (waterIbo != 0) { ids += waterIbo; waterIbo = 0 }
        if (ids.isNotEmpty()) GLES30.glDeleteBuffers(ids.size, ids.toIntArray(), 0)
        builtWorldId = ""
    }

    private fun computeTileRgb(
        w: WorldSnapshot,
        x: Int,
        z: Int,
        h: Float,
        slope: Float,
        ownerMap: IntArray
    ): Triple<Float, Float, Float> {
        val i = z * WORLD_SIZE + x
        val e = w.elevation[i]
        val biome = Biome.fromId(w.biomeIds[i])

        var r: Float; var g: Float; var b: Float
        if (h < WATER_LEVEL_Y + 0.08f) {
            // Sandy riverbed / seabed beneath transparent water
            r = 0.72f; g = 0.67f; b = 0.48f
        } else if (e >= 5 || h >= 4.75f) {
            // Snow-capped alpine summits
            r = 0.90f; g = 0.94f; b = 0.97f
        } else if (slope > 0.24f) {
            // Stratified cliff rock faces
            val strata = if ((h * 3f).toInt() % 2 == 0) 0.94f else 1.04f
            r = 0.56f * strata; g = 0.52f * strata; b = 0.46f * strata
        } else {
            val base = when (biome) {
                Biome.FLOODPLAIN -> Triple(0.38f, 0.64f, 0.29f)
                Biome.MEADOW -> Triple(0.54f, 0.74f, 0.34f)
                Biome.DENSE_FOREST -> Triple(0.24f, 0.52f, 0.30f)
                Biome.ORCHARD -> Triple(0.45f, 0.69f, 0.31f)
                Biome.ROCKY_HIGHLAND -> Triple(0.62f, 0.59f, 0.52f)
                Biome.MARSH -> Triple(0.31f, 0.54f, 0.43f)
                Biome.COAST_MANGROVE -> Triple(0.86f, 0.78f, 0.54f)
                Biome.ARID_STEPPE -> Triple(0.79f, 0.63f, 0.38f)
            }
            r = base.first; g = base.second; b = base.third

            // Seasonal color mood
            when (w.season) {
                Season.FLOWERS -> { g = min(1f, g + 0.04f); r = min(1f, r + 0.02f) }
                Season.SUN -> { r = min(1f, r + 0.05f); g = min(1f, g + 0.02f); b = max(0f, b - 0.03f) }
                Season.MIST -> { r = r * 0.90f + 0.08f; g = g * 0.92f + 0.09f; b = b * 0.95f + 0.12f }
                Season.WATERS -> { b = min(1f, b + 0.03f) }
            }

            // Golden beaches hugging the shoreline
            if (h < WATER_LEVEL_Y + 0.35f) {
                r = r * 0.45f + 0.88f * 0.55f
                g = g * 0.45f + 0.79f * 0.55f
                b = b * 0.45f + 0.56f * 0.55f
            }

            // Sparkling copper/iron ore veins!
            if (w.oreRichness[i] > 0) {
                r = r * 0.52f + 0.86f * 0.48f
                g = g * 0.52f + 0.50f * 0.48f
                b = b * 0.52f + 0.22f * 0.48f
            }
        }

        // Crisp Kingdom Territory Border Ribbon
        val owner = ownerMap[i]
        if (owner >= 0 && x > 0 && x < WORLD_SIZE - 1 && z > 0 && z < WORLD_SIZE - 1) {
            val isEdge = ownerMap[i - 1] != owner || ownerMap[i + 1] != owner ||
                ownerMap[i - WORLD_SIZE] != owner || ownerMap[i + WORLD_SIZE] != owner
            if (isEdge) {
                val hex = if (owner == 0) 0xFF14D9B5L else (w.neighbors.find { it.id == owner }?.bannerColorHex ?: 0xFFD97706L)
                val br = ((hex shr 16) and 0xFF) / 255f
                val bg = ((hex shr 8) and 0xFF) / 255f
                val bb = (hex and 0xFF) / 255f
                r = r * 0.28f + br * 0.72f
                g = g * 0.28f + bg * 0.72f
                b = b * 0.28f + bb * 0.72f
            }
        }

        return Triple(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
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

    private fun uploadFloatVbo(vbo: Int, data: FloatArray) {
        val buf: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(data)
        buf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun uploadIntIbo(ibo: Int, data: IntArray) {
        val buf: IntBuffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(data)
        buf.position(0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.size * 4, buf, GLES30.GL_STATIC_DRAW)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }
}
