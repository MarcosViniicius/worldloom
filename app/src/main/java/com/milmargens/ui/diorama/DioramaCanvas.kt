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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import com.milmargens.sim.*
import kotlinx.coroutines.isActive
import kotlin.math.*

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
    selectedBuildType: StructureType? = null,
    onCameraChange: (Float, Float, Float) -> Unit,
    onTileInteract: (Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val neighborBorderKey = remember(world.neighbors, world.playerTerritoryRadius) {
        world.neighbors.fold(world.playerTerritoryRadius) { acc, n ->
            acc * 31 + n.id * 17 + n.territoryRadius + n.x * 3 + n.y * 7
        }
    }
    val terrainBitmap: Bitmap = remember(
        world.worldId,
        world.terrainRevision,
        world.season,
        lens,
        neighborBorderKey
    ) {
        IsometricTerrainRenderer.render(world, lens)
    }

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
    val currentBuildType by rememberUpdatedState(selectedBuildType)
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
    val treeSpots = remember(world.worldId, world.terrainRevision) {
        val spots = mutableListOf<Triple<Int, Int, Int>>()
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
    val faunaSpots = remember(world.worldId, world.terrainRevision) {
        val list = mutableListOf<Triple<Int, Int, Int>>()
        for (y in 2 until WORLD_SIZE - 2 step 2) {
            for (x in 2 until WORLD_SIZE - 2 step 2) {
                val fa = world.faunaKind[y * WORLD_SIZE + x]
                if (fa > 0) list += Triple(x, y, fa)
            }
        }
        list
    }

    // Reusable buffers for drawBitmapMesh (zero per-frame allocations!)
    val meshVerts = remember { FloatArray((MESH_COLS + 1) * (MESH_ROWS + 1) * 2) }
    val meshColors = remember { IntArray((MESH_COLS + 1) * (MESH_ROWS + 1)) }
    val meshPaint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }

    val bannerBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val bannerBorderPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f }
    }
    val bannerTextPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val bannerSubPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(225, 240, 234)
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
    }
    val residentTagPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 2f, android.graphics.Color.argb(200, 10, 18, 28))
        }
    }
    val bannerRect = remember { RectF() }

    val duskFactor = when (lightMode) {
        LightMode.MORNING_SUN -> 0f
        LightMode.LANTERN_DUSK -> 0.82f
        LightMode.AUTO_CYCLE -> when (world.turnPhase) {
            TurnPhase.DAWN -> 0.14f
            TurnPhase.WORK -> 0f
            TurnPhase.DISTRIBUTION -> 0.22f
            TurnPhase.CLOSING -> 0.72f
        }
    }

    val skyBrush = remember(duskFactor, world.season) {
        if (duskFactor > 0.45f) {
            Brush.verticalGradient(listOf(Color(0xFF030712), Color(0xFF0A192F), Color(0xFF0D2842)))
        } else if (world.season == Season.MIST) {
            Brush.verticalGradient(listOf(Color(0xFF0F263B), Color(0xFF1F4E6E), Color(0xFF12364E)))
        } else {
            Brush.verticalGradient(listOf(Color(0xFF081B33), Color(0xFF154B75), Color(0xFF0E3859)))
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
                    var multiTouchUsed = false
                    var dragPaintedAny = false
                    var maxDist = 0f
                    var lastPaintedTile: Pair<Int, Int>? = null
                    var lastPaintTimeMs = 0L

                    val wPx = size.width.toFloat().coerceAtLeast(1f)
                    val hPx = size.height.toFloat().coerceAtLeast(1f)

                    fun screenToGrid(pos: Offset): Pair<Int, Int> {
                        val globeR = GlobeProjection.globeRadiusPx(wPx, hPx, currentZoom)
                        val raw = GlobeProjection.unproject(pos, wPx, hPx, globeR)
                        val scale = (min(wPx, hPx) / 620f) * currentZoom
                        val camBmpX = ORIGIN_X + (currentCamX - currentCamY) * ISO_HALF_W
                        val camBmpY = ORIGIN_Y + (currentCamX + currentCamY) * ISO_HALF_H - 12f
                        val bx = (raw.x - wPx * 0.5f) / scale + camBmpX
                        val by = (raw.y - hPx * 0.5f) / scale + camBmpY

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
                                if (ndx + ndy <= 1.15f) {
                                    val depth = (gx + gy) * 10 + lift
                                    if (depth > bestDepth) {
                                        bestDepth = depth
                                        bestTile = gx to gy
                                    }
                                }
                            }
                        }
                        if (bestTile != null) return bestTile

                        val sum = (by + 12f - ORIGIN_Y) / ISO_HALF_H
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
                            multiTouchUsed = true
                            val zoomChange = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            val oldZoom = currentZoom
                            val newZoom = (oldZoom * zoomChange).coerceIn(0.45f, 4.2f)
                            val oldScale = (min(wPx, hPx) / 620f) * oldZoom
                            val newScale = (min(wPx, hPx) / 620f) * newZoom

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
                        } else if (!multiTouchUsed) {
                            val ch = pressed.first()
                            val delta = ch.position - ch.previousPosition
                            maxDist = max(maxDist, (ch.position - firstDown.position).getDistance())
                            if (maxDist > 26f) moved = true

                            val painting = currentBrush != null && currentPaintMode
                            if (painting) {
                                val tile = screenToGrid(ch.position)
                                hoverGrid = tile
                                val buildType = currentBuildType
                                val isSingleBuildingAim = buildType != null &&
                                    buildType != StructureType.ROAD &&
                                    buildType != StructureType.LEVEE &&
                                    buildType != StructureType.BRIDGE &&
                                    buildType != StructureType.GARDEN
                                val now = System.currentTimeMillis()
                                // Continuous paint for Powers & line structures; drag-to-aim preview for single buildings!
                                if (!isSingleBuildingAim && moved && tile != lastPaintedTile && now - lastPaintTimeMs >= 90L) {
                                    lastPaintedTile = tile
                                    lastPaintTimeMs = now
                                    dragPaintedAny = true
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

                    // On release: fire tap OR drop aimed single building on hovered tile!
                    if (!multiTouchUsed) {
                        val upTile = hoverGrid ?: downTile
                        val isSingleBuildDrop = currentBuildType != null && currentPaintMode && !dragPaintedAny
                        if (!moved || isSingleBuildDrop) {
                            currentOnInteract(upTile.first, upTile.second, false)
                        }
                    }
                    hoverGrid = null
                }
            }
    ) {
        val t = frameTimeSec.floatValue
        val scale = (min(size.width, size.height) / 620f) * cameraZoom
        val globeR = GlobeProjection.globeRadiusPx(size.width, size.height, cameraZoom)
        val camBmpX = ORIGIN_X + (cameraCenterX - cameraCenterY) * ISO_HALF_W
        val camBmpY = ORIGIN_Y + (cameraCenterX + cameraCenterY) * ISO_HALF_H - 12f
        val dstLeft = size.width * 0.5f - camBmpX * scale
        val dstTop = size.height * 0.5f - camBmpY * scale

        fun isoToScreen(gx: Float, gy: Float, liftPx: Float = 12f): Offset {
            val bx = ORIGIN_X + (gx - gy) * ISO_HALF_W
            val by = ORIGIN_Y + (gx + gy) * ISO_HALF_H - liftPx
            val raw = Offset(dstLeft + bx * scale, dstTop + by * scale)
            return GlobeProjection.project(raw, size.width, size.height, globeR)
        }

        // 0. Celestial Cosmos + Curved 3D Planetary Earth Sphere & Fresnel Atmospheric Halo
        val pNorth = isoToScreen(0f, 0f, BASE_WATER_LIFT.toFloat())
        val pSouth = isoToScreen((WORLD_SIZE - 1).toFloat(), (WORLD_SIZE - 1).toFloat(), BASE_WATER_LIFT.toFloat())
        val pWest = isoToScreen(0f, (WORLD_SIZE - 1).toFloat(), BASE_WATER_LIFT.toFloat())
        val pEast = isoToScreen((WORLD_SIZE - 1).toFloat(), 0f, BASE_WATER_LIFT.toFloat())
        val planetCenter = Offset((pWest.x + pEast.x) * 0.5f, (pNorth.y + pSouth.y) * 0.5f)
        val planetRadius = max(
            max(hypot(pNorth.x - planetCenter.x, pNorth.y - planetCenter.y), hypot(pSouth.x - planetCenter.x, pSouth.y - planetCenter.y)),
            max(hypot(pWest.x - planetCenter.x, pWest.y - planetCenter.y), hypot(pEast.x - planetCenter.x, pEast.y - planetCenter.y))
        ) * 1.12f
        drawPlanetaryBackdrop(size.width, size.height, planetCenter, planetRadius, duskFactor, t)

        // 1. Fold-Free Smooth 3D Spherical-Curvature Terrain Mesh (single native call, zero GC!)
        drawCurvedPlanetTerrainMesh(
            bitmap = terrainBitmap,
            dstLeft = dstLeft,
            dstTop = dstTop,
            dstW = BMP_W * scale,
            dstH = BMP_H * scale,
            wPx = size.width,
            hPx = size.height,
            globeR = globeR,
            duskFactor = duskFactor,
            verts = meshVerts,
            colors = meshColors,
            paint = meshPaint
        )

        // 2. Animated 3D Water Wave Crests & Sun Glints
        if (!reduceMotion && scale >= 0.68f) {
            drawIsoWaterWaves(world, scale, t, ::isoToScreen, size.width, size.height)
        }

        // 3. Diplomacy Trade & War Arcs arching above the curved planet
        drawIsoDiplomacyArcs(world, scale, t, ::isoToScreen)

        // 4. Viewport-Culled Layered Swaying 3D Trees
        val unitPx = ISO_HALF_W * scale
        val treeAlpha = ((scale - 0.50f) / 0.52f).coerceIn(0f, 1f)
        if (treeAlpha > 0.05f) {
            treeSpots.forEach { (tx, ty, kind) ->
                val idx = ty * WORLD_SIZE + tx
                if (occupied.contains(idx)) return@forEach
                val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
                val p = isoToScreen(tx.toFloat(), ty.toFloat(), lift)
                if (p.x < -34f || p.x > size.width + 34f || p.y < -48f || p.y > size.height + 44f) return@forEach
                draw3DTree(p, unitPx, kind, world.season, world.fireTimer[idx] > 0, world.frostTimer[idx] > 0, treeAlpha, t, tx * 31 + ty)
            }
        }

        // 5. Living Wildlife (jumping fish ripples, butterflies, roaming wild boars)
        if (scale >= 0.78f) {
            drawFaunaLife(world, faunaSpots, unitPx, t, ::isoToScreen, size.width, size.height)
        }

        // 6. Painter-Sorted Handcrafted 3D Architectural Miniatures (24+ distinct silhouettes!)
        structuresByDepth.forEach { s ->
            if (!world.inBounds(s.x, s.y)) return@forEach
            val idx = s.y * WORLD_SIZE + s.x
            val lift = if (s.type.onWater) BASE_WATER_LIFT.toFloat() else tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
            val p = isoToScreen(s.x.toFloat(), s.y.toFloat(), lift)
            if (p.x < -84f || p.x > size.width + 84f || p.y < -120f || p.y > size.height + 80f) return@forEach
            val ownerAccent = if (s.ownerCityId == 0) Color(0xFF00A896) else (neighborColorMap[s.ownerCityId] ?: Color(0xFFD97706))
            draw3DStructure(s, p, unitPx, ownerAccent, duskFactor, t)
        }

        // 7. 3D Wooden Sailboats with billowing sails & wake
        boats.forEach { b ->
            val p = isoToScreen(b.x, b.y, BASE_WATER_LIFT.toFloat())
            if (p.x < -48f || p.x > size.width + 48f || p.y < -48f || p.y > size.height + 48f) return@forEach
            draw3DBoat(b, p, unitPx, duskFactor, t)
        }

        // 8. Expressive Articulated 3D Citizens (directional facing, tools, cargo & live emotes!)
        if (scale >= 0.62f) {
            world.residents.forEach { r ->
                if (!r.isAlive) return@forEach
                val rx = r.worldX.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val ry = r.worldY.roundToInt().coerceIn(0, WORLD_SIZE - 1)
                val idx = ry * WORLD_SIZE + rx
                val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
                val p = isoToScreen(r.worldX, r.worldY, lift)
                if (p.x < -40f || p.x > size.width + 40f || p.y < -58f || p.y > size.height + 48f) return@forEach
                draw3DVillager(r, p, unitPx, r.id == selectedResidentId, t, residentTagPaint)
            }
        }

        // 9. Warm Dusk Lantern Atmosphere & Radial City Glows
        if (duskFactor > 0.06f) {
            drawRect(Color(0xFF06101F).copy(alpha = duskFactor * 0.34f))
            val pIdx = world.plazaY * WORLD_SIZE + world.plazaX
            val pLift = tileLiftPx(world.elevation[pIdx], 0).toFloat()
            drawLanternHalo(isoToScreen(world.plazaX.toFloat(), world.plazaY.toFloat(), pLift), unitPx * 6.0f, duskFactor * 0.62f)
            world.neighbors.forEach { n ->
                val nIdx = n.y * WORLD_SIZE + n.x
                val nLift = tileLiftPx(world.elevation[nIdx], 0).toFloat()
                drawLanternHalo(isoToScreen(n.x.toFloat(), n.y.toFloat(), nLift), unitPx * 4.8f, duskFactor * 0.50f)
            }
            structuresByDepth.forEach { s ->
                if (s.isComplete && (s.type == StructureType.MONUMENT_LIGHTHOUSE || s.type == StructureType.TAVERN || s.type == StructureType.MARKET || s.type == StructureType.MINE_FORGE)) {
                    val idx = s.y * WORLD_SIZE + s.x
                    val p = isoToScreen(s.x.toFloat(), s.y.toFloat(), tileLiftPx(world.elevation[idx], 0).toFloat())
                    if (p.x in -64f..(size.width + 64f) && p.y in -64f..(size.height + 64f)) {
                        drawLanternHalo(p, unitPx * (if (s.type == StructureType.MONUMENT_LIGHTHOUSE) 7.8f else 3.2f), duskFactor * 0.62f)
                    }
                }
            }
        }

        // 10. Soft 3D Drifting Clouds with Ground Shadows
        draw3DClouds(unitPx, t, duskFactor, ::isoToScreen)

        // 11. Dramatic Multi-Layered Power, Miracle & Festival VFX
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

        // 12. Floating Kingdom Banners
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

        // 13. 3D Isometric Brush Ring OR Aimed Blueprint Hologram under finger
        val hover = hoverGrid
        if (activeBrushRadius != null && isPaintMode && hover != null) {
            val idx = hover.second * WORLD_SIZE + hover.first
            val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
            val center = isoToScreen(hover.first.toFloat(), hover.second.toFloat(), lift)
            if (selectedBuildType != null) {
                val validSpot = canPreviewBuild(world, selectedBuildType, hover.first, hover.second)
                val ghostCol = if (validSpot) Color(0xFF2DD4BF) else Color(0xFFEF4444)
                val pad = isoDiamond(center, unitPx * 1.15f, unitPx * 0.60f)
                drawPath(pad, ghostCol.copy(alpha = 0.36f))
                drawPath(pad, ghostCol, style = Stroke(width = 3.2f))
                drawIsoExtrudedBox(center, unitPx * 0.72f, unitPx * 0.36f, unitPx * 0.96f, ghostCol.copy(alpha = 0.50f), ghostCol.copy(alpha = 0.35f), ghostCol.copy(alpha = 0.65f))
            } else {
                val rad = activeBrushRadius.coerceAtLeast(1) + 0.5f
                val rx = rad * unitPx * 1.4f
                val ry = rad * unitPx * 0.7f
                drawOval(Color(0xFFFFD166).copy(alpha = 0.24f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
                drawOval(Color(0xFFFFD166), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 3.2f))
            }
        }
    }
}

