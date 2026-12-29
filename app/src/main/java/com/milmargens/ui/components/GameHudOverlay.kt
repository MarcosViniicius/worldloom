package com.milmargens.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.BannerToast
import com.milmargens.viewmodel.DockTab
import com.milmargens.viewmodel.MilMargensUiState
import kotlin.math.abs

@Composable
fun TopHudPillBar(
    state: MilMargensUiState,
    isLandscape: Boolean,
    onMenuClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTogglePause: () -> Unit,
    onStepDay: () -> Unit,
    onCycleSpeed: () -> Unit,
    onSelectScale: (CameraScale) -> Unit,
    onSelectLens: (DataLens) -> Unit,
    onCycleLight: () -> Unit,
    onRotateCamera: () -> Unit,
    onFocusLia: () -> Unit,
    onOpenGoal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val w = state.world
    val animatedTreasury by animateIntAsState(
        targetValue = w.treasury,
        animationSpec = tween(if (state.prefs.reduceMotion) 0 else 280),
        label = "treasury_counter"
    )
    var lensMenuOpen by remember { mutableStateOf(false) }
    var scaleMenuOpen by remember { mutableStateOf(false) }
    val currentScale = CameraScale.entries.minByOrNull { abs(it.zoom - state.cameraZoom) } ?: CameraScale.CITY

    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = if (isLandscape) 3.dp else 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (isLandscape) {
            // LANDSCAPE: 1 ultra-compact single row (~48.dp total) leaving maximum vertical map space!
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // City + Telemetry combined slim pill
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = c.superficie.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, c.linha),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        IconButton(onClick = onMenuClick, modifier = Modifier.testTag("hud_menu_button")) {
                            Icon(Icons.Rounded.Menu, contentDescription = tr(lang, "Menu inicial", "Home menu"), tint = c.acao)
                        }
                        Text(
                            text = "${w.cityName} · E${w.era} · ${w.livingResidents().size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.tinta,
                            maxLines = 1
                        )
                        Spacer(Modifier.width(10.dp))
                        TelemetryMiniChip(Icons.Rounded.BakeryDining, "${w.foodFree}", if (w.foodFree < w.livingResidents().size) c.erro else c.sucesso)
                        Spacer(Modifier.width(8.dp))
                        TelemetryMiniChip(Icons.Rounded.MonetizationOn, "$animatedTreasury", c.ouro)
                        Spacer(Modifier.width(8.dp))
                        TelemetryMiniChip(
                            if (w.protestActive) Icons.Rounded.Warning else Icons.Rounded.SentimentSatisfied,
                            "${w.trust}%",
                            if (w.trust < 45) c.erro else c.acao
                        )
                    }
                }

                // Compact Time Pill
                TimeControlsPill(
                    w = w,
                    compact = true,
                    onTogglePause = onTogglePause,
                    onStepDay = onStepDay,
                    onCycleSpeed = onCycleSpeed
                )

                // Zoom Scale Dropdown Pill
                ScaleSelectorPill(
                    currentScale = currentScale,
                    expanded = scaleMenuOpen,
                    onOpen = { scaleMenuOpen = true },
                    onDismiss = { scaleMenuOpen = false },
                    onSelect = { onSelectScale(it); scaleMenuOpen = false }
                )

                // Data Lens Dropdown Pill
                LensSelectorPill(
                    activeLens = state.activeLens,
                    expanded = lensMenuOpen,
                    onOpen = { lensMenuOpen = true },
                    onDismiss = { lensMenuOpen = false },
                    onSelect = { onSelectLens(it); lensMenuOpen = false }
                )

                // Compact Utility Icons
                TopCircleIconButton(
                    icon = Icons.Rounded.Rotate90DegreesCw,
                    desc = tr(lang, "Girar planeta 90°", "Rotate globe 90°"),
                    tint = c.acao,
                    tag = "rotate_camera_button",
                    onClick = onRotateCamera
                )
                TopCircleIconButton(
                    icon = when (state.prefs.lightMode) {
                        LightMode.MORNING_SUN -> Icons.Rounded.WbSunny
                        LightMode.LANTERN_DUSK -> Icons.Rounded.NightsStay
                        LightMode.AUTO_CYCLE -> Icons.Rounded.BrightnessAuto
                    },
                    desc = tr(lang, "Alternar iluminação", "Cycle lighting"),
                    tint = c.ouro,
                    tag = "light_mode_button",
                    onClick = onCycleLight
                )
                if (w.livingResidents().any { it.favorited }) {
                    TopCircleIconButton(
                        icon = Icons.Rounded.Star,
                        desc = tr(lang, "Focar favorito", "Focus favorite"),
                        tint = c.ouro,
                        tag = "focus_favorite_button",
                        onClick = onFocusLia
                    )
                }
                TopCircleIconButton(
                    icon = Icons.Rounded.Explore,
                    desc = tr(lang, "Objetivo atual", "Current goal"),
                    tint = c.acao,
                    tag = "goal_tip_button",
                    onClick = onOpenGoal
                )
                TopCircleIconButton(
                    icon = Icons.Rounded.Tune,
                    desc = tr(lang, "Opções", "Settings"),
                    tint = c.tintaSecundaria,
                    tag = "hud_settings_button",
                    onClick = onSettingsClick
                )
            }
        } else {
            // PORTRAIT: Compact 2-row HUD leaving 80%+ screen space clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = c.superficie.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, c.linha),
                    shadowElevation = 3.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        IconButton(onClick = onMenuClick, modifier = Modifier.testTag("hud_menu_button")) {
                            Icon(Icons.Rounded.Menu, contentDescription = tr(lang, "Menu inicial", "Home menu"), tint = c.acao)
                        }
                        Column(modifier = Modifier.widthIn(max = 128.dp)) {
                            Text(
                                text = w.cityName,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.tinta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Era ${w.era} · ${w.livingResidents().size} ${tr(lang, "hab", "pop")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.tintaMuted,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = c.superficie.copy(alpha = 0.95f),
                        border = BorderStroke(1.dp, c.linha),
                        shadowElevation = 3.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TelemetryMiniChip(Icons.Rounded.BakeryDining, "${w.foodFree}", if (w.foodFree < w.livingResidents().size) c.erro else c.sucesso)
                            TelemetryMiniChip(Icons.Rounded.MonetizationOn, "$animatedTreasury", c.ouro)
                            TelemetryMiniChip(
                                if (w.protestActive) Icons.Rounded.Warning else Icons.Rounded.SentimentSatisfied,
                                "${w.trust}%",
                                if (w.trust < 45) c.erro else c.acao
                            )
                        }
                    }
                    TopCircleIconButton(
                        icon = Icons.Rounded.Tune,
                        desc = tr(lang, "Opções", "Settings"),
                        tint = c.tintaSecundaria,
                        tag = "hud_settings_button",
                        onClick = onSettingsClick
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeControlsPill(
                    w = w,
                    compact = false,
                    onTogglePause = onTogglePause,
                    onStepDay = onStepDay,
                    onCycleSpeed = onCycleSpeed
                )
                ScaleSelectorPill(
                    currentScale = currentScale,
                    expanded = scaleMenuOpen,
                    onOpen = { scaleMenuOpen = true },
                    onDismiss = { scaleMenuOpen = false },
                    onSelect = { onSelectScale(it); scaleMenuOpen = false }
                )
                LensSelectorPill(
                    activeLens = state.activeLens,
                    expanded = lensMenuOpen,
                    onOpen = { lensMenuOpen = true },
                    onDismiss = { lensMenuOpen = false },
                    onSelect = { onSelectLens(it); lensMenuOpen = false }
                )
                TopCircleIconButton(
                    icon = Icons.Rounded.Rotate90DegreesCw,
                    desc = tr(lang, "Girar planeta 90°", "Rotate globe 90°"),
                    tint = c.acao,
                    tag = "rotate_camera_button",
                    onClick = onRotateCamera
                )
                TopCircleIconButton(
                    icon = when (state.prefs.lightMode) {
                        LightMode.MORNING_SUN -> Icons.Rounded.WbSunny
                        LightMode.LANTERN_DUSK -> Icons.Rounded.NightsStay
                        LightMode.AUTO_CYCLE -> Icons.Rounded.BrightnessAuto
                    },
                    desc = tr(lang, "Alternar iluminação", "Cycle lighting"),
                    tint = c.ouro,
                    tag = "light_mode_button",
                    onClick = onCycleLight
                )
                if (w.livingResidents().any { it.favorited }) {
                    TopCircleIconButton(
                        icon = Icons.Rounded.Star,
                        desc = tr(lang, "Focar favorito", "Focus favorite"),
                        tint = c.ouro,
                        tag = "focus_favorite_button",
                        onClick = onFocusLia
                    )
                }
                TopCircleIconButton(
                    icon = Icons.Rounded.Explore,
                    desc = tr(lang, "Objetivo atual", "Current goal"),
                    tint = c.acao,
                    tag = "goal_tip_button",
                    onClick = onOpenGoal
                )
            }
        }

        // Slim Data Lens Legend Chip only when a special lens is active
        if (state.activeLens != DataLens.NORMAL) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.superficieElevada.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, c.informacao)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = tr(lang, state.activeLens.legendPt, state.activeLens.legendEn),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tinta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = tr(lang, "Limpar", "Clear"),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.acao,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onSelectLens(DataLens.NORMAL) }
                            .padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeControlsPill(
    w: WorldSnapshot,
    compact: Boolean,
    onTogglePause: () -> Unit,
    onStepDay: () -> Unit,
    onCycleSpeed: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = c.superficie.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 3.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 4.dp)
        ) {
            IconButton(onClick = onTogglePause, modifier = Modifier.testTag("time_pause_button")) {
                Icon(
                    if (w.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = tr(lang, "Pausar ou continuar", "Pause or play"),
                    tint = if (w.paused) c.poder else c.acao
                )
            }
            Text(
                text = if (compact) "D${w.day}" else "${tr(lang, "Dia", "Day")} ${w.day} · ${tr(lang, w.season.namePt, w.season.nameEn)}",
                style = MaterialTheme.typography.labelMedium,
                color = c.tinta,
                maxLines = 1
            )
            TextButton(
                onClick = onStepDay,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.testTag("time_step_day")
            ) {
                Text("+1d", style = MaterialTheme.typography.labelMedium, color = c.acao)
            }
            TextButton(
                onClick = onCycleSpeed,
                contentPadding = PaddingValues(horizontal = 6.dp),
                modifier = Modifier.testTag("time_speed_button")
            ) {
                Text("${w.speedMultiplier}×", style = MaterialTheme.typography.labelMedium, color = c.ouro, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ScaleSelectorPill(
    currentScale: CameraScale,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (CameraScale) -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Box {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = c.superficie.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, c.linha),
            shadowElevation = 3.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpen)
                .testTag("scale_selector_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = c.acao, modifier = Modifier.size(16.dp))
                Text(tr(lang, currentScale.namePt, currentScale.nameEn), style = MaterialTheme.typography.labelMedium, color = c.tinta)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = c.superficie) {
            CameraScale.entries.forEach { sc ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = tr(lang, sc.namePt, sc.nameEn),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sc == currentScale) c.acao else c.tinta,
                            fontWeight = if (sc == currentScale) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = { onSelect(sc) }
                )
            }
        }
    }
}

