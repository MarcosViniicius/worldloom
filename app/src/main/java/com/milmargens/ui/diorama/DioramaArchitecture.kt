package com.milmargens.ui.diorama

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.milmargens.sim.BoatEntity
import com.milmargens.sim.Season
import com.milmargens.sim.Structure
import com.milmargens.sim.StructureType
import com.milmargens.sim.WORLD_SIZE
import com.milmargens.sim.WorldSnapshot
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val OUTLINE_DARK = Color(0x55181C24)
private val TIMBER_DARK = Color(0xFF5A3921)
private val TIMBER_MID = Color(0xFF7D4E2A)
private val STONE_LIGHT = Color(0xFFD5DCE4)
private val STONE_MID = Color(0xFF9AA7B8)
private val STONE_DARK = Color(0xFF64748B)

internal fun DrawScope.draw3DTree(
    base: Offset,
    u: Float,
    kind: Int,
    season: Season,
    burning: Boolean,
    frosted: Boolean,
    alpha: Float,
    t: Float,
    seed: Int
) {
    val sway = sin(t * 1.8f + seed * 0.7f) * u * 0.08f
    val h = u * 1.38f

    // Soft dappled ground shadow
    drawOval(
        color = Color(0xFF0A1D24).copy(alpha = 0.28f * alpha),
        topLeft = Offset(base.x - u * 0.14f, base.y - u * 0.14f),
        size = Size(u * 1.08f, u * 0.46f)
    )

    // Tapered shaded trunk + root flare
    val trunk = Path().apply {
        moveTo(base.x - u * 0.14f, base.y + u * 0.04f)
        lineTo(base.x + u * 0.14f, base.y + u * 0.04f)
        lineTo(base.x + u * 0.08f + sway * 0.35f, base.y - h * 0.44f)
        lineTo(base.x - u * 0.08f + sway * 0.35f, base.y - h * 0.44f)
        close()
    }
    drawPath(trunk, Color(0xFF6B4426).copy(alpha = alpha))

    if (kind == 0) {
        // Layered 3D Alpine Pine with shaded right facet & sunlit left facet
        val shadeCol = if (frosted) Color(0xFF7BB4C9) else Color(0xFF194B2D)
        val midCol = if (frosted) Color(0xFFB7E1EE) else Color(0xFF286E3E)
        val litCol = if (frosted) Color(0xFFF0FAFF) else Color(0xFF459E56)
        for (tier in 0..2) {
            val ty = base.y - h * (0.28f + tier * 0.28f)
            val tw = u * (0.68f - tier * 0.15f)
            val th = h * 0.44f
            val tipX = base.x + sway * (0.5f + tier * 0.3f)
            val leftCone = Path().apply {
                moveTo(tipX, ty - th)
                lineTo(tipX, ty + u * 0.08f)
                lineTo(base.x - tw + sway * 0.2f, ty)
                close()
            }
            val rightCone = Path().apply {
                moveTo(tipX, ty - th)
                lineTo(base.x + tw + sway * 0.2f, ty)
                lineTo(tipX, ty + u * 0.08f)
                close()
            }
            drawPath(rightCone, shadeCol.copy(alpha = alpha))
            drawPath(leftCone, (if (tier == 2) litCol else midCol).copy(alpha = alpha))
        }
    } else {
        // Lush Multi-Cluster Painterly Canopy (Oak / Orchard)
        val darkLeaf = when {
            frosted -> Color(0xFF8EC2D6)
            season == Season.SUN -> Color(0xFF2E6B2C)
            else -> Color(0xFF1F5D33)
        }
        val midLeaf = when {
            frosted -> Color(0xFFC8E9F5)
            season == Season.FLOWERS && kind == 2 -> Color(0xFFF48FB1)
            season == Season.SUN -> Color(0xFF559E40)
            else -> Color(0xFF388E49)
        }
        val litLeaf = when {
            frosted -> Color(0xFFF2FBFF)
            season == Season.FLOWERS && kind == 2 -> Color(0xFFFFD1E0)
            season == Season.SUN -> Color(0xFF88CC54)
            else -> Color(0xFF66BE60)
        }
        val cx = base.x + sway
        val cy = base.y - h * 0.60f
        drawCircle(darkLeaf.copy(alpha = alpha), radius = u * 0.48f, center = Offset(cx + u * 0.16f, cy + u * 0.08f))
        drawCircle(darkLeaf.copy(alpha = alpha), radius = u * 0.42f, center = Offset(cx - u * 0.18f, cy + u * 0.10f))
        drawCircle(midLeaf.copy(alpha = alpha), radius = u * 0.46f, center = Offset(cx, cy - u * 0.06f))
        drawCircle(litLeaf.copy(alpha = alpha), radius = u * 0.30f, center = Offset(cx - u * 0.14f, cy - u * 0.20f))

        if (kind == 2 && !frosted) {
            drawCircle(Color(0xFFFF6D3B).copy(alpha = alpha), radius = u * 0.10f, center = Offset(cx - u * 0.22f, cy - u * 0.04f))
            drawCircle(Color(0xFFFFD54F).copy(alpha = alpha), radius = u * 0.09f, center = Offset(cx + u * 0.18f, cy - u * 0.14f))
            drawCircle(Color(0xFFFF8A65).copy(alpha = alpha), radius = u * 0.09f, center = Offset(cx + u * 0.04f, cy + u * 0.10f))
        }
    }

    if (burning) {
        val flicker = 0.85f + 0.15f * sin(t * 14f + seed)
        drawCircle(Color(0xFFFF5722).copy(alpha = 0.85f * alpha), radius = u * 0.48f * flicker, center = Offset(base.x, base.y - h * 0.62f))
        drawCircle(Color(0xFFFFE066).copy(alpha = 0.90f * alpha), radius = u * 0.26f * flicker, center = Offset(base.x, base.y - h * 0.68f))
    }
}

