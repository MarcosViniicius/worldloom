package com.milmargens.ui.gl

import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.opengl.GLSurfaceView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.milmargens.R
import com.milmargens.sim.*
import com.milmargens.ui.components.romanEra
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.tr
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.min

/**
 * Full-bleed OpenGL ES 3.0 3D Living Planet View integrated cleanly with Jetpack Compose.
 * Remains alive as a single instance across Home Showcase (gentle orbital spin) and Gameplay
 * (smooth camera dive-in, zero OpenGL context reload or flicker).
 * Includes Atlas Cartographic city banners with zoom-aware LOD, colorblind-safe diplomacy arcs,
 * and configurable camera sensitivity / pan inversion / tap-only painting.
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
    targetCameraZoom: Float = cameraZoom,
    cameraYawDeg: Float,
    selectedResidentId: Int?,
    orderingResidentId: Int?,
    activeBrushRadius: Int?,
    isPaintMode: Boolean,
    selectedBuildType: StructureType? = null,
    isHomeShowcase: Boolean = false,
    isDarkTheme: Boolean = false,
    isColorblindMode: Boolean = false,
    cameraSensitivity: Float = 1.0f,
    invertCameraPan: Boolean = false,
    tapOnlyPaint: Boolean = false,
    onHomeSpin: (Float) -> Unit = {},
    onHomeZoom: (Float) -> Unit = {},
    onOrbit: (Float) -> Unit,
    onCameraChange: (Float, Float, Float) -> Unit,
    onCityInspect: (Int) -> Unit,
    onTileInteract: (Int, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val popSuffix = tr(lang, "hab", "pop")
    val camera = remember { GlCameraController() }
    val stateRef = remember { AtomicReference<RenderSceneState?>(null) }
    val renderer = remember { MilMargensGlRenderer(stateRef) }
    var hoverTile by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val arcDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val orderDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
    val arcPath = remember { Path() }

    // Push latest immutable scene snapshot to the GL thread with zero locking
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
            selectedResidentId = if (isHomeShowcase) null else selectedResidentId,
            hoverTile = if (isHomeShowcase) null else hoverTile,
            activeBrushRadius = if (isHomeShowcase) null else activeBrushRadius,
            isPaintMode = !isHomeShowcase && isPaintMode,
            selectedBuildType = if (isHomeShowcase) null else selectedBuildType,
            isColorblindMode = isColorblindMode,
            isHomeShowcase = isHomeShowcase
        )
    )

    val currentCamX by rememberUpdatedState(cameraCenterX)
    val currentCamY by rememberUpdatedState(cameraCenterY)
    val currentZoom by rememberUpdatedState(targetCameraZoom)
    val currentYaw by rememberUpdatedState(cameraYawDeg)
    val currentBrush by rememberUpdatedState(activeBrushRadius)
    val currentPaintMode by rememberUpdatedState(isPaintMode)
    val currentBuildType by rememberUpdatedState(selectedBuildType)
    val currentOrdering by rememberUpdatedState(orderingResidentId)
    val currentWorld by rememberUpdatedState(world)
    val currentHomeShowcase by rememberUpdatedState(isHomeShowcase)
    val currentSensitivity by rememberUpdatedState(cameraSensitivity.coerceIn(0.5f, 1.8f))
    val currentInvertPan by rememberUpdatedState(invertCameraPan)
    val currentTapOnly by rememberUpdatedState(tapOnlyPaint)
    val currentOnOrbit by rememberUpdatedState(onOrbit)
    val currentOnHomeSpin by rememberUpdatedState(onHomeSpin)
    val currentOnHomeZoom by rememberUpdatedState(onHomeZoom)
    val currentOnCamera by rememberUpdatedState(onCameraChange)
    val currentOnInteract by rememberUpdatedState(onTileInteract)
    val currentOnCityInspect by rememberUpdatedState(onCityInspect)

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

    // Load real bundled Cinzel & Plus Jakarta Sans typefaces for crisp diegetic 3D map banners
    val cinzelTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.cinzel) }.getOrNull()
            ?: Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val sansTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
            ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    val bannerBgPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }
    val bannerOuterBorderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f } }
    val bannerInnerBorderPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.2f } }
    val bannerStemPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.2f } }
    val bannerPinPaint = remember { Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL } }

    val bannerTextPaint = remember(cinzelTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 23f
            typeface = Typeface.create(cinzelTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val bannerSubPaint = remember(sansTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 17.5f
            typeface = Typeface.create(sansTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
    }
    val residentTagPaint = remember(sansTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(248, 242, 228)
            textSize = 22f
            typeface = Typeface.create(sansTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            setShadowLayer(5f, 0f, 2f, android.graphics.Color.argb(220, 12, 20, 24))
        }
    }
    val bannerRect = remember { RectF() }
    val innerRect = remember { RectF() }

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
                    isClickable = false
                    isFocusable = false
                    glViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // 2. Transparent Gesture & Atlas Cartographic 2D Overlay
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag("diorama_canvas")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val firstDown = awaitFirstDown(requireUnconsumed = false)

                        // Interactive Planet Spin & Pinch Zoom right on the Home Showcase!
                        if (currentHomeShowcase) {
                            var homeGestureZoom = currentZoom
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2) {
                                    val zc = event.calculateZoom()
                                    if (zc.isFinite() && zc > 0.01f && kotlin.math.abs(zc - 1f) > 0.001f) {
                                        homeGestureZoom = (homeGestureZoom * zc).coerceIn(0.30f, 1.85f)
                                        currentOnHomeZoom(homeGestureZoom)
                                    }
                                    val pan = event.calculatePan()
                                    if (kotlin.math.abs(pan.x) > 0.4f) {
                                        currentOnHomeSpin(pan.x * 0.22f)
                                    }
                                    pressed.forEach { if (it.positionChanged()) it.consume() }
                                } else {
                                    val ch = pressed.first()
                                    val dx = ch.position.x - ch.previousPosition.x
                                    if (kotlin.math.abs(dx) > 0.5f) {
                                        currentOnHomeSpin(dx * 0.25f)
                                        ch.consume()
                                    }
                                }
                            }
                            return@awaitEachGesture
                        }

                        var moved = false
                        var multiTouchUsed = false
                        var dragPaintedAny = false
                        var maxDist = 0f
                        var lastPaintedTile: Pair<Int, Int>? = null
                        var lastPaintTimeMs = 0L

                        // Local gesture accumulators prevent 120Hz touch events from losing deltas between recompositions!
                        var liveCamX = currentCamX
                        var liveCamY = currentCamY
                        var liveZoom = currentZoom
                        var liveYaw = currentYaw

                        val downTile = camera.screenToGrid(firstDown.position.x, firstDown.position.y, currentWorld)
                        hoverTile = downTile

                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break

                            val panSign = if (currentInvertPan) -1f else 1f
                            val sens = currentSensitivity
                            val worldLimit = currentWorld.gridSize.toFloat()

                            if (pressed.size >= 2) {
                                moved = true
                                multiTouchUsed = true
                                hoverTile = null
                                val p0 = pressed[0]
                                val p1 = pressed[1]
                                val zoomChange = if (p0.previousPressed && p1.previousPressed) {
                                    val prevSpan = (p0.previousPosition - p1.previousPosition).getDistance()
                                    val currSpan = (p0.position - p1.position).getDistance()
                                    if (prevSpan > 8f && currSpan > 8f) currSpan / prevSpan else event.calculateZoom()
                                } else event.calculateZoom()
                                val pan = event.calculatePan()
                                val rotation = event.calculateRotation()
                                if (zoomChange.isFinite() && zoomChange > 0.01f) {
                                    liveZoom = (liveZoom * zoomChange).coerceIn(0.28f, 4.5f)
                                }
                                camera.updateMatrices(
                                    liveCamX,
                                    liveCamY,
                                    liveZoom,
                                    liveYaw,
                                    size.width.coerceAtLeast(1),
                                    size.height.coerceAtLeast(1)
                                )
                                val (dGx, dGz) = camera.screenDeltaToWorldPan(pan.x * sens * panSign, pan.y * sens * panSign)
                                liveCamX = (liveCamX + dGx).coerceIn(0f, worldLimit)
                                liveCamY = (liveCamY + dGz).coerceIn(0f, worldLimit)
                                if (rotation.isFinite() && kotlin.math.abs(rotation) > 0.08f) {
                                    liveYaw = (liveYaw + rotation + 360f) % 360f
                                    currentOnOrbit(rotation)
                                }
                                // Push directly to GL thread for 0ms visual feedback before Compose even recomposes!
                                stateRef.get()?.let { prev ->
                                    stateRef.set(prev.copy(
                                        cameraCenterX = liveCamX,
                                        cameraCenterY = liveCamY,
                                        cameraZoom = liveZoom,
                                        cameraYawDeg = liveYaw,
                                        hoverTile = null
                                    ))
                                }
                                currentOnCamera(liveCamX, liveCamY, liveZoom)
                                pressed.forEach { ch -> ch.consume() }
                            } else {
                                val ch = pressed.first()
                                val delta = ch.position - ch.previousPosition
                                maxDist = max(maxDist, (ch.position - firstDown.position).getDistance())
                                if (maxDist > 20f) moved = true

                                val painting = !multiTouchUsed && currentBrush != null && currentPaintMode && currentOrdering == null
                                if (painting && !currentTapOnly) {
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
                                    camera.updateMatrices(
                                        liveCamX,
                                        liveCamY,
                                        liveZoom,
                                        liveYaw,
                                        size.width.coerceAtLeast(1),
                                        size.height.coerceAtLeast(1)
                                    )
                                    val (dGx, dGz) = camera.screenDeltaToWorldPan(delta.x * sens * panSign, delta.y * sens * panSign)
                                    liveCamX = (liveCamX + dGx).coerceIn(0f, worldLimit)
                                    liveCamY = (liveCamY + dGz).coerceIn(0f, worldLimit)
                                    stateRef.get()?.let { prev ->
                                        stateRef.set(prev.copy(
                                            cameraCenterX = liveCamX,
                                            cameraCenterY = liveCamY,
                                            cameraZoom = liveZoom
                                        ))
                                    }
                                    currentOnCamera(liveCamX, liveCamY, liveZoom)
                                    if (ch.positionChanged()) ch.consume()
                                }
                            }
                        }

                        if (!multiTouchUsed) {
                            val upTile = hoverTile ?: downTile
                            val isSingleBuildDrop = currentBuildType != null && currentPaintMode && !dragPaintedAny && !currentTapOnly
                            if (!moved || isSingleBuildDrop) {
                                val cityBanner = if (!moved && currentOrdering == null &&
                                    (currentBrush == null || !currentPaintMode)) {
                                    camera.bannerAt(currentWorld, firstDown.position.x, firstDown.position.y)
                                } else null
                                if (cityBanner == null) currentOnInteract(upTile.first, upTile.second, false)
                                else currentOnCityInspect(cityBanner)
                            }
                        }
                        hoverTile = null
                    }
                }
        ) {
            if (isHomeShowcase) return@Canvas

            camera.updateMatrices(
                cameraCenterX,
                cameraCenterY,
                cameraZoom,
                cameraYawDeg,
                size.width.toInt().coerceAtLeast(1),
                size.height.toInt().coerceAtLeast(1)
            )

            // 1. 3D-Projected Diplomacy, Trade & War Arcs (Okabe-Ito colorblind-aware)
            val pH = sampleTerrainHeight(world, world.plazaX.toFloat(), world.plazaY.toFloat())
            val homePos = camera.projectToScreen(world.plazaX.toFloat(), pH + 1.8f, world.plazaY.toFloat())
            if (homePos != null && (!world.isSpontaneous || world.residents.isNotEmpty())) {
                world.neighbors.forEach { nb ->
                    val col = when {
                        nb.hasDispute -> if (isColorblindMode) Color(0xFFE67E22) else Color(0xFFD94A4A)
                        nb.federationMember -> Color(0xFF56B4E9)
                        nb.isAllied -> if (isColorblindMode) Color(0xFF56B4E9) else Color(0xFF4CC5B5)
                        nb.hasTradeRoute -> Color(0xFFD9A74A)
                        else -> return@forEach
                    }
                    val nH = sampleTerrainHeight(world, nb.x.toFloat(), nb.y.toFloat())
                    val destPos = camera.projectToScreen(nb.x.toFloat(), nH + 1.8f, nb.y.toFloat()) ?: return@forEach
                    val midX = (homePos.first + destPos.first) * 0.5f
                    val midY = min(homePos.second, destPos.second) - 36f
                    arcPath.reset()
                    arcPath.moveTo(homePos.first, homePos.second)
                    arcPath.quadraticTo(midX, midY, destPos.first, destPos.second)
                    drawPath(arcPath, col.copy(alpha = 0.84f), style = Stroke(width = 3.2f, pathEffect = arcDashEffect))
                }
            } else if (world.isObserving && world.neighbors.size >= 2) {
                for (i in world.neighbors.indices) {
                    val a = world.neighbors[i]
                    val aH = sampleTerrainHeight(world, a.x.toFloat(), a.y.toFloat())
                    val aPos = camera.projectToScreen(a.x.toFloat(), aH + 1.8f, a.y.toFloat()) ?: continue
                    for (j in i + 1 until world.neighbors.size) {
                        val b = world.neighbors[j]
                        val rel = a.profile.diplomacy[b.id] ?: b.profile.diplomacy[a.id] ?: 0
                        val activeTrade = world.caravans.any {
                            (it.fromCityId == a.id && it.toCityId == b.id) || (it.fromCityId == b.id && it.toCityId == a.id)
                        }
                        val col = when {
                            rel <= -50 -> if (isColorblindMode) Color(0xFFE67E22) else Color(0xFFD94A4A)
                            rel >= 55 -> if (isColorblindMode) Color(0xFF56B4E9) else Color(0xFF4CC5B5)
                            activeTrade -> Color(0xFFD9A74A)
                            else -> continue
                        }
                        val bH = sampleTerrainHeight(world, b.x.toFloat(), b.y.toFloat())
                        val bPos = camera.projectToScreen(b.x.toFloat(), bH + 1.8f, b.y.toFloat()) ?: continue
                        val midX = (aPos.first + bPos.first) * 0.5f
                        val midY = min(aPos.second, bPos.second) - 32f
                        arcPath.reset()
                        arcPath.moveTo(aPos.first, aPos.second)
                        arcPath.quadraticTo(midX, midY, bPos.first, bPos.second)
                        drawPath(arcPath, col.copy(alpha = 0.80f), style = Stroke(width = 2.8f, pathEffect = arcDashEffect))
                    }
                }
            }

            // 2. Atlas Cartographic City Banners with Progressive Zoom LOD & Brass Pin Stem
            val nc = drawContext.canvas.nativeCanvas
            val distantLod = cameraZoom < 0.78f
            val bgColor = if (isDarkTheme) android.graphics.Color.argb(228, 16, 28, 32) else android.graphics.Color.argb(236, 244, 236, 220)
            val titleColor = if (isDarkTheme) android.graphics.Color.rgb(244, 236, 220) else android.graphics.Color.rgb(30, 25, 20)
            val subColor = if (isDarkTheme) android.graphics.Color.rgb(203, 191, 169) else android.graphics.Color.rgb(74, 63, 51)
            val brassArgb = if (isDarkTheme) android.graphics.Color.rgb(217, 167, 74) else android.graphics.Color.rgb(143, 98, 20)
            val brassHairArgb = if (isDarkTheme) android.graphics.Color.argb(120, 217, 167, 74) else android.graphics.Color.argb(120, 143, 98, 20)

            fun drawAtlasBanner(wx: Float, wz: Float, title: String, sub: String?, accentArgb: Int) {
                val anchorH = sampleTerrainHeight(world, wx, wz) + 2.1f
                val anchor = camera.projectToScreen(wx, anchorH, wz) ?: return
                if (anchor.first < -160f || anchor.first > size.width + 160f || anchor.second < -90f || anchor.second > size.height + 90f) return

                bannerTextPaint.color = titleColor
                bannerSubPaint.color = subColor
                val titleW = bannerTextPaint.measureText(title)
                val subW = if (sub != null) bannerSubPaint.measureText(sub) else 0f
                val boxW = max(titleW, subW) + 34f
                val boxH = if (sub != null) 54f else 34f
                val stemH = if (distantLod) 14f else 20f
                val top = anchor.second - stemH - boxH

                // Brass pin & stem connecting banner to town plaza
                bannerStemPaint.color = brassArgb
                bannerPinPaint.color = accentArgb
                nc.drawLine(anchor.first, anchor.second, anchor.first, top + boxH, bannerStemPaint)
                nc.drawCircle(anchor.first, anchor.second, 4.5f, bannerPinPaint)

                // Double-bordered parchment/obsidian plaque
                bannerRect.set(anchor.first - boxW * 0.5f, top, anchor.first + boxW * 0.5f, top + boxH)
                innerRect.set(bannerRect.left + 4f, bannerRect.top + 4f, bannerRect.right - 4f, bannerRect.bottom - 4f)
                bannerBgPaint.color = bgColor
                bannerOuterBorderPaint.color = accentArgb
                bannerInnerBorderPaint.color = brassHairArgb

                nc.drawRoundRect(bannerRect, 10f, 10f, bannerBgPaint)
                nc.drawRoundRect(bannerRect, 10f, 10f, bannerOuterBorderPaint)
                nc.drawRoundRect(innerRect, 7f, 7f, bannerInnerBorderPaint)

                if (sub != null) {
                    nc.drawText(title, anchor.first, top + 24f, bannerTextPaint)
                    nc.drawText(sub, anchor.first, top + 44f, bannerSubPaint)
                } else {
                    nc.drawText(title, anchor.first, top + 24f, bannerTextPaint)
                }
            }

            val playerAccent = if (isDarkTheme) 0xFF4CC5B5.toInt() else 0xFF0A5E56.toInt()
            if (!world.isSpontaneous || world.residents.isNotEmpty()) drawAtlasBanner(
                wx = world.plazaX.toFloat(),
                wz = world.plazaY.toFloat(),
                title = if (distantLod) "✦ ${world.cityName.uppercase()} · ${romanEra(world.era)}" else "✦ ${world.cityName.uppercase()}",
                sub = if (distantLod) null else "Era ${romanEra(world.era)} · ${world.livingResidents().size} $popSuffix",
                accentArgb = playerAccent
            )
            world.neighbors.forEach { nb ->
                val tag = when {
                    nb.hasDispute -> "⚔ "
                    nb.profile.rebelOriginId != null -> "▲ "
                    nb.profile.protectorCityId != null -> "◇ "
                    nb.federationMember -> "♛ "
                    nb.isAllied -> "✦ "
                    else -> "◆ "
                }
                drawAtlasBanner(
                    wx = nb.x.toFloat(),
                    wz = nb.y.toFloat(),
                    title = "$tag${nb.name.uppercase()}",
                    sub = if (distantLod) null else "Era ${romanEra(nb.era)} · ${nb.population} $popSuffix",
                    accentArgb = nb.bannerColorHex.toInt()
                )
            }

            // 3. Selected Resident Nameplate & Active Order Path
            selectedResidentId?.let { id ->
                world.residentWithId(id)?.takeIf { it.isAlive }?.let { r ->
                    val h = sampleTerrainHeight(world, r.worldX, r.worldY) + 1.6f
                    camera.projectToScreen(r.worldX, h, r.worldY)?.let { sp ->
                        val label = r.name
                        val tw = residentTagPaint.measureText(label) + 22f
                        bannerRect.set(sp.first - tw * 0.5f, sp.second - 36f, sp.first + tw * 0.5f, sp.second - 10f)
                        bannerBgPaint.color = android.graphics.Color.argb(215, 16, 28, 32)
                        bannerOuterBorderPaint.color = brassArgb
                        nc.drawRoundRect(bannerRect, 8f, 8f, bannerBgPaint)
                        nc.drawRoundRect(bannerRect, 8f, 8f, bannerOuterBorderPaint)
                        nc.drawText(label, sp.first, sp.second - 17f, residentTagPaint)
                    }
                    if (r.orderTargetX != null && r.orderTargetY != null) {
                        val oh = sampleTerrainHeight(world, r.orderTargetX.toFloat(), r.orderTargetY.toFloat()) + 1.0f
                        val startP = camera.projectToScreen(r.worldX, h - 0.5f, r.worldY)
                        val endP = camera.projectToScreen(r.orderTargetX.toFloat(), oh, r.orderTargetY.toFloat())
                        if (startP != null && endP != null) {
                            drawLine(
                                color = Color(0xFFD9A74A),
                                start = Offset(startP.first, startP.second),
                                end = Offset(endP.first, endP.second),
                                strokeWidth = 3.5f,
                                pathEffect = orderDashEffect
                            )
                            drawCircle(Color(0xFFD9A74A), radius = 10f, center = Offset(endP.first, endP.second), style = Stroke(3f))
                        }
                    }
                }
            }
        }
    }
}
