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
    val isColorblindMode: Boolean,
    val isHomeShowcase: Boolean = false
)

/**
 * Lightweight, zero-GC-churn OpenGL ES 3.0 3D Planet & Diorama Renderer for Mil Margens.
 *
 * Optimizations:
 * - Dedicated GL-thread camera instance (zero data race with UI thread!).
 * - All uniform locations cached once on surface creation (zero glGetUniformLocation per frame!).
 * - Individually streamed terrain sectors, shared water mesh and hardware-instanced models.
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
    private var uTerShadowHeights = -1
    private var uTerTemperature = -1
    private var uTerLensAccessibility = -1
    private val stylesByCity = android.util.SparseArray<ArchitecturalStyle>()
    private var uSkySeason = -1; private var uSkyLightning = -1
    private var uSkySolar = -1
    private var uSkyAsh = -1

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
    private var lastFrameStartNs = 0L

    private class CachedTree(
        val x: Int, val z: Int, val y: Float,
        val kind: MeshKind, val scale: Float, val yaw: Float, val phase: Float
    )
    private class CachedFauna(val x: Int, val z: Int, val kind: Int)

    private var cachedNature: WorldSnapshot? = null
    private var treeSpots: List<CachedTree> = emptyList()
    private var faunaSpots: List<CachedFauna> = emptyList()

    // Reusable per-frame scratch buffers (zero heap or native ByteBuffer churn!)
    private val instanceBatches = HashMap<MeshKind, FloatArrayBuilder>(MeshKind.entries.size)
    private val particleFloats = FloatArrayBuilder(2048)
    private val lanternArray = FloatArray(6 * 4)
    private val neighborColors = android.util.SparseLongArray(16)
    private val occupiedTiles = BooleanArray(LARGE_GRID_SIZE * LARGE_GRID_SIZE)
    private var occupiedStructures: List<Structure>? = null
    private var occupiedGridSize = 0

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        // Keep culling disabled so no procedural face, roof, or water surface can ever be clipped
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        terrainManager.resetForNewContext()
        cachedNature = null
        occupiedStructures = null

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
        lastFrameStartNs = 0L
    }

    private fun cacheUniformLocations() {
        uTerShadowHeights = GLES30.glGetUniformLocation(terrainProgram, "uShadowHeights")
        uTerTemperature = GLES30.glGetUniformLocation(terrainProgram, "uTemperatureOffset")
        uTerLensAccessibility = GLES30.glGetUniformLocation(terrainProgram, "uLensAccessibility")
        uSkyDusk = GLES30.glGetUniformLocation(skyProgram, "uDusk")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")
        uSkyZoom = GLES30.glGetUniformLocation(skyProgram, "uZoom")
        uSkySeason = GLES30.glGetUniformLocation(skyProgram, "uSeason")
        uSkySolar = GLES30.glGetUniformLocation(skyProgram, "uSolarPosition")
        uSkyAsh = GLES30.glGetUniformLocation(skyProgram, "uAsh")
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
        if (lastFrameStartNs > 0L) {
            val elapsedMs = (frameStartNs - lastFrameStartNs) / 1_000_000L
            if (elapsedMs < targetFrameMs) {
                try {
                    Thread.sleep(targetFrameMs - elapsedMs)
                } catch (_: InterruptedException) {
                }
            }
        }
        lastFrameStartNs = System.nanoTime()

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

        val solarTime = when (st.lightMode) {
            LightMode.MORNING_SUN -> 0.38f
            LightMode.LANTERN_DUSK -> 0.76f
            LightMode.AUTO_CYCLE -> if (st.isHomeShowcase) 0.43f + sin(elapsedSec * 0.04f) * 0.07f else world.timeOfDay
        }
        val dusk = SolarClock.darkness(solarTime)
        val solarAngle = (solarTime - 0.25f) * (2f * Math.PI.toFloat())
        val altitude = SolarClock.altitude(solarTime)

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
        val sunScreenX = 0.53f + cos(solarAngle - effectiveYaw * (Math.PI.toFloat() / 180f)) * 0.36f
        drawSky(dusk, elapsedSec, st.cameraZoom, world.season.ordinal.toFloat(), lightningFlash,
            sunScreenX, 0.25f + altitude * 0.62f, world.day < world.ashUntilDay)

        val sunX = cos(solarAngle)
        val sunY = altitude
        val sunZ = (1f - altitude * altitude) * 0.32f + 0.18f
        val sunlight = ((altitude + 0.08f) * 3f).coerceIn(0f, 1f)
        val sunset = (1f - altitude * 2f).coerceIn(0f, 1f)
        val sunR = lerp(1.00f, 0.94f, sunset) * sunlight
        val sunG = lerp(0.95f, 0.64f, sunset) * sunlight
        val sunB = lerp(0.84f, 0.44f, sunset) * sunlight
        val skyR = lerp(0.56f, 0.20f, dusk)
        val skyG = lerp(0.76f, 0.30f, dusk)
        val skyB = lerp(0.96f, 0.52f, dusk)
        val gndR = lerp(0.36f, 0.12f, dusk)
        val gndG = lerp(0.34f, 0.14f, dusk)
        val gndB = lerp(0.28f, 0.20f, dusk)

        // Draw the current map's terrain sectors.
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, terrainManager.shadowTexture)
        drawTerrainPass(
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB,
            dusk, elapsedSec, st.lens.ordinal.toFloat(), lightningFlash,
            world.plazaX.toFloat(), world.plazaY.toFloat(), world.playerTerritoryRadius.toFloat(),
            lanternCount, RegionalClimate.hourlyOffset(world.timeOfDay) / 55f, st.isColorblindMode
        )
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, 0)

        // 3. Animated 3D Water Surface
        drawWaterPass(sunX, sunY, sunZ, dusk, elapsedSec, lanternCount)

        // 4. Hardware-Instanced 3D Objects
        buildAndDrawInstances(
            st, dusk, elapsedSec,
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB, lightningFlash
        )

        // 5. Dynamic 3D Weather & Power VFX Particles
        drawParticlesPass(st, elapsedSec, nowMs, dusk)

    }

    private fun drawSky(dusk: Float, time: Float, zoom: Float, seasonOrd: Float, lightning: Float,
        sunX: Float, sunY: Float, ash: Boolean) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniform1f(uSkyDusk, dusk)
        GLES30.glUniform1f(uSkyTime, time)
        GLES30.glUniform1f(uSkyZoom, zoom)
        GLES30.glUniform1f(uSkySeason, seasonOrd)
        GLES30.glUniform2f(uSkySolar, sunX, sunY)
        GLES30.glUniform1f(uSkyAsh, if (ash) 1f else 0f)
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
        lanternCount: Int,
        temperatureOffset: Float,
        accessibleLens: Boolean
    ) {
        GLES30.glUseProgram(terrainProgram)
        GLES30.glUniform1i(uTerShadowHeights, 0)
        GLES30.glUniform1f(uTerTemperature, temperatureOffset)
        GLES30.glUniform1f(uTerLensAccessibility, if (accessibleLens) 1f else 0f)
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
        stylesByCity.clear()
        stylesByCity.put(0, world.profile.style)
        for (nb in world.neighbors) {
            neighborColors.put(nb.id, nb.bannerColorHex)
            stylesByCity.put(nb.id, nb.profile.style)
        }
        if (occupiedStructures !== world.structures || occupiedGridSize != world.gridSize) {
            occupiedStructures = world.structures
            occupiedGridSize = world.gridSize
            occupiedTiles.fill(false)
            for (s in world.structures) if (world.inBounds(s.x, s.y)) occupiedTiles[world.idx(s.x, s.y)] = true
        }

        val glowBase = (dusk * 1.15f + (if (world.festivalDaysLeft > 0) 0.55f else 0.12f)).coerceIn(0.10f, 1.25f)

        // 1. Structures (100% flush with rendered smoothed terrain heightmap!)
        for (s in world.structures) {
            if (!world.inBounds(s.x, s.y)) continue
            val dx = s.x - cx; val dz = s.y - cz
            if (dx * dx + dz * dz > cullR2 * 1.5f) continue
            val h = if (s.type.onWater) WATER_LEVEL_Y else terrainManager.sampleSmoothedHeight(s.x.toFloat(), s.y.toFloat())
            val style = stylesByCity.get(s.ownerCityId) ?: ArchitecturalStyle.RIVERINE
            val kind = meshLib.meshForStructure(s.type, s.level, s.isComplete, style)
            val accentHex = neighborColors.get(s.ownerCityId, world.profile.style.bannerHex)
            val scale = when {
                s.type.isMonument -> 1.32f
                s.type == StructureType.PLAZA -> 1.18f
                s.type == StructureType.MARKET || s.type == StructureType.SCHOOL || s.type == StructureType.LIBRARY -> 1.06f
                s.type == StructureType.HOUSE && style != ArchitecturalStyle.RIVERINE -> 0.87f + s.level * 0.12f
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
            val idx = t.z * world.gridSize + t.x
            if (occupiedTiles[idx]) continue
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

        // Full gestures at street level, inexpensive silhouettes in the wider district.
        if (st.cameraZoom >= 0.60f) {
            drawResidents(world.residents, st, cx, cz, cullR2, time)
            for (city in world.neighbors) drawResidents(city.residents, st, cx, cz, cullR2, time)
            for (band in world.nomads) drawResidents(band.residents, st, cx, cz, cullR2, time)
        }
        if (st.lens == DataLens.POPULATION) {
            for (index in world.chronicle.indices) {
                val entry = world.chronicle[index]
                if (entry.category != "birth" || world.day - entry.day !in 0..2) continue
                val x = entry.focusX.toFloat()
                val z = entry.focusY.toFloat()
                val h = terrainManager.sampleSmoothedHeight(x, z)
                val ring = if (st.reduceMotion) 1.15f else 1.15f + sin(time * 2.4f + entry.id) * 0.25f
                pushInstance(MeshKind.RING_CURSOR, x, h + 0.12f, z, ring, 0f,
                    0.99f, 0.82f, 0.28f, 0f, 0f, 0.65f, 0.90f)
            }
        }
        for (band in world.nomads) {
            val x = band.siteX.toFloat()
            val z = band.siteY.toFloat()
            val h = terrainManager.sampleSmoothedHeight(x, z)
            pushInstanceHex(MeshKind.HOUSE_BOREAL, x, h, z, 0.70f, band.id * 0.3f,
                band.culture.style.bannerHex, 0f, 0f, glowBase, 1f)
        }
        for (volcano in world.volcanoSites) {
            if (!world.inBounds(volcano.x, volcano.y)) continue
            val vx = volcano.x.toFloat()
            val vz = volcano.y.toFloat()
            val dx = vx - cx
            val dz = vz - cz
            if (dx * dx + dz * dz > cullR2 * 2.2f) continue
            val vh = terrainManager.sampleSmoothedHeight(vx, vz)
            val magmaGlow = if (volcano.erupting) 1.35f else (0.18f + volcano.pressure * 0.009f).coerceIn(0.18f, 1.10f)
            pushInstance(MeshKind.VOLCANO_CONE, vx, vh, vz, 1.32f, (volcano.x * 13 + volcano.y * 7) * 0.4f,
                1f, 0.38f, 0.08f, 0f, 0f, magmaGlow, 1f)
        }
        for (trade in world.caravans) {
            if (trade.route.isEmpty()) continue
            val n = world.gridSize
            val leg = trade.progress.toInt().coerceIn(trade.route.indices)
            val current = trade.route[leg]
            val next = trade.route[(leg + 1).coerceAtMost(trade.route.lastIndex)]
            val blend = trade.progress - leg
            val x = lerp((current % n).toFloat(), (next % n).toFloat(), blend)
            val z = lerp((current / n).toFloat(), (next / n).toFloat(), blend)
            val y = if (trade.byWater) WATER_LEVEL_Y else terrainManager.sampleSmoothedHeight(x, z)
            val yaw = atan2((next % n - current % n).toFloat(), (next / n - current / n).toFloat())
            val model = if (trade.byWater) MeshKind.BOAT else MeshKind.CARAVAN
            val banner = neighborColors.get(trade.fromCityId, world.profile.style.bannerHex)
            pushInstanceHex(model, x, y, z, 0.94f, yaw, banner, trade.id.toFloat(),
                if (st.reduceMotion) 0f else 0.022f, glowBase, 1f)
            if (st.lens == DataLens.WEALTH_TAX || st.lens == DataLens.BORDERS_ROUTES) {
                for (i in 0..trade.route.lastIndex step 3) {
                    val cell = trade.route[i]
                    val rx = (cell % n).toFloat()
                    val rz = (cell / n).toFloat()
                    val ry = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(rx, rz))
                    val pulse = if (st.reduceMotion) 0.50f else 0.50f + sin(time * 3f - i * 0.35f) * 0.19f
                    pushInstanceHex(MeshKind.RING_CURSOR, rx, ry + 0.10f, rz, 0.46f, 0f, banner, 0f, 0f, pulse, pulse)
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
        for (group in world.faunaGroups) {
            val dx = group.x - cx
            val dz = group.y - cz
            if (dx * dx + dz * dz > cullR2) continue
            val yaw = atan2(group.targetX - group.x, group.targetY - group.y)
            val individuals = if (st.cameraZoom > 1.5f) group.count.coerceIn(1, 7) else 1
            val tint = when {
                group.species.aquatic -> 0xFF56B4E9L
                group.species.predator -> 0xFFD55E00L
                group.ownerCityId != null -> 0xFFE8D3A8L
                else -> 0xFFE69F00L
            }
            for (i in 0 until individuals) {
                val x = group.x + cos(i * 2.39f) * i * 0.18f
                val z = group.y + sin(i * 2.39f) * i * 0.18f
                val h = if (group.species.aquatic) WATER_LEVEL_Y + 0.03f else terrainManager.sampleSmoothedHeight(x, z)
                val scale = if (group.species == FaunaSpecies.BEAR || group.species == FaunaSpecies.CATTLE) 0.88f else 0.58f
                pushInstanceHex(MeshKind.FAUNA, x, h, z, scale, yaw, tint, group.id + i * 2f,
                    if (st.reduceMotion) 0f else -0.046f, 0f, 1f)
            }
        }
        if (world.mode == GameMode.STORY && st.cameraZoom >= 1.10f && st.quality != GraphicsQuality.ECONOMY) {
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
                val cloudX = ((ci * 22f + time * (0.42f + (ci % 3) * 0.14f)) % (world.gridSize + 16f)) - 8f
                val cloudZ = 12f + ci * 18f
                val cloudY = 9.5f + (ci % 3) * 1.4f
                pushInstance(MeshKind.CLOUD_PUFF, cloudX, cloudY, cloudZ, 1.45f + (ci % 3) * 0.40f, ci * 0.9f, 1f, 1f, 1f, 0f, 0f, 0f, 0.54f)
            }
        }

        // 8. Interactive 3D Placement Hologram OR Glowing Brush Ring
        val hover = st.hoverTile
        if (hover != null && st.activeBrushRadius != null && st.isPaintMode) {
            val hx = hover.first.coerceIn(0, world.gridSize - 1)
            val hz = hover.second.coerceIn(0, world.gridSize - 1)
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
        val front = world.weather
        val isWet = front.kind == WeatherKind.RAIN || front.kind == WeatherKind.STORM
        val ash = world.day < world.ashUntilDay || front.kind == WeatherKind.ASH
        val snow = front.kind == WeatherKind.SNOW
        if (!st.reduceMotion && (isWet || ash || snow)) {
            val cx = glCamera.targetX
            val cz = glCamera.targetZ
            val samples = if (st.quality == GraphicsQuality.ECONOMY) 16 else if (front.kind == WeatherKind.STORM) 54 else 34
            for (i in 0 until samples) {
                val px = cx + sin(i * 2.74f) * (8f + i % 12) + (if (ash || snow) sin(time * 0.9f + i) * 2f else 0f)
                val pz = cz + cos(i * 5.73f) * (8f + i % 12)
                val fx = px - front.x
                val fz = pz - front.y
                if (!ash && fx * fx + fz * fz > front.radius * front.radius) continue
                val height = terrainManager.sampleSmoothedHeight(px, pz)
                val fall = 1f - (time * (if (isWet) 1.3f else 0.26f) + i * 0.217f) % 1f
                if (isWet) pushParticle(px, height + 0.4f + fall * 12f, pz, 8f, 0.38f, 0.71f, 0.92f, 0.57f)
                else if (snow) pushParticle(px, height + 0.5f + fall * 12f, pz, 13f, 0.86f, 0.94f, 1f, 0.67f)
                else pushParticle(px, height + 0.4f + fall * 9f, pz, 12f, 0.73f, 0.66f, 0.56f, 0.56f)
            }
        }

        for (vfx in st.vfxEvents) {
            val progress = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
            if (progress >= 1f) continue
            val inv = 1f - progress
            val baseH = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(vfx.x, vfx.y))
            val rad = vfx.radius.coerceAtLeast(1.8f)

            when (vfx.kind) {
                "lava" -> for (k in 0 until 28) {
                    val phase = (progress * 3.2f + k * 0.163f) % 1f
                    val a = k * 2.39f + time
                    val d = rad * phase * 0.48f
                    pushParticle(vfx.x + cos(a) * d, baseH + 1.2f + phase * 7f, vfx.y + sin(a) * d,
                        12f + phase * 13f, 1f, 0.26f + phase * 0.29f, 0.09f, (1f - phase) * inv)
                }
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
                "fire" -> {
                    for (k in 0 until 10) {
                        val drift = progress * (1.2f + k % 3)
                        val rise = 0.65f + ((progress * 1.4f + k * 0.13f) % 1f) * 3.1f
                        pushParticle(vfx.x + drift * st.world.weather.directionX, baseH + rise,
                            vfx.y + sin(k * 1.8f) * 0.65f, 12f + rise * 3.2f,
                            0.81f, 0.46f, 0.27f, inv * 0.65f)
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
            for (volcano in world.volcanoSites) {
                if (!world.inBounds(volcano.x, volcano.y)) continue
                val vx = volcano.x.toFloat()
                val vz = volcano.y.toFloat()
                val vh = terrainManager.sampleSmoothedHeight(vx, vz) + 1.55f
                val plumes = if (volcano.erupting) 10 else if (volcano.pressure >= 65) 6 else 3
                for (k in 0 until plumes) {
                    val p = ((time * (if (volcano.erupting) 0.95f else 0.38f) + k * 0.21f + volcano.x * 0.13f) % 1f)
                    val drift = p * 1.35f * world.weather.directionX
                    val px = vx + drift + sin(time * 1.4f + k) * 0.28f
                    val pz = vz + cos(time * 1.1f + k) * 0.28f
                    val py = vh + p * (if (volcano.erupting) 5.2f else 2.8f)
                    if (volcano.erupting && k % 2 == 0) {
                        pushParticle(px, py, pz, 13f + p * 8f, 1.0f, 0.36f + (1f - p) * 0.35f, 0.08f, (1f - p) * 0.88f)
                    } else {
                        pushParticle(px, py, pz, 14f + p * 12f, 0.44f, 0.41f, 0.39f, (1f - p) * 0.52f)
                    }
                }
            }
            if (st.cameraZoom >= 1.65f && world.mode != GameMode.STORY) {
                emitResidentMoodParticles(world.residents, time)
                for (city in world.neighbors) emitResidentMoodParticles(city.residents, time)
                for (band in world.nomads) emitResidentMoodParticles(band.residents, time)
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
        val cached = cachedNature
        if (cached != null && world.worldId == cached.worldId && world.gridSize == cached.gridSize &&
            world.elevation === cached.elevation && world.biomeIds === cached.biomeIds &&
            world.forestDensity === cached.forestDensity && world.faunaKind === cached.faunaKind) return
        cachedNature = world
        val trees = ArrayList<CachedTree>(950)
        val fauna = ArrayList<CachedFauna>(80)
        for (y in 1 until world.gridSize - 1) {
            for (x in 1 until world.gridSize - 1) {
                val i = y * world.gridSize + x
                val e = world.elevation[i]
                val b = world.biomeIds[i]
                if (e in 2..4 && EcosystemEngine.treeCover(world, i) >= 9) {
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

    private fun drawResidents(
        residents: List<Resident>, st: RenderSceneState, cx: Float, cz: Float, cullR2: Float, time: Float
    ) {
        val classic = st.world.mode == GameMode.STORY
        val blend = if (classic || st.world.paused || st.reduceMotion) 1f
            else (st.world.solarMillis % SolarClock.MILLIS_PER_AGENT_TICK).toFloat() / SolarClock.MILLIS_PER_AGENT_TICK
        for (index in residents.indices) {
            val person = residents[index]
            if (!person.isAlive) continue
            val x = if (classic) person.worldX else lerp(person.previousX, person.worldX, blend)
            val z = if (classic) person.worldY else lerp(person.previousY, person.worldY, blend)
            val dx = x - cx
            val dz = z - cz
            val distance = dx * dx + dz * dz
            if (distance > cullR2) continue
            val tier = if (distance < 400f && st.cameraZoom >= 1.45f) 0 else 1
            val h = terrainManager.sampleSmoothedHeight(x, z)
            val moveX = if (classic) person.targetX - x else person.worldX - person.previousX
            val moveZ = if (classic) person.targetY - z else person.worldY - person.previousY
            val moving = moveX * moveX + moveZ * moveZ > 0.01f
            val yaw = if (moving) atan2(moveX, moveZ) else if (classic) person.id * 1.1f else person.facingYaw
            val pose = when {
                st.reduceMotion -> 0f
                moving -> -0.09f
                tier != 0 -> 0f
                else -> when (person.action) {
                    AgentAction.WORK, AgentAction.BUILD -> 2f
                    AgentAction.FISH -> 3f
                    AgentAction.HUNT, AgentAction.PATROL -> 4f
                    AgentAction.FIGHT -> 5f
                    AgentAction.SOCIALIZE, AgentAction.COURT, AgentAction.TRADE -> 6f
                    AgentAction.SLEEP -> 7f
                    else -> 0f
                }
            }
            val variation = 0.96f + (person.appearanceSeed and 7) * 0.012f
            val scale = when {
                person.age < 12 -> 0.47f + person.age * 0.011f
                person.age >= 65 -> 0.71f
                else -> 0.78f
            } * variation
            pushInstanceHex(MeshKind.VILLAGER, x, h, z, scale, yaw, person.outfitHex, person.id * 0.7f, pose, 0f, 1f)
            if (tier == 0 && (person.age >= 65 || person.action in toolActions)) {
                val staffAngle = yaw + 1.57f
                val toolColor = if (person.action == AgentAction.FISH) 0xFFE8D3A8L else 0xFFCB9C62L
                pushInstanceHex(MeshKind.STAFF, x + sin(staffAngle) * 0.22f, h, z + cos(staffAngle) * 0.22f,
                    scale, yaw, toolColor, person.id * 0.7f, if (pose >= 2f) pose else 0f, 0f, 1f)
            }
            if (!classic && tier == 0 && !moving && pose < 2f && person.age >= 16 && person.vocation != Vocation.NONE) {
                pushInstanceHex(MeshKind.CRAFT_HAT, x, h + scale * 1.12f, z,
                    scale, yaw, person.outfitHex, 0f, 0f, 0f, 1f)
            }
            if (st.lens == DataLens.POPULATION && person.activeOrder == "migrate") {
                val tx = person.targetX
                val tz = person.targetY
                for (step in 1..5) {
                    val portion = step / 6f
                    val rx = lerp(x, tx, portion)
                    val rz = lerp(z, tz, portion)
                    val ry = max(WATER_LEVEL_Y, terrainManager.sampleSmoothedHeight(rx, rz))
                    pushInstance(MeshKind.RING_CURSOR, rx, ry + 0.08f, rz, 0.45f, 0f,
                        0.54f, 0.80f, 0.95f, 0f, 0f, 0.35f, 0.58f)
                }
            }
            if (person.id == st.selectedResidentId) {
                pushInstance(MeshKind.RING_CURSOR, x, h + 0.06f, z, 0.75f, time * 1.4f,
                    0.10f, 0.88f, 0.76f, 0f, 0f, 0.9f, 0.92f)
            }
        }
    }

    private val toolActions = setOf(AgentAction.BUILD, AgentAction.FISH, AgentAction.WORK, AgentAction.FIGHT, AgentAction.HUNT)

    private fun emitResidentMoodParticles(residents: List<Resident>, time: Float) {
        val cx = glCamera.targetX
        val cz = glCamera.targetZ
        var emitted = 0
        for (i in residents.indices) {
            if (emitted >= 18) return
            val person = residents[i]
            if (!person.isAlive) continue
            val dx = person.worldX - cx
            val dz = person.worldY - cz
            if (dx * dx + dz * dz > 324f) continue
            val kind = when {
                person.action == AgentAction.SLEEP -> 1
                person.emotion == ResidentEmotion.INSPIRED || person.action == AgentAction.STUDY -> 2
                person.action == AgentAction.COURT || person.emotion == ResidentEmotion.JOY -> 3
                person.action == AgentAction.FIGHT || person.action == AgentAction.COMMIT_CRIME -> 4
                else -> 0
            }
            if (kind == 0) continue
            val p = ((time * 0.72f + person.id * 0.31f) % 1f)
            val baseH = terrainManager.sampleSmoothedHeight(person.worldX, person.worldY) + 0.82f + p * 0.85f
            val ox = sin(time * 2.1f + person.id) * 0.16f
            val oz = cos(time * 1.8f + person.id) * 0.16f
            val alpha = (1f - p) * 0.78f
            when (kind) {
                1 -> pushParticle(person.worldX + ox, baseH, person.worldY + oz, 8.5f, 0.56f, 0.76f, 1.0f, alpha)
                2 -> pushParticle(person.worldX + ox, baseH, person.worldY + oz, 9.5f, 1.0f, 0.86f, 0.28f, alpha)
                3 -> pushParticle(person.worldX + ox, baseH, person.worldY + oz, 9.0f, 1.0f, 0.60f, 0.48f, alpha)
                4 -> pushParticle(person.worldX + ox, baseH, person.worldY + oz, 10.0f, 1.0f, 0.30f, 0.18f, alpha)
            }
            emitted++
        }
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