internal fun DrawScope.drawFaunaLife(
    world: WorldSnapshot,
    faunaSpots: List<Triple<Int, Int, Int>>,
    u: Float,
    t: Float,
    isoToScreen: (Float, Float, Float) -> Offset,
    wPx: Float,
    hPx: Float
) {
    faunaSpots.forEach { (fx, fy, kind) ->
        val idx = fy * WORLD_SIZE + fx
        val lift = tileLiftPx(world.elevation[idx], world.floodTimer[idx]).toFloat()
        val p = isoToScreen(
            fx.toFloat() + sin(t * 0.9f + fx * 1.3f) * 0.38f,
            fy.toFloat() + cos(t * 0.7f + fy * 1.1f) * 0.38f,
            lift
        )
        if (p.x !in -24f..(wPx + 24f) || p.y !in -24f..(hPx + 24f)) return@forEach
        when (kind) {
            1 -> { // Leaping silver river fish + concentric water ripple
                val hop = abs(sin(t * 2.4f + fx * 0.9f))
                if (hop > 0.62f) {
                    val rippleR = (hop - 0.62f) * 2.5f
                    drawOval(
                        Color(0xFFBAE6FD).copy(alpha = (1f - rippleR * 0.5f).coerceIn(0.2f, 0.85f)),
                        Offset(p.x - u * 0.36f * rippleR, p.y - u * 0.14f * rippleR),
                        Size(u * 0.72f * rippleR, u * 0.28f * rippleR),
                        style = Stroke(1.4f)
                    )
                    drawOval(
                        Color(0xFFE2E8F0),
                        Offset(p.x - u * 0.18f, p.y - hop * u * 0.48f),
                        Size(u * 0.36f, u * 0.18f)
                    )
                }
            }
            2 -> { // Fluttering golden-winged butterflies
                val wing = abs(sin(t * 11f + fx))
                val hx = p.x + sin(t * 3.1f + fx) * u * 0.42f
                val hy = p.y - u * 0.62f + cos(t * 4.4f + fy) * u * 0.22f
                drawOval(Color(0xFFFDE047), Offset(hx - u * 0.18f * wing, hy - u * 0.10f), Size(u * 0.18f * wing, u * 0.18f))
                drawOval(Color(0xFFFB923C), Offset(hx, hy - u * 0.10f), Size(u * 0.18f * wing, u * 0.18f))
            }
            3 -> { // Grazing wild boar with shadow, ears & tusks
                drawOval(Color(0x45000000), Offset(p.x - u * 0.28f, p.y - u * 0.04f), Size(u * 0.56f, u * 0.24f))
                drawRoundRect(Color(0xFF6B4226), Offset(p.x - u * 0.26f, p.y - u * 0.30f), Size(u * 0.50f, u * 0.28f), CornerRadius(u * 0.12f))
                drawCircle(Color(0xFF4A2C1A), radius = (u * 0.14f).coerceAtLeast(1.8f), center = Offset(p.x + u * 0.20f, p.y - u * 0.20f))
                drawCircle(Color(0xFFFFFBEB), radius = (u * 0.05f).coerceAtLeast(1.0f), center = Offset(p.x + u * 0.31f, p.y - u * 0.16f))
            }
        }
    }
}

internal fun DrawScope.draw3DBoat(b: BoatEntity, pos: Offset, u: Float, duskFactor: Float, t: Float) {
    val bob = sin(t * 2.6f + b.id) * 1.5f
    val c = Offset(pos.x, pos.y + bob)
    val dir = if (b.dx >= 0f) 1f else -1f

    // Wake foam trail behind hull
    drawOval(
        Color.White.copy(alpha = 0.36f),
        Offset(c.x - u * 1.05f, c.y - u * 0.28f),
        Size(u * 2.1f, u * 0.72f),
        style = Stroke(width = 1.6f)
    )
    // Carved wooden hull + bow prow
    drawIsoExtrudedBox(c, u * 0.76f, u * 0.30f, u * 0.30f, Color(0xFF9C5E2B), Color(0xFF633917), Color(0xFFC2824A))
    // Mast + yards
    drawLine(TIMBER_DARK, Offset(c.x, c.y - u * 0.26f), Offset(c.x, c.y - u * 1.68f), strokeWidth = (u * 0.11f).coerceAtLeast(1.5f))
    // Billowing shaded sail
    val billow = sin(t * 3.2f + b.id) * u * 0.08f
    val sail = Path().apply {
        moveTo(c.x, c.y - u * 1.62f)
        quadraticTo(c.x + dir * (u * 0.85f + billow), c.y - u * 0.98f, c.x + dir * u * 0.68f, c.y - u * 0.36f)
        lineTo(c.x - dir * u * 0.12f, c.y - u * 0.28f)
        close()
    }
    drawPath(sail, if (b.isTradeBarge) Color(0xFFFFE7A3) else Color(0xFFFFFBF2))
    drawPath(sail, OUTLINE_DARK, style = Stroke(width = 1.0f))
    // Red/gold pennant at mast top
    drawCircle(if (b.isTradeBarge) Color(0xFFEA580C) else Color(0xFF0EA5E9), radius = (u * 0.12f).coerceAtLeast(1.5f), center = Offset(c.x + dir * u * 0.16f, c.y - u * 1.62f))
    if (duskFactor > 0.28f && b.hasLantern) {
        drawLanternHalo(Offset(c.x + dir * u * 0.42f, c.y - u * 0.26f), u * 2.8f, duskFactor * 0.62f)
    }
}

