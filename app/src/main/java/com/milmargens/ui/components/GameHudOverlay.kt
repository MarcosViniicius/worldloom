package com.milmargens.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.milmargens.sim.*
import com.milmargens.ui.theme.CinzelDisplayFamily
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.DockTab
import com.milmargens.viewmodel.BannerToast
import com.milmargens.viewmodel.MilMargensUiState

/**
 * Compact, diegetic Atlas Cartográfico HUD that breathes with the 3D world.
 * - Portrait Row 2 fits cleanly on all widths (no clipped buttons on the right edge!).
 * - Groups secondary camera/lens/lighting tools into a crisp "Vista" popover.
 * - Supports Contemplation Mode (hiding the full HUD to admire 98% of the 3D planet).
 */
@Composable
fun TopHudPillBar(
    state: MilMargensUiState,
    isLandscape: Boolean,
    onMenuClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onTogglePause: () -> Unit,
    onStepDay: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSelectScale: (CameraScale) -> Unit,
    onStepZoom: (Float) -> Unit,
    onSelectLens: (DataLens) -> Unit,
    onCycleLight: () -> Unit,
    onRotateCamera: () -> Unit,
    onFocusLia: () -> Unit,
    onOpenGoal: () -> Unit,
    onToggleImmersive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val w = state.world
    val regionalTemperature = RegionalClimate.averageAt(w, state.cameraCenterX.toInt(), state.cameraCenterY.toInt())
    val displayedCity = if (w.isObserving) tr(lang, "Atlas Vivo", "Living Atlas") else w.cityName
    val displayedEra = if (w.isObserving) maxOf(w.era, w.neighbors.maxOfOrNull { it.era } ?: 1) else w.era
    val displayedPopulation = w.totalLivingPopulation()
    val displayedFood = if (w.isObserving && w.residents.isEmpty()) {
        w.neighbors.sumOf { it.profile.stock.food } + w.nomads.sumOf { it.stock }
    } else w.foodFree
    val rawTreasury = if (w.isObserving && w.residents.isEmpty()) {
        w.neighbors.sumOf { it.treasury }
    } else w.treasury
    val animatedTreasury by animateIntAsState(targetValue = rawTreasury, label = "treasury_anim")

    var scaleMenuOpen by remember { mutableStateOf(false) }
    var viewMenuOpen by remember { mutableStateOf(false) }

    val currentScale = remember(state.cameraZoom) {
        when {
            state.cameraZoom < 0.85f -> CameraScale.ATLAS
            state.cameraZoom < 1.75f -> CameraScale.CITY
            state.cameraZoom < 2.80f -> CameraScale.STREET
            else -> CameraScale.PERSON
        }
    }

    // Contemplation Mode: only two tiny corner badges, leaving 98% of the 3D planet clear!
    if (state.immersiveHudHidden) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = c.vidroHud,
                border = BorderStroke(1.dp, c.lataoFilete),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onTogglePause)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        if (w.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = tr(lang, "Pausar", "Pause"),
                        tint = if (w.paused) c.poder else c.acao,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "$displayedCity · D${w.day} · ${solarTimeLabel(w)}",
                        style = MilTheme.mono(sizeSp = 11.5f, bold = true),
                        color = c.tinta
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = c.vidroHud,
                border = BorderStroke(1.2.dp, c.latao),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleImmersive)
                    .testTag("restore_hud_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Visibility, contentDescription = tr(lang, "Mostrar HUD", "Show HUD"), tint = c.latao, modifier = Modifier.size(16.dp))
                    Text(tr(lang, "Atlas", "Atlas"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                }
            }
        }
        return
    }

    val topSubtleVignette = Brush.verticalGradient(
        0.0f to Color(0x55081115),
        1.0f to Color.Transparent
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(topSubtleVignette)
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (isLandscape) {
            // LANDSCAPE: Single crisp 44dp bar leaving entire world open
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CityEmblemPill(
                        cityName = displayedCity,
                        era = displayedEra,
                        pop = displayedPopulation,
                        compact = true,
                        onMenuClick = onMenuClick
                    )
                    TimeInstrumentPill(
                        w = w,
                        temperature = regionalTemperature,
                        onTogglePause = onTogglePause,
                        onStepDay = onStepDay,
                        onSelectSpeed = onSelectSpeed
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TelemetryInstrumentPill(
                        foodFree = displayedFood,
                        popCount = displayedPopulation,
                        treasury = animatedTreasury,
                        trust = w.trust,
                        protestActive = w.protestActive
                    )
                    ScaleInstrumentPill(
                        currentScale = currentScale,
                        expanded = scaleMenuOpen,
                        onOpen = { scaleMenuOpen = true },
                        onDismiss = { scaleMenuOpen = false },
                        onStepZoom = onStepZoom,
                        onSelect = { onSelectScale(it); scaleMenuOpen = false }
                    )
                    AtlasViewPopoverButton(
                        state = state,
                        expanded = viewMenuOpen,
                        onOpen = { viewMenuOpen = true },
                        onDismiss = { viewMenuOpen = false },
                        onSelectLens = { onSelectLens(it); viewMenuOpen = false },
                        onRotateCamera = { onRotateCamera(); viewMenuOpen = false },
                        onCycleLight = { onCycleLight(); viewMenuOpen = false },
                        onFocusFavorite = { onFocusLia(); viewMenuOpen = false },
                        onOpenGoal = { onOpenGoal(); viewMenuOpen = false },
                        onOpenSettings = { onSettingsClick(); viewMenuOpen = false }
                    )
                    HudSquareMedallion(
                        icon = Icons.Rounded.VisibilityOff,
                        desc = tr(lang, "Modo Contemplação", "Contemplation Mode"),
                        tint = c.latao,
                        tag = "toggle_immersive_hud",
                        onClick = onToggleImmersive
                    )
                }
            }
        } else {
            // PORTRAIT ROW 1: City Emblem + Tabular Telemetry + Contemplation Eye
            val mirroredPortrait = state.prefs.leftHandedPortrait
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!mirroredPortrait) {
                    CityEmblemPill(
                        cityName = displayedCity,
                        era = displayedEra,
                        pop = displayedPopulation,
                        compact = false,
                        onMenuClick = onMenuClick
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        TelemetryInstrumentPill(
                            foodFree = displayedFood,
                            popCount = displayedPopulation,
                            treasury = animatedTreasury,
                            trust = w.trust,
                            protestActive = w.protestActive
                        )
                        HudSquareMedallion(
                            icon = Icons.Rounded.VisibilityOff,
                            desc = tr(lang, "Modo Contemplação", "Contemplation Mode"),
                            tint = c.latao,
                            tag = "toggle_immersive_hud",
                            onClick = onToggleImmersive
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        HudSquareMedallion(
                            icon = Icons.Rounded.VisibilityOff,
                            desc = tr(lang, "Modo Contemplação", "Contemplation Mode"),
                            tint = c.latao,
                            tag = "toggle_immersive_hud",
                            onClick = onToggleImmersive
                        )
                        TelemetryInstrumentPill(
                            foodFree = displayedFood,
                            popCount = displayedPopulation,
                            treasury = animatedTreasury,
                            trust = w.trust,
                            protestActive = w.protestActive
                        )
                    }
                    CityEmblemPill(
                        cityName = displayedCity,
                        era = displayedEra,
                        pop = displayedPopulation,
                        compact = false,
                        onMenuClick = onMenuClick
                    )
                }
            }

            // PORTRAIT ROW 2: Fits 100% cleanly on every screen width (zero clipped buttons!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TimeInstrumentPill(
                    w = w,
                    temperature = regionalTemperature,
                    onTogglePause = onTogglePause,
                    onStepDay = onStepDay,
                    onSelectSpeed = onSelectSpeed
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    ScaleInstrumentPill(
                        currentScale = currentScale,
                        expanded = scaleMenuOpen,
                        onOpen = { scaleMenuOpen = true },
                        onDismiss = { scaleMenuOpen = false },
                        onStepZoom = onStepZoom,
                        onSelect = { onSelectScale(it); scaleMenuOpen = false }
                    )
                    AtlasViewPopoverButton(
                        state = state,
                        expanded = viewMenuOpen,
                        onOpen = { viewMenuOpen = true },
                        onDismiss = { viewMenuOpen = false },
                        onSelectLens = { onSelectLens(it); viewMenuOpen = false },
                        onRotateCamera = { onRotateCamera(); viewMenuOpen = false },
                        onCycleLight = { onCycleLight(); viewMenuOpen = false },
                        onFocusFavorite = { onFocusLia(); viewMenuOpen = false },
                        onOpenGoal = { onOpenGoal(); viewMenuOpen = false },
                        onOpenSettings = { onSettingsClick(); viewMenuOpen = false }
                    )
                }
            }
        }

        // Active Data Lens Legend Ribbon (only when a special lens is toggled)
        if (state.activeLens != DataLens.NORMAL) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = c.vidroHud,
                border = BorderStroke(1.2.dp, c.informacao),
                shadowElevation = 3.dp,
                modifier = if (isLandscape) Modifier.padding(
                    start = if (state.prefs.leftHandedLandscape) 0.dp else 72.dp,
                    end = if (state.prefs.leftHandedLandscape) 72.dp else 0.dp
                ) else Modifier
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Layers, contentDescription = null, tint = c.informacao, modifier = Modifier.size(15.dp))
                    Text(
                        text = tr(lang, state.activeLens.legendPt, state.activeLens.legendEn),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.tinta,
                        maxLines = 2,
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
private fun CityEmblemPill(
    cityName: String,
    era: Int,
    pop: Int,
    compact: Boolean,
    onMenuClick: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = c.vidroHud,
        border = BorderStroke(1.1.dp, c.lataoFilete),
        shadowElevation = 4.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(end = 10.dp)
        ) {
            IconButton(onClick = onMenuClick, modifier = Modifier.testTag("hud_menu_button")) {
                Icon(Icons.Rounded.Menu, contentDescription = tr(lang, "Pausa e Menu", "Pause menu"), tint = c.latao)
            }
            Column(modifier = Modifier.widthIn(max = if (compact) 118.dp else 112.dp)) {
                Text(
                    text = cityName,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = CinzelDisplayFamily, fontWeight = FontWeight.Bold),
                    color = c.tinta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Era ${romanEra(era)} · $pop ${tr(lang, "hab", "pop")}",
                    style = MilTheme.mono(sizeSp = 10f, bold = false),
                    color = c.tintaMuted,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TelemetryInstrumentPill(
    foodFree: Int,
    popCount: Int,
    treasury: Int,
    trust: Int,
    protestActive: Boolean
) {
    val c = MilTheme.colors
    val foodLow = foodFree < popCount
    val trustLow = trust < 45 || protestActive
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = c.vidroHud,
        border = BorderStroke(1.1.dp, if (foodLow || trustLow) c.erro else c.lataoFilete),
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TelemetryMonoStat(
                icon = Icons.Rounded.BakeryDining,
                value = if (foodLow) "${foodFree}▼" else "$foodFree",
                tint = if (foodLow) c.erro else c.sucesso
            )
            TelemetryMonoStat(
                icon = Icons.Rounded.MonetizationOn,
                value = "$treasury",
                tint = c.ouro
            )
            TelemetryMonoStat(
                icon = if (trustLow) Icons.Rounded.WarningAmber else Icons.Rounded.SentimentSatisfied,
                value = if (trustLow) "${trust}%!" else "$trust%",
                tint = if (trustLow) c.erro else c.acao
            )
        }
    }
}

@Composable
private fun TelemetryMonoStat(icon: ImageVector, value: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(
            text = value,
            style = MilTheme.mono(sizeSp = 11.5f, bold = true),
            color = MilTheme.colors.tinta,
            maxLines = 1
        )
    }
}