@Composable
private fun LensSelectorPill(
    activeLens: DataLens,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onSelect: (DataLens) -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Box {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (activeLens != DataLens.NORMAL) c.acaoSuave else c.superficie.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, if (activeLens != DataLens.NORMAL) c.acao else c.linha),
            shadowElevation = 3.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpen)
                .testTag("lens_selector_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = c.acao, modifier = Modifier.size(16.dp))
                Text(
                    text = if (activeLens == DataLens.NORMAL) tr(lang, "Lentes", "Lenses") else tr(lang, activeLens.namePt, activeLens.nameEn),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.tinta,
                    maxLines = 1
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss, containerColor = c.superficie) {
            DataLens.entries.forEach { lens ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(tr(lang, lens.namePt, lens.nameEn), style = MaterialTheme.typography.labelLarge, color = c.tinta)
                            Text(tr(lang, lens.legendPt, lens.legendEn), style = MaterialTheme.typography.bodySmall, color = c.tintaMuted)
                        }
                    },
                    onClick = { onSelect(lens) }
                )
            }
        }
    }
}

@Composable
private fun TopCircleIconButton(
    icon: ImageVector,
    desc: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Surface(
        shape = CircleShape,
        color = c.superficie.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 3.dp
    ) {
        IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
            Icon(icon, contentDescription = desc, tint = tint)
        }
    }
}