internal fun DrawScope.draw3DStructure(
    s: Structure,
    base: Offset,
    u: Float,
    ownerAccent: Color,
    duskFactor: Float,
    t: Float
) {
    // Ground contact shadow
    drawOval(
        color = Color(0x4A091520),
        topLeft = Offset(base.x - u * 0.72f, base.y - u * 0.26f),
        size = Size(u * 1.88f, u * 0.86f)
    )

    when (s.type) {
        StructureType.ROAD -> {
            val pad = isoDiamond(base, u * 0.92f, u * 0.46f)
            drawPath(pad, Color(0xFFD9C7A6))
            drawPath(pad, Color(0xFF9E8A6A), style = Stroke(width = 1.2f))
            // Cobblestone highlights
            drawCircle(Color(0xFFEDE0C8), radius = (u * 0.12f).coerceAtLeast(1.3f), center = Offset(base.x - u * 0.24f, base.y - u * 0.05f))
            drawCircle(Color(0xFFC5B08C), radius = (u * 0.10f).coerceAtLeast(1.2f), center = Offset(base.x + u * 0.22f, base.y + u * 0.08f))
        }

        StructureType.LEVEE -> {
            drawIsoExtrudedBox(base, u * 0.92f, u * 0.44f, u * 0.64f, STONE_MID, STONE_DARK, STONE_LIGHT)
            // Dressed stone blocks
            drawLine(OUTLINE_DARK, Offset(base.x - u * 0.90f, base.y - u * 0.32f), Offset(base.x, base.y + u * 0.12f), strokeWidth = 1.0f)
            drawLine(OUTLINE_DARK, Offset(base.x, base.y + u * 0.12f), Offset(base.x + u * 0.90f, base.y - u * 0.32f), strokeWidth = 1.0f)
        }

        StructureType.GARDEN -> {
            val soil = isoDiamond(base, u * 0.94f, u * 0.48f)
            drawPath(soil, Color(0xFF5D3F26))
            drawPath(soil, Color(0xFF8C6239), style = Stroke(width = 1.5f))
            for (k in -1..1) {
                val yOff = k * u * 0.17f
                drawLine(Color(0xFF6CD44E), Offset(base.x - u * 0.52f, base.y + yOff), Offset(base.x + u * 0.52f, base.y + yOff), strokeWidth = (u * 0.18f).coerceAtLeast(2f), cap = StrokeCap.Round)
                drawCircle(Color(0xFFFACC15), radius = (u * 0.11f).coerceAtLeast(1.5f), center = Offset(base.x + k * u * 0.24f, base.y - u * 0.08f + yOff))
                drawCircle(Color(0xFFF97316), radius = (u * 0.09f).coerceAtLeast(1.3f), center = Offset(base.x - k * u * 0.26f, base.y + u * 0.04f + yOff))
            }
        }

        StructureType.CORRAL -> {
            val pad = isoDiamond(base, u * 0.98f, u * 0.50f)
            drawPath(pad, Color(0xFFA68658))
            drawPath(pad, TIMBER_DARK, style = Stroke(width = (u * 0.13f).coerceAtLeast(1.8f)))
            drawCraftedHouse(Offset(base.x - u * 0.26f, base.y - u * 0.10f), u * 0.44f, u * 0.52f, Color(0xFFB5743C), Color(0xFF855227), Color(0xFFD97706), duskFactor, halfTimber = false)
            // Grazing sheep & calf
            drawCircle(Color(0xFFFFFBF2), radius = (u * 0.14f).coerceAtLeast(1.8f), center = Offset(base.x + u * 0.30f, base.y + u * 0.08f))
            drawCircle(Color(0xFF78350F), radius = (u * 0.13f).coerceAtLeast(1.6f), center = Offset(base.x + u * 0.06f, base.y + u * 0.22f))
        }

        StructureType.FOREST_CAMP -> {
            drawCraftedHouse(Offset(base.x - u * 0.20f, base.y), u * 0.60f, u * 0.68f, Color(0xFF9C6639), Color(0xFF6B4221), Color(0xFF4D7C0F), duskFactor)
            for (k in 0..2) {
                val lx = base.x + u * (0.40f + k * 0.15f)
                val ly = base.y + u * (0.14f - (k % 2) * 0.10f)
                drawCircle(Color(0xFF7C4D26), radius = (u * 0.15f).coerceAtLeast(1.8f), center = Offset(lx, ly))
                drawCircle(Color(0xFFE5B572), radius = (u * 0.09f).coerceAtLeast(1.2f), center = Offset(lx, ly))
            }
        }

        StructureType.QUARRY -> {
            drawIsoExtrudedBox(base, u * 0.94f, u * 0.48f, u * 0.34f, STONE_MID, STONE_DARK, STONE_LIGHT)
            drawIsoExtrudedBox(Offset(base.x - u * 0.28f, base.y - u * 0.34f), u * 0.38f, u * 0.20f, u * 0.40f, Color(0xFFF1F5F9), STONE_MID, Color(0xFFFFFFFF))
            // Timber Derrick Crane + hanging stone block
            val topMast = Offset(base.x + u * 0.30f, base.y - u * 1.48f)
            val boomTip = Offset(base.x - u * 0.44f, base.y - u * 1.15f)
            drawLine(TIMBER_DARK, Offset(base.x + u * 0.30f, base.y - u * 0.28f), topMast, strokeWidth = (u * 0.14f).coerceAtLeast(1.8f))
            drawLine(TIMBER_MID, topMast, boomTip, strokeWidth = (u * 0.11f).coerceAtLeast(1.5f))
            drawLine(Color(0xFFE2E8F0), boomTip, Offset(boomTip.x, boomTip.y + u * 0.45f), strokeWidth = 1.2f)
            drawRect(STONE_LIGHT, Offset(boomTip.x - u * 0.14f, boomTip.y + u * 0.42f), Size(u * 0.28f, u * 0.22f))
        }

        StructureType.MINE_FORGE -> {
            drawIsoExtrudedBox(base, u * 0.88f, u * 0.46f, u * 0.82f, Color(0xFF475569), Color(0xFF334155), Color(0xFF64748B))
            // Slanted forge roof + glowing molten smelter mouth + brick smokestack
            drawCraftedRoof(Offset(base.x, base.y - u * 0.82f), u * 0.94f, u * 0.50f, Color(0xFF7C2D12), Color(0xFF431407))
            val pulse = 0.85f + 0.15f * sin(t * 7f)
            drawCircle(Color(0xFFFF6B1A), radius = (u * 0.24f * pulse).coerceAtLeast(2.4f), center = Offset(base.x - u * 0.38f, base.y - u * 0.26f))
            drawCircle(Color(0xFFFFE066), radius = (u * 0.12f * pulse).coerceAtLeast(1.4f), center = Offset(base.x - u * 0.38f, base.y - u * 0.26f))
            drawIsoExtrudedBox(Offset(base.x + u * 0.30f, base.y - u * 0.65f), u * 0.24f, u * 0.14f, u * 1.05f, Color(0xFF9A3412), Color(0xFF7C2D12), Color(0xFF431407))
            drawChimneySmoke(Offset(base.x + u * 0.30f, base.y - u * 1.78f), u, t, duskFactor)
        }

        StructureType.WORKSHOP -> {
            drawCraftedHouse(base, u * 0.72f, u * 0.80f, Color(0xFFF6E9D2), Color(0xFFD2BE9E), Color(0xFFEA580C), duskFactor)
            // Domed pottery/glass kiln beside workshop
            drawIsoCylinder(Offset(base.x + u * 0.54f, base.y + u * 0.04f), u * 0.28f, u * 0.44f, Color(0xFFB45309), Color(0xFF78350F), Color(0xFFD97706), conical = true)
            drawCircle(Color(0xFFFFD166), radius = (u * 0.10f).coerceAtLeast(1.4f), center = Offset(base.x + u * 0.48f, base.y - u * 0.14f))
        }

        StructureType.GRANARY -> {
            // Stone base + Twin Banded Cylindrical Grain Silos with conical tile roofs
            drawIsoExtrudedBox(base, u * 0.84f, u * 0.42f, u * 0.18f, STONE_LIGHT, STONE_MID, Color(0xFFE2E8F0))
            drawIsoCylinder(Offset(base.x - u * 0.26f, base.y - u * 0.14f), u * 0.38f, u * 1.15f, Color(0xFFF3E2C0), Color(0xFFC5A87E), Color(0xFFC2410C))
            drawIsoCylinder(Offset(base.x + u * 0.34f, base.y - u * 0.02f), u * 0.32f, u * 0.92f, Color(0xFFF6E7CA), Color(0xFFC2A47A), Color(0xFFD97706))
        }

        StructureType.MARKET -> {
            // Cobble plaza + Two Colorful Striped Bazaar Pavilions + wooden crates
            drawIsoExtrudedBox(base, u * 0.96f, u * 0.48f, u * 0.20f, Color(0xFFE0CEAE), Color(0xFFB39F7E), Color(0xFFF2E5CE))
            drawCraftedHouse(Offset(base.x - u * 0.28f, base.y - u * 0.20f), u * 0.48f, u * 0.58f, Color(0xFFFFFBF2), Color(0xFFFDE68A), Color(0xFFDC2626), duskFactor, halfTimber = false)
            drawCraftedHouse(Offset(base.x + u * 0.32f, base.y - u * 0.12f), u * 0.44f, u * 0.52f, Color(0xFFFFFBF2), Color(0xFFFDE68A), Color(0xFF0284C7), duskFactor, halfTimber = false)
            // White awning stripes
            drawLine(Color.White, Offset(base.x - u * 0.46f, base.y - u * 0.86f), Offset(base.x - u * 0.28f, base.y - u * 1.14f), strokeWidth = (u * 0.10f).coerceAtLeast(1.4f))
            drawLine(Color.White, Offset(base.x + u * 0.18f, base.y - u * 0.72f), Offset(base.x + u * 0.32f, base.y - u * 0.96f), strokeWidth = (u * 0.10f).coerceAtLeast(1.4f))
        }

        StructureType.WELL -> {
            drawIsoCylinder(base, u * 0.40f, u * 0.40f, STONE_LIGHT, STONE_MID, Color(0xFF38BDF8), conical = false)
            drawLine(TIMBER_DARK, Offset(base.x - u * 0.30f, base.y - u * 0.36f), Offset(base.x - u * 0.30f, base.y - u * 0.98f), strokeWidth = (u * 0.11f).coerceAtLeast(1.5f))
            drawLine(TIMBER_DARK, Offset(base.x + u * 0.30f, base.y - u * 0.36f), Offset(base.x + u * 0.30f, base.y - u * 0.98f), strokeWidth = (u * 0.11f).coerceAtLeast(1.5f))
            drawCraftedRoof(Offset(base.x, base.y - u * 0.94f), u * 0.46f, u * 0.24f, Color(0xFFC2410C), Color(0xFF9A3412))
        }

        StructureType.CISTERN -> {
            drawIsoExtrudedBox(base, u * 0.88f, u * 0.45f, u * 0.62f, STONE_LIGHT, STONE_MID, Color(0xFF0EA5E9))
            drawOval(Color(0xFF7DD3FC).copy(alpha = 0.6f), Offset(base.x - u * 0.46f, base.y - u * 0.82f), Size(u * 0.92f, u * 0.38f))
        }

        StructureType.DOCK, StructureType.FISHERY, StructureType.CUSTOMS_FERRY -> {
            // Timber pilings + plank pier + boathouse + fluttering pennant
            drawIsoExtrudedBox(base, u * 0.92f, u * 0.46f, u * 0.34f, Color(0xFFA6703F), Color(0xFF704925), Color(0xFFC48B54))
            drawCraftedHouse(Offset(base.x - u * 0.22f, base.y - u * 0.32f), u * 0.44f, u * 0.48f, Color(0xFFF8F1E3), Color(0xFFD6C8B0), ownerAccent, duskFactor)
            val mastTop = Offset(base.x + u * 0.40f, base.y - u * 1.42f)
            drawLine(TIMBER_DARK, Offset(base.x + u * 0.40f, base.y - u * 0.32f), mastTop, strokeWidth = (u * 0.11f).coerceAtLeast(1.5f))
            drawWavingPennant(mastTop, u, ownerAccent, t)
        }

        StructureType.BRIDGE, StructureType.MONUMENT_BRIDGE -> {
            val isMon = s.type == StructureType.MONUMENT_BRIDGE
            val leftC = if (isMon) Color(0xFFF8FAFC) else Color(0xFFB57C47)
            val rightC = if (isMon) STONE_LIGHT else Color(0xFF82552E)
            val topC = if (isMon) Color(0xFFFFFFFF) else Color(0xFFE5D4B3)
            drawIsoExtrudedBox(base, u * 0.96f, u * 0.48f, u * 0.52f, leftC, rightC, topC)
            if (isMon) {
                drawIsoExtrudedBox(Offset(base.x, base.y - u * 0.52f), u * 0.26f, u * 0.24f, u * 1.38f, Color(0xFFF8FAFC), STONE_LIGHT, Color(0xFFFFD166))
                drawWavingPennant(Offset(base.x, base.y - u * 2.02f), u, Color(0xFFFFD166), t)
            }
        }

        StructureType.SCHOOL, StructureType.TRADE_SCHOOL, StructureType.LIBRARY, StructureType.MONUMENT_ACADEMY -> {
            val isGrand = s.type == StructureType.LIBRARY || s.type == StructureType.MONUMENT_ACADEMY
            val roof = if (s.type == StructureType.MONUMENT_ACADEMY) Color(0xFF0284C7) else Color(0xFF1D4ED8)
            val hw = u * (if (isGrand) 0.94f else 0.80f)
            val wallH = u * (if (isGrand) 1.18f else 0.96f)
            drawCraftedHouse(base, hw, wallH, Color(0xFFF8FAFC), STONE_LIGHT, roof, duskFactor, halfTimber = false)
            // Classical Observatory Dome + Gold Astrolabe Finial
            val domeY = base.y - wallH - hw * 0.78f
            drawCircle(Color(0xFF38BDF8), radius = u * (if (isGrand) 0.40f else 0.32f), center = Offset(base.x, domeY))
            drawCircle(Color(0xFFBAE6FD), radius = u * 0.16f, center = Offset(base.x - u * 0.10f, domeY - u * 0.10f))
            drawCircle(Color(0xFFFFD166), radius = u * 0.13f, center = Offset(base.x, domeY - u * 0.44f))
        }

        StructureType.CLINIC -> {
            drawCraftedHouse(base, u * 0.80f, u * 0.92f, Color(0xFFFFFFFF), Color(0xFFD1FAE5), Color(0xFF059669), duskFactor, halfTimber = false)
            drawLine(Color(0xFF10B981), Offset(base.x - u * 0.52f, base.y - u * 0.48f), Offset(base.x - u * 0.24f, base.y - u * 0.48f), strokeWidth = (u * 0.13f).coerceAtLeast(1.8f))
            drawLine(Color(0xFF10B981), Offset(base.x - u * 0.38f, base.y - u * 0.62f), Offset(base.x - u * 0.38f, base.y - u * 0.34f), strokeWidth = (u * 0.13f).coerceAtLeast(1.8f))
        }

        StructureType.TAVERN -> {
            drawCraftedHouse(base, u * 0.82f, u * 1.05f, Color(0xFFF9EAD0), Color(0xFFD4BA92), Color(0xFF9A3412), duskFactor, chimney = true)
            // Warm glowing tavern porch lantern
            drawCircle(Color(0xFFFFD166), radius = (u * 0.17f).coerceAtLeast(2.2f), center = Offset(base.x + u * 0.70f, base.y - u * 0.58f))
            drawChimneySmoke(Offset(base.x - u * 0.26f, base.y - u * 1.85f), u, t, duskFactor)
        }

        StructureType.PALISADE, StructureType.GUARD_POST -> {
            val h = if (s.type == StructureType.GUARD_POST) u * 1.55f else u * 1.10f
            drawIsoExtrudedBox(base, u * 0.60f, u * 0.32f, h, STONE_MID, STONE_DARK, STONE_LIGHT)
            // Overhanging crenellated battlement crown
            drawIsoExtrudedBox(Offset(base.x, base.y - h), u * 0.68f, u * 0.36f, u * 0.24f, STONE_LIGHT, STONE_MID, Color(0xFFF1F5F9))
            val poleTop = Offset(base.x, base.y - h - u * 1.02f)
            drawLine(Color(0xFF475569), Offset(base.x, base.y - h - u * 0.24f), poleTop, strokeWidth = (u * 0.10f).coerceAtLeast(1.5f))
            drawWavingPennant(poleTop, u, ownerAccent, t)
        }

        StructureType.MONUMENT_FLOODGATE -> {
            drawIsoExtrudedBox(Offset(base.x - u * 0.48f, base.y), u * 0.36f, u * 0.20f, u * 1.75f, STONE_MID, STONE_DARK, STONE_LIGHT)
            drawIsoExtrudedBox(Offset(base.x + u * 0.48f, base.y), u * 0.36f, u * 0.20f, u * 1.75f, STONE_MID, STONE_DARK, STONE_LIGHT)
            drawIsoExtrudedBox(Offset(base.x, base.y - u * 1.32f), u * 0.90f, u * 0.24f, u * 0.38f, Color(0xFF334155), Color(0xFF1E293B), Color(0xFFFFD166))
        }

        StructureType.MONUMENT_LIGHTHOUSE -> {
            drawIsoCylinder(base, u * 0.48f, u * 2.28f, Color(0xFFF8FAFC), STONE_LIGHT, Color(0xFFDC2626))
            // Red maritime stripe around tower
            drawRect(Color(0xFFDC2626), Offset(base.x - u * 0.48f, base.y - u * 1.45f), Size(u * 0.96f, u * 0.34f))
            val lanternPos = Offset(base.x, base.y - u * 2.46f)
            drawCircle(Color(0xFFFFE57F), radius = u * 0.38f, center = lanternPos)
            val ang = t * 0.9f
            drawLine(
                color = Color(0xFFFFE57F).copy(alpha = 0.28f + duskFactor * 0.50f),
                start = lanternPos,
                end = Offset(lanternPos.x + cos(ang) * u * 7.5f, lanternPos.y + sin(ang) * u * 3.8f),
                strokeWidth = (u * 0.62f).coerceAtLeast(4f),
                cap = StrokeCap.Round
            )
        }

        StructureType.PLAZA -> {
            // Grand Civic Stone Courtyard + Town Hall Spire + Waving Faction Silk Banner
            val pad = isoDiamond(base, u * 1.85f, u * 0.96f)
            drawPath(pad, Color(0xFFECE3CF))
            drawPath(pad, ownerAccent, style = Stroke(width = (u * 0.16f).coerceAtLeast(2.0f)))
            drawCraftedHouse(base, u * 0.96f, u * 1.38f, Color(0xFFFAF4E8), Color(0xFFD8CCB7), ownerAccent, duskFactor, chimney = false)
            // Clock/Bell Spire
            drawIsoExtrudedBox(Offset(base.x, base.y - u * 1.80f), u * 0.30f, u * 0.16f, u * 0.68f, Color(0xFFFFFBF2), Color(0xFFD8CCB7), Color(0xFFFFD166))
            val spireTop = Offset(base.x, base.y - u * 3.12f)
            drawLine(Color(0xFFFFD166), Offset(base.x, base.y - u * 2.45f), spireTop, strokeWidth = (u * 0.12f).coerceAtLeast(1.8f))
            drawWavingPennant(spireTop, u * 1.25f, ownerAccent, t)
        }

        StructureType.HOUSE -> {
            when {
                s.level >= 3 -> { // Grand L-Wing Colonial Sobrado Estate with Golden Terracotta Roof!
                    drawCraftedHouse(Offset(base.x + u * 0.24f, base.y + u * 0.10f), u * 0.58f, u * 1.00f, Color(0xFFFCF6EA), Color(0xFFD9CBB4), Color(0xFFD99B26), duskFactor)
                    drawCraftedHouse(Offset(base.x - u * 0.18f, base.y - u * 0.05f), u * 0.72f, u * 1.42f, Color(0xFFFFFBF2), Color(0xFFE0D4BC), Color(0xFFE5A933), duskFactor, chimney = true)
                    drawChimneySmoke(Offset(base.x - u * 0.42f, base.y - u * 2.25f), u, t, duskFactor)
                }
                s.level == 2 -> { // Whitewashed Half-Timber 2-Story Townhouse
                    drawCraftedHouse(base, u * 0.78f, u * 1.12f, Color(0xFFFAF5EC), Color(0xFFD7CCB7), if (s.ownerCityId > 0) ownerAccent else Color(0xFFD97706), duskFactor, chimney = true)
                    drawChimneySmoke(Offset(base.x + u * 0.24f, base.y - u * 1.80f), u, t, duskFactor)
                }
                else -> { // Charming Timber-Framed Terracotta Cottage
                    drawCraftedHouse(base, u * 0.70f, u * 0.78f, Color(0xFFF6EDD9), Color(0xFFCFC0A7), if (s.ownerCityId > 0) ownerAccent else Color(0xFFC85838), duskFactor)
                }
            }
        }
    }

    if (!s.isComplete) {
        val pct = (s.buildProgress.toFloat() / s.maxProgress.coerceAtLeast(1)).coerceIn(0.15f, 0.95f)
        drawLine(Color(0xFFF59E0B), Offset(base.x - u * 0.80f, base.y), Offset(base.x - u * 0.80f, base.y - u * 1.25f), strokeWidth = 2.2f)
        drawLine(Color(0xFFF59E0B), Offset(base.x + u * 0.80f, base.y), Offset(base.x + u * 0.80f, base.y - u * 1.25f), strokeWidth = 2.2f)
        drawLine(Color(0xFFFBBF24), Offset(base.x - u * 0.80f, base.y - u * 0.95f * pct), Offset(base.x + u * 0.80f, base.y - u * 0.95f * pct), strokeWidth = 2.0f)
    }
    if (s.damaged) {
        drawCircle(Color(0xFFEF4444), radius = (u * 0.34f).coerceAtLeast(3f), center = Offset(base.x, base.y - u * 1.65f))
    }
}

