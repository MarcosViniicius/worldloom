package com.milmargens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milmargens.sim.GameMode
import com.milmargens.ui.components.*
import com.milmargens.ui.gl.DioramaGlView
import com.milmargens.ui.theme.AppLanguage
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilMargensTheme
import com.milmargens.ui.theme.tr
import com.milmargens.viewmodel.AppScreen
import com.milmargens.viewmodel.DockTab
import com.milmargens.viewmodel.GameViewModel
import com.milmargens.viewmodel.InspectionKind
import com.milmargens.viewmodel.MilMargensUiState

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val lang = if (state.prefs.languagePt) AppLanguage.PT_BR else AppLanguage.EN

            CompositionLocalProvider(LocalAppLanguage provides lang) {
                MilMargensTheme(
                    darkTheme = state.prefs.darkTheme,
                    textScale = state.prefs.textScale,
                    colorblindProfile = state.prefs.colorblindProfile,
                    highContrast = state.prefs.highContrast
                ) {
                    MilMargensApp(state = state, viewModel = viewModel)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.resumeForLifecycle()
    }

    override fun onPause() {
        super.onPause()
        viewModel.pauseForLifecycle()
    }
}

@Composable
private fun MilMargensApp(state: MilMargensUiState, viewModel: GameViewModel) {
    val lang = LocalAppLanguage.current

    // Predictable Back stack: clears tools/sheets, toggles Contemplation HUD, or opens integrated Pause Menu
    BackHandler(enabled = state.screen == AppScreen.GAME_WORLD) {
        when {
            state.showPauseMenu -> viewModel.closePauseMenu()
            state.immersiveHudHidden -> viewModel.toggleImmersiveHud()
            state.orderingResidentId != null -> viewModel.clearActiveTool()
            state.inspection != null -> viewModel.dismissInspection()
            state.selectedResidentId != null -> viewModel.selectResident(null)
            state.selectedPower != null || state.selectedBuildType != null -> viewModel.clearActiveTool()
            state.activeDockTab != DockTab.MAP -> viewModel.selectDockTab(DockTab.MAP)
            else -> viewModel.openPauseMenu()
        }
    }

    val isHome = state.screen == AppScreen.HOME_HUB
    val animDuration = if (state.prefs.reduceMotion) 0 else 520
    val homeBlend by animateFloatAsState(
        targetValue = if (isHome) 1f else 0f,
        animationSpec = tween(durationMillis = animDuration, easing = FastOutSlowInEasing),
        label = "atlas_home_blend"
    )
    // Pure zero-lag cameraZoom during gameplay; smooth cinematic blend only when entering/leaving Home!
    val renderedZoom = state.cameraZoom + (state.homeZoom - state.cameraZoom) * homeBlend
    val activeBrushRadius = when {
        isHome -> null
        state.selectedPower != null -> state.powerBrushRadius
        state.selectedBuildType != null -> 0
        else -> null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // LAYER 0 (ALWAYS ALIVE): Single OpenGL ES 3.0 3D Living Planet shared seamlessly by Home & Gameplay
        DioramaGlView(
            world = state.world,
            boats = state.boats,
            vfxEvents = state.vfxEvents,
            lens = if (isHome) com.milmargens.sim.DataLens.NORMAL else state.activeLens,
            lightMode = state.prefs.lightMode,
            quality = state.prefs.graphicsQuality,
            reduceMotion = state.prefs.reduceMotion,
            cameraCenterX = if (isHome) state.world.plazaX.toFloat() else state.cameraCenterX,
            cameraCenterY = if (isHome) state.world.plazaY.toFloat() else state.cameraCenterY,
            cameraZoom = renderedZoom,
            targetCameraZoom = if (isHome) state.homeZoom else state.cameraZoom,
            cameraYawDeg = state.cameraYawDeg,
            selectedResidentId = state.selectedResidentId,
            orderingResidentId = state.orderingResidentId,
            activeBrushRadius = activeBrushRadius,
            isPaintMode = state.paintModeActive,
            selectedBuildType = state.selectedBuildType,
            isHomeShowcase = isHome,
            isDarkTheme = state.prefs.darkTheme,
            isColorblindMode = state.prefs.colorblindProfile != "STANDARD",
            cameraSensitivity = state.prefs.cameraSensitivity,
            invertCameraPan = state.prefs.invertCameraPan,
            tapOnlyPaint = state.prefs.tapOnlyPaint,
            onHomeSpin = viewModel::spinHomeOrbit,
            onHomeZoom = viewModel::setHomeZoom,
            onOrbit = viewModel::spinHomeOrbit,
            onCameraChange = viewModel::setCamera,
            onCityInspect = { viewModel.openInspection(InspectionKind.CITY, it) },
            onTileInteract = viewModel::onTileTappedOrPainted
        )

        // LAYER 1: Floating Atlas Home Overlay directly over the live rotating 3D planet
        AnimatedVisibility(
            visible = isHome,
            enter = fadeIn(tween(if (state.prefs.reduceMotion) 0 else 280)),
            exit = fadeOut(tween(if (state.prefs.reduceMotion) 0 else 240))
        ) {
            HomeHubScreen(
                state = state,
                onContinueWorld = viewModel::openCurrentWorld,
                onOpenGenerator = { viewModel.setShowGenerator(true) },
                onOpenStories = { viewModel.setShowStories(true) },
                onOpenSavedWorlds = { viewModel.setShowSavedWorlds(true) },
                onOpenCodex = { viewModel.setShowCodex(true) },
                onToggleTheme = viewModel::toggleDarkTheme,
                onToggleLanguage = viewModel::toggleLanguage,
                onOpenSettings = { viewModel.setShowSettings(true) }
            )
        }

        // LAYER 2: Compact Diegetic Gameplay HUD, Drawers & Resident Inspector
        AnimatedVisibility(
            visible = !isHome,
            enter = fadeIn(tween(if (state.prefs.reduceMotion) 0 else 280)),
            exit = fadeOut(tween(if (state.prefs.reduceMotion) 0 else 220))
        ) {
            GameWorldHudLayer(state = state, viewModel = viewModel)
        }

        // LAYER 3: Integrated Atlas Pause Menu over paused 3D world
        AnimatedVisibility(
            visible = !isHome && state.showPauseMenu,
            enter = fadeIn(tween(if (state.prefs.reduceMotion) 0 else 180)),
            exit = fadeOut(tween(if (state.prefs.reduceMotion) 0 else 150))
        ) {
            PauseOverlay(
                world = state.world,
                onResume = viewModel::closePauseMenu,
                onSaveBranch = { viewModel.createTimelineBranch("Pausa D${state.world.day}") },
                onOpenSavedWorlds = { viewModel.setShowSavedWorlds(true) },
                onOpenSettings = { viewModel.setShowSettings(true) },
                onReturnToGlobe = viewModel::returnToHub
            )
        }
    }

    // LAYER 4: Shared Atlas Modal Dialogs & Wax Seal Confirmations
    state.pendingCatastrophePower?.let { power ->
        ConfirmSealDialog(
            title = tr(lang, "Invocar ${power.namePt}?", "Unleash ${power.nameEn}?"),
            message = tr(
                lang,
                "Este poder catastrófico altera permanentemente o relevo, as obras e a vida dos moradores nesta linha do tempo.",
                "This catastrophic power permanently reshapes terrain, structures, and lives on this timeline."
            ),
            confirmLabel = tr(lang, "Armar Poder", "Arm Power"),
            isDestructive = true,
            secondaryActionLabel = tr(lang, "Salvar Ramificação antes de armar", "Save Safety Branch First"),
            onSecondaryAction = { viewModel.confirmCatastrophePower(saveSafetyBranch = true) },
            onConfirm = { viewModel.confirmCatastrophePower(saveSafetyBranch = false) },
            onDismiss = viewModel::dismissCatastropheConfirm
        )
    }

    if (state.showGeneratorSheet) {
        WorldGeneratorDialog(
            onDismiss = { viewModel.setShowGenerator(false) },
            onCreateWorld = { worldName, cityName, mode, params, startType, family ->
                viewModel.startNewWorld(worldName, cityName, mode, params, startType, family)
            }
        )
    }
    if (state.showStoriesSheet) {
        StoriesPickerDialog(
            onSelectStory = { viewModel.startStory(it) },
            onDismiss = { viewModel.setShowStories(false) }
        )
    }
    if (state.showCodexSheet) {
        CodexDialog(
            unlockedIds = state.unlockedCodex,
            onDismiss = { viewModel.setShowCodex(false) }
        )
    }
    if (state.showSavedWorldsSheet) {
        SavedWorldsDialog(
            worlds = state.savedWorlds,
            onLoad = { viewModel.loadSavedWorld(it) },
            onDelete = { viewModel.deleteSavedWorld(it) },
            onDismiss = { viewModel.setShowSavedWorlds(false) }
        )
    }
    if (state.showSettingsDialog) {
        SettingsDialog(
            prefs = state.prefs,
            exportedJson = state.exportedJsonPreview,
            onUpdatePrefs = { viewModel.updatePrefs(it) },
            onExportJson = viewModel::exportWorldJsonBackup,
            onImportJson = { viewModel.importWorldJsonBackup(it) },
            onDismiss = { viewModel.setShowSettings(false) }
        )
    }
    if (state.showAudienceDialog) {
        state.world.activeAudience?.let { aud ->
            AudienceDialog(
                audience = aud,
                onResolve = { viewModel.resolveAudience(it) },
                onDismiss = { viewModel.setShowAudience(false) }
            )
        }
    }
    if (state.showFirstFloodDialog) {
        FirstFloodDialog(
            onDecide = { viewModel.decideFirstFlood(it) },
            onInspectGarden = { viewModel.focusCell(44, 48, 2.4f) },
            onDismiss = { viewModel.setShowFirstFlood(false) }
        )
    }
    if (state.showGoalDialog) {
        GoalTipDialog(
            goal = state.world.currentGuidedGoal(),
            onGoToTab = { tab ->
                when (tab) {
                    "powers" -> viewModel.selectDockTab(DockTab.POWERS)
                    "build" -> viewModel.selectDockTab(DockTab.BUILD)
                    "gov" -> viewModel.selectDockTab(DockTab.GOVERNMENT)
                    "chronicle" -> viewModel.selectDockTab(DockTab.CHRONICLE)
                    else -> viewModel.selectDockTab(DockTab.MAP)
                }
            },
            onDismiss = { viewModel.setShowGoal(false) }
        )
    }
    if (state.showDynastyTreeDialog) {
        DynastyTreeDialog(
            world = state.world,
            onSelectResident = { viewModel.selectResident(it) },
            onDismiss = { viewModel.setShowDynastyTree(false) }
        )
    }
    if (state.showBranchComparatorDialog) {
        BranchComparatorDialog(
            branches = state.branches,
            onLoadBranch = { viewModel.loadSavedWorld(it) },
            onDismiss = { viewModel.setShowBranchComparator(false) }
        )
    }
    if (state.showFamilyCreatorDialog) {
        FamilyCreatorDialog(
            onCreateFamily = { familyName, members -> viewModel.createCustomFamily(familyName, members) },
            onDismiss = { viewModel.setShowFamilyCreator(false) }
        )
    }
    if (state.screen == AppScreen.GAME_WORLD && !state.showPauseMenu) {
        val inspection = state.inspection
        val selected = state.selectedResidentId?.let(state.world::residentWithId)
        if (inspection != null) {
            LivingMapDialog(state, inspection, viewModel::dismissInspection, viewModel::manageCity, viewModel::observeCities,
                viewModel::followVessel, viewModel::selectResident)
        } else if (selected != null && state.world.mode != GameMode.STORY && state.editingResidentId == null &&
            state.orderingResidentId == null && !state.immersiveHudHidden) {
            LivingResidentDialog(
                state.world, selected, state.followingResidentId == selected.id,
                onClose = { viewModel.selectResident(null) },
                onFollow = { viewModel.followResident(selected.id) },
                onFamily = { viewModel.openInspection(InspectionKind.FAMILY, it) },
                onAction = { viewModel.performResidentAction(selected.id, it) },
                onOrder = { viewModel.startDirectOrderForResident(selected.id) },
                onEdit = { viewModel.setEditingResident(selected.id) }
            )
        }
    }
    state.editingResidentId?.let { rid ->
        state.world.residents.find { it.id == rid }?.let { res ->
            ResidentCustomizeDialog(
                resident = res,
                onSave = { name, title, outfitHex -> viewModel.customizeResident(rid, name, title, outfitHex) },
                onDismiss = { viewModel.setEditingResident(null) }
            )
        }
    }
}