@Composable
private fun TelemetryMiniChip(icon: ImageVector, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
        Text(value, style = MaterialTheme.typography.labelLarge, color = MilTheme.colors.tinta, maxLines = 1)
    }
}

/**
 * Slim, non-intrusive floating notification chips: never blocks the center of the diorama.
 * Big events (First Flood, Audience) appear as compact 1-line pills that open clean dialogs on tap!
 */
@Composable
fun FloatingAlertsStack(
    state: MilMargensUiState,
    onOpenAudience: () -> Unit,
    onOpenFirstFlood: () -> Unit,
    onDismissToast: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val w = state.world

    Column(
        modifier = modifier.padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = state.toast != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            state.toast?.let { toast: BannerToast ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.acao.copy(alpha = 0.95f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .clickable(onClick = onDismissToast)
                        .testTag("toast_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.acaoTexto, modifier = Modifier.size(15.dp))
                        Text(
                            text = tr(lang, toast.pt, toast.en),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.acaoTexto,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = c.acaoTexto.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Slim 1-row pill for active Plaza Audience or F01 Flood (opens modal on tap instead of burying the map!)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (w.firstFlood.active && w.firstFlood.decision == "pending") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.superficie.copy(alpha = 0.95f),
                    border = BorderStroke(1.2.dp, c.informacao),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenFirstFlood)
                        .testTag("f01_decision_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Water, contentDescription = null, tint = c.informacao, modifier = Modifier.size(16.dp))
                        Text(
                            text = tr(lang, "Primeira Cheia (-4) · Resolver", "First Flood (-4) · Decide"),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.tinta,
                            maxLines = 1
                        )
                    }
                }
            }

            w.activeAudience?.let { aud ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = c.ouroSuave.copy(alpha = 0.96f),
                    border = BorderStroke(1.2.dp, c.ouro),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenAudience)
                        .testTag("audience_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = c.ouro, modifier = Modifier.size(16.dp))
                        Text(
                            text = "${tr(lang, "Audiência", "Audience")} (${aud.daysLeft}d)",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.tinta,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveToolBanner(
    state: MilMargensUiState,
    onTogglePaintCamera: () -> Unit,
    onSelectRadius: (Int) -> Unit,
    onReopenDrawer: () -> Unit,
    onSaveSafetyBranch: () -> Unit,
    onClearTool: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val power = state.selectedPower
    val build = state.selectedBuildType
    val orderingRes = state.orderingResidentId?.let { id -> state.world.residents.find { it.id == id } }
    if (orderingRes != null) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = c.acaoSuave.copy(alpha = 0.96f),
            border = BorderStroke(1.2.dp, c.acao),
            shadowElevation = 5.dp,
            modifier = modifier.padding(horizontal = 8.dp).testTag("direct_order_banner")
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = c.acao, modifier = Modifier.size(18.dp))
                Text(
                    text = tr(lang, "Toque no mapa para enviar ${orderingRes.name}", "Tap map to send ${orderingRes.name}"),
                    style = MaterialTheme.typography.labelLarge,
                    color = c.tinta
                )
                IconButton(onClick = onClearTool) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Cancelar ordem", "Cancel order"), tint = c.tintaSecundaria)
                }
            }
        }
        return
    }
    if (power == null && build == null) return

    val title = power?.let { tr(lang, it.namePt, it.nameEn) } ?: build?.let { tr(lang, it.namePt, it.nameEn) } ?: ""
    val isCatastrophe = power?.isCatastrophe == true

    // Single slim horizontal pill so it never stacks up over the diorama!
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isCatastrophe) c.poderSuave.copy(alpha = 0.96f) else c.superficieElevada.copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, if (isCatastrophe) c.poder else c.acao),
        shadowElevation = 5.dp,
        modifier = modifier
            .padding(horizontal = 8.dp)
            .testTag("active_tool_banner")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "$title ▾",
                style = MaterialTheme.typography.labelLarge,
                color = c.tinta,
                maxLines = 1,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onReopenDrawer)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            )
            if (power != null) {
                listOf(1, 3, 5, 8).forEach { r ->
                    val active = state.powerBrushRadius == r
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (active) c.poder else c.rebaixo,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onSelectRadius(r) }
                    ) {
                        Text(
                            text = "$r",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) c.acaoTexto else c.tinta,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            if (isCatastrophe) {
                TextButton(
                    onClick = onSaveSafetyBranch,
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text(tr(lang, "Salvar", "Save"), style = MaterialTheme.typography.labelSmall, color = c.poder)
                }
            }
            FilterChip(
                selected = state.paintModeActive,
                onClick = onTogglePaintCamera,
                label = {
                    Text(
                        if (state.paintModeActive) tr(lang, "Pintar", "Paint") else tr(lang, "Câmera", "Cam"),
                        style = MaterialTheme.typography.labelSmall
                    )
                },
                modifier = Modifier.testTag("toggle_paint_camera")
            )
            IconButton(onClick = onClearTool, modifier = Modifier.testTag("clear_tool_button")) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar ferramenta", "Clear tool"), tint = c.tintaSecundaria)
            }
        }
    }
}

