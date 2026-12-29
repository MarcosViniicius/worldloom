package com.milmargens.ui.diorama

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.milmargens.sim.*
import kotlinx.coroutines.isActive
import kotlin.math.*

private const val ISO_HALF_W = 10
private const val ISO_HALF_H = 5
private const val BMP_W = 1960
private const val BMP_H = 1050
private const val ORIGIN_X = BMP_W / 2
private const val ORIGIN_Y = 58
private const val BASE_WATER_LIFT = 5
private const val PLINTH_BASE_Y_OFFSET = 14

private fun tileLiftPx(elev: Int, flood: Int): Int = when {
    elev <= 0 -> BASE_WATER_LIFT
    elev == 1 -> BASE_WATER_LIFT
    flood > 0 -> 8
    elev == 2 -> 11
    elev == 3 -> 17
    elev == 4 -> 24
    else -> 32
}

@Composable
fun DioramaCanvas(
    world: WorldSnapshot,
    boats: List<BoatEntity>,
    vfxEvents: List<VfxEvent>,
    lens: DataLens,
    lightMode: LightMode,
    reduceMotion: Boolean,
    cameraCenterX: Float,
    cameraCenterY: Float,
    cameraZoom: Float,
    selectedResidentId: Int?,
    activeBrushRadius: Int?,
    isPaintMode: Boolean,
    onCameraChange: (Float, Float, Float) -> Unit,
    onTileInteract: (Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // Cache the full 96x96 2.5D Isometric Voxel Bitmap (walls, textures, cliffs, AO shadows, borders).
    // Only rebuilds when terrainRevision, season, lens, or kingdom territory changes!
    val neighborBorderKey = remember(world.neighbors, world.playerTerritoryRadius) {
        world.neighbors.fold(world.playerTerritoryRadius) { acc, n ->
            acc * 31 + n.id * 17 + n.territoryRadius + n.x * 3 + n.y * 7
        }
    }
    val isometricWorldBitmap: ImageBitmap = remember(
        world.worldId,
        world.terrainRevision,
        world.season,
        lens,
        neighborBorderKey
    ) {
        IsometricDioramaRenderer.render(world, lens)
    }

    // Smooth animation time read exclusively inside DrawScope (zero Compose tree recomposition)
    val frameTimeSec = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            frameTimeSec.floatValue = 0f
            return@LaunchedEffect
        }
        val startNs = withFrameNanos { it }
        while (isActive) {
            withFrameNanos { now ->
                frameTimeSec.floatValue = ((now - startNs) / 1_000_000_000f)
            }
        }
    }

    val currentCamX by rememberUpdatedState(cameraCenterX)
    val currentCamY by rememberUpdatedState(cameraCenterY)
    val currentZoom by rememberUpdatedState(cameraZoom)
    val currentBrush by rememberUpdatedState(activeBrushRadius)
    val currentPaintMode by rememberUpdatedState(isPaintMode)
    val currentWorld by rememberUpdatedState(world)
    val currentOnCamera by rememberUpdatedState(onCameraChange)
    val currentOnInteract by rememberUpdatedState(onTileInteract)

    var hoverGrid by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    val neighborColorMap = remember(world.neighbors) {
        world.neighbors.associate { it.id to Color(it.bannerColorHex) }
    }
    val structuresByDepth = remember(world.structures) {
        world.structures.sortedBy { it.x + it.y }
    }
    val occupied = remember(world.structures) {
        world.structures.map { it.x * WORLD_SIZE + it.y }.toHashSet()
    }
    // Sample trees on visible forest/orchard tiles for rich 3D canopy depth
    val treeSpots = remember(world.worldId, world.terrainRevision) {
        val spots = mutableListOf<Triple<Int, Int, Int>>() // x, y, kind (0=pine, 1=broadleaf, 2=orchard)
        val n = WORLD_SIZE
        for (y in 0 until n) {
            for (x in 0 until n) {
                val i = y * n + x
                val b = world.biomeIds[i]
                val e = world.elevation[i]
                if (e >= 2 && (b == Biome.DENSE_FOREST.id || b == Biome.ORCHARD.id)) {
                    val h = ((x * 73856093) xor (y * 19349663)) and 7
                    if (h < 4) {
                        val kind = when {
                            b == Biome.ORCHARD.id -> 2
                            e >= 3 && (h and 1) == 0 -> 0
                            else -> 1
                        }
                        spots += Triple(x, y, kind)
                    }
                }
            }
        }
        spots
    }

    val bannerBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val bannerBorderPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f }
    }
    val bannerTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val bannerSubPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(225, 240, 234)
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val bannerRect = remember { RectF() }

    val duskFactor = when (lightMode) {
        LightMode.MORNING_SUN -> 0f
        LightMode.LANTERN_DUSK -> 0.85f
        LightMode.AUTO_CYCLE -> when (world.turnPhase) {
            TurnPhase.DAWN -> 0.16f
            TurnPhase.WORK -> 0f
            TurnPhase.DISTRIBUTION -> 0.24f
            TurnPhase.CLOSING -> 0.76f
        }
    }

    val skyBrush = remember(duskFactor, world.season) {
        if (duskFactor > 0.45f) {
            Brush.verticalGradient(listOf(Color(0xFF0A1628), Color(0xFF153147), Color(0xFF0E2336)))
        } else if (world.season == Season.MIST) {
            Brush.verticalGradient(listOf(Color(0xFF6B93A3), Color(0xFF3E7087), Color(0xFF1E4E68)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF83B8CE), Color(0xFF3B7F9E), Color(0xFF154E6B)))
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(skyBrush)
            .testTag("diorama_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    var moved = false
                    var lastPaintedTile: Pair<Int, Int>? = null
                    var lastPaintTimeMs = 0L

                    val wPx = size.width.toFloat().coerceAtLeast(1f)
                    val hPx = size.height.toFloat().coerceAtLeast(1f)

                    fun screenToGrid(pos: Offset): Pair<Int, Int> {
                        val scale = (min(wPx, hPx) / 620f) * currentZoom
                        val camBmpX = ORIGIN_X + (currentCamX - currentCamY) * ISO_HALF_W
                        val camBmpY = ORIGIN_Y + (currentCamX + currentCamY) * ISO_HALF_H - 11f
                        val bx = (pos.x - wPx * 0.5f) / scale + camBmpX
                        val by = (pos.y - hPx * 0.5f) / scale + camBmpY

                        // Elevation-aware isometric hit test (front-most / highest peak wins!)
                        val wSnap = currentWorld
                        val approxSum = (by + 18f - ORIGIN_Y) / ISO_HALF_H
                        val approxDiff = (bx - ORIGIN_X) / ISO_HALF_W
                        val approxX = ((approxSum + approxDiff) * 0.5f).roundToInt()
                        val approxY = ((approxSum - approxDiff) * 0.5f).roundToInt()

                        var bestTile: Pair<Int, Int>? = null
                        var bestDepth = Int.MIN_VALUE
                        for (dy in -4..4) {
                            for (dx in -4..4) {
                                val gx = approxX + dx
                                val gy = approxY + dy
                                if (!wSnap.inBounds(gx, gy)) continue
                                val i = gy * WORLD_SIZE + gx
                                val lift = tileLiftPx(wSnap.elevation[i], wSnap.floodTimer[i])
                                val tcx = ORIGIN_X + (gx - gy) * ISO_HALF_W
                                val tcy = ORIGIN_Y + (gx + gy) * ISO_HALF_H - lift
                                val ndx = abs(bx - tcx) / ISO_HALF_W.toFloat()
                                val ndy = abs(by - tcy) / ISO_HALF_H.toFloat()
                                if (ndx + ndy <= 1.08f) {
                                    val depth = (gx + gy) * 10 + lift
                                    if (depth > bestDepth) {
                                        bestDepth = depth
                                        bestTile = gx to gy
                                    }
                                }
                            }
                        }
                        if (bestTile != null) return bestTile

                        // Fallback to ground plane coordinate
                        val sum = (by + 11f - ORIGIN_Y) / ISO_HALF_H
                        val diff = (bx - ORIGIN_X) / ISO_HALF_W
                        val fx = ((sum + diff) * 0.5f).roundToInt().coerceIn(0, WORLD_SIZE - 1)
                        val fy = ((sum - diff) * 0.5f).roundToInt().coerceIn(0, WORLD_SIZE - 1)
                        return fx to fy
                    }

                    val downTile = screenToGrid(firstDown.position)
                    hoverGrid = downTile

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (pressed.size >= 2) {
                            moved = true
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val newZoom = (oldZoom * zoomChange).coerceIn(0.45f, 4.2f)
                            val oldScale = (min(wPx, hPx) / 620f) * oldZoom
                            val newScale = (min(wPx, hPx) / 620f) * newZoom

                            // Convert pan in screen space to isometric grid delta
                            val panBmpX = pan.x / newScale
                            val panBmpY = pan.y / newScale
                            val zoomOffsetX = (centroid.x - wPx * 0.5f) * (1f / oldScale - 1f / newScale)
                            val zoomOffsetY = (centroid.y - hPx * 0.5f) * (1f / oldScale - 1f / newScale)

                            val dBmpX = -panBmpX + zoomOffsetX
                            val dBmpY = -panBmpY + zoomOffsetY
                            val dDiff = dBmpX / ISO_HALF_W
                            val dSum = dBmpY / ISO_HALF_H
                            val dGx = (dSum + dDiff) * 0.5f
                            val dGy = (dSum - dDiff) * 0.5f

                            currentOnCamera(currentCamX + dGx, currentCamY + dGy, newZoom)
                            pressed.forEach { if (it.positionChanged()) it.consume() }
                        } else {
                            val ch = pressed.first()
                            val delta = ch.position - ch.previousPosition
                            if (delta.getDistance() > 3.5f) moved = true

                            val painting = currentBrush != null && currentPaintMode
                            if (painting) {
                                val tile = screenToGrid(ch.position)
                                hoverGrid = tile
                                val now = System.currentTimeMillis()
                                if (moved && tile != lastPaintedTile && now - lastPaintTimeMs >= 75L) {
                                    lastPaintedTile = tile
                                    lastPaintTimeMs = now
                                    currentOnInteract(tile.first, tile.second, true)
                                }
                                if (ch.positionChanged()) ch.consume()
                            } else if (moved) {
                                val scale = (min(wPx, hPx) / 620f) * currentZoom
                                val dBmpX = -delta.x / scale
                                val dBmpY = -delta.y / scale
                                val dDiff = dBmpX / ISO_HALF_W
                                val dSum = dBmpY / ISO_HALF_H
                                currentOnCamera(
                                    currentCamX + (dSum + dDiff) * 0.5f,
                                    currentCamY + (dSum - dDiff) * 0.5f,
                                    currentZoom
                                )
                                if (ch.positionChanged()) ch.consume()
                            }
                        }
                    }

                    if (!moved) {
                        currentOnInteract(downTile.first, downTile.second, false)
                    }
                    hoverGrid = null
                }
            }
    ) {
        val t = frameTimeSec.floatValue
        val scale = (min(size.width, size.height) / 620f) * cameraZoom
        val camBmpX = ORIGIN_X + (cameraCenterX - cameraCenterY) * ISO_HALF_W
        val camBmpY = ORIGIN_Y + (cameraCenterX + cameraCenterY) * ISO_HALF_H - 11f
        val dstLeft = size.width * 0.5f - camBmpX * scale
        val dstTop = size.height * 0.5f - camBmpY * scale

        fun isoToScreen(gx: Float, gy: Float, liftPx: Float = 11f): Offset {
            val bx = ORIGIN_X + (gx - gy) * ISO_HALF_W
            val by = ORIGIN_Y + (gx + gy) * ISO_HALF_H - liftPx
            return Offset(dstLeft + bx * scale, dstTop + by * scale)
        }

        // 1. SINGLE GPU-ACCELERATED DRAW CALL FOR THE FULL 96x96 3D ISOMETRIC VOXEL TERRAIN!
        drawImage(
            image = isometricWorldBitmap,
            dstOffset = IntOffset(dstLeft.roundToInt(), dstTop.roundToInt()),
            dstSize = IntSize((BMP_W * scale).roundToInt().coerceAtLeast(1), (BMP_H * scale).roundToInt().coerceAtLeast(1))
        )

        // 2. Animated 3D Water Wave Crests (only visible viewport!)
        if (!reduceMotion && scale >= 0.75f) {
            drawIsoWaterWaves(world, scale, t, ::isoToScreen, size.width, size.height)
        }

        // 3. Diplomacy Trade & War Arcs in 3D space
        drawIsoDiplomacyArcs(world, scale, t, ::isoToScreen)

        // 4. Viewport-culled 3D Trees (behind/around buildings)
        val unitPx = ISO_HALF_W * scale
        val treeAlpha = ((scale - 0.55f) / 0.55f).coerceIn(0f, 1f)
        if (treeAlpha > 0.05f) {
            treeSpots.forEach { (tx, ty, kind) ->
                val idx = ty * WORLD_SIZE + tx
                if (occupied.contains(idx)) return@forEach
                val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
                val p = isoToScreen(tx.toFloat(), ty.toFloat(), lift)
                if (p.x < -30f || p.x > size.width + 30f || p.y < -40f || p.y > size.height + 40f) return@forEach
                draw3DTree(p, unitPx, kind, world.season, world.fireTimer[idx] > 0, world.frostTimer[idx] > 0, treeAlpha)
            }
        }

        // 5. Painter-Sorted 3D Extruded Structures
        structuresByDepth.forEach { s ->
            if (!world.inBounds(s.x, s.y)) return@forEach
            val idx = s.y * WORLD_SIZE + s.x
            val lift = if (s.type.onWater) BASE_WATER_LIFT.toFloat() else tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
            val p = isoToScreen(s.x.toFloat(), s.y.toFloat(), lift)
            if (p.x < -60f || p.x > size.width + 60f || p.y < -90f || p.y > size.height + 60f) return@forEach
            val ownerAccent = if (s.ownerCityId == 0) Color(0xFF00897B) else (neighborColorMap[s.ownerCityId] ?: Color(0xFFD97706))
            draw3DStructure(s, p, unitPx, ownerAccent, duskFactor, t)
        }

        // 6. 3D Sailing Ships with billowing sails & glowing lanterns
        boats.forEach { b ->
            val p = isoToScreen(b.x, b.y, BASE_WATER_LIFT.toFloat())
            if (p.x < -40f || p.x > size.width + 40f || p.y < -40f || p.y > size.height + 40f) return@forEach
            draw3DBoat(b, p, unitPx, duskFactor, t)
        }

        // 7. 3D Walkable Residents (with shadow, tunic, crown)
        if (scale >= 0.7f) {
            world.residents.forEach { r ->
                if (!r.isAlive) return@forEach
                val rx = r.worldX.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val ry = r.worldY.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val idx = ry * WORLD_SIZE + rx
                val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
                val p = isoToScreen(r.worldX, r.worldY, lift)
                if (p.x < -30f || p.x > size.width + 30f || p.y < -40f || p.y > size.height + 40f) return@forEach
                draw3DVillager(r, p, unitPx, r.id == selectedResidentId, t)
            }
        }

        // 8. Evening Lantern Atmosphere & Warm Radial Glows
        if (duskFactor > 0.06f) {
            drawRect(Color(0xFF081426).copy(alpha = duskFactor * 0.42f))
            val pIdx = world.plazaY * WORLD_SIZE + world.plazaX
            val pLift = tileLiftPx(world.elevation[pIdx], 0).toFloat()
            drawLanternHalo(isoToScreen(world.plazaX.toFloat(), world.plazaY.toFloat(), pLift), unitPx * 5.2f, duskFactor * 0.6f)
            world.neighbors.forEach { n ->
                val nIdx = n.y * WORLD_SIZE + n.x
                val nLift = tileLiftPx(world.elevation[nIdx], 0).toFloat()
                drawLanternHalo(isoToScreen(n.x.toFloat(), n.y.toFloat(), nLift), unitPx * 4.2f, duskFactor * 0.48f)
            }
            structuresByDepth.forEach { s ->
                if (s.isComplete && (s.type == StructureType.MONUMENT_LIGHTHOUSE || s.type == StructureType.TAVERN || s.type == StructureType.MARKET)) {
                    val idx = s.y * WORLD_SIZE + s.x
                    val p = isoToScreen(s.x.toFloat(), s.y.toFloat(), tileLiftPx(world.elevation[idx], 0).toFloat())
                    if (p.x in -60f..(size.width + 60f) && p.y in -60f..(size.height + 60f)) {
                        drawLanternHalo(p, unitPx * (if (s.type == StructureType.MONUMENT_LIGHTHOUSE) 7f else 2.8f), duskFactor * 0.58f)
                    }
                }
            }
        }

        // 9. Soft 3D Drifting Clouds with Ground Shadows
        draw3DClouds(unitPx, t, duskFactor, ::isoToScreen)

        // 10. Dramatic Power & Festival VFX
        val nowMs = System.currentTimeMillis()
        vfxEvents.forEach { vfx ->
            val progress = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
            if (progress < 1f) {
                val gx = vfx.x.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val gy = vfx.y.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val lift = tileLiftPx(world.elevation[gy * WORLD_SIZE + gx], 0).toFloat()
                draw3DVfx(vfx, isoToScreen(vfx.x, vfx.y, lift), unitPx, progress)
            }
        }

        // 11. Floating Kingdom Banners (always crisp & clickable!)
        drawKingdomNameplates(
            world = world,
            isoToScreen = ::isoToScreen,
            unitPx = unitPx,
            bgPaint = bannerBgPaint,
            borderPaint = bannerBorderPaint,
            titlePaint = bannerTextPaint,
            subPaint = bannerSubPaint,
            rect = bannerRect
        )

        // 12. 3D Isometric Brush Diamond Ring when painting
        val hover = hoverGrid
        if (activeBrushRadius != null && isPaintMode && hover != null) {
            val idx = hover.second * WORLD_SIZE + hover.first
            val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
            val center = isoToScreen(hover.first.toFloat(), hover.second.toFloat(), lift)
            val rad = activeBrushRadius.coerceAtLeast(1) + 0.5f
            val rx = rad * unitPx * 1.4f
            val ry = rad * unitPx * 0.7f
            drawOval(Color(0xFFFFD166).copy(alpha = 0.22f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFFFD166), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 3f))
        }
    }
}