private fun solarTimeLabel(world: WorldSnapshot): String {
    val minute = SolarClock.minuteOfDay(world)
    return (minute / 60).toString().padStart(2, '0') + ":" + (minute % 60).toString().padStart(2, '0')
}

@Composable
private fun TimeInstrumentPill(
    w: WorldSnapshot,
    temperature: Int,
    onTogglePause: () -> Unit,
    onStepDay: () -> Unit,
    onSelectSpeed: (Int) -> Unit
) {
    val colors = MilTheme.colors
    val lang = LocalAppLanguage.current
    var menuOpen by remember { mutableStateOf(false) }
    val clock = solarTimeLabel(w)
    val period = when (SolarClock.minuteOfDay(w) / 60) {
        in 5..11 -> tr(lang, "Manhã", "Morning")
        in 12..16 -> tr(lang, "Sol alto", "High sun")
        in 17..19 -> tr(lang, "Entardecer", "Dusk")
        else -> tr(lang, "Noite", "Night")
    }
    Box {
        Surface(
            onClick = { menuOpen = true },
            modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).testTag("time_speed_button"),
            shape = RoundedCornerShape(14.dp),
            color = colors.vidroHud,
            border = BorderStroke(1.dp, if (w.paused) colors.poder else colors.lataoFilete)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    "$clock · ${temperature}°C",
                    style = MilTheme.mono(sizeSp = 11f, bold = true),
                    color = colors.tinta,
                    maxLines = 1
                )
                Text(
                    if (w.paused) tr(lang, "Pausa", "Paused") else "$period · ${w.speedMultiplier}×",
                    style = MilTheme.mono(sizeSp = 10f),
                    color = colors.tintaSecundaria,
                    maxLines = 1
                )
            }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            Text(
                "${tr(lang, "Dia", "Day")} ${w.day} · ${tr(lang, w.season.namePt, w.season.nameEn)}",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = colors.tintaSecundaria
            )
            DropdownMenuItem(
                text = { Text(if (w.paused) tr(lang, "Continuar", "Resume") else tr(lang, "Pausar", "Pause")) },
                onClick = { menuOpen = false; onTogglePause() },
                modifier = Modifier.heightIn(min = 48.dp).testTag("time_pause_button")
            )
            for (speed in SolarClock.speeds) {
                DropdownMenuItem(
                    text = { Text("${speed}×", style = MilTheme.mono(bold = !w.paused && w.speedMultiplier == speed)) },
                    onClick = { menuOpen = false; onSelectSpeed(speed) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("time_speed_$speed")
                )
            }
            DropdownMenuItem(
                text = { Text(tr(lang, "+1 dia", "+1 day")) },
                onClick = { menuOpen = false; onStepDay() },
                modifier = Modifier.heightIn(min = 48.dp).testTag("time_step_day")
            )
        }
    }
}

