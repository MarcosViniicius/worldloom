package com.milmargens.ui.diorama

import android.graphics.Paint
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.milmargens.sim.Resident
import com.milmargens.sim.Vocation
import kotlin.math.abs
import kotlin.math.sin

private val SKIN_PALETTE = listOf(
    Color(0xFFF6D5B0),
    Color(0xFFEBC097),
    Color(0xFFD59B6E),
    Color(0xFFAE7449),
    Color(0xFFFCE0C6)
)

private val HAIR_PALETTE = listOf(
    Color(0xFF3E2723),
    Color(0xFF5D4037),
    Color(0xFF1F2937),
    Color(0xFF92400E),
    Color(0xFF78350F)
)

/**
 * Expressive, Charming Articulated 3D Miniature Citizen:
 * - Directional facing toward walking destination
 * - Crisp silhouette outline so every citizen pops over grass, stone, and water
 * - Striding boots, shaded cloak/tunic + trim + belt, animated swinging arms
 * - Expressive face with eyes, cheek blush, age-aware hair/silver elder hair
 * - Vocation headgear & visible held tools (hoe, hammer, pickaxe, halberd+shield, book, staff, rod)
 * - Carried goods bundle & live floating activity/genius emotes!
 */
internal fun DrawScope.draw3DVillager(
    r: Resident,
    pos: Offset,
    u: Float,
    selected: Boolean,
    t: Float,
    labelPaint: Paint
) {
    val ageScale = if (r.age < 12) 0.78f else 1.0f
    val sz = (u * 0.40f * ageScale).coerceIn(3.8f, 15.0f)
    val dx = r.targetX - r.worldX
    val dy = r.targetY - r.worldY
    val isWalking = dx * dx + dy * dy > 0.015f
    // Isometric screen-X direction is proportional to (dx - dy)
    val facing = if ((dx - dy) >= -0.02f) 1f else -1f
    val stride = if (isWalking) sin(t * 7.2f + r.id * 1.7f) else 0f
    val workSwing = if (!isWalking && (r.activityCode == "work" || r.activityCode == "build" || r.activityCode == "craft")) {
        sin(t * 6.4f + r.id)
    } else 0f
    val bob = if (isWalking) abs(stride) * sz * 0.24f else if (r.activityCode == "sleep") -sz * 0.20f else abs(sin(t * 2.2f + r.id)) * sz * 0.05f
    val c = Offset(pos.x, pos.y - bob)
    val outlineCol = Color(0xCC1E242B)

    // Selected golden targeting halo
    if (selected) {
        drawOval(Color(0xFFFFD166).copy(alpha = 0.36f), Offset(pos.x - sz * 2.3f, pos.y - sz * 1.05f), Size(sz * 4.6f, sz * 2.1f))
        drawOval(Color.White, Offset(pos.x - sz * 2.3f, pos.y - sz * 1.05f), Size(sz * 4.6f, sz * 2.1f), style = Stroke(width = 2.4f))
    }

    // Soft Ground Contact Shadow
    drawOval(Color(0x5A0A141E), Offset(pos.x - sz * 0.88f, pos.y - sz * 0.20f), Size(sz * 1.76f, sz * 0.74f))

    // Back Arm (animated opposite to front leg)
    val outfit = Color(r.outfitHex)
    val outfitDark = Color(outfit.red * 0.72f, outfit.green * 0.72f, outfit.blue * 0.72f, 1f)
    val skin = SKIN_PALETTE[r.id % SKIN_PALETTE.size]
    drawLine(
        outfitDark,
        Offset(c.x - facing * sz * 0.34f, c.y - sz * 1.24f),
        Offset(c.x - facing * sz * 0.56f - stride * sz * 0.28f, c.y - sz * 0.72f),
        strokeWidth = (sz * 0.26f).coerceAtLeast(1.5f),
        cap = StrokeCap.Round
    )

    // Striding Boots & Legs
    val legCol = Color(0xFF3E2723)
    drawLine(legCol, Offset(c.x - sz * 0.20f, c.y - sz * 0.54f), Offset(c.x - sz * 0.24f + stride * sz * 0.34f, c.y - sz * 0.04f), strokeWidth = (sz * 0.30f).coerceAtLeast(1.6f), cap = StrokeCap.Round)
    drawLine(legCol, Offset(c.x + sz * 0.20f, c.y - sz * 0.54f), Offset(c.x + sz * 0.24f - stride * sz * 0.34f, c.y - sz * 0.04f), strokeWidth = (sz * 0.30f).coerceAtLeast(1.6f), cap = StrokeCap.Round)

    // Flowing Cloak / Shaded Tunic Body with Crisp Outline & Belt
    val bodyPath = Path().apply {
        moveTo(c.x - sz * 0.44f, c.y - sz * 1.44f)
        lineTo(c.x + sz * 0.44f, c.y - sz * 1.44f)
        lineTo(c.x + sz * 0.58f, c.y - sz * 0.44f)
        lineTo(c.x - sz * 0.58f, c.y - sz * 0.44f)
        close()
    }
    drawPath(bodyPath, outfit)
    // Shaded right side of tunic for 3D cylindrical volume
    val shadeHalf = Path().apply {
        moveTo(c.x + sz * 0.05f, c.y - sz * 1.44f)
        lineTo(c.x + sz * 0.44f, c.y - sz * 1.44f)
        lineTo(c.x + sz * 0.58f, c.y - sz * 0.44f)
        lineTo(c.x + sz * 0.05f, c.y - sz * 0.44f)
        close()
    }
    drawPath(shadeHalf, outfitDark.copy(alpha = 0.55f))
    drawPath(bodyPath, outlineCol, style = Stroke(width = (sz * 0.10f).coerceIn(0.9f, 1.6f)))
    // Leather Belt + Gold Buckle
    drawRect(Color(0xFF4E342E), Offset(c.x - sz * 0.50f, c.y - sz * 0.84f), Size(sz * 1.00f, sz * 0.17f))
    drawRect(Color(0xFFFFD166), Offset(c.x + facing * sz * 0.05f - sz * 0.09f, c.y - sz * 0.84f), Size(sz * 0.18f, sz * 0.17f))

    // Front Arm + Held Vocation Tool!
    val handX = c.x + facing * (sz * 0.56f + workSwing * sz * 0.18f) + stride * sz * 0.24f
    val handY = c.y - sz * 0.82f - abs(workSwing) * sz * 0.24f
    drawLine(
        outfit,
        Offset(c.x + facing * sz * 0.30f, c.y - sz * 1.24f),
        Offset(handX, handY),
        strokeWidth = (sz * 0.27f).coerceAtLeast(1.5f),
        cap = StrokeCap.Round
    )
    drawCircle(skin, radius = (sz * 0.16f).coerceAtLeast(1.2f), center = Offset(handX, handY))
    drawHeldTool(r.vocation, Offset(handX, handY), facing, sz, workSwing)

    // Expressive Head with Soft Outline, Eyes & Rosy Cheeks
    val headCenter = Offset(c.x, c.y - sz * 1.92f)
    drawCircle(skin, radius = sz * 0.56f, center = headCenter)
    drawCircle(outlineCol, radius = sz * 0.56f, center = headCenter, style = Stroke(width = (sz * 0.10f).coerceIn(0.9f, 1.5f)))

    if (sz >= 5.0f) {
        val eyeY = headCenter.y + sz * 0.02f
        val eye1X = headCenter.x + facing * sz * 0.14f
        val eye2X = headCenter.x + facing * sz * 0.34f
        if (r.activityCode == "sleep") {
            drawLine(Color(0xFF1F2937), Offset(eye1X - sz * 0.06f, eyeY), Offset(eye1X + sz * 0.06f, eyeY), strokeWidth = 1.2f)
            drawLine(Color(0xFF1F2937), Offset(eye2X - sz * 0.06f, eyeY), Offset(eye2X + sz * 0.06f, eyeY), strokeWidth = 1.2f)
        } else {
            drawCircle(Color(0xFF111827), radius = (sz * 0.08f).coerceAtLeast(1.1f), center = Offset(eye1X, eyeY))
            drawCircle(Color(0xFF111827), radius = (sz * 0.08f).coerceAtLeast(1.1f), center = Offset(eye2X, eyeY))
            // Rosy cheek glow
            drawCircle(Color(0x55EF4444), radius = (sz * 0.09f).coerceAtLeast(1.0f), center = Offset(headCenter.x + facing * sz * 0.24f, eyeY + sz * 0.16f))
        }
        // Silver elder beard / mustache for elders
        if (r.age >= 58) {
            drawArc(
                Color(0xFFE2E8F0),
                0f, 180f, true,
                Offset(headCenter.x - sz * 0.30f + facing * sz * 0.12f, headCenter.y + sz * 0.18f),
                Size(sz * 0.60f, sz * 0.44f)
            )
        }
    }

    // Hair & Distinct Vocation Headgear
    val hairCol = if (r.age >= 58) Color(0xFFE2E8F0) else HAIR_PALETTE[r.id % HAIR_PALETTE.size]
    when (r.vocation) {
        Vocation.GROWER -> { // Wide Woven Golden Straw Hat
            drawOval(Color(0xFFEAB308), Offset(c.x - sz * 0.96f, headCenter.y - sz * 0.50f), Size(sz * 1.92f, sz * 0.42f))
            drawOval(Color(0xFFCA8A04), Offset(c.x - sz * 0.46f, headCenter.y - sz * 0.78f), Size(sz * 0.92f, sz * 0.44f))
            drawOval(outlineCol, Offset(c.x - sz * 0.96f, headCenter.y - sz * 0.50f), Size(sz * 1.92f, sz * 0.42f), style = Stroke(width = 0.9f))
        }
        Vocation.GUARD -> { // Polished Steel Guard Helm + Red Plume
            drawArc(Color(0xFFCBD5E1), 175f, 190f, true, Offset(c.x - sz * 0.60f, headCenter.y - sz * 0.62f), Size(sz * 1.20f, sz * 0.80f))
            drawArc(outlineCol, 175f, 190f, true, Offset(c.x - sz * 0.60f, headCenter.y - sz * 0.62f), Size(sz * 1.20f, sz * 0.80f), style = Stroke(width = 1.0f))
            drawOval(Color(0xFFDC2626), Offset(c.x - sz * 0.14f, headCenter.y - sz * 0.86f), Size(sz * 0.28f, sz * 0.34f))
        }
        Vocation.SCHOLAR -> { // Deep Indigo Academic Beret + Gold Tassel
            drawOval(Color(0xFF1E3A8A), Offset(c.x - sz * 0.68f, headCenter.y - sz * 0.70f), Size(sz * 1.36f, sz * 0.42f))
            drawCircle(Color(0xFFFFD166), radius = (sz * 0.11f).coerceAtLeast(1.2f), center = Offset(c.x + facing * sz * 0.62f, headCenter.y - sz * 0.44f))
        }
        Vocation.HEALER -> { // White & Emerald Herbalist Hood
            drawArc(Color(0xFFECFDF5), 175f, 190f, true, Offset(c.x - sz * 0.60f, headCenter.y - sz * 0.62f), Size(sz * 1.20f, sz * 0.84f))
            drawArc(Color(0xFF10B981), 185f, 170f, false, Offset(c.x - sz * 0.56f, headCenter.y - sz * 0.56f), Size(sz * 1.12f, sz * 0.74f), style = Stroke(width = (sz * 0.14f).coerceAtLeast(1.4f)))
        }
        Vocation.MINER_SMITH -> { // Forge Leather Cap
            drawArc(Color(0xFF78350F), 175f, 190f, true, Offset(c.x - sz * 0.58f, headCenter.y - sz * 0.58f), Size(sz * 1.16f, sz * 0.72f))
        }
        Vocation.BOATER, Vocation.FISHER -> { // River Sailor Cap
            drawArc(Color(0xFF0369A1), 175f, 190f, true, Offset(c.x - sz * 0.58f, headCenter.y - sz * 0.58f), Size(sz * 1.16f, sz * 0.70f))
            drawRect(Color(0xFF0C4A6E), Offset(c.x + facing * sz * 0.12f, headCenter.y - sz * 0.34f), Size(facing * sz * 0.52f, sz * 0.14f))
        }
        else -> { // Styled Hair Crown
            drawArc(hairCol, 172f, 196f, true, Offset(c.x - sz * 0.58f, headCenter.y - sz * 0.60f), Size(sz * 1.16f, sz * 0.74f))
        }
    }

    // Carried Visible Cargo Bundle on Back/Shoulder!
    if (r.carriedGood.isNotEmpty() && sz >= 4.2f) {
        val bundleCol = when (r.carriedGood) {
            "food" -> Color(0xFF84CC16)
            "fish" -> Color(0xFF38BDF8)
            "wood" -> Color(0xFF92400E)
            "ore" -> Color(0xFFF97316)
            "scroll" -> Color(0xFFFEF08A)
            else -> Color(0xFFE2E8F0)
        }
        val bx = c.x - facing * sz * 0.62f
        val by = c.y - sz * 1.06f
        drawCircle(bundleCol, radius = sz * 0.32f, center = Offset(bx, by))
        drawCircle(outlineCol, radius = sz * 0.32f, center = Offset(bx, by), style = Stroke(width = 0.9f))
    }

    // Live Activity / Genius Emote Badges!
    val badgeY = c.y - sz * 2.95f
    if (r.favorited) {
        drawCircle(Color(0xFFFFD166), radius = (sz * 0.30f).coerceAtLeast(2.2f), center = Offset(c.x, badgeY))
    }
    if (r.activityCode == "invent" || r.intelligence >= 82 || r.inspiredDays > 0) {
        val pulse = 0.65f + 0.35f * sin(t * 4.5f + r.id)
        drawCircle(Color(0xFF38BDF8).copy(alpha = pulse * 0.85f), radius = sz * 1.38f, center = Offset(c.x, c.y - sz * 1.12f), style = Stroke(width = 1.6f))
        if (r.activityCode == "invent" || r.inspiredDays > 0) {
            // Glowing golden lightbulb/eureka spark above head!
            val sparkPos = Offset(c.x + facing * sz * 0.62f, badgeY + sin(t * 5f + r.id) * sz * 0.14f)
            drawCircle(Color(0xFFFDE047), radius = (sz * 0.32f).coerceAtLeast(2.4f), center = sparkPos)
            drawCircle(Color.White, radius = (sz * 0.14f).coerceAtLeast(1.2f), center = sparkPos)
        }
    } else if (sz >= 6.5f) {
        when (r.activityCode) {
            "social" -> { // Floating tiny warm speech bubble
                drawRoundRect(Color(0xEEFFFFFF), Offset(c.x + sz * 0.42f, badgeY - sz * 0.18f), Size(sz * 0.86f, sz * 0.50f), CornerRadius(sz * 0.20f))
                drawCircle(Color(0xFF00897B), radius = sz * 0.08f, center = Offset(c.x + sz * 0.68f, badgeY + sz * 0.07f))
                drawCircle(Color(0xFF00897B), radius = sz * 0.08f, center = Offset(c.x + sz * 0.96f, badgeY + sz * 0.07f))
            }
            "sleep" -> { // Gentle indigo moon dot
                drawCircle(Color(0xFF93C5FD).copy(alpha = 0.78f), radius = sz * 0.22f, center = Offset(c.x + sz * 0.52f, badgeY))
            }
        }
    }

    if (selected) {
        drawContext.canvas.nativeCanvas.drawText(r.name, pos.x, c.y - sz * 3.35f, labelPaint)
    }
}

