package com.milmargens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.milmargens.ui.components.*
import com.milmargens.ui.gl.DioramaGlView
import com.milmargens.ui.theme.AppLanguage
import com.milmargens.ui.theme.LocalAppLanguage
import com.milmargens.ui.theme.MilMargensTheme
import com.milmargens.viewmodel.AppScreen
import com.milmargens.viewmodel.DockTab
import com.milmargens.viewmodel.GameViewModel
import com.milmargens.viewmodel.MilMargensUiState

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val lang = if (state.prefs.languagePt) AppLanguage.PT_BR else AppLanguage.EN

            CompositionLocalProvider(LocalAppLanguage provides lang) {
                MilMargensTheme(
                    darkTheme = state.prefs.darkTheme,
                    textScale = state.prefs.textScale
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
    // Predictable Android Back stack per docs/08-interface.md
    BackHandler(enabled = state.screen == AppScreen.GAME_WORLD) {
        when {
            state.orderingResidentId != null -> viewModel.clearActiveTool()
            state.selectedResidentId != null -> viewModel.selectResident(null)
            state.selectedPower != null || state.selectedBuildType != null -> viewModel.clearActiveTool()
            state.activeDockTab != DockTab.MAP -> viewModel.selectDockTab(DockTab.MAP)
            else -> viewModel.returnToHub()
        }
    }

    when (state.screen) {
        AppScreen.HOME_HUB -> HomeHubScreen(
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

        AppScreen.GAME_WORLD -> GameWorldScreen(state = state, viewModel = viewModel)
    }

    // Shared Modal Dialogs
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
private fun GameWorldScreen(state: MilMargensUiState, viewModel: GameViewModel) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isLandscape = maxWidth > maxHeight
        val portraitSheetMaxH = (maxHeight * 0.39f).coerceIn(220.dp, 285.dp)
        val activeBrushRadius = when {
            state.selectedPower != null -> state.powerBrushRadius
            state.selectedBuildType != null -> 0
            else -> null
        }

        // Full-bleed Real OpenGL ES 3.0 3D Living Planet & Dynamic Lighting Engine
        DioramaGlView(
            world = state.world,
            boats = state.boats,
            vfxEvents = state.vfxEvents,
            lens = state.activeLens,
            lightMode = state.prefs.lightMode,
            quality = state.prefs.graphicsQuality,
            reduceMotion = state.prefs.reduceMotion,
            cameraCenterX = state.cameraCenterX,
            cameraCenterY = state.cameraCenterY,
            cameraZoom = state.cameraZoom,
            cameraYawDeg = state.cameraYawDeg,
            selectedResidentId = state.selectedResidentId,
            orderingResidentId = state.orderingResidentId,
            activeBrushRadius = activeBrushRadius,
            isPaintMode = state.paintModeActive,
            selectedBuildType = state.selectedBuildType,
            onCameraChange = viewModel::setCamera,
            onTileInteract = viewModel::onTileTappedOrPainted
        )

        // Top HUD Pill Bar + Non-intrusive Slim Notification Strip
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopHudPillBar(
                state = state,
                isLandscape = isLandscape,
                onMenuClick = viewModel::returnToHub,
                onSettingsClick = { viewModel.setShowSettings(true) },
                onTogglePause = viewModel::togglePause,
                onStepDay = viewModel::stepOneDay,
                onCycleSpeed = {
                    val next = when (state.world.speedMultiplier) { 1 -> 2; 2 -> 4; else -> 1 }
                    viewModel.setSpeed(next)
                },
                onSelectScale = viewModel::setCameraScale,
                onSelectLens = viewModel::setDataLens,
                onCycleLight = viewModel::cycleLightMode,
                onRotateCamera = viewModel::rotateCamera90,
                onFocusLia = {
                    val fav = state.world.livingResidents().firstOrNull { it.favorited }
                    if (fav != null) viewModel.selectResident(fav.id)
                },
                onOpenGoal = { viewModel.setShowGoal(true) }
            )
            FloatingAlertsStack(
                state = state,
                onOpenAudience = { viewModel.setShowAudience(true) },
                onOpenFirstFlood = { viewModel.setShowFirstFlood(true) },
                onDismissToast = viewModel::dismissToast
            )
        }

        // Drawer / Side Sheet content builder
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
            // LANDSCAPE: Vertical navigation rail + optional opposite-side drawer (mirrors cleanly for Left-Handed mode!)
            LandscapeNavRail(
                activeTab = state.activeDockTab,
                onSelectTab = viewModel::selectDockTab,
                modifier = Modifier
                    .align(if (mirrored) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(end = if (mirrored) 8.dp else 0.dp)
            )

            if (state.activeDockTab != DockTab.MAP) {
                Box(
                    modifier = Modifier
                        .align(if (mirrored) Alignment.BottomStart else Alignment.BottomEnd)
                        .widthIn(min = 270.dp, max = 330.dp)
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
                        start = if (mirrored) (if (state.activeDockTab != DockTab.MAP) 342.dp else 10.dp) else 76.dp,
                        end = if (mirrored) 76.dp else (if (state.activeDockTab != DockTab.MAP) 342.dp else 10.dp),
                        bottom = 6.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.selectedResidentId?.let { id ->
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
            // PORTRAIT: Slim Bottom Stack leaving top 60–85% clear
            Column(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.selectedResidentId?.let { id ->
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
                if (state.activeDockTab != DockTab.MAP) {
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