/**
 * Renders all 9,216 3D Isometric Voxel Columns in painter's back-to-front order (gx + gy)
 * with textured top diamonds, sunlit NW / shaded SE vertical cliff walls, shoreline foam,
 * cast AO shadows, 3D diorama wooden plinth, and terrain-hugging territory borders!
 */
private object IsometricDioramaRenderer {
    private val pixels = IntArray(BMP_W * BMP_H)

    fun render(world: WorldSnapshot, lens: DataLens): ImageBitmap {
        pixels.fill(0) // Transparent sky around the floating 3D diorama island!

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

        // Fast territory ownership grid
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
        factionColors[1] = 0xFF00C9A7.toInt()
        for (ni in neighbors.indices) factionColors[ni + 2] = neighbors[ni].bannerColorHex.toInt()

        // Draw back-to-front in strict isometric painter order (sum = gx + gy)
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

                // 1. Compute textured Top Diamond base color
                var topColor = when {
                    e == 0 -> when {
                        hasLandNeighbor -> 0xFF2889A8.toInt()
                        (eNW == 1 || eNE == 1 || eSW == 1 || eSE == 1) -> 0xFF1F7094.toInt()
                        else -> 0xFF165678.toInt()
                    }
                    e == 1 -> if (hasLandNeighbor) 0xFF4AB7C9.toInt() else 0xFF3193B2.toInt()
                    fl > 0 -> 0xFF2E8EC2.toInt()
                    hasWaterNeighbor && b != Biome.ROCKY_HIGHLAND.id && e == 2 -> 0xFFE9D298.toInt()
                    else -> baseBiomeColor(b, e, season)
                }

                // Ambient variation & NW sunlit boost
                if (!isWater && fl == 0) {
                    val lightSlope = ((lift - liftSW) + (lift - liftSE)) * 2 + ((hash and 7) - 3) * 3
                    topColor = adjustBrightness(topColor, lightSlope.coerceIn(-22, 26))
                    // Soft Ambient Occlusion shadow if NW or NE neighbor is taller!
                    if (liftNW > lift + 2 || liftNE > lift + 2) {
                        topColor = adjustBrightness(topColor, -18)
                    }
                } else if (isWater) {
                    topColor = adjustBrightness(topColor, ((hash and 7) - 3) * 2)
                }

                if (fr > 0) topColor = blendArgb(topColor, 0xFFDDF4FF.toInt(), 0.6f)
                if (fi > 0) topColor = blendArgb(topColor, 0xFFFF5A1F.toInt(), 0.72f)
                if (lens != DataLens.NORMAL) {
                    topColor = applyLensColor(topColor, lens, e, b, m, fi, fl, gx, gy, world, serviceCenters)
                }

                val owner = ownerGrid[i].toInt()
                val factionCol = if (owner > 0) factionColors[owner] else 0
                if (owner > 0 && !isWater) {
                    topColor = blendArgb(topColor, factionCol, if (lens == DataLens.BORDERS_ROUTES) 0.36f else 0.14f)
                }

                // Check territory borders for crisp 3D edge highlighting
                val bNW = owner > 0 && (gy == 0 || ownerGrid[i - n].toInt() != owner)
                val bNE = owner > 0 && (gx == 0 || ownerGrid[i - 1].toInt() != owner)
                val bSW = owner > 0 && (gx == n - 1 || ownerGrid[i + 1].toInt() != owner)
                val bSE = owner > 0 && (gy == n - 1 || ownerGrid[i + n].toInt() != owner)

                // 2. Draw 3D Left Wall (South-West facing) if taller than SW neighbor or at map edge
                val leftWallH = (lift - liftSW).coerceAtLeast(0)
                if (leftWallH > 0) {
                    val isEdge = gx == n - 1
                    val leftWallBase = when {
                        isEdge && isWater -> 0xFF144A68.toInt()
                        isEdge -> 0xFF6B4E35.toInt() // Warm diorama wood/earth cutaway!
                        e >= 4 -> 0xFF8C8476.toInt()
                        b == Biome.COAST_MANGROVE.id && e == 2 -> 0xFFC8AE78.toInt()
                        else -> 0xFF7D5D42.toInt()
                    }
                    val grassLip = if (!isWater && fl == 0) adjustBrightness(topColor, -14) else leftWallBase
                    drawIsoLeftWall(cx, cy, leftWallH, leftWallBase, grassLip, isEdge)
                }

                // 3. Draw 3D Right Wall (South-East facing, shadowed) if taller than SE neighbor or at map edge
                val rightWallH = (lift - liftSE).coerceAtLeast(0)
                if (rightWallH > 0) {
                    val isEdge = gy == n - 1
                    val rightWallBase = when {
                        isEdge && isWater -> 0xFF0E3750.toInt()
                        isEdge -> 0xFF4C3623.toInt()
                        e >= 4 -> 0xFF676158.toInt()
                        b == Biome.COAST_MANGROVE.id && e == 2 -> 0xFFA48D5E.toInt()
                        else -> 0xFF5A412D.toInt()
                    }
                    val grassLip = if (!isWater && fl == 0) adjustBrightness(topColor, -26) else rightWallBase
                    drawIsoRightWall(cx, cy, rightWallH, rightWallBase, grassLip, isEdge)
                }

                // 4. Draw Textured Top Diamond Face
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
        return bmp.asImageBitmap()
    }