private fun DrawScope.drawWavingPennant(top: Offset, u: Float, color: Color, t: Float) {
    val wave = sin(t * 5.2f + top.x * 0.05f) * u * 0.14f
    val flag = Path().apply {
        moveTo(top.x, top.y)
        lineTo(top.x + u * 0.56f, top.y + u * 0.14f + wave)
        lineTo(top.x, top.y + u * 0.34f)
        close()
    }
    drawPath(flag, color)
}

private fun DrawScope.drawChimneySmoke(origin: Offset, u: Float, t: Float, duskFactor: Float) {
    if (u < 5.5f) return
    for (p in 0..2) {
        val phase = ((t * 0.55f + p * 0.33f) % 1f)
        val c = Offset(origin.x + phase * u * 0.48f, origin.y - phase * u * 0.95f)
        drawCircle(
            color = Color(if (duskFactor > 0.45f) 0xFF94A3B8 else 0xFFF1F5F9).copy(alpha = (1f - phase) * 0.48f),
            radius = (u * (0.14f + phase * 0.18f)).coerceAtLeast(1.6f),
            center = c
        )
    }
}

internal fun DrawScope.drawIsoExtrudedBox(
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
    drawPath(leftWall, OUTLINE_DARK, style = Stroke(width = 0.9f))

    val rightWall = Path().apply {
        moveTo(base.x, base.y + hh)
        lineTo(base.x + hw, base.y)
        lineTo(base.x + hw, base.y - height)
        lineTo(base.x, base.y + hh - height)
        close()
    }
    drawPath(rightWall, rightCol)
    drawPath(rightWall, OUTLINE_DARK, style = Stroke(width = 0.9f))

    val topFace = Path().apply {
        moveTo(base.x, base.y - hh - height)
        lineTo(base.x + hw, base.y - height)
        lineTo(base.x, base.y + hh - height)
        lineTo(base.x - hw, base.y - height)
        close()
    }
    drawPath(topFace, topCol)
}

