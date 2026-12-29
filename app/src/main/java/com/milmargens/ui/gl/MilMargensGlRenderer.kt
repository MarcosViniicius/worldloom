package com.milmargens.ui.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.milmargens.sim.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

internal data class RenderSceneState(
    val world: WorldSnapshot,
    val boats: List<BoatEntity>,
    val vfxEvents: List<VfxEvent>,
    val lens: DataLens,
    val lightMode: LightMode,
    val quality: GraphicsQuality,
    val reduceMotion: Boolean,
    val cameraCenterX: Float,
    val cameraCenterY: Float,
    val cameraZoom: Float,
    val cameraYawDeg: Float,
    val selectedResidentId: Int?,
    val hoverTile: Pair<Int, Int>?,
    val activeBrushRadius: Int?,
    val isPaintMode: Boolean,
    val selectedBuildType: StructureType?,
    val isHomeShowcase: Boolean = false
)

/**
 * Lightweight, zero-GC-churn OpenGL ES 3.0 3D Planet & Diorama Renderer for Mil Margens.
 *
 * Optimizations:
 * - Dedicated GL-thread camera instance (zero data race with UI thread!).
 * - All uniform locations cached once on surface creation (zero glGetUniformLocation per frame!).
 * - Single-draw-call merged terrain VBO + 32x32 water mesh + hardware-instanced 3D models.
 * - Reusable off-heap FloatBuffers inside FloatArrayBuilder (zero ByteBuffer.allocateDirect per frame!).
 * - Pre-baked tree heights/scales/yaws and capped 30 FPS frame pacing so mobile GPUs & emulators stay silky smooth.
 */
