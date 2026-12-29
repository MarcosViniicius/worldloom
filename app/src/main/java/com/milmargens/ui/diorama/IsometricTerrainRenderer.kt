package com.milmargens.ui.diorama

import android.graphics.Bitmap
import com.milmargens.sim.Biome
import com.milmargens.sim.DataLens
import com.milmargens.sim.Season
import com.milmargens.sim.StructureType
import com.milmargens.sim.WORLD_SIZE
import com.milmargens.sim.WorldSnapshot
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Painterly 3D Isometric Voxel Terrain Renderer.
 * Renders all 9,216 elevated 3D tiles back-to-front with directional sunlit shading,
 * coastal turquoise bathymetry, sandy shore bevels, stratified rock cliffs, ambient occlusion,
 * seasonal foliage tints, and crisp faction borders.
 */
internal object IsometricTerrainRenderer {
    private val pixels = IntArray(BMP_W * BMP_H)

    fun render(world: WorldSnapshot, lens: DataLens): Bitmap {
        pixels.fill(0)

        val n = WORLD_SIZE
        val elev = world.elevation
        val biomes = world.biomeIds
        val moist = world.moisture
        val ores = world.oreRichness
        val fire = world.fireTimer
        val flood = world.floodTimer
        val frost = world.frostTimer
        val fauna = world.faunaKind
        val season = world.season
        val neighbors = world.neighbors
        val pX = world.plazaX
        val pY = world.plazaY
        val pRadSq = world.playerTerritoryRadius * world.playerTerritoryRadius

        val serviceCenters = if (lens == DataLens.SERVICES) {
            world.structures.filter {
                it.type == StructureType.WELL || it.type == StructureType.SCHOOL ||
                    it.type == StructureType.CLINIC || it.type == StructureType.CISTERN ||
                    it.type == StructureType.MARKET
            }.map { it.x to it.y }
        } else emptyList()

        val ownerGrid = ByteArray(n * n)
        for (y in 0 until n) {
            val rowOff = y * n
            for (x in 0 until n) {
                if (elev[rowOff + x] <= 1) continue
                val dpx = x - pX; val dpy = y - pY
                var bestDist = dpx * dpx + dpy * dpy
                var bestOwner = if (bestDist <= pRadSq) 1 else 0
                for (ni in neighbors.indices) {
                    val nb = neighbors[ni]
                    val dx = x - nb.x; val dy = y - nb.y
                    val d2 = dx * dx + dy * dy
                    val nRadSq = nb.territoryRadius * nb.territoryRadius
                    if (d2 <= nRadSq && (bestOwner == 0 || d2 < bestDist)) {
                        bestDist = d2; bestOwner = ni + 2
                    }
                }
                ownerGrid[rowOff + x] = bestOwner.toByte()
            }
        }

        val factionColors = IntArray(neighbors.size + 2)
        factionColors[1] = 0xFF14D9B5.toInt()
        for (ni in neighbors.indices) factionColors[ni + 2] = neighbors[ni].bannerColorHex.toInt()

        for (sum in 0..(2 * (n - 1))) {
            val minX = max(0, sum - (n - 1))
            val maxX = min(n - 1, sum)
            for (gx in minX..maxX) {
                val gy = sum - gx
                val i = gy * n + gx
                val e = elev[i]
                val b = biomes[i]
                val fl = flood[i]
                val fi = fire[i]
                val fr = frost[i]
                val m = moist[i]
                val o = ores[i]
                val fa = fauna[i]
                val lift = tileLiftPx(e, fl)

                val cx = ORIGIN_X + (gx - gy) * ISO_HALF_W
                val cy = ORIGIN_Y + (gx + gy) * ISO_HALF_H - lift

                val eNW = if (gy > 0) elev[i - n] else 0
                val eNE = if (gx > 0) elev[i - 1] else 0
                val eSW = if (gx < n - 1) elev[i + 1] else -1
                val eSE = if (gy < n - 1) elev[i + n] else -1
                val liftSW = if (gx < n - 1) tileLiftPx(eSW, flood[i + 1]) else -PLINTH_BASE_Y_OFFSET
                val liftSE = if (gy < n - 1) tileLiftPx(eSE, flood[i + n]) else -PLINTH_BASE_Y_OFFSET
                val liftNW = if (gy > 0) tileLiftPx(eNW, flood[i - n]) else 0
                val liftNE = if (gx > 0) tileLiftPx(eNE, flood[i - 1]) else 0

                val isWater = e <= 1
                val hasLandNeighbor = isWater && (eNW > 1 || eNE > 1 || eSW > 1 || eSE > 1)
                val hasWaterNeighbor = !isWater && (eNW <= 1 || eNE <= 1 || eSW <= 1 || eSE <= 1)
                val hash = ((gx * 73856093) xor (gy * 19349663) xor 0x5A17) and 0xFF
                // Smooth low-frequency meadow wave so grass has warm sunlit patches instead of noisy pixels
                val macroWave = (((gx / 3 + gy / 2) * 37 + (gx * 5 - gy * 3)) and 15) - 7

                var topColor = when {
                    e == 0 -> when {
                        hasLandNeighbor -> 0xFF1F92B2.toInt()
                        (eNW == 1 || eNE == 1 || eSW == 1 || eSE == 1) -> 0xFF157699.toInt()
                        else -> 0xFF0E5A7D.toInt()
                    }
                    e == 1 -> if (hasLandNeighbor) 0xFF47C4D1.toInt() else 0xFF289DBB.toInt()
                    fl > 0 -> 0xFF2B8EC4.toInt()
                    hasWaterNeighbor && b != Biome.ROCKY_HIGHLAND.id && e == 2 -> 0xFFF1DA9C.toInt()
                    else -> baseBiomeColor(b, e, season)
                }

                if (!isWater && fl == 0) {
                    val lightSlope = ((lift - liftSW) + (lift - liftSE)) * 2 + (macroWave / 2)
                    topColor = adjustBrightness(topColor, lightSlope.coerceIn(-18, 22))
                    // Soft ambient occlusion shadow cast from taller cliffs to NW/NE
                    val occlude = max(0, max(liftNW - lift, liftNE - lift))
                    if (occlude > 2) {
                        topColor = adjustBrightness(topColor, -(occlude * 2).coerceAtMost(24))
                    }
                } else if (isWater) {
                    topColor = adjustBrightness(topColor, (macroWave / 2))
                }

                if (fr > 0) topColor = blendArgb(topColor, 0xFFE2F5FF.toInt(), 0.65f)
                if (fi > 0) topColor = blendArgb(topColor, 0xFFFF5A1F.toInt(), 0.72f)
                if (lens != DataLens.NORMAL) {
                    topColor = applyLensColor(topColor, lens, e, b, m, fi, fl, gx, gy, world, serviceCenters)
                }

                val owner = ownerGrid[i].toInt()
                val factionCol = if (owner > 0) factionColors[owner] else 0
                if (owner > 0 && !isWater) {
                    topColor = blendArgb(topColor, factionCol, if (lens == DataLens.BORDERS_ROUTES) 0.34f else 0.11f)
                }

                val bNW = owner > 0 && (gy == 0 || ownerGrid[i - n].toInt() != owner)
                val bNE = owner > 0 && (gx == 0 || ownerGrid[i - 1].toInt() != owner)
                val bSW = owner > 0 && (gx == n - 1 || ownerGrid[i + 1].toInt() != owner)
                val bSE = owner > 0 && (gy == n - 1 || ownerGrid[i + n].toInt() != owner)

                val leftWallH = (lift - liftSW).coerceAtLeast(0)
                if (leftWallH > 0) {
                    val isEdge = gx == n - 1
                    val leftWallBase = when {
                        isEdge && isWater -> 0xFF0E4968.toInt()
                        isEdge -> 0xFF6B533D.toInt()
                        e >= 5 -> 0xFF9EA6B0.toInt()
                        e >= 4 -> 0xFF8C877B.toInt()
                        hasWaterNeighbor && e == 2 -> 0xFFD4BA82.toInt()
                        else -> 0xFF8A6849.toInt()
                    }
                    val grassLip = if (!isWater && fl == 0) adjustBrightness(topColor, -10) else leftWallBase
                    drawIsoLeftWall(cx, cy, leftWallH, leftWallBase, grassLip, isEdge)
                }

                val rightWallH = (lift - liftSE).coerceAtLeast(0)
                if (rightWallH > 0) {
                    val isEdge = gy == n - 1
                    val rightWallBase = when {
                        isEdge && isWater -> 0xFF09344D.toInt()
                        isEdge -> 0xFF493625.toInt()
                        e >= 5 -> 0xFF737C88.toInt()
                        e >= 4 -> 0xFF646058.toInt()
                        hasWaterNeighbor && e == 2 -> 0xFFA8905F.toInt()
                        else -> 0xFF5F452E.toInt()
                    }
                    val grassLip = if (!isWater && fl == 0) adjustBrightness(topColor, -24) else rightWallBase
                    drawIsoRightWall(cx, cy, rightWallH, rightWallBase, grassLip, isEdge)
                }

                drawIsoTopDiamond(
                    cx = cx, cy = cy, baseCol = topColor, b = b, e = e, o = o, fi = fi, fa = fa,
                    isWater = isWater, hasLandNeighbor = hasLandNeighbor,
                    eNW = eNW, eNE = eNE, eSW = eSW, eSE = eSE,
                    season = season, hash = hash,
                    factionCol = factionCol, bNW = bNW, bNE = bNE, bSW = bSW, bSE = bSE
                )
            }
        }

        val bmp = Bitmap.createBitmap(BMP_W, BMP_H, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, BMP_W, 0, 0, BMP_W, BMP_H)
        return bmp
    }