@Composable
fun BottomPillDock(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = c.superficie.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 6.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .fillMaxWidth()
            .widthIn(max = 500.dp)
            .testTag("bottom_pill_dock")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockPillItem(Icons.Rounded.Explore, tr(lang, "Mapa", "Map"), activeTab == DockTab.MAP, c.acao, c.acaoSuave, "dock_map") { onSelectTab(DockTab.MAP) }
            DockPillItem(Icons.Rounded.AutoFixHigh, tr(lang, "Poderes", "Powers"), activeTab == DockTab.POWERS, c.poder, c.poderSuave, "dock_powers") { onSelectTab(DockTab.POWERS) }
            DockPillItem(Icons.Rounded.Foundation, tr(lang, "Obras", "Build"), activeTab == DockTab.BUILD, c.acao, c.acaoSuave, "dock_build") { onSelectTab(DockTab.BUILD) }
            DockPillItem(Icons.Rounded.AccountBalance, tr(lang, "Gov & $", "Gov & $"), activeTab == DockTab.GOVERNMENT, c.ouro, c.ouroSuave, "dock_government") { onSelectTab(DockTab.GOVERNMENT) }
            DockPillItem(Icons.Rounded.HistoryEdu, tr(lang, "Crônica", "Chronicle"), activeTab == DockTab.CHRONICLE, c.acao, c.acaoSuave, "dock_chronicle") { onSelectTab(DockTab.CHRONICLE) }
        }
    }
}