private fun canPreviewBuild(w: WorldSnapshot, type: StructureType, x: Int, y: Int): Boolean {
    if (!w.inBounds(x, y)) return false
    if (w.structures.any { it.x == x && it.y == y }) return false
    val isWater = w.elevation[w.idx(x, y)] <= 1
    val isCoast = type == StructureType.DOCK || type == StructureType.FISHERY || type == StructureType.CUSTOMS_FERRY
    val nearWater = (-1..1).any { dy -> (-1..1).any { dx -> w.inBounds(x + dx, y + dy) && w.elevation[w.idx(x + dx, y + dy)] <= 1 } }
    return when {
        isCoast -> isWater || nearWater
        type.onWater -> isWater
        else -> !isWater
    }
}

/**
 * Renders a crisp deep-cosmos starfield + a grand, smooth 3D curved planetary ocean horizon
 * with a luminous cyan-turquoise Fresnel atmospheric glow curving around the Earth!
 */
private fun DrawScope.drawPlanetaryBackdrop(
    wPx: Float,
    hPx: Float,
    planetCenter: Offset,
    planetRadius: Float,
    duskFactor: Float,
    t: Float
) {
    // Twinkling celestial starfield in cosmic void
    val starAlpha = (0.48f + duskFactor * 0.46f).coerceIn(0.36f, 0.94f)
    for (i in 0 until 64) {
        val sx = (((i * 7919) xor 0x3A1) % 997) / 997f * wPx
        val sy = (((i * 6271) xor 0x7F5) % 991) / 991f * hPx
        val twinkle = 0.55f + 0.45f * sin(t * 1.8f + i * 1.37f)
        drawCircle(
            color = Color(0xFFE0F2FE).copy(alpha = starAlpha * twinkle * 0.78f),
            radius = if (i % 5 == 0) 2.2f else 1.25f,
            center = Offset(sx, sy)
        )
    }

    val safeRadius = planetRadius.coerceAtLeast(180f)
    // Outer Atmospheric Fresnel Limb Halo curving cleanly around the entire planet
    val atmoRadius = safeRadius + (safeRadius * 0.085f).coerceIn(32f, 96f)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.86f to Color.Transparent,
                0.93f to (if (duskFactor > 0.45f) Color(0xFF38BDF8) else Color(0xFF7DD3FC)).copy(alpha = 0.42f),
                0.97f to Color(0xFFBAE6FD).copy(alpha = 0.24f),
                1.00f to Color.Transparent
            ),
            center = planetCenter,
            radius = atmoRadius
        ),
        radius = atmoRadius,
        center = planetCenter
    )

    // Seamless Curved 3D Planetary Ocean Sphere matching the terrain water palette
    val oceanCenter = if (duskFactor > 0.45f) Color(0xFF0A2E47) else Color(0xFF0E4F73)
    val oceanMid = if (duskFactor > 0.45f) Color(0xFF0C3B5B) else Color(0xFF15698F)
    val oceanLimb = if (duskFactor > 0.45f) Color(0xFF145982) else Color(0xFF32A5C4)
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.00f to oceanCenter,
                0.76f to oceanMid,
                0.94f to oceanLimb,
                0.99f to Color(0xFF7DD3FC).copy(alpha = 0.72f),
                1.00f to Color(0xFFBAE6FD).copy(alpha = 0.25f)
            ),
            center = planetCenter,
            radius = safeRadius
        ),
        radius = safeRadius,
        center = planetCenter
    )
}