    private fun drawIsoTopDiamond(
        cx: Int, cy: Int, baseCol: Int, b: Int, e: Int, o: Int, fi: Int, fa: Int,
        isWater: Boolean, hasLandNeighbor: Boolean,
        eNW: Int, eNE: Int, eSW: Int, eSE: Int,
        season: Season, hash: Int,
        factionCol: Int, bNW: Boolean, bNE: Boolean, bSW: Boolean, bSE: Boolean
    ) {
        val foamCol = 0xFFD9F7FA.toInt()
        val furrowCol = adjustBrightness(baseCol, -16)
        val grassHighlight = adjustBrightness(baseCol, 18)
        val blossomCol = if (season == Season.FLOWERS) 0xFFFFB5C5.toInt() else 0xFFFFCF56.toInt()
        val oreCol = 0xFFE68332.toInt()

        for (dy in -ISO_HALF_H..ISO_HALF_H) {
            val rowSpan = ((ISO_HALF_H - abs(dy)) * ISO_HALF_W) / ISO_HALF_H
            val py = cy + dy
            if (py !in 0 until BMP_H) continue
            val rowOff = py * BMP_W
            for (dx in -rowSpan..rowSpan) {
                val px = cx + dx
                if (px !in 0 until BMP_W) continue
                var c = baseCol

                // Crisp rim highlight on NW edges / subtle shadow on SE edges for tactile 3D relief
                val onTopLeftEdge = dx <= -rowSpan + 1 && dy <= 0
                val onTopRightEdge = dx >= rowSpan - 1 && dy <= 0
                val onBotLeftEdge = dx <= -rowSpan + 1 && dy > 0
                val onBotRightEdge = dx >= rowSpan - 1 && dy > 0

                if (!isWater) {
                    if (onTopLeftEdge || onTopRightEdge) c = adjustBrightness(c, 16)

                    // Rich painterly micro-textures inside each isometric diamond!
                    when (b) {
                        Biome.FLOODPLAIN.id -> if ((dy and 1) == 0 && abs(dx) < rowSpan - 1) c = furrowCol
                        Biome.DENSE_FOREST.id -> if (((dx + dy + hash) and 3) == 0) c = adjustBrightness(c, -18)
                        Biome.ORCHARD.id -> if (((dx * 3 + dy + hash) and 7) == 0) c = blossomCol
                        Biome.ROCKY_HIGHLAND.id -> {
                            if (o >= 2 && abs(dx) <= 2 && abs(dy) <= 1) c = oreCol
                            else if (((dx + dy * 2 + hash) % 5) == 0) c = adjustBrightness(c, 22)
                        }
                        Biome.MARSH.id -> if (abs(dx) <= 2 && dy == 0 && (hash and 1) == 0) c = 0xFF3E8FA1.toInt()
                        Biome.MEADOW.id -> {
                            if (((dx + hash) and 7) == 0 && dy == ((hash shr 3) and 3) - 1) {
                                c = if (season == Season.FLOWERS) 0xFFFFF2A6.toInt() else grassHighlight
                            }
                        }
                        Biome.ARID_STEPPE.id -> if (dy == 0 && (dx and 1) == 0) c = adjustBrightness(c, 12)
                    }

                    if (fi > 0 && abs(dx) <= 2 && abs(dy) <= 1) {
                        c = if ((dx + dy) % 2 == 0) 0xFFFFD166.toInt() else 0xFFFF4D1A.toInt()
                    } else if (fa == 2 && dx == 0 && dy == 0) {
                        c = 0xFFFFE57F.toInt()
                    } else if (fa == 3 && abs(dx) <= 1 && dy == 0) {
                        c = 0xFF5D3A24.toInt()
                    }

                    // Kingdom border ribbons painted over the 3D surface edges
                    if (factionCol != 0) {
                        val onB = (bNE && onTopLeftEdge) || (bNW && onTopRightEdge) ||
                            (bSW && onBotLeftEdge) || (bSE && onBotRightEdge)
                        if (onB) c = blendArgb(c, factionCol, 0.88f)
                    }
                } else {
                    // Water foam along shore edges
                    if (hasLandNeighbor) {
                        val shore = (eNE > 1 && onTopLeftEdge) || (eNW > 1 && onTopRightEdge) ||
                            (eSW > 1 && onBotLeftEdge) || (eSE > 1 && onBotRightEdge)
                        if (shore && ((dx + dy + hash) and 1) == 0) c = blendArgb(c, foamCol, 0.78f)
                    } else if (fa == 1 && abs(dx) <= 2 && dy == 0) {
                        c = 0xFFB8F2FF.toInt()
                    }
                }

                pixels[rowOff + px] = c
            }
        }
    }

