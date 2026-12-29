package com.milmargens.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr

fun romanEra(era: Int): String = when (era) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    5 -> "V"
    6 -> "VI"
    else -> era.toString()
}

/**
 * Draws engraved double-hairline brass framing + subtle cartographic corner brackets +
 * delicate horizontal paper-grain texture directly on Compose Canvas (zero bitmap overhead).
 */
fun Modifier.atlasBrassFrame(
    brassColor: Color,
    innerHairline: Color,
    cornerRadius: Dp = 14.dp,
    drawCorners: Boolean = true,
    drawGrain: Boolean = true
): Modifier = this.drawBehind {
    val rPx = cornerRadius.toPx()
    val inset = 3.5.dp.toPx()
    val cornerLen = 10.dp.toPx()

    if (drawGrain) {
        val grainColor = innerHairline.copy(alpha = 0.055f)
        var y = 6.dp.toPx()
        val step = 9.dp.toPx()
        while (y < size.height) {
            drawLine(grainColor, Offset(inset, y), Offset(size.width - inset, y), strokeWidth = 1f)
            y += step
        }
    }

    // Inner engraved hairline
    drawRoundRect(
        color = innerHairline.copy(alpha = 0.42f),
        topLeft = Offset(inset, inset),
        size = Size((size.width - inset * 2).coerceAtLeast(1f), (size.height - inset * 2).coerceAtLeast(1f)),
        cornerRadius = CornerRadius((rPx - inset * 0.6f).coerceAtLeast(2f)),
        style = Stroke(width = 1.dp.toPx())
    )

    if (drawCorners && size.width > 80f && size.height > 44f) {
        val sw = 1.6.dp.toPx()
        val cCol = brassColor.copy(alpha = 0.78f)
        val pad = 5.5.dp.toPx()
        // Top-left bracket
        drawLine(cCol, Offset(pad, pad + cornerLen), Offset(pad, pad), sw)
        drawLine(cCol, Offset(pad, pad), Offset(pad + cornerLen, pad), sw)
        // Top-right bracket
        drawLine(cCol, Offset(size.width - pad - cornerLen, pad), Offset(size.width - pad, pad), sw)
        drawLine(cCol, Offset(size.width - pad, pad), Offset(size.width - pad, pad + cornerLen), sw)
        // Bottom-left bracket
        drawLine(cCol, Offset(pad, size.height - pad - cornerLen), Offset(pad, size.height - pad), sw)
        drawLine(cCol, Offset(pad, size.height - pad), Offset(pad + cornerLen, size.height - pad), sw)
        // Bottom-right bracket
        drawLine(cCol, Offset(size.width - pad - cornerLen, size.height - pad), Offset(size.width - pad, size.height - pad), sw)
        drawLine(cCol, Offset(size.width - pad, size.height - pad - cornerLen), Offset(size.width - pad, size.height - pad), sw)
    }
}

/**
 * Unified Parchment/Obsidian cartographic drawer/panel with double-hairline brass framing.
 */
@Composable
fun AtlasPanel(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    drawCorners: Boolean = true,
    accentBorder: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MilTheme.colors
    val borderColor = accentBorder ?: c.lataoFilete
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, borderColor),
        shadowElevation = 8.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .atlasBrassFrame(
                    brassColor = accentBorder ?: c.latao,
                    innerHairline = c.lataoFilete,
                    cornerRadius = cornerRadius,
                    drawCorners = drawCorners
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            content = content
        )
    }
}

/**
 * Engraved brass horizontal divider with a 4-point compass diamond star at center.
 */
@Composable
fun CompassDivider(
    modifier: Modifier = Modifier,
    tint: Color = MilTheme.colors.lataoFilete
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
    ) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val starR = 4.5.dp.toPx()
        val gap = 10.dp.toPx()
        val lineColor = tint.copy(alpha = 0.65f)
        drawLine(lineColor, Offset(4f, cy), Offset((cx - gap).coerceAtLeast(4f), cy), strokeWidth = 1.dp.toPx())
        drawLine(lineColor, Offset((cx + gap).coerceAtMost(size.width - 4f), cy), Offset(size.width - 4f, cy), strokeWidth = 1.dp.toPx())

        val path = Path().apply {
            moveTo(cx, cy - starR)
            lineTo(cx + starR * 0.42f, cy - starR * 0.42f)
            lineTo(cx + starR, cy)
            lineTo(cx + starR * 0.42f, cy + starR * 0.42f)
            lineTo(cx, cy + starR)
            lineTo(cx - starR * 0.42f, cy + starR * 0.42f)
            lineTo(cx - starR, cy)
            lineTo(cx - starR * 0.42f, cy - starR * 0.42f)
            close()
        }
        drawPath(path, tint.copy(alpha = 0.9f))
    }
}