private fun DrawScope.drawIsoCylinder(
    base: Offset, radius: Float, height: Float,
    lightCol: Color, shadowCol: Color, roofCol: Color, conical: Boolean = true
) {
    drawOval(shadowCol, Offset(base.x - radius, base.y - radius * 0.42f), Size(radius * 2f, radius * 0.84f))
    val cylBrush = Brush.horizontalGradient(
        colors = listOf(lightCol, lightCol, shadowCol),
        startX = base.x - radius,
        endX = base.x + radius
    )
    drawRect(cylBrush, Offset(base.x - radius, base.y - height), Size(radius * 2f, height))
    // Wooden/iron barrel hoop bands
    drawLine(OUTLINE_DARK, Offset(base.x - radius, base.y - height * 0.45f), Offset(base.x + radius, base.y - height * 0.45f), strokeWidth = 1.2f)
    if (conical) {
        val litCone = Path().apply {
            moveTo(base.x, base.y - height - radius * 1.05f)
            lineTo(base.x, base.y - height + radius * 0.25f)
            lineTo(base.x - radius * 1.15f, base.y - height)
            close()
        }
        val darkCone = Path().apply {
            moveTo(base.x, base.y - height - radius * 1.05f)
            lineTo(base.x + radius * 1.15f, base.y - height)
            lineTo(base.x, base.y - height + radius * 0.25f)
            close()
        }
        drawPath(darkCone, Color(roofCol.red * 0.76f, roofCol.green * 0.76f, roofCol.blue * 0.76f, 1f))
        drawPath(litCone, roofCol)
    } else {
        drawOval(roofCol, Offset(base.x - radius, base.y - height - radius * 0.42f), Size(radius * 2f, radius * 0.84f))
    }
}