    private fun drawIsoLeftWall(cx: Int, cy: Int, wallH: Int, wallCol: Int, lipCol: Int, isDioramaRim: Boolean) {
        // Left (SW) face runs from (cx - ISO_HALF_W, cy) down-right to (cx, cy + ISO_HALF_H)
        for (dx in -ISO_HALF_W..0) {
            val px = cx + dx
            if (px !in 0 until BMP_W) continue
            val topY = cy + ((dx + ISO_HALF_W) * ISO_HALF_H) / ISO_HALF_W
            for (h in 1..wallH) {
                val py = topY + h
                if (py !in 0 until BMP_H) continue
                val col = when {
                    h <= 2 -> lipCol
                    isDioramaRim && h >= wallH - 3 -> 0xFF3E291A.toInt() // Dark wooden diorama base trim
                    (h % 5 == 0) -> adjustBrightness(wallCol, -12) // Stratified geological band!
                    else -> wallCol
                }
                pixels[py * BMP_W + px] = col
            }
        }
    }

    private fun drawIsoRightWall(cx: Int, cy: Int, wallH: Int, wallCol: Int, lipCol: Int, isDioramaRim: Boolean) {
        // Right (SE) face runs from (cx, cy + ISO_HALF_H) up-right to (cx + ISO_HALF_W, cy)
        for (dx in 0..ISO_HALF_W) {
            val px = cx + dx
            if (px !in 0 until BMP_W) continue
            val topY = cy + ((ISO_HALF_W - dx) * ISO_HALF_H) / ISO_HALF_W
            for (h in 1..wallH) {
                val py = topY + h
                if (py !in 0 until BMP_H) continue
                val col = when {
                    h <= 2 -> lipCol
                    isDioramaRim && h >= wallH - 3 -> 0xFF2B1C11.toInt()
                    (h % 5 == 0) -> adjustBrightness(wallCol, -10)
                    else -> wallCol
                }
                pixels[py * BMP_W + px] = col
            }
        }
    }