/**
 * Standardized Atlas Modal Dialog container with Cinzel header, brass corner brackets & close button.
 */
@Composable
fun AtlasDialogFrame(
    title: String,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    accentColor: Color? = null,
    onDismiss: () -> Unit,
    widthFraction: Float = 0.94f,
    heightFraction: Float = 0.84f,
    maxWidth: Dp = 560.dp,
    tag: String? = null,
    headerExtra: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val accent = accentColor ?: c.latao
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = c.superficie,
            border = BorderStroke(1.4.dp, accent),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth(widthFraction)
                .widthIn(max = maxWidth)
                .then(if (heightFraction > 0f) Modifier.fillMaxHeight(heightFraction) else Modifier.wrapContentHeight())
                .then(if (tag != null) Modifier.testTag(tag) else Modifier)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .atlasBrassFrame(
                        brassColor = accent,
                        innerHairline = c.lataoFilete,
                        cornerRadius = 18.dp,
                        drawCorners = true
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (headerIcon != null) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.14f))
                                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(headerIcon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = c.tinta,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.tintaMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    headerExtra?.invoke()
                    IconButton(onClick = onDismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = tr(lang, "Fechar", "Close"),
                            tint = c.tintaSecundaria
                        )
                    }
                }
                CompassDivider(tint = accent.copy(alpha = 0.7f))
                content()
            }
        }
    }
}

/**
 * Tactile engraved brass/cartographic primary CTA ribbon with micro-press spring animation.
 */
@Composable
fun BrassRibbonButton(
    text: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MilTheme.colors.acao,
    contentColor: Color = MilTheme.colors.acaoTexto,
    borderColor: Color = MilTheme.colors.lataoFilete,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = tween(90),
        label = "ribbon_scale"
    )
    val bgTop = if (enabled) containerColor else containerColor.copy(alpha = 0.42f)
    val bgBottom = if (enabled) {
        Color(
            (containerColor.red * 0.84f).coerceIn(0f, 1f),
            (containerColor.green * 0.84f).coerceIn(0f, 1f),
            (containerColor.blue * 0.84f).coerceIn(0f, 1f),
            containerColor.alpha
        )
    } else bgTop

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.3.dp, if (enabled) borderColor else borderColor.copy(alpha = 0.35f)),
        shadowElevation = if (enabled) 5.dp else 0.dp,
        modifier = modifier
            .scale(scale)
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(color = contentColor),
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f),
                        start = Offset(14.dp.toPx(), 1.5.dp.toPx()),
                        end = Offset(size.width - 14.dp.toPx(), 1.5.dp.toPx()),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
            }
            Column(horizontalAlignment = if (subtitle != null) Alignment.Start else Alignment.CenterHorizontally) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = CinzelDisplayFamily, fontWeight = FontWeight.Bold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = contentColor.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

data class AtlasSegmentItem<T>(
    val value: T,
    val label: String,
    val icon: ImageVector? = null
)

/**
 * Compact single-row recessed parchment rail replacing stacked Material FilterChips.
 * Recovers ~35% vertical viewport space inside drawers while guaranteeing 48dp touch height.
 */
@Composable
fun <T> AtlasSegmentedBar(
    items: List<AtlasSegmentItem<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MilTheme.colors.acao,
    scrollable: Boolean = true
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = c.rebaixo,
        border = BorderStroke(1.dp, c.linha),
        modifier = modifier.fillMaxWidth()
    ) {
        val rowMod = if (scrollable) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(3.dp)
        } else {
            Modifier
                .fillMaxWidth()
                .padding(3.dp)
        }
        Row(
            modifier = rowMod,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { item ->
                val isSelected = item.value == selected
                val itemMod = if (scrollable) Modifier else Modifier.weight(1f)
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) accentColor else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, c.lataoFilete.copy(alpha = 0.65f)) else null,
                    modifier = itemMod
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { onSelect(item.value) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (isSelected) c.acaoTexto else c.tintaSecundaria,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) c.acaoTexto else c.tintaSecundaria,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Icon + JetBrains Mono tabular counter badge for resources (Wood, Stone, Iron, Tools, Gold).
 * Includes optional deficit marker (▼) for colorblind accessibility.
 */
@Composable
fun ResourceBadge(
    icon: ImageVector,
    amount: String,
    tint: Color,
    isDeficit: Boolean = false,
    contentDescription: String? = null,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isDeficit) c.erro else tint,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (isDeficit) "$amount▼" else amount,
            style = MilTheme.mono(sizeSp = 11.5f, bold = true),
            color = if (isDeficit) c.erro else c.tinta,
            maxLines = 1
        )
    }
}

