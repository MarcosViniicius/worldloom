package com.milmargens.ui.gl

import android.opengl.Matrix
import com.milmargens.sim.LARGE_GRID_SIZE
import com.milmargens.sim.WorldSnapshot
import kotlin.math.*

/**
 * 3D Orbital Camera & Exact Curved-Planet Raycaster.
 *
 * Smoothly transitions camera elevation & pitch across the 4 Mil Margens scales:
 *   Atlas (zoom 0.45)  -> High orbital dome view (pitch 62°, visible curved 3D planet!)
 *   Kingdom (1.25)     -> Strategic diorama view (pitch 48°)
 *   City (2.25)        -> Neighborhood view (pitch 38°)
 *   Person (3.4..4.2)  -> Intimate street-level facade view (pitch 26°)
 */
internal class GlCameraController {
    val projMatrix = FloatArray(16)
    val viewMatrix = FloatArray(16)
    val vpMatrix = FloatArray(16)
    val invVpMatrix = FloatArray(16)

    @Volatile var viewportW: Int = 1
    @Volatile var viewportH: Int = 1
    @Volatile var targetX: Float = LARGE_GRID_SIZE * 0.5f
    @Volatile var targetZ: Float = LARGE_GRID_SIZE * 0.5f
    @Volatile var zoom: Float = 1.25f
    @Volatile var yawDeg: Float = 45f
    @Volatile var camPosX: Float = 48f
    @Volatile var camPosY: Float = 38f
    @Volatile var camPosZ: Float = 86f
    @Volatile var planetRadius: Float = 190f

    fun planetDropY(wx: Float, wz: Float): Float {
        val dx = wx - targetX
        val dz = wz - targetZ
        val d2 = dx * dx + dz * dz
        val r = planetRadius
        val maxD2 = r * r * 0.84f
        val clamped = min(d2, maxD2)
        var drop = r - sqrt(max(0.0001f, r * r - clamped))
        if (d2 > maxD2) {
            drop += (sqrt(d2) - sqrt(maxD2)) * 1.15f
        }
        return drop
    }