    private fun baseBiomeColor(biomeId: Int, elev: Int, season: Season): Int {
        val base = when (biomeId) {
            Biome.FLOODPLAIN.id -> 0xFF6DB85E.toInt()
            Biome.MEADOW.id -> 0xFF87C468.toInt()
            Biome.DENSE_FOREST.id -> 0xFF4B9452.toInt()
            Biome.ORCHARD.id -> 0xFF7BC062.toInt()
            Biome.ROCKY_HIGHLAND.id -> if (elev >= 5) 0xFFD9D0C3.toInt() else 0xFFA9A192.toInt()
            Biome.MARSH.id -> 0xFF5D8E70.toInt()
            Biome.COAST_MANGROVE.id -> 0xFFE6CE93.toInt()
            Biome.ARID_STEPPE.id -> 0xFFDDB26C.toInt()
            else -> 0xFF87C468.toInt()
        }
        return when (season) {
            Season.WATERS -> base
            Season.FLOWERS -> blendArgb(base, 0xFFA8E272.toInt(), 0.14f)
            Season.SUN -> blendArgb(base, 0xFFE8C15A.toInt(), 0.18f)
            Season.MIST -> blendArgb(base, 0xFF6D909C.toInt(), 0.22f)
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

private fun DrawScope.drawIsoWaterWaves(
    world: WorldSnapshot,
    scale: Float,
    t: Float,
    isoToScreen: (Float, Float, Float) -> Offset,
    wPx: Float,
    hPx: Float
) {
    val waveCol = Color.White.copy(alpha = 0.30f)
    val len = (ISO_HALF_W * scale * 0.45f).coerceAtLeast(3f)
    var y = 3
    while (y < WORLD_SIZE - 3) {
        var x = 3
        while (x < WORLD_SIZE - 3) {
            if (world.elevation[y * WORLD_SIZE + x] <= 1) {
                val wave = sin(t * 2.4f + x * 0.6f + y * 0.45f)
                if (wave > 0.35f) {
                    val p = isoToScreen(x.toFloat(), y.toFloat(), BASE_WATER_LIFT.toFloat())
                    if (p.x in -20f..(wPx + 20f) && p.y in -20f..(hPx + 20f)) {
                        drawLine(
                            color = waveCol,
                            start = Offset(p.x - len * wave, p.y),
                            end = Offset(p.x + len * wave, p.y),
                            strokeWidth = (1.6f * scale).coerceIn(1.2f, 3f)
                        )
                    }
                }
            }
            x += 5
        }
        y += 5
    }
}

private fun DrawScope.drawIsoDiplomacyArcs(
    world: WorldSnapshot,
    scale: Float,
    t: Float,
    isoToScreen: (Float, Float, Float) -> Offset
) {
    val pLift = tileLiftPx(world.elevation[world.plazaY * WORLD_SIZE + world.plazaX], 0).toFloat()
    val home = isoToScreen(world.plazaX.toFloat(), world.plazaY.toFloat(), pLift + 8f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), -t * 24f)
    world.neighbors.forEach { n ->
        val nLift = tileLiftPx(world.elevation[n.y * WORLD_SIZE + n.x], 0).toFloat()
        val dest = isoToScreen(n.x.toFloat(), n.y.toFloat(), nLift + 8f)
        val col = when {
            n.hasDispute -> Color(0xFFEF4444)
            n.isAllied -> Color(0xFF34D399)
            n.hasTradeRoute -> Color(0xFFFBBF24)
            else -> return@forEach
        }
        val mid = Offset((home.x + dest.x) * 0.5f, min(home.y, dest.y) - 26f * scale)
        val arc = Path().apply {
            moveTo(home.x, home.y)
            quadraticTo(mid.x, mid.y, dest.x, dest.y)
        }
        drawPath(arc, col.copy(alpha = 0.7f), style = Stroke(width = (2.4f * scale).coerceIn(2f, 4.5f), pathEffect = dash))
    }
}

private fun DrawScope.draw3DTree(
    base: Offset,
    u: Float,
    kind: Int,
    season: Season,
    burning: Boolean,
    frosted: Boolean,
    alpha: Float
) {
    val h = u * 1.15f
    // Cast shadow to SE
    drawOval(
        color = Color(0x400A1920).copy(alpha = 0.25f * alpha),
        topLeft = Offset(base.x - u * 0.1f, base.y - u * 0.12f),
        size = Size(u * 0.9f, u * 0.42f)
    )
    // Trunk
    drawRect(
        color = Color(0xFF6B462B).copy(alpha = alpha),
        topLeft = Offset(base.x - u * 0.11f, base.y - h * 0.35f),
        size = Size(u * 0.22f, h * 0.38f)
    )
    if (kind == 0) {
        // Layered 3D Pine Tree
        val darkLeaf = if (frosted) Color(0xFF9ACBD9) else Color(0xFF215A36)
        val lightLeaf = if (frosted) Color(0xFFDFF4FA) else Color(0xFF39854B)
        for (tier in 0..1) {
            val ty = base.y - h * (0.32f + tier * 0.32f)
            val tw = u * (0.58f - tier * 0.14f)
            val th = h * 0.48f
            val p = Path().apply {
                moveTo(base.x, ty - th)
                lineTo(base.x + tw, ty)
                lineTo(base.x - tw, ty)
                close()
            }
            drawPath(p, (if (tier == 1) lightLeaf else darkLeaf).copy(alpha = alpha))
        }
    } else {
        // Lush 3D Canopy Sphere with NW sun highlight
        val darkLeaf = when {
            frosted -> Color(0xFF9BCAD8)
            season == Season.SUN -> Color(0xFF367834)
            else -> Color(0xFF2A6B3B)
        }
        val lightLeaf = when {
            frosted -> Color(0xFFDFF5FC)
            season == Season.FLOWERS && kind == 2 -> Color(0xFFFFB7C5)
            season == Season.SUN -> Color(0xFF5DA847)
            else -> Color(0xFF479D53)
        }
        drawCircle(darkLeaf.copy(alpha = alpha), radius = u * 0.46f, center = Offset(base.x + u * 0.05f, base.y - h * 0.56f))
        drawCircle(lightLeaf.copy(alpha = alpha), radius = u * 0.38f, center = Offset(base.x - u * 0.07f, base.y - h * 0.65f))
    }
    if (burning) {
        drawCircle(Color(0xFFFF6B1A).copy(alpha = alpha), radius = u * 0.42f, center = Offset(base.x, base.y - h * 0.6f))
    }
}

private fun DrawScope.draw3DStructure(
    s: Structure,
    base: Offset,
    u: Float,
    ownerAccent: Color,
    duskFactor: Float,
    t: Float
) {
    // Ground drop shadow
    drawOval(
        color = Color(0x4808141E),
        topLeft = Offset(base.x - u * 0.65f, base.y - u * 0.25f),
        size = Size(u * 1.65f, u * 0.78f)
    )

    when (s.type) {
        StructureType.GARDEN -> {
            val w = u * 0.85f
            val soil = Path().apply {
                moveTo(base.x, base.y - u * 0.45f)
                lineTo(base.x + w, base.y)
                lineTo(base.x, base.y + u * 0.45f)
                lineTo(base.x - w, base.y)
                close()
            }
            drawPath(soil, Color(0xFF5C4026))
            for (k in -1..1) {
                drawLine(Color(0xFF8BD850), Offset(base.x - u * 0.4f, base.y + k * u * 0.16f), Offset(base.x + u * 0.4f, base.y + k * u * 0.16f), strokeWidth = (u * 0.14f).coerceAtLeast(1.8f))
            }
        }
        StructureType.ROAD -> {
            val road = Path().apply {
                moveTo(base.x, base.y - u * 0.42f)
                lineTo(base.x + u * 0.85f, base.y)
                lineTo(base.x, base.y + u * 0.42f)
                lineTo(base.x - u * 0.85f, base.y)
                close()
            }
            drawPath(road, Color(0xFFCBB998))
        }
        StructureType.BRIDGE, StructureType.MONUMENT_BRIDGE -> {
            val deckColor = if (s.type == StructureType.MONUMENT_BRIDGE) Color(0xFFEDE2C7) else Color(0xFFA67343)
            drawIsoExtrudedBox(base, u * 0.9f, u * 0.45f, u * 0.45f, deckColor, Color(0xFF7B522D), Color(0xFFDFCFAF))
        }
        StructureType.WELL, StructureType.CISTERN -> {
            drawIsoExtrudedBox(base, u * 0.55f, u * 0.28f, u * 0.42f, Color(0xFFD1C9B8), Color(0xFF9E9686), Color(0xFF38BDF8))
        }
        StructureType.DOCK, StructureType.FISHERY, StructureType.CUSTOMS_FERRY -> {
            drawIsoExtrudedBox(base, u * 0.82f, u * 0.40f, u * 0.30f, Color(0xFF9A683B), Color(0xFF6B4624), Color(0xFFB57F4C))
            // Dock bollard + owner pennant
            drawLine(Color(0xFF4A2F18), Offset(base.x, base.y - u * 0.3f), Offset(base.x, base.y - u * 1.15f), strokeWidth = (u * 0.12f).coerceAtLeast(1.5f))
            drawCircle(ownerAccent, radius = u * 0.22f, center = Offset(base.x + u * 0.18f, base.y - u * 1.05f))
        }
        StructureType.MONUMENT_LIGHTHOUSE -> {
            drawIsoExtrudedBox(base, u * 0.58f, u * 0.30f, u * 2.1f, Color(0xFFF6EFE0), Color(0xFFCBBFA8), Color(0xFFC94A38))
            val lanternPos = Offset(base.x, base.y - u * 2.3f)
            drawCircle(Color(0xFFFFE57F), radius = u * 0.32f, center = lanternPos)
            val ang = t * 0.9f
            drawLine(
                color = Color(0xFFFFE57F).copy(alpha = 0.26f + duskFactor * 0.45f),
                start = lanternPos,
                end = Offset(lanternPos.x + cos(ang) * u * 6.5f, lanternPos.y + sin(ang) * u * 3.2f),
                strokeWidth = (u * 0.55f).coerceAtLeast(4f)
            )
        }
        StructureType.PLAZA -> {
            // Grand Civic Stone Courtyard + Tall Town Hall + Banner
            val pad = Path().apply {
                moveTo(base.x, base.y - u * 0.85f)
                lineTo(base.x + u * 1.65f, base.y)
                lineTo(base.x, base.y + u * 0.85f)
                lineTo(base.x - u * 1.65f, base.y)
                close()
            }
            drawPath(pad, Color(0xFFE7DEC9))
            drawPath(pad, ownerAccent, style = Stroke(width = (u * 0.16f).coerceAtLeast(1.8f)))
            drawIsoHouse(base, u * 0.95f, u * 1.15f, Color(0xFFF6EFE2), Color(0xFFD2C6B0), ownerAccent, duskFactor)
        }
        else -> {
            val h = when {
                s.type == StructureType.HOUSE && s.level >= 3 -> u * 1.35f
                s.type == StructureType.HOUSE && s.level == 2 -> u * 1.0f
                s.type.isMonument -> u * 1.6f
                else -> u * 0.88f
            }
            val roofCol = when {
                s.ownerCityId > 0 -> ownerAccent
                s.type == StructureType.HOUSE && s.level >= 3 -> Color(0xFFD99B26)
                s.type == StructureType.MARKET -> Color(0xFFE0523D)
                s.type == StructureType.CLINIC -> Color(0xFF10B981)
                s.type == StructureType.SCHOOL || s.type == StructureType.LIBRARY -> Color(0xFF2563EB)
                s.type == StructureType.MINE_FORGE || s.type == StructureType.QUARRY -> Color(0xFF52606D)
                s.type == StructureType.GRANARY -> Color(0xFFB45309)
                else -> Color(0xFFC45B3B)
            }
            drawIsoHouse(base, u * 0.72f, h, Color(0xFFF5EFE2), Color(0xFFCFC3AC), roofCol, duskFactor)
        }
    }

    if (!s.isComplete) {
        drawCircle(Color(0xFFF59E0B), radius = u * 0.75f, center = base, style = Stroke(width = 2.2f))
    }
    if (s.damaged) {
        drawCircle(Color(0xFFEF4444), radius = u * 0.32f, center = Offset(base.x, base.y - u * 1.5f))
    }
}

private fun DrawScope.drawIsoExtrudedBox(
    base: Offset, hw: Float, hh: Float, height: Float,
    leftCol: Color, rightCol: Color, topCol: Color
) {
    val leftWall = Path().apply {
        moveTo(base.x - hw, base.y)
        lineTo(base.x, base.y + hh)
        lineTo(base.x, base.y + hh - height)
        lineTo(base.x - hw, base.y - height)
        close()
    }
    drawPath(leftWall, leftCol)

    val rightWall = Path().apply {
        moveTo(base.x, base.y + hh)
        lineTo(base.x + hw, base.y)
        lineTo(base.x + hw, base.y - height)
        lineTo(base.x, base.y + hh - height)
        close()
    }
    drawPath(rightWall, rightCol)

    val topFace = Path().apply {
        moveTo(base.x, base.y - hh - height)
        lineTo(base.x + hw, base.y - height)
        lineTo(base.x, base.y + hh - height)
        lineTo(base.x - hw, base.y - height)
        close()
    }
    drawPath(topFace, topCol)
}

private fun DrawScope.drawIsoHouse(
    base: Offset, hw: Float, wallH: Float,
    leftWallCol: Color, rightWallCol: Color, roofCol: Color, duskFactor: Float
) {
    val hh = hw * 0.5f
    drawIsoExtrudedBox(base, hw, hh, wallH, leftWallCol, rightWallCol, roofCol)

    // Pitched 3D Roof Pyramid
    val apex = Offset(base.x, base.y - wallH - hw * 0.72f)
    val leftSlope = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(base.x, base.y + hh - wallH)
        lineTo(base.x - hw, base.y - wallH)
        close()
    }
    drawPath(leftSlope, roofCol)

    val rightSlope = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(base.x + hw, base.y - wallH)
        lineTo(base.x, base.y + hh - wallH)
        close()
    }
    drawPath(rightSlope, Color(roofCol.red * 0.78f, roofCol.green * 0.78f, roofCol.blue * 0.78f, 1f))