private fun DrawScope.drawCraftedRoof(eaveBase: Offset, hw: Float, hh: Float, litCol: Color, shadeCol: Color) {
    val apex = Offset(eaveBase.x, eaveBase.y - hw * 0.76f)
    val leftSlope = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(eaveBase.x, eaveBase.y + hh)
        lineTo(eaveBase.x - hw, eaveBase.y)
        close()
    }
    val rightSlope = Path().apply {
        moveTo(apex.x, apex.y)
        lineTo(eaveBase.x + hw, eaveBase.y)
        lineTo(eaveBase.x, eaveBase.y + hh)
        close()
    }
    drawPath(rightSlope, shadeCol)
    drawPath(leftSlope, litCol)
    drawPath(leftSlope, OUTLINE_DARK, style = Stroke(width = 0.9f))
    drawPath(rightSlope, OUTLINE_DARK, style = Stroke(width = 0.9f))
    // Sunlit ridge highlight
    drawLine(Color.White.copy(alpha = 0.35f), apex, Offset(eaveBase.x - hw, eaveBase.y), strokeWidth = 1.2f)
}

/**
 * High-craft 3D Architectural Miniature:
 * Stone plinth + sunlit/shaded plaster walls + half-timber oak beams +
 * overhanging pitched roof with ridge highlight + arched doorway + warm lantern windows + chimney!
 */