    private fun drawIsoTopDiamond(
        cx: Int, cy: Int, baseCol: Int, b: Int, e: Int, o: Int, fi: Int, fa: Int,
        isWater: Boolean, hasLandNeighbor: Boolean,
        eNW: Int, eNE: Int, eSW: Int, eSE: Int,
        season: Season, hash: Int,
        factionCol: Int, bNW: Boolean, bNE: Boolean, bSW: Boolean, bSE: Boolean
    ) {
        val foamCol = 0xFFE3FBFF.toInt()
        val furrowCol = adjustBrightness(baseCol, -13)
        val grassLight = adjustBrightness(baseCol, 14)
        val blossomCol = if (season == Season.FLOWERS) 0xFFFFC1D0.toInt() else 0xFFFFD86B.toInt()
        val oreCol = 0xFFF59E0B.toInt()
        val snowSpec = 0xFFF8FAFC.toInt()

        for (dy in -ISO_HALF_H..ISO_HALF_H) {
            val rowSpan = ((ISO_HALF_H - abs(dy)) * ISO_HALF_W) / ISO_HALF_H
            val py = cy + dy
            if (py !in 0 until BMP_H) continue
            val rowOff = py * BMP_W
            for (dx in -rowSpan..rowSpan) {
                val px = cx + dx
                if (px !in 0 until BMP_W) continue
                var c = baseCol

                val onTopLeftEdge = dx <= -rowSpan + 1 && dy <= 0
                val onTopRightEdge = dx >= rowSpan - 1 && dy <= 0
                val onBotLeftEdge = dx <= -rowSpan + 1 && dy > 0
                val onBotRightEdge = dx >= rowSpan - 1 && dy > 0

                if (!isWater) {
                    // Subtle top-NW sunlight rim bevel
                    if (onTopLeftEdge) c = adjustBrightness(c, 15)
                    else if (onTopRightEdge) c = adjustBrightness(c, 7)

                    when (b) {
                        Biome.FLOODPLAIN.id -> if ((dy and 1) == 0 && abs(dx) < rowSpan - 1) c = furrowCol
                        Biome.DENSE_FOREST.id -> if (abs(dx) <= 3 && dy == 0 && (hash and 3) == 0) c = adjustBrightness(c, -12)
                        Biome.ORCHARD.id -> if (dx == ((hash and 3) - 1) * 2 && dy == 0) c = blossomCol
                        Biome.ROCKY_HIGHLAND.id -> {
                            if (o >= 2 && abs(dx) <= 2 && abs(dy) <= 1) c = oreCol
                            else if (e >= 5 && abs(dx) <= 4 && dy <= 0) c = blendArgb(c, snowSpec, 0.55f)
                            else if (dy == -1 && abs(dx) <= 3) c = adjustBrightness(c, 14)
                        }
                        Biome.MARSH.id -> if (abs(dx) <= 3 && dy == 0 && (hash and 1) == 0) c = 0xFF3A96A8.toInt()
                        Biome.MEADOW.id -> {
                            if (dx == ((hash and 7) - 3) && dy == ((hash shr 3) and 1)) {
                                c = if (season == Season.FLOWERS) 0xFFFFF0A8.toInt() else grassLight
                            }
                        }
                        Biome.ARID_STEPPE.id -> if (dy == 0 && abs(dx) <= 3) c = adjustBrightness(c, 10)
                    }

                    if (fi > 0 && abs(dx) <= 2 && abs(dy) <= 1) {
                        c = if ((dx + dy) % 2 == 0) 0xFFFFE066.toInt() else 0xFFFF5722.toInt()
                    }

                    if (factionCol != 0) {
                        val onB = (bNE && onTopLeftEdge) || (bNW && onTopRightEdge) ||
                            (bSW && onBotLeftEdge) || (bSE && onBotRightEdge)
                        if (onB) c = blendArgb(c, factionCol, 0.92f)
                    }
                } else {
                    if (hasLandNeighbor) {
                        val shore = (eNE > 1 && onTopLeftEdge) || (eNW > 1 && onTopRightEdge) ||
                            (eSW > 1 && onBotLeftEdge) || (eSE > 1 && onBotRightEdge)
                        if (shore) c = blendArgb(c, foamCol, if (((dx + dy + hash) and 1) == 0) 0.82f else 0.36f)
                    } else if (fa == 1 && abs(dx) <= 2 && dy == 0) {
                        c = 0xFFBFF5FF.toInt()
                    } else if (dy == -1 && abs(dx) <= 3 && (hash and 7) == 0) {
                        c = adjustBrightness(c, 12)
                    }
                }

                pixels[rowOff + px] = c
            }
        }
    }