/**
 * Projects the isometric voxel terrain bitmap onto the exact, strictly monotonic 3D sphere mesh.
 * ZERO folding, ZERO self-intersection, gentle 3D limb lighting!
 */
private fun DrawScope.drawCurvedPlanetTerrainMesh(
    bitmap: Bitmap,
    dstLeft: Float,
    dstTop: Float,
    dstW: Float,
    dstH: Float,
    wPx: Float,
    hPx: Float,
    globeR: Float,
    duskFactor: Float,
    verts: FloatArray,
    colors: IntArray,
    paint: Paint
) {
    val cx = wPx * 0.5f
    val cy = hPx * 0.5f
    var vi = 0
    var ci = 0

    for (row in 0..MESH_ROWS) {
        val v = row.toFloat() / MESH_ROWS
        val rawY = dstTop + v * dstH
        for (col in 0..MESH_COLS) {
            val u = col.toFloat() / MESH_COLS
            val rawX = dstLeft + u * dstW
            val warped = GlobeProjection.project(Offset(rawX, rawY), wPx, hPx, globeR)
            verts[vi++] = warped.x
            verts[vi++] = warped.y

            // Gentle spherical Lambertian limb shading based on radial angle from screen center
            val dist = hypot(warped.x - cx, warped.y - cy)
            val norm = (dist / (max(wPx, hPx) * 0.85f)).coerceIn(0f, 1.15f)
            val shade = (1f - norm * norm * (0.18f + duskFactor * 0.12f)).coerceIn(0.68f, 1f)
            val r = (255f * (shade * (1f - norm * 0.05f))).toInt().coerceIn(0, 255)
            val g = (255f * (shade * (1f - norm * 0.01f))).toInt().coerceIn(0, 255)
            val b = (255f * shade).toInt().coerceIn(0, 255)
            colors[ci++] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    drawContext.canvas.nativeCanvas.drawBitmapMesh(
        bitmap,
        MESH_COLS,
        MESH_ROWS,
        verts,
        0,
        colors,
        0,
        paint
    )
}

private fun DrawScope.drawIsoWaterWaves(
    world: WorldSnapshot,
    scale: Float,
    t: Float,
    isoToScreen: (Float, Float, Float) -> Offset,
    wPx: Float,
    hPx: Float
) {
    val waveCol = Color.White.copy(alpha = 0.36f)
    val len = (ISO_HALF_W * scale * 0.50f).coerceAtLeast(3f)
    var y = 3
    while (y < WORLD_SIZE - 3) {
        var x = 3
        while (x < WORLD_SIZE - 3) {
            if (world.elevation[y * WORLD_SIZE + x] <= 1) {
                val wave = sin(t * 2.1f + x * 0.55f + y * 0.42f)
                if (wave > 0.34f) {
                    val p = isoToScreen(x.toFloat(), y.toFloat(), BASE_WATER_LIFT.toFloat())
                    if (p.x in -20f..(wPx + 20f) && p.y in -20f..(hPx + 20f)) {
                        drawLine(
                            color = waveCol,
                            start = Offset(p.x - len * wave, p.y),
                            end = Offset(p.x + len * wave, p.y),
                            strokeWidth = (1.6f * scale).coerceIn(1.2f, 3f),
                            cap = StrokeCap.Round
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
    val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), -t * 22f)
    world.neighbors.forEach { n ->
        val nLift = tileLiftPx(world.elevation[n.y * WORLD_SIZE + n.x], 0).toFloat()
        val dest = isoToScreen(n.x.toFloat(), n.y.toFloat(), nLift + 8f)
        val col = when {
            n.hasDispute -> Color(0xFFEF4444)
            n.isAllied -> Color(0xFF34D399)
            n.hasTradeRoute -> Color(0xFFFBBF24)
            else -> return@forEach
        }
        val mid = Offset((home.x + dest.x) * 0.5f, min(home.y, dest.y) - 34f * scale)
        val arc = Path().apply {
            moveTo(home.x, home.y)
            quadraticTo(mid.x, mid.y, dest.x, dest.y)
        }
        drawPath(arc, col.copy(alpha = 0.76f), style = Stroke(width = (2.5f * scale).coerceIn(2f, 4.5f), pathEffect = dash))
    }
}

private fun DrawScope.draw3DClouds(
    u: Float, t: Float, duskFactor: Float, isoToScreen: (Float, Float, Float) -> Offset
) {
    val cloudCol = if (duskFactor > 0.45f) Color(0x28D8B4FE) else Color(0x3EFFFFFF)
    val shadowCol = Color(0x16001524)
    for (i in 0 until 6) {
        val gx = ((i * 19.5f) + t * (0.45f + (i % 3) * 0.16f)) % (WORLD_SIZE + 14f) - 7f
        val gy = 12f + i * 14f
        val ground = isoToScreen(gx, gy, 14f)
        val sky = Offset(ground.x - u * 1.2f, ground.y - u * 5.2f)
        val rx = (4.2f + (i % 3) * 1.8f) * u
        val ry = rx * 0.48f
        if (sky.x + rx < -40f || sky.x - rx > size.width + 40f || sky.y + ry < -40f || sky.y - ry > size.height + 40f) continue
        drawOval(shadowCol, Offset(ground.x - rx * 0.9f, ground.y - ry * 0.8f), Size(rx * 1.8f, ry * 1.6f))
        drawOval(cloudCol, Offset(sky.x - rx, sky.y - ry), Size(rx * 2f, ry * 2f))
        drawOval(cloudCol, Offset(sky.x - rx * 0.45f, sky.y - ry * 1.45f), Size(rx * 1.25f, ry * 1.5f))
    }
}

private fun DrawScope.draw3DVfx(vfx: VfxEvent, center: Offset, u: Float, progress: Float) {
    val inv = 1f - progress
    val rx = (vfx.radius.coerceAtLeast(1.8f) * u * 1.45f) * (0.40f + progress * 1.20f)
    val ry = rx * 0.52f
    when (vfx.kind) {
        "meteor" -> {
            if (progress < 0.35f) {
                drawLine(Color(0xFFFF6B1A), Offset(center.x - size.width * 0.22f, center.y - size.height * 0.45f), center, strokeWidth = 11f, cap = StrokeCap.Round)
                drawCircle(Color(0xFFFFE066), radius = 18f, center = center)
            }
            drawOval(Color(0xFFFF5A1F).copy(alpha = inv * 0.58f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFFFFD166).copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4.5f))
        }
        "lightning" -> {
            if (progress < 0.45f) {
                val p = Path().apply {
                    moveTo(center.x - 14f, center.y - 260f)
                    lineTo(center.x + 18f, center.y - 165f)
                    lineTo(center.x - 16f, center.y - 80f)
                    lineTo(center.x, center.y)
                }
                drawPath(p, Color(0xFFFFF59D).copy(alpha = (inv * 1.4f).coerceAtMost(1f)), style = Stroke(width = 7.5f))
            }
            drawOval(Color(0xFF38BDF8).copy(alpha = inv * 0.65f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4f))
        }
        "rain", "flood" -> {
            drawOval(Color(0xFF38BDF8).copy(alpha = inv * 0.36f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            for (k in -3..3) {
                val sx = center.x + k * u * 0.9f
                val sy = center.y - (1f - progress) * 52f + k * 8
                drawLine(Color(0xFFBAE6FD).copy(alpha = inv), Offset(sx, sy - 18f), Offset(sx - 5f, sy), strokeWidth = 2.6f, cap = StrokeCap.Round)
            }
        }
        "frost" -> {
            drawOval(Color(0xFFBAE6FD).copy(alpha = inv * 0.42f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color.White.copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 3.5f))
        }
        "heal", "peace" -> {
            drawOval(Color(0xFF34D399).copy(alpha = inv * 0.35f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(Color(0xFF6EE7B7).copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4f))
        }
        else -> {
            val col = if (vfx.kind == "festival") Color(0xFFFFA726) else if (vfx.kind == "inspire") Color(0xFF38BDF8) else Color(0xFFFFD166)
            drawOval(col.copy(alpha = inv * 0.34f), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f))
            drawOval(col.copy(alpha = inv), Offset(center.x - rx, center.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(width = 4.2f))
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
    val padY = (unitPx * 2.6f).coerceIn(28f, 64f)

    fun drawBadge(pos: Offset, title: String, sub: String, accentArgb: Int) {
        if (pos.x < -140f || pos.x > size.width + 140f || pos.y < -80f || pos.y > size.height + 80f) return
        val textW = max(titlePaint.measureText(title), subPaint.measureText(sub))
        val boxW = textW + 30f
        val boxH = 54f
        val top = pos.y - padY - boxH
        rect.set(pos.x - boxW * 0.5f, top, pos.x + boxW * 0.5f, top + boxH)
        bgPaint.color = android.graphics.Color.argb(218, 12, 24, 34)
        borderPaint.color = accentArgb
        nc.drawRoundRect(rect, 16f, 16f, bgPaint)
        nc.drawRoundRect(rect, 16f, 16f, borderPaint)
        nc.drawText(title, pos.x, top + 25f, titlePaint)
        nc.drawText(sub, pos.x, top + 45f, subPaint)
    }

    val pLift = tileLiftPx(world.elevation[world.plazaY * WORLD_SIZE + world.plazaX], 0).toFloat()
    drawBadge(
        pos = isoToScreen(world.plazaX.toFloat(), world.plazaY.toFloat(), pLift),
        title = "★ ${world.cityName}",
        sub = "Era ${world.era} · ${world.livingResidents().size} hab",
        accentArgb = 0xFF14D9B5.toInt()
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