@Composable
private fun ScaleInstrumentPill(
    currentScale: CameraScale,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onStepZoom: (Float) -> Unit,
    onSelect: (CameraScale) -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    Box {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = c.vidroHud,
            border = BorderStroke(1.1.dp, c.lataoFilete),
            shadowElevation = 4.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpen)
                .testTag("scale_selector_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = c.acao, modifier = Modifier.size(15.dp))
                Text(
                    text = tr(lang, currentScale.namePt, currentScale.nameEn),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.tinta,
                    maxLines = 1
                )
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            containerColor = c.superficie
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { onStepZoom(0.74f) },
                    modifier = Modifier.heightIn(min = 44.dp).testTag("zoom_out_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = null, tint = c.acao, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr(lang, "Retrair", "Zoom out"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                }
                OutlinedButton(
                    onClick = { onStepZoom(1.35f) },
                    modifier = Modifier.heightIn(min = 44.dp).testTag("zoom_in_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = c.acao, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr(lang, "Zoom +", "Zoom in"), style = MaterialTheme.typography.labelMedium, color = c.tinta)
                }
            }
            HorizontalDivider(color = c.linha, modifier = Modifier.padding(vertical = 2.dp))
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
                    leadingIcon = if (sc == currentScale) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = c.acao, modifier = Modifier.size(16.dp)) }
                    } else null,
                    onClick = { onSelect(sc) }
                )
            }
        }
    }
}