private fun DrawScope.drawCraftedHouse(
    base: Offset,
    hw: Float,
    wallH: Float,
    leftWallCol: Color,
    rightWallCol: Color,
    roofCol: Color,
    duskFactor: Float,
    halfTimber: Boolean = true,
    chimney: Boolean = false
) {
    val hh = hw * 0.5f
    val plinthH = (wallH * 0.16f).coerceAtLeast(1.8f)

    // 1. Stone foundation plinth
    drawIsoExtrudedBox(base, hw * 1.03f, hh * 1.03f, plinthH, STONE_MID, STONE_DARK, STONE_LIGHT)

    // 2. Main walls sitting on stone plinth
    val wallBase = Offset(base.x, base.y - plinthH)
    val mainH = wallH - plinthH
    drawIsoExtrudedBox(wallBase, hw, hh, mainH, leftWallCol, rightWallCol, roofCol)

    // 3. Half-timber oak framing beams (gives rich medieval/colonial diorama character!)
    if (halfTimber && hw > 4.2f) {
        val beamW = (hw * 0.08f).coerceIn(1.0f, 2.2f)
        drawLine(TIMBER_DARK, Offset(wallBase.x - hw, wallBase.y - mainH * 0.52f), Offset(wallBase.x, wallBase.y + hh - mainH * 0.52f), strokeWidth = beamW)
        drawLine(TIMBER_DARK, Offset(wallBase.x, wallBase.y + hh - mainH * 0.52f), Offset(wallBase.x + hw, wallBase.y - mainH * 0.52f), strokeWidth = beamW)
        drawLine(TIMBER_DARK, Offset(wallBase.x, wallBase.y + hh), Offset(wallBase.x, wallBase.y + hh - mainH), strokeWidth = beamW)
    }

    // 4. Optional stone chimney rising past roof
    if (chimney && hw > 4.2f) {
        drawIsoExtrudedBox(
            Offset(wallBase.x + hw * 0.34f, wallBase.y - mainH - hh * 0.15f),
            hw * 0.18f, hh * 0.18f, hw * 0.65f,
            STONE_MID, STONE_DARK, Color(0xFF334155)
        )
    }

    // 5. Overhanging 3D pitched roof (1.12x overhang for crisp architectural eaves!)
    val shadeRoof = Color(roofCol.red * 0.74f, roofCol.green * 0.74f, roofCol.blue * 0.74f, 1f)
    drawCraftedRoof(Offset(wallBase.x, wallBase.y - mainH + hh * 0.06f), hw * 1.12f, hh * 1.12f, roofCol, shadeRoof)

    // 6. Arched timber doorway & framed glowing windows
    if (hw > 4.0f) {
        drawRoundRect(
            color = TIMBER_DARK,
            topLeft = Offset(wallBase.x - hw * 0.56f, wallBase.y - mainH * 0.34f),
            size = Size(hw * 0.24f, mainH * 0.42f),
            cornerRadius = CornerRadius(hw * 0.10f, hw * 0.10f)
        )
        val winCol = if (duskFactor > 0.26f) Color(0xFFFFD166) else Color(0xFF93C5FD)
        // Right facade glowing window with frame
        drawRect(TIMBER_DARK, Offset(wallBase.x + hw * 0.24f, wallBase.y - mainH * 0.60f), Size(hw * 0.30f, mainH * 0.30f))
        drawRect(winCol, Offset(wallBase.x + hw * 0.27f, wallBase.y - mainH * 0.56f), Size(hw * 0.24f, mainH * 0.22f))
        // Upper dormer/second window on taller buildings
        if (mainH > hw * 1.05f) {
            drawRect(TIMBER_DARK, Offset(wallBase.x - hw * 0.56f, wallBase.y - mainH * 0.78f), Size(hw * 0.26f, mainH * 0.20f))
            drawRect(winCol, Offset(wallBase.x - hw * 0.53f, wallBase.y - mainH * 0.75f), Size(hw * 0.20f, mainH * 0.15f))
        }
    }
}

internal fun DrawScope.drawLanternHalo(center: Offset, radius: Float, alpha: Float) {
    if (radius <= 2f) return
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFFFFD166).copy(alpha = alpha), Color.Transparent), center = center, radius = radius),
        radius = radius, center = center
    )
}

internal fun isoDiamond(center: Offset, hw: Float, hh: Float): Path = Path().apply {
    moveTo(center.x, center.y - hh)
    lineTo(center.x + hw, center.y)
    lineTo(center.x, center.y + hh)
    lineTo(center.x - hw, center.y)
    close()
}
