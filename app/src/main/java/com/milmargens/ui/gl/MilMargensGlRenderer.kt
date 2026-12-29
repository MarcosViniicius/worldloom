package com.milmargens.ui.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import com.milmargens.sim.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
    val selectedBuildType: StructureType?
)

/**
 * Real-time OpenGL ES 3.0 3D Planet & Diorama Renderer for Mil Margens.
 * Renders cosmic sky, curved 3D terrain chunks, animated GPU ocean/rivers, dynamic sun & dusk
 * lanterns, hardware-instanced 3D buildings/trees/villagers/boats/squads, and 3D weather VFX.
 */
internal class MilMargensGlRenderer(
    val camera: GlCameraController,
    private val stateRef: AtomicReference<RenderSceneState?>
) : GLSurfaceView.Renderer {

    private var skyProgram = 0
    private var terrainProgram = 0
    private var waterProgram = 0
    private var instancedProgram = 0
    private var particleProgram = 0

    private val terrainManager = GlTerrainManager()
    private val meshLib = GlMeshLibrary()
    private var instanceVbo = 0
    private var particleVbo = 0

    private var startTimeNs = System.nanoTime()
    private var cachedTreeWorldId = ""
    private var cachedTreeRev = -1
    private var treeSpots: List<Triple<Int, Int, Int>> = emptyList()
    private var faunaSpots: List<Triple<Int, Int, Int>> = emptyList()

    // Reusable per-frame scratch buffers (zero GC churn!)
    private val instanceBatches = HashMap<MeshKind, FloatArrayBuilder>()
    private val particleFloats = FloatArrayBuilder(4096)
    private val lanternArray = FloatArray(16 * 4)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        skyProgram = GlShaderLib.buildSkyProgram()
        terrainProgram = GlShaderLib.buildTerrainProgram()
        waterProgram = GlShaderLib.buildWaterProgram()
        instancedProgram = GlShaderLib.buildInstancedProgram()
        particleProgram = GlShaderLib.buildParticleProgram()

        meshLib.buildAll()
        val vbos = IntArray(2)
        GLES30.glGenBuffers(2, vbos, 0)
        instanceVbo = vbos[0]
        particleVbo = vbos[1]
        startTimeNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width.coerceAtLeast(1), height.coerceAtLeast(1))
        val st = stateRef.get()
        if (st != null) {
            camera.updateMatrices(st.cameraCenterX, st.cameraCenterY, st.cameraZoom, st.cameraYawDeg, width, height)
        } else {
            camera.updateMatrices(WORLD_SIZE * 0.5f, WORLD_SIZE * 0.5f, 1.25f, 45f, width, height)
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = stateRef.get() ?: return
        val world = st.world
        val nowMs = System.currentTimeMillis()
        val elapsedSec = if (st.reduceMotion) 0f else ((System.nanoTime() - startTimeNs) / 1_000_000_000f)

        camera.updateMatrices(
            st.cameraCenterX,
            st.cameraCenterY,
            st.cameraZoom,
            st.cameraYawDeg,
            camera.viewportW,
            camera.viewportH
        )

        // Contemplative slow atmospheric cycle (~3.5 min full cycle) so dusk never flashes rapidly!
        val dusk = when (st.lightMode) {
            LightMode.MORNING_SUN -> 0.0f
            LightMode.LANTERN_DUSK -> 0.85f
            LightMode.AUTO_CYCLE -> {
                val slowCycle = (sin(elapsedSec * 0.032f - 0.6f) * 0.5f + 0.5f)
                val phaseNudge = if (world.turnPhase == TurnPhase.CLOSING) 0.16f else 0.0f
                (slowCycle * 0.78f + phaseNudge).coerceIn(0f, 0.88f)
            }
        }

        // Check active lightning flash
        var lightningFlash = 0f
        for (vfx in st.vfxEvents) {
            if (vfx.kind == "lightning" || vfx.kind == "meteor") {
                val p = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
                if (p < 0.25f) lightningFlash = max(lightningFlash, 1f - p * 4f)
            }
        }

        // Rebuild 3D terrain chunks ONLY when terrainRevision / season / lens / borders changed!
        terrainManager.ensureUpToDate(world, st.lens)
        ensureNatureCaches(world)

        // Collect up to 16 warm lantern point-lights (plazas, markets, taverns, forges, lighthouses)
        val lanternCount = collectLanterns(world)

        GLES30.glClearColor(0.03f, 0.08f, 0.16f, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Cosmic Starfield & Planetary Atmospheric Dome
        drawSky(dusk, elapsedSec, st.cameraZoom, world.season.ordinal.toFloat(), lightningFlash)

        // Compute directional Sun / Moon lighting vectors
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

        // 2. 3D Sculpted Curved Terrain Chunks
        drawTerrainPass(
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB,
            dusk, elapsedSec, st.lens.ordinal.toFloat(), lightningFlash, lanternCount
        )

        // 3. Animated 3D Water Surface (with waves, shore foam & specular sun/lantern reflection)
        drawWaterPass(sunX, sunY, sunZ, dusk, elapsedSec, lanternCount)

        // 4. Hardware-Instanced 3D Objects (Buildings, Trees, Citizens, Boats, Squads, Clouds, Cursors)
        buildAndDrawInstances(
            st, dusk, elapsedSec,
            sunX, sunY, sunZ, sunR, sunG, sunB, skyR, skyG, skyB, gndR, gndG, gndB, lightningFlash
        )

        // 5. Dynamic 3D Weather & Power VFX Particles
        drawParticlesPass(st, elapsedSec, nowMs, dusk)
    }

    private fun drawSky(dusk: Float, time: Float, zoom: Float, seasonOrd: Float, lightning: Float) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uDusk"), dusk)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uTime"), time)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uZoom"), zoom)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uSeason"), seasonOrd)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uLightning"), lightning)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDepthMask(true)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawTerrainPass(
        sunX: Float, sunY: Float, sunZ: Float,
        sunR: Float, sunG: Float, sunB: Float,
        skyR: Float, skyG: Float, skyB: Float,
        gndR: Float, gndG: Float, gndB: Float,
        dusk: Float, time: Float, lensOrd: Float, lightning: Float, lanternCount: Int
    ) {
        GLES30.glUseProgram(terrainProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(terrainProgram, "uViewProj"), 1, false, camera.vpMatrix, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(terrainProgram, "uCamTarget"), camera.targetX, camera.targetZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uPlanetR"), camera.planetRadius)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uSunDir"), sunX, sunY, sunZ)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uSunColor"), sunR, sunG, sunB)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uSkyColor"), skyR, skyG, skyB)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uGroundColor"), gndR, gndG, gndB)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uDusk"), dusk)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uTime"), time)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uLensMode"), lensOrd)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uLightning"), lightning)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(terrainProgram, "uLanternCount"), lanternCount)
        if (lanternCount > 0) {
            GLES30.glUniform4fv(GLES30.glGetUniformLocation(terrainProgram, "uLanterns"), lanternCount, lanternArray, 0)
        }
        terrainManager.drawTerrain(terrainProgram)
    }

    private fun drawWaterPass(sunX: Float, sunY: Float, sunZ: Float, dusk: Float, time: Float, lanternCount: Int) {
        GLES30.glUseProgram(waterProgram)
        GLES30.glDepthMask(false)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(waterProgram, "uViewProj"), 1, false, camera.vpMatrix, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(waterProgram, "uCamTarget"), camera.targetX, camera.targetZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(waterProgram, "uPlanetR"), camera.planetRadius)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(waterProgram, "uCamPos"), camera.camPosX, camera.camPosY, camera.camPosZ)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(waterProgram, "uSunDir"), sunX, sunY, sunZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(waterProgram, "uDusk"), dusk)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(waterProgram, "uTime"), time)
        GLES30.glUniform1i(GLES30.glGetUniformLocation(waterProgram, "uLanternCount"), lanternCount)
        if (lanternCount > 0) {
            GLES30.glUniform4fv(GLES30.glGetUniformLocation(waterProgram, "uLanterns"), lanternCount, lanternArray, 0)
        }
        terrainManager.drawWater(waterProgram)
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
        val cx = camera.targetX
        val cz = camera.targetZ
        val cullRadius = when (st.quality) {
            GraphicsQuality.HIGH -> 78f
            GraphicsQuality.BALANCED -> 62f
            GraphicsQuality.ECONOMY -> 48f
        } / st.cameraZoom.coerceIn(0.6f, 2.5f)
        val cullR2 = (cullRadius * cullRadius).coerceAtLeast(1100f)

        val neighborColors = HashMap<Int, Long>(world.neighbors.size)
        world.neighbors.forEach { neighborColors[it.id] = it.bannerColorHex }
        val occupied = HashSet<Int>(world.structures.size * 2)
        world.structures.forEach { occupied.add(it.y * WORLD_SIZE + it.x) }

        val glowBase = (dusk * 1.15f + (if (world.festivalDaysLeft > 0) 0.55f else 0.12f)).coerceIn(0.10f, 1.25f)

        // 1. Structures (all 28+ types with 3-level house evolution & faction colors!)
        for (s in world.structures) {
            if (!world.inBounds(s.x, s.y)) continue
            val dx = s.x - cx; val dz = s.y - cz
            if (dx * dx + dz * dz > cullR2 * 1.6f) continue
            val h = if (s.type.onWater) WATER_LEVEL_Y else sampleTerrainHeight(world, s.x.toFloat(), s.y.toFloat())
            val kind = meshLib.meshForStructure(s.type, s.level, s.isComplete)
            val accentHex = if (s.ownerCityId == 0) 0xFF14B8A6L else (neighborColors[s.ownerCityId] ?: 0xFFD97706L)
            val (tr, tg, tb) = hexToRgb(accentHex)
            val scale = when {
                s.type.isMonument -> 1.32f
                s.type == StructureType.PLAZA -> 1.18f
                s.type == StructureType.MARKET || s.type == StructureType.SCHOOL || s.type == StructureType.LIBRARY -> 1.06f
                else -> 0.94f
            }
            val yaw = ((s.x * 17 + s.y * 31) and 3) * (PI.toFloat() * 0.5f)
            val em = if (s.type == StructureType.MINE_FORGE || s.type == StructureType.MONUMENT_LIGHTHOUSE) max(0.85f, glowBase) else glowBase
            pushInstance(kind, s.x.toFloat(), h, s.y.toFloat(), scale, yaw, tr, tg, tb, s.id.toFloat(), 0f, em, 1f)
        }

        // 2. Swaying 3D Trees (LOD density adapted to zoom & graphics quality)
        val treeStep = when {
            st.quality == GraphicsQuality.ECONOMY -> 3
            st.cameraZoom < 0.72f -> 2
            else -> 1
        }
        val seasonLeafTint = when (world.season) {
            Season.FLOWERS -> Triple(0.32f, 0.70f, 0.30f)
            Season.SUN -> Triple(0.36f, 0.62f, 0.24f)
            Season.MIST -> Triple(0.76f, 0.58f, 0.24f) // Golden autumn-mist foliage!
            Season.WATERS -> Triple(0.22f, 0.58f, 0.30f)
        }
        var ti = 0
        while (ti < treeSpots.size) {
            val (tx, ty, kindCode) = treeSpots[ti]
            ti += treeStep
            val idx = ty * WORLD_SIZE + tx
            if (occupied.contains(idx)) continue
            val dx = tx - cx; val dz = ty - cz
            if (dx * dx + dz * dz > cullR2) continue
            val h = sampleTerrainHeight(world, tx.toFloat(), ty.toFloat())
            val mesh = when (kindCode) {
                0 -> MeshKind.TREE_PINE
                2 -> MeshKind.TREE_ORCHARD
                else -> MeshKind.TREE_OAK
            }
            val (r, g, b) = when {
                world.fireTimer[idx] > 0 -> Triple(0.95f, 0.35f, 0.10f)
                world.frostTimer[idx] > 0 -> Triple(0.86f, 0.94f, 1.0f)
                else -> seasonLeafTint
            }
            val hash = ((tx * 73856093) xor (ty * 19349663)) and 255
            val sc = 0.72f + (hash / 255f) * 0.42f
            val sway = if (st.reduceMotion) 0f else 0.045f
            pushInstance(mesh, tx.toFloat(), h, ty.toFloat(), sc, (hash * 0.05f), r, g, b, hash * 0.13f, sway, 0f, 1f)
        }

        // 3. Articulated 3D Citizens (smooth walk bounce, directional facing, outfit colors)
        if (st.cameraZoom >= 0.65f) {
            for (res in world.residents) {
                if (!res.isAlive) continue
                val dx = res.worldX - cx; val dz = res.worldY - cz
                if (dx * dx + dz * dz > cullR2) continue
                val h = sampleTerrainHeight(world, res.worldX, res.worldY)
                val (tr, tg, tb) = hexToRgb(res.outfitHex)
                val moveDx = res.targetX - res.worldX
                val moveDz = res.targetY - res.worldY
                val moving = (moveDx * moveDx + moveDz * moveDz) > 0.01f
                val yaw = if (moving) atan2(moveDx, moveDz) else (res.id * 1.1f)
                val bounce = if (moving && !st.reduceMotion) -0.09f else 0f
                val sc = if (res.age < 12) 0.56f else 0.78f
                pushInstance(MeshKind.VILLAGER, res.worldX, h, res.worldY, sc, yaw, tr, tg, tb, res.id * 0.7f, bounce, 0f, 1f)

                if (res.id == st.selectedResidentId) {
                    pushInstance(MeshKind.RING_CURSOR, res.worldX, h + 0.06f, res.worldY, 0.75f, time * 1.4f, 0.10f, 0.88f, 0.76f, 0f, 0f, 0.9f, 0.92f)
                }
            }
        }

        // 4. 3D Wooden Sailboats & Physical Trade Convoys
        for (boat in st.boats) {
            val yaw = atan2(boat.dx, boat.dy)
            val (tr, tg, tb) = hexToRgb(boat.bannerHex)
            val sc = if (boat.isTradeBarge) 1.05f else 0.78f
            val rock = if (st.reduceMotion) 0f else 0.035f
            pushInstance(MeshKind.BOAT, boat.x, WATER_LEVEL_Y - 0.05f, boat.y, sc, yaw, tr, tg, tb, boat.id * 1.3f, rock, glowBase, 1f)
        }
        for (convoy in world.convoys) {
            val yaw = atan2(convoy.targetX - convoy.x, convoy.targetY - convoy.y)
            val (tr, tg, tb) = hexToRgb(convoy.bannerHex)
            val h = max(WATER_LEVEL_Y, sampleTerrainHeight(world, convoy.x, convoy.y))
            pushInstance(MeshKind.BOAT, convoy.x, h, convoy.y, 1.12f, yaw, tr, tg, tb, convoy.id * 0.9f, 0.03f, 0.85f, 1f)
        }

        // 5. Tactical 3D Military & Guard Squads (marching & clashing on borders!)
        for (sq in world.squads) {
            val h = sampleTerrainHeight(world, sq.x, sq.y)
            val yaw = atan2(sq.targetX - sq.x, sq.targetY - sq.y)
            val (tr, tg, tb) = hexToRgb(sq.bannerHex)
            val bounce = if (st.reduceMotion) 0f else if (sq.isClashing) -0.14f else -0.07f
            pushInstance(MeshKind.SQUAD, sq.x, h, sq.y, 1.08f, yaw, tr, tg, tb, sq.id * 0.8f, bounce, 0.4f, 1f)
        }

        // 6. Living Fauna
        if (st.cameraZoom >= 0.95f && st.quality != GraphicsQuality.ECONOMY) {
            for ((fx, fy, fa) in faunaSpots) {
                val dx = fx - cx; val dz = fy - cz
                if (dx * dx + dz * dz > cullR2 * 0.65f) continue
                val wanderX = fx + sin(time * 0.7f + fx) * 0.55f
                val wanderZ = fy + cos(time * 0.6f + fy) * 0.55f
                val h = max(WATER_LEVEL_Y, sampleTerrainHeight(world, wanderX, wanderZ))
                val (r, g, b) = when (fa) {
                    1 -> Triple(0.32f, 0.82f, 0.94f)
                    2 -> Triple(0.98f, 0.82f, 0.24f)
                    else -> Triple(0.50f, 0.34f, 0.22f)
                }
                pushInstance(MeshKind.FAUNA, wanderX, h, wanderZ, 0.65f, time * 0.4f + fx, r, g, b, fx.toFloat(), -0.05f, 0f, 1f)
            }
        }

        // 7. Drifting 3D Soft Clouds high above the curved planet
        if (st.quality != GraphicsQuality.ECONOMY) {
            for (ci in 0 until 7) {
                val cloudX = ((ci * 18.5f + time * (0.45f + (ci % 3) * 0.14f)) % (WORLD_SIZE + 16f)) - 8f
                val cloudZ = 10f + ci * 13.5f
                val cloudY = 9.5f + (ci % 3) * 1.4f
                pushInstance(MeshKind.CLOUD_PUFF, cloudX, cloudY, cloudZ, 1.45f + (ci % 3) * 0.45f, ci * 0.9f, 1f, 1f, 1f, 0f, 0f, 0f, 0.56f)
            }
        }

        // 8. Interactive 3D Placement Hologram OR Glowing Power Brush Ring under finger!
        val hover = st.hoverTile
        if (hover != null && st.activeBrushRadius != null && st.isPaintMode) {
            val hx = hover.first.coerceIn(0, WORLD_SIZE - 1)
            val hz = hover.second.coerceIn(0, WORLD_SIZE - 1)
            val hh = max(WATER_LEVEL_Y, sampleTerrainHeight(world, hx.toFloat(), hz.toFloat()))
            val bType = st.selectedBuildType
            if (bType != null) {
                val valid = canPreviewBuild3D(world, bType, hx, hz)
                val (hr, hg, hb) = if (valid) Triple(0.16f, 0.88f, 0.76f) else Triple(0.96f, 0.28f, 0.24f)
                val mesh = meshLib.meshForStructure(bType, 1, true)
                pushInstance(mesh, hx.toFloat(), hh + 0.08f, hz.toFloat(), 1.05f, 0f, hr, hg, hb, 0f, 0f, 0.75f, 0.64f)
                pushInstance(MeshKind.RING_CURSOR, hx.toFloat(), hh + 0.08f, hz.toFloat(), 1.0f, time * 1.8f, hr, hg, hb, 0f, 0f, 0.9f, 0.85f)
            } else {
                val rad = st.activeBrushRadius.coerceAtLeast(1) + 0.55f
                pushInstance(MeshKind.RING_CURSOR, hx.toFloat(), hh + 0.14f, hz.toFloat(), rad, time * 1.5f, 1.0f, 0.80f, 0.26f, 0f, 0f, 0.9f, 0.88f)
            }
        }

        // Issue one single instanced draw call per MeshKind!
        GLES30.glUseProgram(instancedProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(instancedProgram, "uViewProj"), 1, false, camera.vpMatrix, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(instancedProgram, "uCamTarget"), camera.targetX, camera.targetZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(instancedProgram, "uPlanetR"), camera.planetRadius)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(instancedProgram, "uTime"), time)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(instancedProgram, "uSunDir"), sunX, sunY, sunZ)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(instancedProgram, "uSunColor"), sunR, sunG, sunB)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(instancedProgram, "uSkyColor"), skyR, skyG, skyB)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(instancedProgram, "uGroundColor"), gndR, gndG, gndB)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(instancedProgram, "uDusk"), dusk)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(instancedProgram, "uLightning"), lightning)

        val vStride = 10 * 4
        val iStride = 12 * 4

        for ((kind, builder) in instanceBatches) {
            val count = builder.size / 12
            if (count <= 0) continue
            val mesh = meshLib.get(kind) ?: continue

            // Bind per-vertex geometry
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

            // Upload & bind per-instance attributes
            val buf = builder.asFloatBuffer()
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

        // Reset divisors cleanly
        GLES30.glVertexAttribDivisor(3, 0)
        GLES30.glVertexAttribDivisor(4, 0)
        GLES30.glVertexAttribDivisor(5, 0)
        GLES30.glDisableVertexAttribArray(3)
        GLES30.glDisableVertexAttribArray(4)
        GLES30.glDisableVertexAttribArray(5)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, 0)
    }

    private fun drawParticlesPass(st: RenderSceneState, time: Float, nowMs: Long, dusk: Float) {
        particleFloats.clear()
        val world = st.world

        // Active Power & Event 3D VFX bursts
        for (vfx in st.vfxEvents) {
            val progress = ((nowMs - vfx.createdAtMs).toFloat() / vfx.durationMs.toFloat()).coerceIn(0f, 1f)
            if (progress >= 1f) continue
            val inv = 1f - progress
            val baseH = max(WATER_LEVEL_Y, sampleTerrainHeight(world, vfx.x, vfx.y))
            val rad = vfx.radius.coerceAtLeast(1.8f)

            when (vfx.kind) {
                "meteor" -> {
                    if (progress < 0.42f) {
                        val fallT = progress / 0.42f
                        val mx = vfx.x - (1f - fallT) * 14f
                        val my = baseH + (1f - fallT) * 24f
                        val mz = vfx.y - (1f - fallT) * 9f
                        pushParticle(mx, my, mz, 42f, 1.0f, 0.92f, 0.55f, 1f)
                        for (k in 1..10) {
                            pushParticle(mx - k * 0.7f, my + k * 1.1f, mz - k * 0.4f, 26f - k * 1.5f, 1.0f, 0.42f, 0.10f, 0.85f)
                        }
                    } else {
                        for (k in 0 until 20) {
                            val a = k * 0.314f
                            val d = rad * (0.4f + progress * 1.6f)
                            pushParticle(vfx.x + cos(a) * d, baseH + 0.6f + progress * 2.5f, vfx.y + sin(a) * d, 24f * inv, 1.0f, 0.45f, 0.12f, inv)
                        }
                    }
                }
                "lightning" -> {
                    if (progress < 0.5f) {
                        for (k in 0..14) {
                            val zig = if (k % 2 == 0) 0.45f else -0.45f
                            pushParticle(vfx.x + zig, baseH + k * 1.3f, vfx.y + zig * 0.6f, 22f, 1.0f, 0.98f, 0.68f, inv * 1.6f)
                        }
                    }
                    for (k in 0 until 12) {
                        val a = k * 0.52f
                        val d = rad * progress * 1.4f
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.5f, vfx.y + sin(a) * d, 18f * inv, 0.38f, 0.84f, 1.0f, inv)
                    }
                }
                "rain", "flood" -> {
                    for (k in 0 until 22) {
                        val rx = vfx.x + sin(k * 2.1f) * rad
                        val rz = vfx.y + cos(k * 1.7f) * rad
                        val ry = baseH + ((1f - ((progress * 2.2f + k * 0.17f) % 1f)) * 9f)
                        pushParticle(rx, ry, rz, 12f, 0.45f, 0.82f, 1.0f, inv * 0.9f)
                    }
                }
                "frost" -> {
                    for (k in 0 until 16) {
                        val a = k * 0.39f + time
                        val d = rad * (0.25f + (k % 4) * 0.25f)
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.8f + progress * 2.2f, vfx.y + sin(a) * d, 16f * inv, 0.82f, 0.95f, 1.0f, inv)
                    }
                }
                "heal", "peace" -> {
                    for (k in 0 until 16) {
                        val a = k * 0.39f + time * 1.5f
                        val d = rad * (0.3f + progress * 0.9f)
                        pushParticle(vfx.x + cos(a) * d, baseH + 0.5f + progress * 3.8f, vfx.y + sin(a) * d, 18f * inv, 0.22f, 0.94f, 0.64f, inv)
                    }
                }
                else -> {
                    val isFest = vfx.kind == "festival"
                    for (k in 0 until 18) {
                        val a = k * 0.35f + time * 1.2f
                        val d = rad * (0.3f + progress * 1.1f)
                        pushParticle(
                            vfx.x + cos(a) * d, baseH + 0.6f + progress * 4.2f, vfx.y + sin(a) * d,
                            20f * inv,
                            if (isFest) 1.0f else 0.98f,
                            if (isFest) 0.68f else 0.86f,
                            if (isFest) 0.22f else 0.34f,
                            inv
                        )
                    }
                }
            }
        }

        // Ambient 3D Rising Smoke from Forges & Festival River Lanterns + Clash Sparks
        if (!st.reduceMotion && st.quality != GraphicsQuality.ECONOMY) {
            for (s in world.structures) {
                if (!s.isComplete) continue
                if (s.type == StructureType.MINE_FORGE || (dusk > 0.35f && s.type == StructureType.HOUSE && s.level >= 2)) {
                    val h = sampleTerrainHeight(world, s.x.toFloat(), s.y.toFloat())
                    val p = ((time * 0.55f + s.id * 0.37f) % 1f)
                    pushParticle(s.x + 0.3f + sin(time + s.id) * 0.25f, h + 1.8f + p * 2.4f, s.y - 0.2f, 14f + p * 12f, 0.78f, 0.76f, 0.74f, (1f - p) * 0.42f)
                }
            }
            for (sq in world.squads) {
                if (sq.isClashing) {
                    val h = sampleTerrainHeight(world, sq.x, sq.y)
                    val p = ((time * 3.5f + sq.id) % 1f)
                    pushParticle(sq.x + sin(time * 9f + sq.id) * 0.5f, h + 0.9f + p * 1.1f, sq.y + cos(time * 7f) * 0.5f, 18f * (1f - p), 1.0f, 0.86f, 0.32f, 1f - p)
                }
            }
            // Seasonal drifting petals in Flowers or misty rain droplets in Waters
            val ambCount = if (st.quality == GraphicsQuality.HIGH) 24 else 12
            if (world.season == Season.FLOWERS || world.season == Season.WATERS || world.festivalDaysLeft > 0) {
                for (k in 0 until ambCount) {
                    val px = camera.targetX + sin(k * 1.73f + time * 0.22f) * 20f
                    val pz = camera.targetZ + cos(k * 2.11f - time * 0.19f) * 20f
                    val py = when {
                        world.festivalDaysLeft > 0 -> 1.4f + ((time * 0.8f + k * 0.31f) % 6f)
                        world.season == Season.WATERS -> 10f - ((time * 4.5f + k * 0.77f) % 9f)
                        else -> 4.5f + sin(time * 1.2f + k) * 2.2f
                    }
                    when {
                        world.festivalDaysLeft > 0 -> pushParticle(px, py, pz, 14f, 1.0f, 0.78f, 0.26f, 0.82f)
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
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(particleProgram, "uViewProj"), 1, false, camera.vpMatrix, 0)
        GLES30.glUniform2f(GLES30.glGetUniformLocation(particleProgram, "uCamTarget"), camera.targetX, camera.targetZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(particleProgram, "uPlanetR"), camera.planetRadius)

        val buf = particleFloats.asFloatBuffer()
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, particleVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, particleFloats.size * 4, buf, GLES30.GL_STREAM_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 4, GLES30.GL_FLOAT, false, 8 * 4, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 4, GLES30.GL_FLOAT, false, 8 * 4, 4 * 4)
        GLES30.glDrawArrays(GLES30.GL_POINTS, 0, count)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glDepthMask(true)
    }

    private fun collectLanterns(world: WorldSnapshot): Int {
        var idx = 0
        fun add(x: Float, z: Float, rad: Float) {
            if (idx >= 16) return
            val y = sampleTerrainHeight(world, x, z) + 1.2f
            lanternArray[idx * 4 + 0] = x
            lanternArray[idx * 4 + 1] = y
            lanternArray[idx * 4 + 2] = z
            lanternArray[idx * 4 + 3] = rad
            idx++
        }
        add(world.plazaX.toFloat(), world.plazaY.toFloat(), 11.5f)
        for (nb in world.neighbors) add(nb.x.toFloat(), nb.y.toFloat(), 9.5f)
        for (s in world.structures) {
            if (!s.isComplete) continue
            val r = when (s.type) {
                StructureType.MONUMENT_LIGHTHOUSE -> 16f
                StructureType.MARKET, StructureType.TAVERN, StructureType.MINE_FORGE -> 7.5f
                StructureType.HOUSE -> if (s.level >= 3) 5.5f else 0f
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
        val trees = ArrayList<Triple<Int, Int, Int>>(900)
        val fauna = ArrayList<Triple<Int, Int, Int>>(120)
        for (y in 1 until WORLD_SIZE - 1) {
            for (x in 1 until WORLD_SIZE - 1) {
                val i = y * WORLD_SIZE + x
                val e = world.elevation[i]
                val b = world.biomeIds[i]
                if (e >= 2 && (b == Biome.DENSE_FOREST.id || b == Biome.ORCHARD.id)) {
                    val h = ((x * 73856093) xor (y * 19349663)) and 7
                    if (h < 4) {
                        val k = when {
                            b == Biome.ORCHARD.id -> 2
                            e >= 3 && (h and 1) == 0 -> 0
                            else -> 1
                        }
                        trees.add(Triple(x, y, k))
                    }
                }
                if ((x and 1) == 0 && (y and 1) == 0 && world.faunaKind[i] > 0) {
                    fauna.add(Triple(x, y, world.faunaKind[i]))
                }
            }
        }
        treeSpots = trees
        faunaSpots = fauna
    }

    private fun pushInstance(
        kind: MeshKind,
        x: Float, y: Float, z: Float, scale: Float,
        yaw: Float, r: Float, g: Float, b: Float,
        animPhase: Float, swayAmp: Float, emissive: Float, alpha: Float
    ) {
        val batch = instanceBatches.getOrPut(kind) { FloatArrayBuilder(512) }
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

    private fun hexToRgb(hex: Long): Triple<Float, Float, Float> = Triple(
        ((hex shr 16) and 0xFF) / 255f,
        ((hex shr 8) and 0xFF) / 255f,
        (hex and 0xFF) / 255f
    )

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private class FloatArrayBuilder(initialCap: Int) {
        private var arr = FloatArray(initialCap)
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

        fun asFloatBuffer(): java.nio.FloatBuffer {
            val buf = ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            buf.put(arr, 0, size)
            buf.position(0)
            return buf
        }
    }
}