    // Glowing amber evening window on front-left sunlit wall
    if (duskFactor > 0.35f && hw > 4f) {
        drawRect(
            color = Color(0xFFFFD166),
            topLeft = Offset(base.x - hw * 0.58f, base.y - wallH * 0.52f),
            size = Size(hw * 0.28f, wallH * 0.28f)
        )
    }
}

private fun DrawScope.draw3DBoat(b: BoatEntity, pos: Offset, u: Float, duskFactor: Float, t: Float) {
    val bob = sin(t * 3.0f + b.id) * 1.6f
    val c = Offset(pos.x, pos.y + bob)
    drawOval(Color.White.copy(alpha = 0.32f), Offset(c.x - u * 0.9f, c.y - u * 0.25f), Size(u * 1.8f, u * 0.65f), style = Stroke(width = 1.5f))
    drawIsoExtrudedBox(c, u * 0.65f, u * 0.28f, u * 0.25f, Color(0xFF8D5524), Color(0xFF5C3515), Color(0xFFA66A36))
    val sail = Path().apply {
        moveTo(c.x, c.y - u * 1.35f)
        lineTo(c.x + u * 0.65f, c.y - u * 0.35f)
        lineTo(c.x - u * 0.15f, c.y - u * 0.25f)
        close()
    }
    drawPath(sail, if (b.isTradeBarge) Color(0xFFFFE4A0) else Color(0xFFFFFBF2))
    if (duskFactor > 0.3f && b.hasLantern) {
        drawLanternHalo(Offset(c.x + u * 0.35f, c.y - u * 0.2f), u * 2.4f, duskFactor * 0.6f)
    }
}