@Composable
private fun GameWorldHudLayer(state: MilMargensUiState, viewModel: GameViewModel) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val portraitSheetMaxH = (maxHeight * 0.42f).coerceIn(235.dp, 310.dp)

        // Top HUD + Wax Seal Alerts
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopHudPillBar(
                state = state,
                isLandscape = isLandscape,
                onMenuClick = viewModel::openPauseMenu,
                onSettingsClick = { viewModel.setShowSettings(true) },
                onTogglePause = viewModel::togglePause,
                onStepDay = viewModel::stepOneDay,
                onSelectSpeed = viewModel::setSpeed,
                onSelectScale = viewModel::setCameraScale,
                onStepZoom = viewModel::stepCameraZoom,
                onSelectLens = viewModel::setDataLens,
                onCycleLight = viewModel::cycleLightMode,
                onRotateCamera = viewModel::rotateCamera90,
                onFocusLia = {
                    val fav = sequenceOf(
                        state.world.livingResidents().asSequence(),
                        state.world.neighbors.asSequence().flatMap { it.residents.asSequence().filter { r -> r.isAlive } },
                        state.world.nomads.asSequence().flatMap { it.residents.asSequence().filter { r -> r.isAlive } }
                    ).flatten().firstOrNull { it.favorited }
                    if (fav != null) viewModel.selectResident(fav.id)
                },
                onOpenGoal = { viewModel.setShowGoal(true) },
                onToggleImmersive = viewModel::toggleImmersiveHud
            )
            FloatingAlertsStack(
                state = state,
                onOpenAudience = { viewModel.setShowAudience(true) },
                onOpenFirstFlood = { viewModel.setShowFirstFlood(true) },
                onDismissToast = viewModel::dismissToast
            )
        }

        if (state.immersiveHudHidden) return@BoxWithConstraints

        val sheetContent: @Composable (Modifier) -> Unit = { mod ->
            when (state.activeDockTab) {
                DockTab.POWERS -> PowersSheet(
                    worldMode = state.world.mode,
                    selectedPower = state.selectedPower,
                    radius = state.powerBrushRadius,
                    onSelectPower = viewModel::selectPower,
                    onSelectRadius = viewModel::setPowerRadius,
                    onSwitchSandboxCopy = viewModel::switchToSandboxCopy,
                    onClose = { viewModel.selectDockTab(DockTab.MAP) },
                    modifier = mod
                )
                DockTab.BUILD -> BuildSheet(
                    world = state.world,
                    selectedBuild = state.selectedBuildType,
                    onSelectBuild = viewModel::selectBuildType,
                    onClose = { viewModel.selectDockTab(DockTab.MAP) },
                    modifier = mod
                )
                DockTab.GOVERNMENT -> GovernmentSheet(
                    world = state.world,
                    onCraftTaxChange = viewModel::updateCraftTax,
                    onMarketTariffChange = viewModel::updateMarketTariff,
                    onPropertyTaxChange = viewModel::updatePropertyTax,
                    onExemptVocation = viewModel::setExemptVocation,
                    onBudgetChange = viewModel::updateBudget,
                    onRegimeChange = viewModel::setRegime,
                    onLawChange = viewModel::setMunicipalLaw,
                    onConstitutionChange = viewModel::updateConstitution,
                    onHoldFestival = viewModel::holdFestival,
                    onDiplomacyAction = viewModel::diplomacyAction,
                    onManageCity = viewModel::manageCity,
                    onObserveOnly = viewModel::observeCities,
                    onFoundNeighbor = viewModel::foundNeighborColony,
                    onClose = { viewModel.selectDockTab(DockTab.MAP) },
                    modifier = mod
                )
                DockTab.CHRONICLE -> ChronicleSheet(
                    world = state.world,
                    onJumpToCell = { x, y -> viewModel.focusCell(x, y) },
                    onSelectResident = { viewModel.selectResident(it) },
                    onCreateBranch = { viewModel.createTimelineBranch() },
                    onOpenComparator = viewModel::recordCurrentWorldForComparator,
                    onOpenDynastyTree = { viewModel.setShowDynastyTree(true) },
                    onOpenFamilyCreator = { viewModel.setShowFamilyCreator(true) },
                    onClose = { viewModel.selectDockTab(DockTab.MAP) },
                    modifier = mod
                )
                DockTab.MAP -> {}
            }
        }

        if (isLandscape) {
            val mirrored = state.prefs.leftHandedLandscape
            LandscapeNavRail(
                activeTab = state.activeDockTab,
                onSelectTab = viewModel::selectDockTab,
                modifier = Modifier
                    .align(if (mirrored) Alignment.TopEnd else Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(top = 58.dp, start = if (mirrored) 0.dp else 8.dp, end = if (mirrored) 8.dp else 0.dp)
            )

            if (state.activeDockTab != DockTab.MAP) {
                Box(
                    modifier = Modifier
                        .align(if (mirrored) Alignment.BottomStart else Alignment.BottomEnd)
                        .widthIn(min = 280.dp, max = 340.dp)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(
                            top = 56.dp,
                            start = if (mirrored) 8.dp else 0.dp,
                            end = if (mirrored) 0.dp else 8.dp,
                            bottom = 6.dp
                        )
                ) {
                    sheetContent(Modifier.fillMaxHeight())
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(
                        start = if (mirrored) (if (state.activeDockTab != DockTab.MAP) 352.dp else 10.dp) else 76.dp,
                        end = if (mirrored) 76.dp else (if (state.activeDockTab != DockTab.MAP) 352.dp else 10.dp),
                        bottom = 6.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.selectedResidentId?.takeIf { state.world.mode == GameMode.STORY }?.let { id ->
                    state.world.residents.find { it.id == id }?.let { res ->
                        ResidentInspectorCard(
                            resident = res,
                            household = state.world.households.find { it.id == res.householdId },
                            isFollowing = state.followingResidentId == res.id,
                            onFollow = { viewModel.followResident(res.id) },
                            onAction = { viewModel.performResidentAction(res.id, it) },
                            onDirectOrder = { viewModel.startDirectOrderForResident(res.id) },
                            onEditResident = { viewModel.setEditingResident(res.id) },
                            onOpenDynastyTree = { viewModel.setShowDynastyTree(true) },
                            onClose = { viewModel.selectResident(null) }
                        )
                    }
                }
                ActiveToolBanner(
                    state = state,
                    onTogglePaintCamera = viewModel::togglePaintMode,
                    onSelectRadius = viewModel::setPowerRadius,
                    onReopenDrawer = {
                        viewModel.selectDockTab(if (state.selectedPower != null) DockTab.POWERS else DockTab.BUILD)
                    },
                    onSaveSafetyBranch = { viewModel.createTimelineBranch("Marco Seguro D${state.world.day}") },
                    onClearTool = viewModel::clearActiveTool
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.selectedResidentId?.takeIf { state.world.mode == GameMode.STORY }?.let { id ->
                    if (state.activeDockTab == DockTab.MAP) {
                        state.world.residents.find { it.id == id }?.let { res ->
                            ResidentInspectorCard(
                                resident = res,
                                household = state.world.households.find { it.id == res.householdId },
                                isFollowing = state.followingResidentId == res.id,
                                onFollow = { viewModel.followResident(res.id) },
                                onAction = { viewModel.performResidentAction(res.id, it) },
                                onDirectOrder = { viewModel.startDirectOrderForResident(res.id) },
                                onEditResident = { viewModel.setEditingResident(res.id) },
                                onOpenDynastyTree = { viewModel.setShowDynastyTree(true) },
                                onClose = { viewModel.selectResident(null) }
                            )
                        }
                    }
                }
                ActiveToolBanner(
                    state = state,
                    onTogglePaintCamera = viewModel::togglePaintMode,
                    onSelectRadius = viewModel::setPowerRadius,
                    onReopenDrawer = {
                        viewModel.selectDockTab(if (state.selectedPower != null) DockTab.POWERS else DockTab.BUILD)
                    },
                    onSaveSafetyBranch = { viewModel.createTimelineBranch("Marco Seguro D${state.world.day}") },
                    onClearTool = viewModel::clearActiveTool
                )
                AnimatedVisibility(
                    visible = state.activeDockTab != DockTab.MAP,
                    enter = fadeIn() + slideInVertically { it / 3 },
                    exit = fadeOut() + slideOutVertically { it / 3 }
                ) {
                    Box(modifier = Modifier.padding(horizontal = 8.dp)) {
                        sheetContent(Modifier.height(portraitSheetMaxH))
                    }
                }
                BottomPillDock(
                    activeTab = state.activeDockTab,
                    onSelectTab = viewModel::selectDockTab
                )
            }
        }
    }
}