/**
 * Slim vertical rail on the Left edge in Landscape mode so the entire bottom of the wide screen stays 100% clear!
 */
@Composable
fun LandscapeNavRail(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = c.superficie.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, c.linha),
        shadowElevation = 6.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(start = 8.dp, top = 54.dp, bottom = 8.dp)
            .width(62.dp)
            .testTag("landscape_nav_rail")
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RailPillItem(Icons.Rounded.Explore, tr(lang, "Mapa", "Map"), activeTab == DockTab.MAP, c.acao, c.acaoSuave, "dock_map") { onSelectTab(DockTab.MAP) }
            RailPillItem(Icons.Rounded.AutoFixHigh, tr(lang, "Poderes", "Powers"), activeTab == DockTab.POWERS, c.poder, c.poderSuave, "dock_powers") { onSelectTab(DockTab.POWERS) }
            RailPillItem(Icons.Rounded.Foundation, tr(lang, "Obras", "Build"), activeTab == DockTab.BUILD, c.acao, c.acaoSuave, "dock_build") { onSelectTab(DockTab.BUILD) }
            RailPillItem(Icons.Rounded.AccountBalance, tr(lang, "Gov", "Gov"), activeTab == DockTab.GOVERNMENT, c.ouro, c.ouroSuave, "dock_government") { onSelectTab(DockTab.GOVERNMENT) }
            RailPillItem(Icons.Rounded.HistoryEdu, tr(lang, "Crônica", "Log"), activeTab == DockTab.CHRONICLE, c.acao, c.acaoSuave, "dock_chronicle") { onSelectTab(DockTab.CHRONICLE) }
        }
    }
}

@Composable
private fun RowScope.DockPillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    softBg: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Column(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) softBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else c.tintaSecundaria, modifier = Modifier.size(20.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else c.tintaSecundaria,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RailPillItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    softBg: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) softBg else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) accent else c.tintaSecundaria, modifier = Modifier.size(19.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else c.tintaSecundaria,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