    private fun drawIsoLeftWall(cx: Int, cy: Int, wallH: Int, wallCol: Int, lipCol: Int, isDioramaRim: Boolean) {
        for (dx in -ISO_HALF_W..0) {
            val px = cx + dx
            if (px !in 0 until BMP_W) continue
            val topY = cy + ((dx + ISO_HALF_W) * ISO_HALF_H) / ISO_HALF_W
            for (h in 1..wallH) {
                val py = topY + h
                if (py !in 0 until BMP_H) continue
                val col = when {
                    h <= 2 -> lipCol
                    isDioramaRim && h >= wallH - 4 -> 0xFF32251C.toInt()
                    (h % 4 == 0) -> adjustBrightness(wallCol, -10)
                    else -> wallCol
                }
                pixels[py * BMP_W + px] = col
            }
        }
    }

    private fun drawIsoRightWall(cx: Int, cy: Int, wallH: Int, wallCol: Int, lipCol: Int, isDioramaRim: Boolean) {
        for (dx in 0..ISO_HALF_W) {
            val px = cx + dx
            if (px !in 0 until BMP_W) continue
            val topY = cy + ((ISO_HALF_W - dx) * ISO_HALF_H) / ISO_HALF_W
            for (h in 1..wallH) {
                val py = topY + h
                if (py !in 0 until BMP_H) continue
                val col = when {
                    h <= 2 -> lipCol
                    isDioramaRim && h >= wallH - 4 -> 0xFF211812.toInt()
                    (h % 4 == 0) -> adjustBrightness(wallCol, -9)
                    else -> wallCol
                }
                pixels[py * BMP_W + px] = col
            }
        }
    }