private fun DrawScope.draw3DVillager(r: Resident, pos: Offset, u: Float, selected: Boolean, t: Float) {
    val sz = (u * 0.28f).coerceIn(2.6f, 10.5f)
    val bob = abs(sin(t * 5.2f + r.id * 1.7f)) * (sz * 0.42f)
    val c = Offset(pos.x, pos.y - bob)

    if (selected) {
        drawOval(Color(0xFFFFD166).copy(alpha = 0.36f), Offset(pos.x - sz * 2.4f, pos.y - sz * 1.2f), Size(sz * 4.8f, sz * 2.4f))
        drawOval(Color.White, Offset(pos.x - sz * 2.4f, pos.y - sz * 1.2f), Size(sz * 4.8f, sz * 2.4f), style = Stroke(width = 2.4f))
    }

    drawOval(Color(0x50000000), Offset(pos.x - sz * 0.9f, pos.y - sz * 0.2f), Size(sz * 1.8f, sz * 0.85f))
    drawRoundRect(Color(r.outfitHex), Offset(c.x - sz * 0.6f, c.y - sz * 1.35f), Size(sz * 1.2f, sz * 1.3f), CornerRadius(sz * 0.5f))
    drawCircle(Color(0xFFF6D5B0), radius = sz * 0.58f, center = Offset(c.x, c.y - sz * 1.75f))
    if (r.favorited) {
        drawCircle(Color(0xFFFFD166), radius = sz * 0.42f, center = Offset(c.x, c.y - sz * 2.7f))
    }
    if (r.inspiredDays > 0) {
        drawCircle(Color(0xFF38BDF8), radius = sz * 1.4f, center = Offset(c.x, c.y - sz), style = Stroke(width = 1.6f))
    }
}