    fun updateMatrices(cx: Float, cz: Float, zVal: Float, yaw: Float, w: Int, h: Int) {
        viewportW = w.coerceAtLeast(1)
        viewportH = h.coerceAtLeast(1)
        targetX = cx
        targetZ = cz
        zoom = zVal.coerceIn(0.28f, 4.5f)
        yawDeg = yaw

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val fovY = if (aspect > 1.2f) 40f else 46f
        Matrix.perspectiveM(projMatrix, 0, fovY, aspect, 1.5f, 560f)

        // Smooth camera distance & pitch from Atlas (orbital) to Person (street)
        val tZoom = ((zoom - 0.28f) / (4.5f - 0.28f)).coerceIn(0f, 1f)
        val dist = 62f / zoom.pow(0.88f)
        val pitchDeg = 64f - tZoom * 38f // 64° orbital -> 26° street!
        planetRadius = 104f + zoom * 78f  // Dramatic round planet zoomed out -> gentle horizon zoomed in!

        val pitchRad = Math.toRadians(pitchDeg.toDouble()).toFloat()
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val horizDist = dist * cos(pitchRad)
        val vertDist = dist * sin(pitchRad)

        val lookY = 1.4f
        camPosX = targetX + horizDist * sin(yawRad)
        camPosY = lookY + vertDist
        camPosZ = targetZ + horizDist * cos(yawRad)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camPosX, camPosY, camPosZ,
            targetX, lookY, targetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invVpMatrix, 0, vpMatrix, 0)
    }

    /**
     * Converts a 2D screen drag delta into world (dx, dz) aligned with the current camera yaw!
     */
    fun screenDeltaToWorldPan(deltaPxX: Float, deltaPxY: Float): Pair<Float, Float> {
        val worldPerPx = (66f / zoom.pow(0.88f)) / min(viewportW, viewportH).coerceAtLeast(300).toFloat()
        val yawRad = Math.toRadians(yawDeg.toDouble()).toFloat()
        val rightX = cos(yawRad)
        val rightZ = -sin(yawRad)
        val fwdX = -sin(yawRad)
        val fwdZ = -cos(yawRad)

        val moveRight = -deltaPxX * worldPerPx
        val moveFwd = deltaPxY * worldPerPx * 1.28f
        return (rightX * moveRight + fwdX * moveFwd) to (rightZ * moveRight + fwdZ * moveFwd)
    }

    /**
     * Projects any 3D world position (including spherical planet curvature drop) into 2D screen pixels
     * for razor-sharp floating Compose nameplates & markers.
     */
    fun projectToScreen(wx: Float, wy: Float, wz: Float): Pair<Float, Float>? {
        val curvedY = wy - planetDropY(wx, wz)
        val inVec = floatArrayOf(wx, curvedY, wz, 1f)
        val clip = FloatArray(4)
        Matrix.multiplyMV(clip, 0, vpMatrix, 0, inVec, 0)
        if (clip[3] <= 0.1f) return null
        val ndcX = clip[0] / clip[3]
        val ndcY = clip[1] / clip[3]
        if (ndcX < -1.3f || ndcX > 1.3f || ndcY < -1.3f || ndcY > 1.3f) return null
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        return sx to sy
    }

    fun bannerAt(world: WorldSnapshot, sx: Float, sy: Float): Int? {
        var best: Int? = null
        var closest = Float.MAX_VALUE
        val centerOffset = if (zoom < 0.78f) 31f else 47f
        fun check(id: Int, x: Int, y: Int) {
            val height = sampleTerrainHeight(world, x.toFloat(), y.toFloat()) + 2.1f
            val anchor = projectToScreen(x.toFloat(), height, y.toFloat()) ?: return
            val dx = abs(anchor.first - sx)
            val dy = abs(anchor.second - centerOffset - sy)
            if (dx <= 75f && dy <= 28f && dx + dy < closest) {
                best = id
                closest = dx + dy
            }
        }
        if (!world.isSpontaneous || world.residents.isNotEmpty()) check(0, world.plazaX, world.plazaY)
        for (city in world.neighbors) check(city.id, city.x, city.y)
        return best
    }

    /**
     * Exact 3D curved-terrain ray-marcher: unprojects screen touch (sx, sy) into a 3D world ray
     * and intersects the exact heightmap + spherical planet curvature with binary refinement!
     */
    fun screenToGrid(sx: Float, sy: Float, world: WorldSnapshot): Pair<Int, Int> {
        val ndcX = (sx / viewportW) * 2f - 1f
        val ndcY = 1f - (sy / viewportH) * 2f

        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)
        Matrix.multiplyMV(nearWorld, 0, invVpMatrix, 0, floatArrayOf(ndcX, ndcY, -1f, 1f), 0)
        Matrix.multiplyMV(farWorld, 0, invVpMatrix, 0, floatArrayOf(ndcX, ndcY, 1f, 1f), 0)
        if (abs(nearWorld[3]) < 1e-5f || abs(farWorld[3]) < 1e-5f) {
            return targetX.roundToInt().coerceIn(0, world.gridSize - 1) to targetZ.roundToInt().coerceIn(0, world.gridSize - 1)
        }

        val ox = nearWorld[0] / nearWorld[3]
        val oy = nearWorld[1] / nearWorld[3]
        val oz = nearWorld[2] / nearWorld[3]
        var dx = farWorld[0] / farWorld[3] - ox
        var dy = farWorld[1] / farWorld[3] - oy
        var dz = farWorld[2] / farWorld[3] - oz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        dx /= len; dy /= len; dz /= len

        // Ray-march against curved terrain surface
        var prevT = 0f
        var hitX = targetX
        var hitZ = targetZ
        var found = false
        val maxT = 380f
        val step = 1.6f
        var t = 2f
        while (t <= maxT) {
            val px = ox + dx * t
            val py = oy + dy * t
            val pz = oz + dz * t
            val surfY = sampleTerrainHeight(world, px, pz) - planetDropY(px, pz)
            if (py <= surfY) {
                // Binary search refinement (5 steps -> <0.05 tile precision!)
                var lo = prevT
                var hi = t
                repeat(5) {
                    val mid = (lo + hi) * 0.5f
                    val mx = ox + dx * mid
                    val my = oy + dy * mid
                    val mz = oz + dz * mid
                    val mSurf = sampleTerrainHeight(world, mx, mz) - planetDropY(mx, mz)
                    if (my <= mSurf) hi = mid else lo = mid
                }
                val finalT = (lo + hi) * 0.5f
                hitX = ox + dx * finalT
                hitZ = oz + dz * finalT
                found = true
                break
            }
            prevT = t
            t += step
        }

        if (!found && abs(dy) > 1e-4f) {
            val planeT = (1.2f - oy) / dy
            if (planeT > 0f) {
                hitX = ox + dx * planeT
                hitZ = oz + dz * planeT
            }
        }

        return hitX.roundToInt().coerceIn(0, world.gridSize - 1) to hitZ.roundToInt().coerceIn(0, world.gridSize - 1)
    }
}
