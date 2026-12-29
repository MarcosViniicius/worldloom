package com.milmargens.ui.gl

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.milmargens.sim.*
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min

/**
 * Full-bleed OpenGL ES 3.0 3D Living Planet View integrated cleanly with Jetpack Compose.
 * Includes exact curved-planet raycasting, yaw-aligned touch gestures, 3D building aim/drop,
 * direct resident map-orders, and crisp native-DPI floating Kingdom Nameplates & Diplomacy Arcs.
 */
@Composable
fun DioramaGlView(
    world: WorldSnapshot,
    boats: List<BoatEntity>,
    vfxEvents: List<VfxEvent>,
    lens: DataLens,
    lightMode: LightMode,
    quality: GraphicsQuality,
    reduceMotion: Boolean,
    cameraCenterX: Float,
    cameraCenterY: Float,
    cameraZoom: Float,
    cameraYawDeg: Float,
    selectedResidentId: Int?,
    orderingResidentId: Int?,
    activeBrushRadius: Int?,
    isPaintMode: Boolean,
    selectedBuildType: StructureType? = null,
    onCameraChange: (Float, Float, Float) -> Unit,
    onTileInteract: (Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val camera = remember { GlCameraController() }
    val stateRef = remember { AtomicReference<RenderSceneState?>(null) }
    val renderer = remember { MilMargensGlRenderer(stateRef) }
    var hoverTile by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val arcDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val orderDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
    val arcPath = remember { Path() }

    // Push latest immutable scene snapshot to the GL thread with zero locking!
    stateRef.set(
        RenderSceneState(
            world = world,
            boats = boats,
            vfxEvents = vfxEvents,
            lens = lens,
            lightMode = lightMode,
            quality = quality,
            reduceMotion = reduceMotion,
            cameraCenterX = cameraCenterX,
            cameraCenterY = cameraCenterY,
            cameraZoom = cameraZoom,
            cameraYawDeg = cameraYawDeg,
            selectedResidentId = selectedResidentId,
            hoverTile = hoverTile,
            activeBrushRadius = activeBrushRadius,
            isPaintMode = isPaintMode,
            selectedBuildType = selectedBuildType
        )
    )

    val currentCamX by rememberUpdatedState(cameraCenterX)
    val currentCamY by rememberUpdatedState(cameraCenterY)
    val currentZoom by rememberUpdatedState(cameraZoom)
    val currentBrush by rememberUpdatedState(activeBrushRadius)
    val currentPaintMode by rememberUpdatedState(isPaintMode)
    val currentBuildType by rememberUpdatedState(selectedBuildType)
    val currentOrdering by rememberUpdatedState(orderingResidentId)
    val currentWorld by rememberUpdatedState(world)
    val currentOnCamera by rememberUpdatedState(onCameraChange)
    val currentOnInteract by rememberUpdatedState(onTileInteract)

    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glViewRef?.onResume()
                Lifecycle.Event.ON_PAUSE -> glViewRef?.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Crisp native-DPI Paints for floating Kingdom Nameplates & Selected Resident Tag
    val bannerBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val bannerBorderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f } }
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
            textSize = 23f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(4f, 0f, 2f, android.graphics.Color.argb(210, 8, 16, 26))
        }
    }
    val bannerRect = remember { RectF() }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Real OpenGL ES 3.0 3D Planet Surface
        AndroidView(
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(3)
                    setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                    setRenderer(renderer)
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    preserveEGLContextOnPause = true
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Transparent Gesture & Crisp 2D Nameplate/Arc Overlay (synchronized to 3D Camera VP Matrix!)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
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

                        val downTile = camera.screenToGrid(firstDown.position.x, firstDown.position.y, currentWorld)
                        hoverTile = downTile

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            if (pressed.size >= 2) {
                                moved = true
                                multiTouchUsed = true
                                val zoomChange = event.calculateZoom()
                                val pan = event.calculatePan()
                                val newZoom = (currentZoom * zoomChange).coerceIn(0.45f, 4.2f)
                                val (dGx, dGz) = camera.screenDeltaToWorldPan(pan.x, pan.y)
                                currentOnCamera(currentCamX + dGx, currentCamY + dGz, newZoom)
                                pressed.forEach { if (it.positionChanged()) it.consume() }
                            } else if (!multiTouchUsed) {
                                val ch = pressed.first()
                                val delta = ch.position - ch.previousPosition
                                maxDist = max(maxDist, (ch.position - firstDown.position).getDistance())
                                if (maxDist > 24f) moved = true

                                val painting = currentBrush != null && currentPaintMode && currentOrdering == null
                                if (painting) {
                                    val tile = camera.screenToGrid(ch.position.x, ch.position.y, currentWorld)
                                    hoverTile = tile
                                    val bType = currentBuildType
                                    val isSingleBuildAim = bType != null &&
                                        bType != StructureType.ROAD &&
                                        bType != StructureType.LEVEE &&
                                        bType != StructureType.BRIDGE &&
                                        bType != StructureType.GARDEN
                                    val now = System.currentTimeMillis()
                                    if (!isSingleBuildAim && moved && tile != lastPaintedTile && now - lastPaintTimeMs >= 85L) {
                                        lastPaintedTile = tile
                                        lastPaintTimeMs = now
                                        dragPaintedAny = true
                                        currentOnInteract(tile.first, tile.second, true)
                                    }
                                    if (ch.positionChanged()) ch.consume()
                                } else if (moved) {
                                    val (dGx, dGz) = camera.screenDeltaToWorldPan(delta.x, delta.y)
                                    currentOnCamera(currentCamX + dGx, currentCamY + dGz, currentZoom)
                                    if (ch.positionChanged()) ch.consume()
                                }
                            }
                        }

                        if (!multiTouchUsed) {
                            val upTile = hoverTile ?: downTile
                            val isSingleBuildDrop = currentBuildType != null && currentPaintMode && !dragPaintedAny
                            if (!moved || isSingleBuildDrop) {
                                currentOnInteract(upTile.first, upTile.second, false)
                            }
                        }
                        hoverTile = null
                    }
                }
        ) {
            // Keep camera viewport synchronized for exact 2D nameplate projection
            camera.updateMatrices(
                cameraCenterX,
                cameraCenterY,
                cameraZoom,
                cameraYawDeg,
                size.width.toInt().coerceAtLeast(1),
                size.height.toInt().coerceAtLeast(1)
            )

            // 1. Crisp 3D-Projected Diplomacy, Trade & War Arcs
            val pH = sampleTerrainHeight(world, world.plazaX.toFloat(), world.plazaY.toFloat())
            val homePos = camera.projectToScreen(world.plazaX.toFloat(), pH + 1.8f, world.plazaY.toFloat())
            if (homePos != null) {
                world.neighbors.forEach { nb ->
                    val col = when {
                        nb.hasDispute -> Color(0xFFEF4444)
                        nb.federationMember -> Color(0xFF38BDF8)
                        nb.isAllied -> Color(0xFF34D399)
                        nb.hasTradeRoute -> Color(0xFFFBBF24)
                        else -> return@forEach
                    }
                    val nH = sampleTerrainHeight(world, nb.x.toFloat(), nb.y.toFloat())
                    val destPos = camera.projectToScreen(nb.x.toFloat(), nH + 1.8f, nb.y.toFloat()) ?: return@forEach
                    val midX = (homePos.first + destPos.first) * 0.5f
                    val midY = min(homePos.second, destPos.second) - 36f
                    arcPath.reset()
                    arcPath.moveTo(homePos.first, homePos.second)
                    arcPath.quadraticTo(midX, midY, destPos.first, destPos.second)
                    drawPath(arcPath, col.copy(alpha = 0.78f), style = Stroke(width = 3.2f, pathEffect = arcDashEffect))
                }
            }

            // 2. Razor-Sharp Floating Kingdom Nameplates
            val nc = drawContext.canvas.nativeCanvas
            fun drawBadge(wx: Float, wz: Float, title: String, sub: String, accentArgb: Int) {
                val h = sampleTerrainHeight(world, wx, wz) + 2.8f
                val sp = camera.projectToScreen(wx, h, wz) ?: return
                if (sp.first < -140f || sp.first > size.width + 140f || sp.second < -80f || sp.second > size.height + 80f) return
                val textW = max(bannerTextPaint.measureText(title), bannerSubPaint.measureText(sub))
                val boxW = textW + 28f
                val boxH = 52f
                val top = sp.second - boxH - 12f
                bannerRect.set(sp.first - boxW * 0.5f, top, sp.first + boxW * 0.5f, top + boxH)
                bannerBgPaint.color = android.graphics.Color.argb(215, 11, 23, 33)
                bannerBorderPaint.color = accentArgb
                nc.drawRoundRect(bannerRect, 16f, 16f, bannerBgPaint)
                nc.drawRoundRect(bannerRect, 16f, 16f, bannerBorderPaint)
                nc.drawText(title, sp.first, top + 24f, bannerTextPaint)
                nc.drawText(sub, sp.first, top + 44f, bannerSubPaint)
            }

            drawBadge(
                wx = world.plazaX.toFloat(),
                wz = world.plazaY.toFloat(),
                title = "★ ${world.cityName}",
                sub = "Era ${world.era} · ${world.livingResidents().size} hab · ${world.inventions.size} inv",
                accentArgb = 0xFF14D9B5.toInt()
            )
            world.neighbors.forEach { nb ->
                val tag = when {
                    nb.hasDispute -> "⚔ "
                    nb.federationMember -> "👑 "
                    nb.isAllied -> "✦ "
                    else -> ""
                }
                drawBadge(
                    wx = nb.x.toFloat(),
                    wz = nb.y.toFloat(),
                    title = "$tag${nb.name}",
                    sub = "Era ${nb.era} · ${nb.population} hab",
                    accentArgb = nb.bannerColorHex.toInt()
                )
            }

            // 3. Selected Resident Name & Active Order Destination Marker
            selectedResidentId?.let { id ->
                world.residents.find { it.id == id && it.isAlive }?.let { r ->
                    val h = sampleTerrainHeight(world, r.worldX, r.worldY) + 1.5f
                    camera.projectToScreen(r.worldX, h, r.worldY)?.let { sp ->
                        nc.drawText(r.name, sp.first, sp.second - 14f, residentTagPaint)
                    }
                    if (r.orderTargetX != null && r.orderTargetY != null) {
                        val oh = sampleTerrainHeight(world, r.orderTargetX.toFloat(), r.orderTargetY.toFloat()) + 1.0f
                        val startP = camera.projectToScreen(r.worldX, h - 0.5f, r.worldY)
                        val endP = camera.projectToScreen(r.orderTargetX.toFloat(), oh, r.orderTargetY.toFloat())
                        if (startP != null && endP != null) {
                            drawLine(
                                color = Color(0xFF2DD4BF),
                                start = Offset(startP.first, startP.second),
                                end = Offset(endP.first, endP.second),
                                strokeWidth = 3.5f,
                                pathEffect = orderDashEffect
                            )
                            drawCircle(Color(0xFF2DD4BF), radius = 10f, center = Offset(endP.first, endP.second), style = Stroke(3f))
                        }
                    }
                }
            }
        }
    }
}