/**
 * Unified Atlas View & Instruments Popover: cleanly houses Data Lenses, Rotate 90°,
 * Lighting Cycle, Focus Favorite, Current Goal, and Settings so Portrait Row 2 never overflows!
 */
@Composable
private fun AtlasViewPopoverButton(
    state: MilMargensUiState,
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onSelectLens: (DataLens) -> Unit,
    onRotateCamera: () -> Unit,
    onCycleLight: () -> Unit,
    onFocusFavorite: () -> Unit,
    onOpenGoal: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current
    val lensActive = state.activeLens != DataLens.NORMAL
    val hasFav = state.world.livingResidents().any { it.favorited } ||
        state.world.neighbors.any { city -> city.residents.any { it.isAlive && it.favorited } } ||
        state.world.nomads.any { band -> band.residents.any { it.isAlive && it.favorited } }

    Box {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (lensActive) c.acaoSuave else c.vidroHud,
            border = BorderStroke(1.2.dp, if (lensActive) c.acao else c.lataoFilete),
            shadowElevation = 4.dp,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpen)
                .testTag("lens_selector_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = if (lensActive) c.acao else c.latao, modifier = Modifier.size(15.dp))
                Text(
                    text = if (lensActive) tr(lang, state.activeLens.namePt, state.activeLens.nameEn) else tr(lang, "Vista", "View"),
                    style = MaterialTheme.typography.labelMedium,
                    color = c.tinta,
                    maxLines = 1
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            containerColor = c.superficie,
            modifier = Modifier.widthIn(min = 230.dp)
        ) {
            DropdownMenuItem(
                text = { Text(tr(lang, "Girar Planeta 90°", "Rotate Globe 90°"), style = MaterialTheme.typography.labelLarge, color = c.tinta) },
                leadingIcon = { Icon(Icons.Rounded.Rotate90DegreesCw, contentDescription = null, tint = c.acao) },
                onClick = onRotateCamera,
                modifier = Modifier.testTag("rotate_camera_button")
            )
            DropdownMenuItem(
                text = {
                    Text(
                        "${tr(lang, "Luz", "Light")}: ${tr(lang, state.prefs.lightMode.namePt, state.prefs.lightMode.nameEn)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.tinta
                    )
                },
                leadingIcon = {
                    Icon(
                        when (state.prefs.lightMode) {
                            LightMode.MORNING_SUN -> Icons.Rounded.WbSunny
                            LightMode.LANTERN_DUSK -> Icons.Rounded.NightsStay
                            LightMode.AUTO_CYCLE -> Icons.Rounded.BrightnessAuto
                        },
                        contentDescription = null,
                        tint = c.ouro
                    )
                },
                onClick = onCycleLight,
                modifier = Modifier.testTag("light_mode_button")
            )
            if (hasFav) {
                DropdownMenuItem(
                    text = { Text(tr(lang, "Focar Morador Favorito", "Focus Favorite Citizen"), style = MaterialTheme.typography.labelLarge, color = c.tinta) },
                    leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, tint = c.ouro) },
                    onClick = onFocusFavorite,
                    modifier = Modifier.testTag("focus_favorite_button")
                )
            }
            DropdownMenuItem(
                text = { Text(tr(lang, "Objetivo Atual", "Current Goal"), style = MaterialTheme.typography.labelLarge, color = c.tinta) },
                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = c.acao) },
                onClick = onOpenGoal,
                modifier = Modifier.testTag("goal_tip_button")
            )
            DropdownMenuItem(
                text = { Text(tr(lang, "Opções & Acessibilidade", "Settings & Accessibility"), style = MaterialTheme.typography.labelLarge, color = c.tinta) },
                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null, tint = c.tintaSecundaria) },
                onClick = onOpenSettings,
                modifier = Modifier.testTag("hud_settings_button")
            )
            HorizontalDivider(color = c.linha, modifier = Modifier.padding(vertical = 4.dp))
            Text(
                text = tr(lang, "LENTES CARTOGRÁFICAS", "CARTOGRAPHIC LENSES"),
                style = MaterialTheme.typography.labelSmall,
                color = c.latao,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
            strategicLenses.forEach { lens ->
                val isSelected = state.activeLens == lens
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(
                                tr(lang, lens.namePt, lens.nameEn),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) c.acao else c.tinta,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                            Text(
                                tr(lang, lens.legendPt, lens.legendEn),
                                style = MaterialTheme.typography.bodySmall,
                                color = c.tintaMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    leadingIcon = {
                        Icon(
                            if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) c.acao else c.tintaMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    onClick = { onSelectLens(lens) }
                )
            }
        }
    }
}

