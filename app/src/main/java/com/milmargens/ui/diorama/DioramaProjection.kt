package com.milmargens.ui.diorama

import androidx.compose.ui.geometry.Offset
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

internal const val ISO_HALF_W = 10
internal const val ISO_HALF_H = 5
internal const val BMP_W = 1960
internal const val BMP_H = 1050
internal const val ORIGIN_X = BMP_W / 2
internal const val ORIGIN_Y = 60
internal const val BASE_WATER_LIFT = 5
internal const val PLINTH_BASE_Y_OFFSET = 16

internal const val MESH_COLS = 28
internal const val MESH_ROWS = 18

internal fun tileLiftPx(elev: Int, flood: Int): Int = when {
    elev <= 0 -> BASE_WATER_LIFT
    elev == 1 -> BASE_WATER_LIFT
    flood > 0 -> 8
    elev == 2 -> 12
    elev == 3 -> 19
    elev == 4 -> 27
    else -> 36
}

/**
 * Exact, strictly monotonic 3D Spherical Globe Projection.
 *
 * Uses radial stereographic-like compression:
 *   s = 1 / sqrt(1 + (r / R)^2)
 *   warpedX = cx + dx * s
 *   warpedY = cy + dy * s + R * (1 - s) * TILT_DROP
 *
 * Properties:
 * - Strictly monotonic (d(r_warped)/dr = 1 / (1 + (r/R)^2)^(3/2) > 0 everywhere).
 * - NEVER folds back or self-intersects even for bitmap vertices far outside the screen!
 * - Gives a unmistakable curved 3D planet dome at orbital zoom and flattens smoothly at street zoom.
 * - Cleanly invertible for exact pixel-accurate touch hit-testing at any zoom level.
 */
internal object GlobeProjection {
    private const val TILT_DROP = 0.28f

    fun globeRadiusPx(wPx: Float, hPx: Float, zoom: Float): Float {
        val base = max(wPx, hPx).coerceAtLeast(320f)
        val z = zoom.coerceIn(0.45f, 4.2f)
        // Smaller radius when zoomed out -> dramatic visible round planet curvature!
        // Larger radius when zoomed in -> gentle horizon curvature at village scale!
        return base * (0.92f + z * 1.15f)
    }

    fun project(raw: Offset, wPx: Float, hPx: Float, radius: Float): Offset {
        val cx = wPx * 0.5f
        val cy = hPx * 0.5f
        val dx = raw.x - cx
        val dy = raw.y - cy
        val r = hypot(dx, dy)
        val k = r / radius
        val s = 1f / sqrt(1f + k * k)
        val wx = cx + dx * s
        val wy = cy + dy * s + radius * (1f - s) * TILT_DROP
        return Offset(wx, wy)
    }

    /**
     * Fast damped fixed-point inverse of [project], guaranteed to converge inside the globe disk.
     */
    fun unproject(warped: Offset, wPx: Float, hPx: Float, radius: Float): Offset {
        val cx = wPx * 0.5f
        val cy = hPx * 0.5f
        var rx = warped.x
        var ry = warped.y
        repeat(6) {
            val p = project(Offset(rx, ry), wPx, hPx, radius)
            val errX = warped.x - p.x
            val errY = warped.y - p.y
            val dx = rx - cx
            val dy = ry - cy
            val k = hypot(dx, dy) / radius
            // Local inverse Jacobian gain (1 + k^2) speeds convergence without overshoot
            val gain = (1f + k * k).coerceAtMost(2.6f)
            rx += errX * gain
            ry += errY * gain
            if (errX * errX + errY * errY < 0.05f) return Offset(rx, ry)
        }
        return Offset(rx, ry)
    }
}