private fun DrawScope.draw3DClouds(
    u: Float, t: Float, duskFactor: Float, isoToScreen: (Float, Float, Float) -> Offset
) {
    val cloudCol = if (duskFactor > 0.45f) Color(0x30D8B4FE) else Color(0x46FFFFFF)
    val shadowCol = Color(0x18001524)
    for (i in 0 until 6) {
        val gx = ((i * 19.5f) + t * (0.65f + (i % 3) * 0.25f)) % (WORLD_SIZE + 14f) - 7f
        val gy = 12f + i * 14f
        val ground = isoToScreen(gx, gy, 14f)
        val sky = Offset(ground.x - u * 1.2f, ground.y - u * 4.8f)
        val rx = (4.2f + (i % 3) * 1.8f) * u
        val ry = rx * 0.48f
        if (sky.x + rx < -40f || sky.x - rx > size.width + 40f || sky.y + ry < -40f || sky.y - ry > size.height + 40f) continue
        drawOval(shadowCol, Offset(ground.x - rx * 0.9f, ground.y - ry * 0.8f), Size(rx * 1.8f, ry * 1.6f))
        drawOval(cloudCol, Offset(sky.x - rx, sky.y - ry), Size(rx * 2f, ry * 2f))
        drawOval(cloudCol, Offset(sky.x - rx * 0.45f, sky.y - ry * 1.45f), Size(rx * 1.25f, ry * 1.5f))
    }
}

private fun DrawScope.drawLanternHalo(center: Offset, radius: Float, alpha: Float) {
    if (radius <= 2f) return
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = alpha), Color.Transparent), center = center, radius = radius),
        radius = radius, center = center
    )
}

private fun DrawScope.draw3DVfx(vfx: VfxEvent, center: Offset, u: Float, progress: Float) {
    val inv = 1f - progress
    val rx = (vfx.radius.coerceAtLeast(1.5f) * u * 1.4f) * (0.45f + progress * 1.15f)
    val ry = rx * 0.52f
    when (vfx.kind) {
        "meteor" -> {
            if (progress < 0.35f) {
                drawLine(Color(0xFFFF6B1A), Offset(center.x - size.width * 0.2f, center.y - size.height * 0.42f), center, strokeWidth = 10f)
                drawCircle(Color(0xFFFFE066), radius = 16f, center = center)
            }
            drawOval(Color(0xFFFF5A1F).copy(alpha = inv * 0.6f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFFFD166).copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4.5f))
        }
        "lightning" -> {
            if (progress < 0.45f) {
                val p = Path().apply {
                    moveTo(center.x - 12f, center.y - 250f)
                    lineTo(center.x + 16f, center.y - 160f)
                    lineTo(center.x - 14f, center.y - 75f)
                    lineTo(center.x, center.y)
                }
                drawPath(p, Color(0xFFFFF59D).copy(alpha = inv * 1.3f), style = Stroke(width = 7f))
            }
            drawOval(Color(0xFF38BDF8).copy(alpha = inv * 0.65f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4f))
        }
        "rain", "flood" -> {
            drawOval(Color(0xFF38BDF8).copy(alpha = inv * 0.35f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            for (k in -2..2) {
                val sx = center.x + k * u * 1.1f
                val sy = center.y - (1f - progress) * 46f + k * 9
                drawLine(Color(0xFFBAE6FD).copy(alpha = inv), Offset(sx, sy - 16f), Offset(sx - 4f, sy), strokeWidth = 2.5f)
            }
        }
        else -> {
            val col = if (vfx.kind == "festival") Color(0xFFFFA726) else if (vfx.kind == "inspire") Color(0xFF38BDF8) else Color(0xFFFFD166)
            drawOval(col.copy(alpha = inv * 0.32f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(col.copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4f))
        }
    }
}

private fun DrawScope.drawKingdomNameplates(
    world: WorldSnapshot,
    isoToScreen: (Float, Float, Float) -> Offset,
    unitPx: Float,
    bgPaint: Paint,
    borderPaint: Paint,
    titlePaint: Paint,
    subPaint: Paint,
    rect: RectF
) {
    val nc = drawContext.canvas.nativeCanvas
    val padY = (unitPx * 2.5f).coerceIn(28f, 64f)

    fun drawBadge(pos: Offset, title: String, sub: String, accentArgb: Int) {
        if (pos.x < -140f || pos.x > size.width + 140f || pos.y < -80f || pos.y > size.height + 80f) return
        val textW = max(titlePaint.measureText(title), subPaint.measureText(sub))
        val boxW = textW + 34f
        val boxH = 58f
        val top = pos.y - padY - boxH
        rect.set(pos.x - boxW * 0.5f, top, pos.x + boxW * 0.5f, top + boxH)
        bgPaint.color = android.graphics.Color.argb(218, 14, 28, 36)
        borderPaint.color = accentArgb
        nc.drawRoundRect(rect, 18f, 18f, bgPaint)
        nc.drawRoundRect(rect, 18f, 18f, borderPaint)
        nc.drawText(title, pos.x, top + 27f, titlePaint)
        nc.drawText(sub, pos.x, top + 48f, subPaint)
    }

    val pLift = tileLiftPx(world.elevation[world.plazaY * WORLD_SIZE + world.plazaX], 0).toFloat()
    drawBadge(
        pos = isoToScreen(world.plazaX.toFloat(), world.plazaY.toFloat(), pLift),
        title = "★ ${world.cityName}",
        sub = "Era ${world.era} · ${world.livingResidents().size} hab",
        accentArgb = 0xFF00D4B4.toInt()
    )

    world.neighbors.forEach { n ->
        val nLift = tileLiftPx(world.elevation[n.y * WORLD_SIZE + n.x], 0).toFloat()
        val tag = when {
            n.hasDispute -> "⚔ "
            n.isAllied -> "✦ "
            else -> ""
        }
        drawBadge(
            pos = isoToScreen(n.x.toFloat(), n.y.toFloat(), nLift),
            title = "$tag${n.name}",
            sub = "Era ${n.era} · ${n.population} hab",
            accentArgb = n.bannerColorHex.toInt()
        )
    }
}