private val strategicLenses = listOf(
    DataLens.NORMAL, DataLens.BORDERS_ROUTES, DataLens.WEALTH_TAX, DataLens.POPULATION, DataLens.CLIMATE, DataLens.ECOLOGY,
    DataLens.FOOD_WATER, DataLens.HAPPINESS, DataLens.SERVICES, DataLens.HAZARD_RISK
)

@Composable
private fun HudSquareMedallion(
    icon: ImageVector,
    desc: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    val c = MilTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = c.vidroHud,
        border = BorderStroke(1.1.dp, c.lataoFilete),
        shadowElevation = 4.dp
    ) {
        IconButton(onClick = onClick, modifier = Modifier.testTag(tag)) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/**
 * Slim wax-seal notifications floating softly below the top HUD without blocking the diorama.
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
        verticalArrangement = Arrangement.spacedBy(5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedVisibility(
            visible = state.toast != null,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            state.toast?.let { toast: BannerToast ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = c.acao.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, c.lataoFilete),
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .clickable(onClick = onDismissToast)
                        .testTag("toast_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = c.acaoTexto, modifier = Modifier.size(15.dp))
                        Text(
                            text = tr(lang, toast.pt, toast.en),
                            style = MaterialTheme.typography.labelMedium,
                            color = c.acaoTexto,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(Icons.Rounded.Close, contentDescription = null, tint = c.acaoTexto.copy(alpha = 0.8f), modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        if (!state.immersiveHudHidden) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (w.firstFlood.active && w.firstFlood.decision == "pending") {
                    WaxSealChip(
                        icon = Icons.Rounded.Water,
                        label = tr(lang, "Primeira Cheia · Resolver", "First Flood · Decide"),
                        sealColor = c.informacao,
                        onClick = onOpenFirstFlood,
                        tag = "f01_decision_chip"
                    )
                }

                w.activeAudience?.let { aud ->
                    WaxSealChip(
                        icon = Icons.Rounded.Gavel,
                        label = "${tr(lang, "Audiência", "Audience")} (${aud.daysLeft}d)",
                        sealColor = c.ouro,
                        onClick = onOpenAudience,
                        tag = "audience_banner"
                    )
                }
            }
        }
    }
}

/**
 * Cohesive Atlas active-tool pill featuring visual BrushRadiusDial and clean Paint/Camera toggle.
 */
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
            shape = RoundedCornerShape(16.dp),
            color = c.vidroHud,
            border = BorderStroke(1.3.dp, c.acao),
            shadowElevation = 6.dp,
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
    val accent = if (isCatastrophe) c.erro else if (power != null) c.poder else c.acao

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.vidroHud,
        border = BorderStroke(1.4.dp, accent),
        shadowElevation = 6.dp,
        modifier = modifier
            .padding(horizontal = 8.dp)
            .testTag("active_tool_banner")
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 10.dp, end = 4.dp, top = 3.dp, bottom = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onReopenDrawer)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1
                )
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            }

            if (power != null) {
                BrushRadiusDial(
                    radius = state.powerBrushRadius,
                    onSelectRadius = onSelectRadius,
                    accent = accent
                )
            }

            if (isCatastrophe) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = c.ouroSuave,
                    border = BorderStroke(1.dp, c.latao),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onSaveSafetyBranch)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.AccountTree, contentDescription = null, tint = c.latao, modifier = Modifier.size(14.dp))
                        Text(tr(lang, "Salvar Ramo", "Save Branch"), style = MaterialTheme.typography.labelSmall, color = c.tinta, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (state.paintModeActive) accent else c.rebaixo,
                border = BorderStroke(1.dp, if (state.paintModeActive) c.lataoFilete else c.linha),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onTogglePaintCamera)
                    .testTag("toggle_paint_camera")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        if (state.paintModeActive) Icons.Rounded.Brush else Icons.Rounded.PanTool,
                        contentDescription = null,
                        tint = if (state.paintModeActive) c.acaoTexto else c.tintaSecundaria,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        if (state.paintModeActive) tr(lang, "Pincel", "Paint") else tr(lang, "Câmera", "Pan"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (state.paintModeActive) c.acaoTexto else c.tintaSecundaria
                    )
                }
            }

            IconButton(onClick = onClearTool, modifier = Modifier.testTag("clear_tool_button")) {
                Icon(Icons.Rounded.Close, contentDescription = tr(lang, "Fechar ferramenta", "Clear tool"), tint = c.tintaSecundaria)
            }
        }
    }
}