private fun DrawScope.drawHeldTool(
    vocation: Vocation,
    hand: Offset,
    facing: Float,
    sz: Float,
    swing: Float
) {
    if (sz < 4.5f) return
    val handleCol = Color(0xFF78350F)
    when (vocation) {
        Vocation.GUARD -> { // Steel Halberd + Round Wooden Shield
            drawLine(handleCol, Offset(hand.x, hand.y + sz * 0.45f), Offset(hand.x + facing * sz * 0.12f, hand.y - sz * 1.45f), strokeWidth = (sz * 0.14f).coerceAtLeast(1.3f))
            drawCircle(Color(0xFFE2E8F0), radius = sz * 0.20f, center = Offset(hand.x + facing * sz * 0.14f, hand.y - sz * 1.48f))
        }
        Vocation.BUILDER -> { // Carpenter's Mallet
            val tip = Offset(hand.x + facing * sz * 0.45f, hand.y - sz * 0.45f + swing * sz * 0.3f)
            drawLine(handleCol, hand, tip, strokeWidth = (sz * 0.14f).coerceAtLeast(1.3f))
            drawRect(Color(0xFF94A3B8), Offset(tip.x - sz * 0.18f, tip.y - sz * 0.14f), Size(sz * 0.36f, sz * 0.22f))
        }
        Vocation.MINER_SMITH -> { // Steel Pickaxe
            val tip = Offset(hand.x + facing * sz * 0.48f, hand.y - sz * 0.52f + swing * sz * 0.3f)
            drawLine(handleCol, hand, tip, strokeWidth = (sz * 0.13f).coerceAtLeast(1.2f))
            drawLine(Color(0xFFCBD5E1), Offset(tip.x - sz * 0.24f, tip.y - sz * 0.14f), Offset(tip.x + sz * 0.24f, tip.y + sz * 0.14f), strokeWidth = (sz * 0.16f).coerceAtLeast(1.5f))
        }
        Vocation.GROWER -> { // Farming Hoe / Wheat Sheaf
            val tip = Offset(hand.x + facing * sz * 0.44f, hand.y - sz * 0.58f + swing * sz * 0.25f)
            drawLine(handleCol, Offset(hand.x - facing * sz * 0.15f, hand.y + sz * 0.25f), tip, strokeWidth = (sz * 0.12f).coerceAtLeast(1.2f))
            drawLine(Color(0xFFEAB308), tip, Offset(tip.x + facing * sz * 0.26f, tip.y + sz * 0.18f), strokeWidth = (sz * 0.16f).coerceAtLeast(1.5f))
        }
        Vocation.SCHOLAR -> { // Open Glowing Book
            drawRoundRect(Color(0xFFFEF3C7), Offset(hand.x - sz * 0.18f, hand.y - sz * 0.24f), Size(sz * 0.44f, sz * 0.34f), CornerRadius(2f))
            drawLine(Color(0xFF2563EB), Offset(hand.x + sz * 0.04f, hand.y - sz * 0.24f), Offset(hand.x + sz * 0.04f, hand.y + sz * 0.10f), strokeWidth = 1.2f)
        }
        Vocation.FISHER, Vocation.BOATER -> { // Fishing Rod / Oar
            drawLine(handleCol, hand, Offset(hand.x + facing * sz * 0.78f, hand.y - sz * 0.92f), strokeWidth = (sz * 0.11f).coerceAtLeast(1.2f))
        }
        Vocation.HEALER -> { // Herbal Staff
            drawLine(Color(0xFF047857), Offset(hand.x, hand.y + sz * 0.42f), Offset(hand.x, hand.y - sz * 1.15f), strokeWidth = (sz * 0.13f).coerceAtLeast(1.3f))
            drawCircle(Color(0xFF34D399), radius = sz * 0.16f, center = Offset(hand.x, hand.y - sz * 1.18f))
        }
        else -> {}
    }
}