    private fun baseBiomeColor(biomeId: Int, elev: Int, season: Season): Int {
        val base = when (biomeId) {
            Biome.FLOODPLAIN.id -> 0xFF68BD60.toInt()
            Biome.MEADOW.id -> 0xFF83C966.toInt()
            Biome.DENSE_FOREST.id -> 0xFF479455.toInt()
            Biome.ORCHARD.id -> 0xFF79C462.toInt()
            Biome.ROCKY_HIGHLAND.id -> if (elev >= 5) 0xFFECEAE6.toInt() else 0xFFAFA79A.toInt()
            Biome.MARSH.id -> 0xFF5A9477.toInt()
            Biome.COAST_MANGROVE.id -> 0xFFEDD699.toInt()
            Biome.ARID_STEPPE.id -> 0xFFE3B96D.toInt()
            else -> 0xFF83C966.toInt()
        }
        return when (season) {
            Season.WATERS -> base
            Season.FLOWERS -> blendArgb(base, 0xFFACE678.toInt(), 0.14f)
            Season.SUN -> blendArgb(base, 0xFFF0C65A.toInt(), 0.16f)
            Season.MIST -> blendArgb(base, 0xFF6C92A0.toInt(), 0.22f)
        }
    }

    private fun applyLensColor(
        base: Int, lens: DataLens, e: Int, b: Int, m: Int, fi: Int, fl: Int,
        gx: Int, gy: Int, world: WorldSnapshot, serviceCenters: List<Pair<Int, Int>>
    ): Int = when (lens) {
        DataLens.NORMAL, DataLens.BORDERS_ROUTES -> base
        DataLens.FOOD_WATER -> when {
            e <= 1 -> base
            fl > 0 -> 0xFF38BDF8.toInt()
            m >= 65 || b == Biome.FLOODPLAIN.id -> 0xFF22C55E.toInt()
            m <= 28 -> 0xFFEA580C.toInt()
            else -> blendArgb(base, 0xFFEAB308.toInt(), 0.35f)
        }
        DataLens.HAZARD_RISK -> when {
            fi > 0 -> 0xFFEF4444.toInt()
            fl > 0 -> 0xFF0284C7.toInt()
            e == 2 && m > 55 -> blendArgb(base, 0xFF38BDF8.toInt(), 0.45f)
            b == Biome.DENSE_FOREST.id && m < 35 -> blendArgb(base, 0xFFF97316.toInt(), 0.45f)
            else -> blendArgb(base, 0xFF334155.toInt(), 0.45f)
        }
        DataLens.SERVICES -> if (e <= 1) base else {
            val covered = serviceCenters.any { (sx, sy) ->
                val dx = sx - gx; val dy = sy - gy; dx * dx + dy * dy <= 81
            }
            if (covered) blendArgb(base, 0xFF38BDF8.toInt(), 0.54f)
            else blendArgb(base, 0xFF475569.toInt(), 0.38f)
        }
        DataLens.HAPPINESS -> if (e <= 1) base else {
            val col = when {
                world.trust >= 70 -> 0xFF10B981.toInt()
                world.trust >= 45 -> 0xFFF59E0B.toInt()
                else -> 0xFFEF4444.toInt()
            }
            blendArgb(base, col, 0.44f)
        }
        DataLens.WEALTH_TAX -> if (e <= 1) base else {
            val col = if (world.treasury >= 60) 0xFFF59E0B.toInt() else 0xFF64748B.toInt()
            blendArgb(base, col, 0.40f)
        }
    }

    private fun adjustBrightness(argb: Int, delta: Int): Int {
        val r = (((argb ushr 16) and 0xFF) + delta).coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) + delta).coerceIn(0, 255)
        val b = ((argb and 0xFF) + delta).coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun blendArgb(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (((c1 ushr 16) and 0xFF) * inv + ((c2 ushr 16) and 0xFF) * ratio).toInt().coerceIn(0, 255)
        val g = (((c1 ushr 8) and 0xFF) * inv + ((c2 ushr 8) and 0xFF) * ratio).toInt().coerceIn(0, 255)
        val b = ((c1 and 0xFF) * inv + (c2 and 0xFF) * ratio).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