/**
 * Engraved Atlas Cartográfico Bottom Dock (Portrait).
 */
@Composable
fun BottomPillDock(
    activeTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MilTheme.colors
    val lang = LocalAppLanguage.current

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = c.vidroHud,
        border = BorderStroke(1.2.dp, c.lataoFilete),
        shadowElevation = 7.dp,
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
            DockPillItem(Icons.Rounded.AccountBalance, tr(lang, "Conselho", "Council"), activeTab == DockTab.GOVERNMENT, c.ouro, c.ouroSuave, "dock_government") { onSelectTab(DockTab.GOVERNMENT) }
            DockPillItem(Icons.Rounded.HistoryEdu, tr(lang, "Crônica", "Chronicle"), activeTab == DockTab.CHRONICLE, c.latao, c.ouroSuave, "dock_chronicle") { onSelectTab(DockTab.CHRONICLE) }
        }
    }
}

/**
 * Slim engraved Atlas Vertical Rail in Landscape mode.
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
        shape = RoundedCornerShape(16.dp),
        color = c.vidroHud,
        border = BorderStroke(1.2.dp, c.lataoFilete),
        shadowElevation = 7.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = 8.dp)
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
            RailPillItem(Icons.Rounded.AccountBalance, tr(lang, "Cons.", "Coun."), activeTab == DockTab.GOVERNMENT, c.ouro, c.ouroSuave, "dock_government") { onSelectTab(DockTab.GOVERNMENT) }
            RailPillItem(Icons.Rounded.HistoryEdu, tr(lang, "Crôn.", "Log"), activeTab == DockTab.CHRONICLE, c.latao, c.ouroSuave, "dock_chronicle") { onSelectTab(DockTab.CHRONICLE) }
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) softBg else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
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
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) softBg else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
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