internal class MilMargensGlRenderer(
    private val stateRef: AtomicReference<RenderSceneState?>
) : GLSurfaceView.Renderer {

    private val glCamera = GlCameraController()
    private var viewportW = 1
    private var viewportH = 1

    private var skyProgram = 0
    private var terrainProgram = 0
    private var waterProgram = 0
    private var instancedProgram = 0
    private var particleProgram = 0

    // Cached Uniform Locations (zero string lookups per frame!)
    private var uSkyDusk = -1; private var uSkyTime = -1; private var uSkyZoom = -1
    private var uSkySeason = -1; private var uSkyLightning = -1

    private var uTerViewProj = -1; private var uTerCamTarget = -1; private var uTerPlanetR = -1
    private var uTerSunDir = -1; private var uTerSunColor = -1; private var uTerSkyColor = -1
    private var uTerGroundColor = -1; private var uTerDusk = -1; private var uTerTime = -1
    private var uTerLensMode = -1; private var uTerLightning = -1; private var uTerPlayerBorder = -1
    private var uTerLanternCount = -1; private var uTerLanterns = -1

    private var uWatViewProj = -1; private var uWatCamTarget = -1; private var uWatPlanetR = -1
    private var uWatCamPos = -1; private var uWatSunDir = -1; private var uWatDusk = -1
    private var uWatTime = -1; private var uWatLanternCount = -1; private var uWatLanterns = -1

    private var uInstViewProj = -1; private var uInstCamTarget = -1; private var uInstPlanetR = -1
    private var uInstTime = -1; private var uInstSunDir = -1; private var uInstSunColor = -1
    private var uInstSkyColor = -1; private var uInstGroundColor = -1; private var uInstDusk = -1
    private var uInstLightning = -1

    private var uPartViewProj = -1; private var uPartCamTarget = -1; private var uPartPlanetR = -1

    private val terrainManager = GlTerrainManager()
    private val meshLib = GlMeshLibrary()
    private var instanceVbo = 0
    private var particleVbo = 0

    private var startTimeNs = System.nanoTime()
    private var lastFrameEndNs = 0L

    private class CachedTree(
        val x: Int, val z: Int, val y: Float,
        val kind: MeshKind, val scale: Float, val yaw: Float, val phase: Float
    )
    private class CachedFauna(val x: Int, val z: Int, val kind: Int)

    private var cachedTreeWorldId = ""
    private var cachedTreeRev = -1
    private var treeSpots: List<CachedTree> = emptyList()
    private var faunaSpots: List<CachedFauna> = emptyList()

    // Reusable per-frame scratch buffers (zero heap or native ByteBuffer churn!)
    private val instanceBatches = HashMap<MeshKind, FloatArrayBuilder>(MeshKind.entries.size)
    private val particleFloats = FloatArrayBuilder(2048)
    private val lanternArray = FloatArray(6 * 4)
    private val neighborColors = HashMap<Int, Long>(16)
    private val occupiedTiles = HashSet<Int>(256)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        // Keep culling disabled so no procedural face, roof, or water surface can ever be clipped
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        terrainManager.resetForNewContext()
        cachedTreeWorldId = ""
        cachedTreeRev = -1

        skyProgram = GlShaderLib.buildSkyProgram()
        terrainProgram = GlShaderLib.buildTerrainProgram()
        waterProgram = GlShaderLib.buildWaterProgram()
        instancedProgram = GlShaderLib.buildInstancedProgram()
        particleProgram = GlShaderLib.buildParticleProgram()

        cacheUniformLocations()

        meshLib.buildAll()
        val vbos = IntArray(2)
        GLES30.glGenBuffers(2, vbos, 0)
        instanceVbo = vbos[0]
        particleVbo = vbos[1]
        startTimeNs = System.nanoTime()
        lastFrameEndNs = 0L
    }

    private fun cacheUniformLocations() {
        uSkyDusk = GLES30.glGetUniformLocation(skyProgram, "uDusk")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")
        uSkyZoom = GLES30.glGetUniformLocation(skyProgram, "uZoom")
        uSkySeason = GLES30.glGetUniformLocation(skyProgram, "uSeason")
        uSkyLightning = GLES30.glGetUniformLocation(skyProgram, "uLightning")

        uTerViewProj = GLES30.glGetUniformLocation(terrainProgram, "uViewProj")
        uTerCamTarget = GLES30.glGetUniformLocation(terrainProgram, "uCamTarget")
        uTerPlanetR = GLES30.glGetUniformLocation(terrainProgram, "uPlanetR")
        uTerSunDir = GLES30.glGetUniformLocation(terrainProgram, "uSunDir")
        uTerSunColor = GLES30.glGetUniformLocation(terrainProgram, "uSunColor")
        uTerSkyColor = GLES30.glGetUniformLocation(terrainProgram, "uSkyColor")
        uTerGroundColor = GLES30.glGetUniformLocation(terrainProgram, "uGroundColor")
        uTerDusk = GLES30.glGetUniformLocation(terrainProgram, "uDusk")
        uTerTime = GLES30.glGetUniformLocation(terrainProgram, "uTime")
        uTerLensMode = GLES30.glGetUniformLocation(terrainProgram, "uLensMode")
        uTerLightning = GLES30.glGetUniformLocation(terrainProgram, "uLightning")
        uTerPlayerBorder = GLES30.glGetUniformLocation(terrainProgram, "uPlayerBorder")
        uTerLanternCount = GLES30.glGetUniformLocation(terrainProgram, "uLanternCount")
        uTerLanterns = GLES30.glGetUniformLocation(terrainProgram, "uLanterns")

        uWatViewProj = GLES30.glGetUniformLocation(waterProgram, "uViewProj")
        uWatCamTarget = GLES30.glGetUniformLocation(waterProgram, "uCamTarget")
        uWatPlanetR = GLES30.glGetUniformLocation(waterProgram, "uPlanetR")
        uWatCamPos = GLES30.glGetUniformLocation(waterProgram, "uCamPos")
        uWatSunDir = GLES30.glGetUniformLocation(waterProgram, "uSunDir")
        uWatDusk = GLES30.glGetUniformLocation(waterProgram, "uDusk")
        uWatTime = GLES30.glGetUniformLocation(waterProgram, "uTime")
        uWatLanternCount = GLES30.glGetUniformLocation(waterProgram, "uLanternCount")
        uWatLanterns = GLES30.glGetUniformLocation(waterProgram, "uLanterns")

        uInstViewProj = GLES30.glGetUniformLocation(instancedProgram, "uViewProj")
        uInstCamTarget = GLES30.glGetUniformLocation(instancedProgram, "uCamTarget")
        uInstPlanetR = GLES30.glGetUniformLocation(instancedProgram, "uPlanetR")
        uInstTime = GLES30.glGetUniformLocation(instancedProgram, "uTime")
        uInstSunDir = GLES30.glGetUniformLocation(instancedProgram, "uSunDir")
        uInstSunColor = GLES30.glGetUniformLocation(instancedProgram, "uSunColor")
        uInstSkyColor = GLES30.glGetUniformLocation(instancedProgram, "uSkyColor")
        uInstGroundColor = GLES30.glGetUniformLocation(instancedProgram, "uGroundColor")
        uInstDusk = GLES30.glGetUniformLocation(instancedProgram, "uDusk")
        uInstLightning = GLES30.glGetUniformLocation(instancedProgram, "uLightning")

        uPartViewProj = GLES30.glGetUniformLocation(particleProgram, "uViewProj")
        uPartCamTarget = GLES30.glGetUniformLocation(particleProgram, "uCamTarget")
        uPartPlanetR = GLES30.glGetUniformLocation(particleProgram, "uPlanetR")
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = stateRef.get() ?: return

        // Gentle frame pacing keeps GPU/emulator cool & UI thread 100% responsive!
        val targetFrameMs = when (st.quality) {
            GraphicsQuality.HIGH -> 25L      // ~40 FPS
            GraphicsQuality.BALANCED -> 33L  // ~30 FPS
            GraphicsQuality.ECONOMY -> 45L   // ~22 FPS
        }
        val frameStartNs = System.nanoTime()
        if (lastFrameEndNs > 0L) {
            val elapsedMs = (frameStartNs - lastFrameEndNs) / 1_000_000L
            if (elapsedMs < targetFrameMs) {
                try {
                    Thread.sleep(targetFrameMs - elapsedMs)
                } catch (_: InterruptedException) {
                }
            }
        }

        val world = st.world
        val nowMs = System.currentTimeMillis()
        val elapsedSec = if (st.reduceMotion) 0f else ((System.nanoTime() - startTimeNs) / 1_000_000_000f)

        val effectiveYaw = if (st.isHomeShowcase && !st.reduceMotion) {
            (st.cameraYawDeg + elapsedSec * 6.5f) % 360f
        } else {
            st.cameraYawDeg
        }
        glCamera.updateMatrices(
            st.cameraCenterX,
            st.cameraCenterY,
            st.cameraZoom,
            effectiveYaw,
            viewportW,
            viewportH
        )

        val dusk = when (st.lightMode) {
            LightMode.MORNING_SUN -> 0.0f
            LightMode.LANTERN_DUSK -> 0.85f
            LightMode.AUTO_CYCLE -> {
                val slowCycle = (sin(elapsedSec * 0.032f - 0.6f) * 0.5f + 0.5f)
                val phaseNudge = if (world.turnPhase == TurnPhase.CLOSING) 0.16f else 0.0f
                (slowCycle * 0.78f + phaseNudge).coerceIn(0f, 0.88f)
            }
        }

        var lightningFlash = 0f
        for (vfx in st.vfxEvents) {
            if (vfx.kind == "lightning" || vfx.kind == "meteor") {
                val p = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
                if (p < 0.25f) lightningFlash = max(lightningFlash, 1f - p * 4f)
            }
        }

        terrainManager.ensureUpToDate(world, st.lens)
        ensureNatureCaches(world)
        val lanternCount = if (dusk > 0.08f) collectLanterns(world) else 0

        GLES30.glClearColor(0.03f, 0.08f, 0.16f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Cosmic Starfield & Planetary Atmosphere
        drawSky(dusk, elapsedSec, st.cameraZoom, world.season.ordinal.toFloat(), lightningFlash)

        // Directional Sun / Moon lighting vectors
        val sunAngle = 0.78f + dusk * 1.15f
        val sunX = cos(sunAngle) * 0.75f
        val sunY = (0.86f - dusk * 0.42f).coerceAtLeast(0.32f)
        val sunZ = sin(sunAngle) * 0.55f
        val sunR = lerp(1.00f, 0.94f, dusk)
        val sunG = lerp(0.95f, 0.64f, dusk)
        val sunB = lerp(0.84f, 0.44f, dusk)
        val skyR = lerp(0.56f, 0.20f, dusk)
        val skyG = lerp(0.76f, 0.30f, dusk)
        val skyB = lerp(0.96f, 0.52f, dusk)
        val gndR = lerp(0.36f, 0.12f, dusk)
        val gndG = lerp(0.34f, 0.14f, dusk)
        val gndB = lerp(0.28f, 0.20f, dusk)

        // 2. 3D Sculpted Curved Terrain (1 single draw call!)
        drawTerrainPass(
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB,
            dusk, elapsedSec, st.lens.ordinal.toFloat(), lightningFlash,
            world.plazaX.toFloat(), world.plazaY.toFloat(), world.playerTerritoryRadius.toFloat(),
            lanternCount
        )

        // 3. Animated 3D Water Surface
        drawWaterPass(sunX, sunY, sunZ, dusk, elapsedSec, lanternCount)

        // 4. Hardware-Instanced 3D Objects
        buildAndDrawInstances(
            st, dusk, elapsedSec,
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB, lightningFlash
        )

        // 5. Dynamic 3D Weather & Power VFX Particles
        drawParticlesPass(st, elapsedSec, nowMs, dusk)

        lastFrameEndNs = System.nanoTime()
    }

    private fun drawSky(dusk: Float, time: Float, zoom: Float, seasonOrd: Float, lightning: Float) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniform1f(uSkyDusk, dusk)
        GLES30.glUniform1f(uSkyTime, time)
        GLES30.glUniform1f(uSkyZoom, zoom)
        GLES30.glUniform1f(uSkySeason, seasonOrd)
        GLES30.glUniform1f(uSkyLightning, lightning)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawTerrainPass(
        sunX: Float, sunY: Float, sunZ: Float,
        sunR: Float, sunG: Float, sunB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        gndR: Float, gndG: Float, gndB: Float,
        dusk: Float, time: Float, lensOrd: Float, lightning: Float,
        plazaX: Float, plazaZ: Float, territoryRadius: Float,
        lanternCount: Int
    ) {
        GLES30.glUseProgram(terrainProgram)
        GLES30.glUniformMatrix4fv(uTerViewProj, 1, false, glCamera.vpMatrix, 0)
        GLES30.glUniform2f(uTerCamTarget, glCamera.targetX, glCamera.targetZ)
        GLES30.glUniform1f(uTerPlanetR, glCamera.planetRadius)
        GLES30.glUniform3f(uTerSunDir, sunX, sunY, sunZ)
        GLES30.glUniform3f(uTerSunColor, sunR, sunG, sunB)
        GLES30.glUniform3f(uTerSkyColor, skyR, skyG, skyB)
        GLES30.glUniform3f(uTerGroundColor, gndR, gndG, gndB)
        GLES30.glUniform1f(uTerDusk, dusk)
        GLES30.glUniform1f(uTerTime, time)
        GLES30.glUniform1f(uTerLensMode, lensOrd)
        GLES30.glUniform1f(uTerLightning, lightning)
        GLES30.glUniform3f(uTerPlayerBorder, plazaX, plazaZ, territoryRadius)
        GLES30.glUniform1i(uTerLanternCount, lanternCount)
        if (lanternCount > 0) {
            GLES30.glUniform4fv(uTerLanterns, lanternCount, lanternArray, 0)
        }
        terrainManager.drawTerrain()
    }

    private fun drawWaterPass(sunX: Float, sunY: Float, sunZ: Float, dusk: Float, time: Float, lanternCount: Int) {
        GLES30.glUseProgram(waterProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniformMatrix4fv(uWatViewProj, 1, false, glCamera.vpMatrix, 0)
        GLES30.glUniform2f(uWatCamTarget, glCamera.targetX, glCamera.targetZ)
        GLES30.glUniform1f(uWatPlanetR, glCamera.planetRadius)
        GLES30.glUniform3f(uWatCamPos, glCamera.camPosX, glCamera.camPosY, glCamera.camPosZ)
        GLES30.glUniform3f(uWatSunDir, sunX, sunY, sunZ)
        GLES30.glUniform1f(uWatDusk, dusk)
        GLES30.glUniform1f(uWatTime, time)
        GLES30.glUniform1i(uWatLanternCount, lanternCount)
        if (lanternCount > 0) {
            GLES30.glUniform4fv(uWatLanterns, lanternCount, lanternArray, 0)
        }
        terrainManager.drawWater()
        GLES30.glDepthMask(true)
    }

    private fun buildAndDrawInstances(
        st: RenderSceneState,
        dusk: Float,
        time: Float,
        sunX: Float, sunY: Float, sunZ: Float,
        sunR: Float, sunG: Float, sunB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        gndR: Float, gndG: Float, gndB: Float,
        lightning: Float
    ) {
        instanceBatches.values.forEach { it.clear() }
        val world = st.world
        val cx = glCamera.targetX
        val cz = glCamera.targetZ
        val cullRadius = when (st.quality) {
            GraphicsQuality.HIGH -> 68f
            GraphicsQuality.BALANCED -> 54f
            GraphicsQuality.ECONOMY -> 42f
        } / st.cameraZoom.coerceIn(0.6f, 2.5f)
        val cullR2 = (cullRadius * cullRadius).coerceAtLeast(950f)

        neighborColors.clear()
        for (nb in world.neighbors) neighborColors[nb.id] = nb.bannerColorHex
        occupiedTiles.clear()
        for (s in world.structures) occupiedTiles.add(s.y * WORLD_SIZE + s.x)

        val glowBase = (dusk * 1.15f + (if (world.festivalDaysLeft > 0) 0.55f else 0.12f)).coerceIn(0.10f, 1.25f)

        // 1. Structures (100% flush with rendered smoothed terrain heightmap!)
        for (s in world.structures) {
            if (!world.inBounds(s.x, s.y)) continue
            val dx = s.x - cx; val dz = s.y - cz
            if (dx * dx + dz * dz > cullR2 * 1.5f) continue
            val h = if (s.type.onWater) WATER_LEVEL_Y else terrainManager.sampleSmoothedHeight(s.x.toFloat(), s.y.toFloat())
            val kind = meshLib.meshForStructure(s.type, s.level, s.isComplete)
            val accentHex = if (s.ownerCityId == 0) 0xFF14B8A6L else (neighborColors[s.ownerCityId] ?: 0xFFD97706L)
            val scale = when {
                s.type.isMonument -> 1.32f
                s.type == StructureType.PLAZA -> 1.18f
                s.type == StructureType.MARKET || s.type == StructureType.SCHOOL || s.type == StructureType.LIBRARY -> 1.06f
                else -> 0.94f
            }
            val yaw = ((s.x * 17 + s.y * 31) and 3) * (PI.toFloat() * 0.5f)
            val em = if (s.type == StructureType.MINE_FORGE || s.type == StructureType.MONUMENT_LIGHTHOUSE) max(0.85f, glowBase) else glowBase
            pushInstanceHex(kind, s.x.toFloat(), h, s.y.toFloat(), scale, yaw, accentHex, s.id.toFloat(), 0f, em, 1f)
        }

        // 2. Pre-cached Swaying 3D Trees (LOD adapted to quality & zoom, capped for silky FPS!)
        val treeStep = when {
            st.quality == GraphicsQuality.ECONOMY -> 3
            st.quality == GraphicsQuality.BALANCED -> 1
            else -> 1
        }
        val maxTrees = when (st.quality) {
            GraphicsQuality.HIGH -> 320
            GraphicsQuality.BALANCED -> 230
            GraphicsQuality.ECONOMY -> 120
        }
        var leafR = 0.28f; var leafG = 0.64f; var leafB = 0.28f
        when (world.season) {
            Season.FLOWERS -> { leafR = 0.32f; leafG = 0.70f; leafB = 0.30f }
            Season.SUN -> { leafR = 0.36f; leafG = 0.62f; leafB = 0.24f }
            Season.MIST -> { leafR = 0.76f; leafG = 0.58f; leafB = 0.24f }
            Season.WATERS -> { leafR = 0.22f; leafG = 0.58f; leafB = 0.30f }
        }
        val sway = if (st.reduceMotion) 0f else 0.042f
        var treesDrawn = 0
        var ti = 0
        while (ti < treeSpots.size && treesDrawn < maxTrees) {
            val t = treeSpots[ti]
            ti += treeStep
            val idx = t.z * WORLD_SIZE + t.x
            if (occupiedTiles.contains(idx)) continue
            val dx = t.x - cx; val dz = t.z - cz
            if (dx * dx + dz * dz > cullR2) continue
            val r: Float; val g: Float; val b: Float
            when {
                world.fireTimer[idx] > 0 -> { r = 0.95f; g = 0.35f; b = 0.10f }
                world.frostTimer[idx] > 0 -> { r = 0.86f; g = 0.94f; b = 1.0f }
                else -> { r = leafR; g = leafG; b = leafB }
            }
            pushInstance(t.kind, t.x.toFloat(), t.y, t.z.toFloat(), t.scale, t.yaw, r, g, b, t.phase, sway, 0f, 1f)
            treesDrawn++
        }

        // 3. Articulated 3D Citizens
        if (st.cameraZoom >= 0.60f) {
            for (res in world.residents) {
                if (!res.isAlive) continue
                val dx = res.worldX - cx; val dz = res.worldY - cz
                if (dx * dx + dz * dz > cullR2) continue
                val h = terrainManager.sampleSmoothedHeight(res.worldX, res.worldY)
                val moveDx = res.targetX - res.worldX
                val moveDz = res.targetY - res.worldY
                val moving = (moveDx * moveDx + moveDz * moveDz) > 0.01f
                val yaw = if (moving) atan2(moveDx, moveDz) else (res.id * 1.1f)
                val bounce = if (moving && !st.reduceMotion) -0.09f else 0f
                val sc = if (res.age < 12) 0.56f else 0.78f
                pushInstanceHex(MeshKind.VILLAGER, res.worldX, h, res.worldY, sc, yaw, res.outfitHex, res.id * 0.7f, bounce, 0f, 1f)

                if (res.id == st.selectedResidentId) {
                    pushInstance(MeshKind.RING_CURSOR, res.worldX, h + 0.06f, res.worldY, 0.75f, time * 1.4f, 0.10f, 0.88f, 0.76f, 0f, 0f, 0.9f, 0.92f)
                }
            }
        }

        // 4. 3D Wooden Sailboats & Trade Convoys
        for (boat in st.boats) {
            val yaw = atan2(boat.dx, boat.dy)
            val sc = if (boat.isTradeBarge) 1.05f else 0.78f
            val rock = if (st.reduceMotion) 0f else 0.035f
            pushInstanceHex(MeshKind.BOAT, boat.x, WATER_LEVEL_Y - 0.05f, boat.y, sc, yaw, boat.bannerHex, boat.id * 1.3f, rock, glowBase, 1f)
        }
        for (convoy in world.convoys) {
            val yaw = atan2(convoy.targetX - convoy.x, convoy.targetY - convoy.y)
            val h = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(convoy.x, convoy.y))
            pushInstanceHex(MeshKind.BOAT, convoy.x, h, convoy.y, 1.12f, yaw, convoy.bannerHex, convoy.id * 0.9f, 0.03f, 0.85f, 1f)
        }

        // 5. Military & Guard Squads
        for (sq in world.squads) {
            val h = terrainManager.sampleSmoothedHeight(sq.x, sq.y)
            val yaw = atan2(sq.targetX - sq.x, sq.targetY - sq.y)
            val bounce = if (st.reduceMotion) 0f else if (sq.isClashing) -0.14f else -0.07f
            pushInstanceHex(MeshKind.SQUAD, sq.x, h, sq.y, 1.08f, yaw, sq.bannerHex, sq.id * 0.8f, bounce, 0.4f, 1f)
        }

        // 6. Living Fauna (close zoom only)
        if (st.cameraZoom >= 1.10f && st.quality != GraphicsQuality.ECONOMY) {
            for (f in faunaSpots) {
                val dx = f.x - cx; val dz = f.z - cz
                if (dx * dx + dz * dz > cullR2 * 0.50f) continue
                val wanderX = f.x + sin(time * 0.7f + f.x) * 0.55f
                val wanderZ = f.z + cos(time * 0.6f + f.z) * 0.55f
                val h = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(wanderX, wanderZ))
                val r: Float; val g: Float; val b: Float
                when (f.kind) {
                    1 -> { r = 0.32f; g = 0.82f; b = 0.94f }
                    2 -> { r = 0.98f; g = 0.82f; b = 0.24f }
                    else -> { r = 0.50f; g = 0.34f; b = 0.22f }
                }
                pushInstance(MeshKind.FAUNA, wanderX, h, wanderZ, 0.65f, time * 0.4f + f.x, r, g, b, f.x.toFloat(), -0.05f, 0f, 1f)
            }
        }

        // 7. Drifting 3D Soft Clouds
        if (st.quality != GraphicsQuality.ECONOMY) {
            val cloudCount = if (st.quality == GraphicsQuality.HIGH) 6 else 4
            for (ci in 0 until cloudCount) {
                val cloudX = ((ci * 22f + time * (0.42f + (ci % 3) * 0.14f)) % (WORLD_SIZE + 16f)) - 8f
                val cloudZ = 12f + ci * 18f
                val cloudY = 9.5f + (ci % 3) * 1.4f
                pushInstance(MeshKind.CLOUD_PUFF, cloudX, cloudY, cloudZ, 1.45f + (ci % 3) * 0.40f, ci * 0.9f, 1f, 1f, 1f, 0f, 0f, 0f, 0.54f)
            }
        }

        // 8. Interactive 3D Placement Hologram OR Glowing Brush Ring
        val hover = st.hoverTile
        if (hover != null && st.activeBrushRadius != null && st.isPaintMode) {
            val hx = hover.first.coerceIn(0, WORLD_SIZE - 1)
            val hz = hover.second.coerceIn(0, WORLD_SIZE - 1)
            val hh = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(hx.toFloat(), hz.toFloat()))
            val bType = st.selectedBuildType
            if (bType != null) {
                val valid = canPreviewBuild3D(world, bType, hx, hz)
                val hr = if (valid) 0.16f else 0.96f
                val hg = if (valid) 0.88f else 0.28f
                val hb = if (valid) 0.76f else 0.24f
                val mesh = meshLib.meshForStructure(bType, 1, true)
                pushInstance(mesh, hx.toFloat(), hh + 0.08f, hz.toFloat(), 1.05f, 0f, hr, hg, hb, 0f, 0f, 0.75f, 0.64f)
                pushInstance(MeshKind.RING_CURSOR, hx.toFloat(), hh + 0.08f, hz.toFloat(), 1.0f, time * 1.8f, hr, hg, hb, 0f, 0f, 0.9f, 0.85f)
            } else {
                val rad = st.activeBrushRadius.coerceAtLeast(1) + 0.55f
                pushInstance(MeshKind.RING_CURSOR, hx.toFloat(), hh + 0.14f, hz.toFloat(), rad, time * 1.5f, 1.0f, 0.80f, 0.26f, 0f, 0f, 0.9f, 0.88f)
            }
        }

        // Issue one single instanced draw call per MeshKind
        GLES30.glUseProgram(instancedProgram)
        GLES30.glUniformMatrix4fv(uInstViewProj, 1, false, glCamera.vpMatrix, 0)
        GLES30.glUniform2f(uInstCamTarget, glCamera.targetX, glCamera.targetZ)
        GLES30.glUniform1f(uInstPlanetR, glCamera.planetRadius)
        GLES30.glUniform1f(uInstTime, time)
        GLES30.glUniform3f(uInstSunDir, sunX, sunY, sunZ)
        GLES30.glUniform3f(uInstSunColor, sunR, sunG, sunB)
        GLES30.glUniform3f(uInstSkyColor, skyR, skyG, skyB)
        GLES30.glUniform3f(uInstGroundColor, gndR, gndG, gndB)
        GLES30.glUniform1f(uInstDusk, dusk)
        GLES30.glUniform1f(uInstLightning, lightning)

        val vStride = 10 * 4
        val iStride = 12 * 4

        for ((kind, builder) in instanceBatches) {
            val count = builder.size / 12
            if (count <= 0) continue
            val mesh = meshLib.get(kind) ?: continue

            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, mesh.vbo)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, mesh.ibo)
            GLES30.glEnableVertexAttribArray(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, vStride, 0)
            GLES30.glVertexAttribDivisor(0, 0)
            GLES30.glEnableVertexAttribArray(1)
            GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, vStride, 3 * 4)
            GLES30.glVertexAttribDivisor(1, 0)
            GLES30.glEnableVertexAttribArray(2)
            GLES30.glVertexAttribPointer(2, 4, GLES30.GL_FLOAT, false, vStride, 6 * 4)
            GLES30.glVertexAttribDivisor(2, 0)

            val buf = builder.asReusableFloatBuffer()
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo)
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, builder.size * 4, buf, GLES30.GL_STREAM_DRAW)
            GLES30.glEnableVertexAttribArray(3)
            GLES30.glVertexAttribPointer(3, 4, GLES30.GL_FLOAT, false, iStride, 0)
            GLES30.glVertexAttribDivisor(3, 1)
            GLES30.glEnableVertexAttribArray(4)
            GLES30.glVertexAttribPointer(4, 4, GLES30.GL_FLOAT, false, iStride, 4 * 4)
            GLES30.glVertexAttribDivisor(4, 1)
            GLES30.glEnableVertexAttribArray(5)
            GLES30.glVertexAttribPointer(5, 4, GLES30.GL_FLOAT, false, iStride, 8 * 4)
            GLES30.glVertexAttribDivisor(5, 1)

            GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, mesh.indexCount, GLES30.GL_UNSIGNED_INT, 0, count)
        }

        // Cleanly disable ALL 6 vertex attribute arrays & reset divisors!
        for (loc in 0..5) {
            GLES30.glVertexAttribDivisor(loc, 0)
            GLES30.glDisableVertexAttribArray(loc)
        }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun drawParticlesPass(st: RenderSceneState, time: Float, nowMs: Long, dusk: Float) {
        particleFloats.clear()
        val world = st.world

        for (vfx in st.vfxEvents) {
            val progress = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
            if (progress >= 1f) continue
            val inv = 1f - progress
            val baseH = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(vfx.x, vfx.y))
            val rad = vfx.radius.coerceAtLeast(1.8f)

            when (vfx.kind) {
                "meteor" -> {
                    if (progress < 0.42f) {
                        val fallT = progress / 0.42f
                        val mx = vfx.x - (1f - fallT) * 14f
                        val my = baseH + (1f - fallT) * 24f
                        val mz = vfx.y - (1f - fallT) * 9f
                        pushParticle(mx, my, mz, 40f, 1.0f, 0.92f, 0.55f, 1f)
                        for (k in 1..8) {
                            pushParticle(mx - k * 0.7f, my + k * 1.1f, mz - k * 0.4f, 24f - k * 1.5f, 1.0f, 0.42f, 0.10f, 0.85f)
                        }
                    } else {
                        for (k in 0 until 16) {
                            val a = k * 0.39f
                            val d = rad * (0.4f + progress * 1.6f)
                            pushParticle(vfx.x + cos(a) * d, baseH + 0.6f + progress * 2.5f, vfx.y + sin(a) * d, 22f * inv, 1.0f, 0.45f, 0.12f, inv)
                        }
                    }
                }
                "lightning" -> {
                    if (progress < 0.5f) {
                        for (k in 0..12) {
                            val zig = if (k % 2 == 0) 0.45f else -0.45f
                            pushParticle(vfx.x + zig, baseH + k * 1.3f, vfx.y + zig * 0.6f, 20f, 1.0f, 0.98f, 0.68f, inv * 1.5f)
                        }
                    }
                    for (k in 0 until 10) {
                        val a = k * 0.628f
                        val d = rad * progress * 1.4f
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.5f, vfx.y + sin(a) * d, 16f * inv, 0.38f, 0.84f, 1.0f, inv)
                    }
                }
                "rain", "flood" -> {
                    for (k in 0 until 16) {
                        val rx = vfx.x + sin(k * 2.1f) * rad
                        val rz = vfx.y + cos(k * 1.7f) * rad
                        val ry = baseH + ((1f - ((progress * 2.2f + k * 0.17f) % 1f)) * 9f)
                        pushParticle(rx, ry, rz, 11f, 0.45f, 0.82f, 1.0f, inv * 0.9f)
                    }
                }
                "frost" -> {
                    for (k in 0 until 12) {
                        val a = k * 0.52f + time
                        val d = rad * (0.25f + (k % 4) * 0.25f)
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.8f + progress * 2.2f, vfx.y + sin(a) * d, 15f * inv, 0.82f, 0.95f, 1.0f, inv)
                    }
                }
                "heal", "peace" -> {
                    for (k in 0 until 12) {
                        val a = k * 0.52f + time * 1.5f
                        val d = rad * (0.3f + progress * 0.9f)
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.5f + progress * 3.8f, vfx.y + sin(a) * d, 16f * inv, 0.22f, 0.94f, 0.64f, inv)
                    }
                }
                else -> {
                    val isFest = vfx.kind == "festival"
                    for (k in 0 until 14) {
                        val a = k * 0.45f + time * 1.2f
                        val d = rad * (0.3f + progress * 1.1f)
                        pushParticle(
                            vfx.x + cos(a) * d, baseH + 0.6f + progress * 4.2f, vfx.y + sin(a) * d,
                            18f * inv,
                            if (isFest) 1.0f else 0.98f,
                            if (isFest) 0.68f else 0.86f,
                            if (isFest) 0.22f else 0.34f,
                            inv
                        )
                    }
                }
            }
        }

        if (!st.reduceMotion && st.quality != GraphicsQuality.ECONOMY) {
            var smokeCount = 0
            for (s in world.structures) {
                if (smokeCount >= 12) break
                if (!s.isComplete) continue
                if (s.type == StructureType.MINE_FORGE || (dusk > 0.35f && s.type == StructureType.HOUSE && s.level >= 2)) {
                    val h = terrainManager.sampleSmoothedHeight(s.x.toFloat(), s.y.toFloat())
                    val p = ((time * 0.55f + s.id * 0.37f) % 1f)
                    pushParticle(s.x + 0.3f + sin(time + s.id) * 0.25f, h + 1.8f + p * 2.4f, s.y - 0.2f, 14f + p * 10f, 0.78f, 0.76f, 0.74f, (1f - p) * 0.40f)
                    smokeCount++
                }
            }
            for (sq in world.squads) {
                if (sq.isClashing) {
                    val h = terrainManager.sampleSmoothedHeight(sq.x, sq.y)
                    val p = ((time * 3.5f + sq.id) % 1f)
                    pushParticle(sq.x + sin(time * 9f + sq.id) * 0.5f, h + 0.9f + p * 1.1f, sq.y + cos(time * 7f) * 0.5f, 16f * (1f - p), 1.0f, 0.86f, 0.32f, 1f - p)
                }
            }
            val ambCount = if (st.quality == GraphicsQuality.HIGH) 16 else 8
            if (world.season == Season.FLOWERS || world.season == Season.WATERS || world.festivalDaysLeft > 0) {
                for (k in 0 until ambCount) {
                    val px = glCamera.targetX + sin(k * 1.73f + time * 0.22f) * 20f
                    val pz = glCamera.targetZ + cos(k * 2.11f - time * 0.19f) * 20f
                    val py = when {
                        world.festivalDaysLeft > 0 -> 1.4f + ((time * 0.8f + k * 0.31f) % 6f)
                        world.season == Season.WATERS -> 10f - ((time * 4.5f + k * 0.77f) % 9f)
                        else -> 4.5f + sin(time * 1.2f + k) * 2.2f
                    }
                    when {
                        world.festivalDaysLeft > 0 -> pushParticle(px, py, pz, 13f, 1.0f, 0.78f, 0.26f, 0.82f)
                        world.season == Season.WATERS -> pushParticle(px, py, pz, 8f, 0.68f, 0.88f, 1.0f, 0.45f)
                        else -> pushParticle(px, py, pz, 9f, 1.0f, 0.76f, 0.86f, 0.58f)
                    }
                }
            }
        }

        val count = particleFloats.size / 8
        if (count <= 0) return

        GLES30.glUseProgram(particleProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniformMatrix4fv(uPartViewProj, 1, false, glCamera.vpMatrix, 0)
        GLES30.glUniform2f(uPartCamTarget, glCamera.targetX, glCamera.targetZ)
        GLES30.glUniform1f(uPartPlanetR, glCamera.planetRadius)

        val buf = particleFloats.asReusableFloatBuffer()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, particleFloats.size * 4, buf, GLES30.GL_STREAM_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 4, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 8 * 4, 4 * 4)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
    }

    private fun collectLanterns(world: WorldSnapshot): Int {
        var idx = 0
        fun add(x: Float, z: Float, rad: Float) {
            if (idx >= 6) return
            val invR2 = 1f / (rad * rad).coerceAtLeast(1f)
            lanternArray[idx * 4 + 0] = x
            lanternArray[idx * 4 + 1] = 2.0f
            lanternArray[idx * 4 + 2] = z
            lanternArray[idx * 4 + 3] = invR2
            idx++
        }
        add(world.plazaX.toFloat(), world.plazaY.toFloat(), 13f)
        for (nb in world.neighbors) {
            if (idx >= 6) break
            add(nb.x.toFloat(), nb.y.toFloat(), 10f)
        }
        for (s in world.structures) {
            if (idx >= 6) break
            if (!s.isComplete) continue
            val r = when (s.type) {
                StructureType.MONUMENT_LIGHTHOUSE -> 16f
                StructureType.MARKET, StructureType.TAVERN, StructureType.MINE_FORGE -> 8.5f
                else -> 0f
            }
            if (r > 0f) add(s.x.toFloat(), s.y.toFloat(), r)
        }
        return idx
    }

    private fun ensureNatureCaches(world: WorldSnapshot) {
        if (world.worldId == cachedTreeWorldId && world.terrainRevision == cachedTreeRev) return
        cachedTreeWorldId = world.worldId
        cachedTreeRev = world.terrainRevision
        val trees = ArrayList<CachedTree>(950)
        val fauna = ArrayList<CachedFauna>(80)
        for (y in 1 until WORLD_SIZE - 1) {
            for (x in 1 until WORLD_SIZE - 1) {
                val i = y * WORLD_SIZE + x
                val e = world.elevation[i]
                val b = world.biomeIds[i]
                if (e in 2..4) {
                    val dpX = x - world.plazaX
                    val dpY = y - world.plazaY
                    val clearOfCenter = (dpX * dpX + dpY * dpY) > 20
                    val hash = ((x * 73856093) xor (y * 19349663)) and 255
                    val spawnMesh: MeshKind? = when {
                        b == Biome.DENSE_FOREST.id && (hash and 7) < 4 ->
                            if (e >= 3 && (hash and 1) == 0) MeshKind.TREE_PINE else MeshKind.TREE_OAK
                        b == Biome.ORCHARD.id && (hash and 7) < 3 ->
                            MeshKind.TREE_ORCHARD
                        clearOfCenter && (b == Biome.MEADOW.id || b == Biome.FLOODPLAIN.id) && (hash % 17) == 0 ->
                            if ((hash and 1) == 0) MeshKind.TREE_OAK else MeshKind.TREE_ORCHARD
                        clearOfCenter && b == Biome.ROCKY_HIGHLAND.id && e <= 3 && (hash % 13) == 0 ->
                            MeshKind.TREE_PINE
                        else -> null
                    }
                    if (spawnMesh != null) {
                        val sc = 0.76f + (hash / 255f) * 0.44f
                        val h = terrainManager.sampleSmoothedHeight(x.toFloat(), y.toFloat())
                        if (h > WATER_LEVEL_Y + 0.18f) {
                            trees.add(
                                CachedTree(
                                    x = x,
                                    z = y,
                                    y = h,
                                    kind = spawnMesh,
                                    scale = sc,
                                    yaw = hash * 0.05f,
                                    phase = hash * 0.13f
                                )
                            )
                        }
                    }
                }
                if ((x and 3) == 0 && (y and 3) == 0 && world.faunaKind[i] > 0) {
                    fauna.add(CachedFauna(x, y, world.faunaKind[i]))
                }
            }
        }
        treeSpots = trees
        faunaSpots = fauna
    }

    private fun pushInstanceHex(
        kind: MeshKind,
        x: Float, y: Float, z: Float, scale: Float,
        yaw: Float, hex: Long,
        animPhase: Float, swayAmp: Float, emissive: Float, alpha: Float
    ) {
        val r = ((hex shr 16) and 0xFF) / 255f
        val g = ((hex shr 8) and 0xFF) / 255f
        val b = (hex and 0xFF) / 255f
        pushInstance(kind, x, y, z, scale, yaw, r, g, b, animPhase, swayAmp, emissive, alpha)
    }

    private fun pushInstance(
        kind: MeshKind,
        x: Float, y: Float, z: Float, scale: Float,
        yaw: Float, r: Float, g: Float, b: Float,
        animPhase: Float, swayAmp: Float, emissive: Float, alpha: Float
    ) {
        val batch = instanceBatches.getOrPut(kind) { FloatArrayBuilder(384) }
        batch.add12(x, y, z, scale, yaw, r, g, b, animPhase, swayAmp, emissive, alpha)
    }

    private fun pushParticle(x: Float, y: Float, z: Float, sizePx: Float, r: Float, g: Float, b: Float, a: Float) {
        particleFloats.add8(x, y, z, sizePx, r, g, b, a.coerceIn(0f, 1f))
    }

    private fun canPreviewBuild3D(w: WorldSnapshot, type: StructureType, x: Int, y: Int): Boolean {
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

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /**
     * Zero-allocation growable float builder with a single reusable direct FloatBuffer!
     */
    private class FloatArrayBuilder(initialCap: Int) {
        private var arr = FloatArray(initialCap)
        private var directBuf: FloatBuffer = ByteBuffer
            .allocateDirect(initialCap * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
        var size = 0
            private set

        fun clear() { size = 0 }

        private fun ensure(extra: Int) {
            if (size + extra > arr.size) {
                arr = arr.copyOf(max(arr.size * 2, size + extra))
            }
        }

        fun add8(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float, g: Float, h: Float) {
            ensure(8)
            arr[size++] = a; arr[size++] = b; arr[size++] = c; arr[size++] = d
            arr[size++] = e; arr[size++] = f; arr[size++] = g; arr[size++] = h
        }

        fun add12(
            a: Float, b: Float, c: Float, d: Float,
            e: Float, f: Float, g: Float, h: Float,
            i: Float, j: Float, k: Float, l: Float
        ) {
            ensure(12)
            arr[size++] = a; arr[size++] = b; arr[size++] = c; arr[size++] = d
            arr[size++] = e; arr[size++] = f; arr[size++] = g; arr[size++] = h
            arr[size++] = i; arr[size++] = j; arr[size++] = k; arr[size++] = l
        }

        fun asReusableFloatBuffer(): FloatBuffer {
            if (directBuf.capacity() < size) {
                val nextCap = max(directBuf.capacity() * 2, size)
                directBuf = ByteBuffer.allocateDirect(nextCap * 4)
                    .order(ByteOrder.nativeOrder())
                    .asFloatBuffer()
            }
            directBuf.clear()
            directBuf.put(arr, 0, size)
            directBuf.position(0)
            return directBuf
        }
    }
}