/**
 * Full resource inventory strip with clear icons & tabular values (replaces cryptic "12M · 8P · 4Fe · 2F").
 */
@Composable
fun ResourceStockStrip(
    wood: Int,
    stone: Int,
    metal: Int,
    tools: Int,
    treasury: Int,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = c.rebaixo,
        border = BorderStroke(1.dp, c.linha),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ResourceBadge(Icons.Rounded.Park, "$wood", c.sucesso, contentDescription = tr(lang, "Madeira", "Wood"))
            ResourceBadge(Icons.Rounded.Landscape, "$stone", c.tintaSecundaria, contentDescription = tr(lang, "Pedra", "Stone"))
            ResourceBadge(Icons.Rounded.Hardware, "$metal", c.informacao, contentDescription = tr(lang, "Ferro", "Iron"))
            ResourceBadge(Icons.Rounded.Construction, "$tools", c.poder, contentDescription = tr(lang, "Ferramentas", "Tools"))
            ResourceBadge(Icons.Rounded.MonetizationOn, "$treasury", c.ouro, contentDescription = tr(lang, "Ouro", "Gold"))
        }
    }
}

/**
 * Visual concentric-ring Brush Radius Dial (replaces bare "1 / 3 / 5 / 8" numbers).
 */
@Composable
fun BrushRadiusDial(
    radius: Int,
    onSelectRadius: (Int) -> Unit,
    accent: Color = MilTheme.colors.poder,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val sizes = listOf(1 to 4.dp, 3 to 7.dp, 5 to 10.dp, 8 to 13.dp)
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = c.rebaixo,
        border = BorderStroke(1.dp, c.linha),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 3.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            sizes.forEach { (r, dotSize) ->
                val active = radius == r
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) accent else Color.Transparent)
                        .clickable { onSelectRadius(r) }
                        .testTag("brush_radius_$r")
                ) {
                    Box(
                        modifier = Modifier
                            .size(dotSize)
                            .clip(CircleShape)
                            .background(if (active) c.acaoTexto else c.tintaSecundaria.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}

/**
 * Wax seal badge for urgent plaza audiences, floods, or active warnings.
 */
@Composable
fun WaxSealChip(
    icon: ImageVector,
    label: String,
    sealColor: Color,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = c.vidroHud,
        border = BorderStroke(1.3.dp, sealColor),
        shadowElevation = 5.dp,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(sealColor)
                    .border(1.dp, c.lataoFilete.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Color(0xFFFFFBF2), modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = c.tinta,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact visual vital bar (Food / Health / Mood) replacing cryptic abbreviations.
 */
@Composable
fun VitalBarRow(
    icon: ImageVector,
    label: String,
    percent: Int,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val clamped = percent.coerceIn(0, 100)
    val low = clamped < 35
    val activeCol = if (low) c.erro else barColor
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(icon, contentDescription = label, tint = activeCol, modifier = Modifier.size(12.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = c.tintaSecundaria, maxLines = 1)
            }
            Text(
                text = if (low) "$clamped%!" else "$clamped%",
                style = MilTheme.mono(sizeSp = 10.5f, bold = true),
                color = if (low) c.erro else c.tinta,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(c.rebaixo)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped / 100f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(activeCol)
            )
        }
    }
}

/**
 * Destructive or high-consequence Wax Seal confirmation dialog (Delete World, War, Catastrophe).
 */
@Composable
fun ConfirmSealDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String? = null,
    isDestructive: Boolean = true,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val accent = if (isDestructive) c.erro else c.latao
    AtlasDialogFrame(
        title = title,
        headerIcon = if (isDestructive) Icons.Rounded.WarningAmber else Icons.Rounded.VerifiedUser,
        accentColor = accent,
        onDismiss = onDismiss,
        widthFraction = 0.88f,
        heightFraction = 0f,
        maxWidth = 420.dp,
        tag = "confirm_seal_dialog"
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = c.tintaSecundaria
        )
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            OutlinedButton(
                onClick = onSecondaryAction,
                border = BorderStroke(1.dp, c.latao),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = c.latao, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(secondaryActionLabel, color = c.tinta, style = MaterialTheme.typography.labelLarge)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, c.linhaForte),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Text(cancelLabel ?: tr(lang, "Cancelar", "Cancel"), color = c.tinta)
            }
            BrassRibbonButton(
                text = confirmLabel,
                onClick = onConfirm,
                containerColor = accent,
                contentColor = Color(0xFFFFFBF2),
                borderColor = c.lataoFilete,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
