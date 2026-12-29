package com.milmargens.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.milmargens.audio.SoundScape
import com.milmargens.sim.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppScreen {
    HOME_HUB,
    GAME_WORLD
}

enum class DockTab {
    MAP,
    POWERS,
    BUILD,
    GOVERNMENT,
    CHRONICLE
}

data class BannerToast(
    val id: Long,
    val pt: String,
    val en: String
)

data class MilMargensUiState(
    val screen: AppScreen = AppScreen.HOME_HUB,
    val prefs: AppPreferences = AppPreferences(),
    val world: WorldSnapshot = WorldFactory.createDefaultSandbox(),
    val savedWorlds: List<SavedWorldSummary> = emptyList(),
    val branches: List<BranchComparisonSummary> = emptyList(),
    val unlockedCodex: Set<String> = emptySet(),
    val activeDockTab: DockTab = DockTab.MAP,
    val activeLens: DataLens = DataLens.NORMAL,
    val selectedPower: PowerTool? = null,
    val powerBrushRadius: Int = 3,
    val paintModeActive: Boolean = true,
    val selectedBuildType: StructureType? = null,
    val selectedResidentId: Int? = null,
    val followingResidentId: Int? = null,
    val cameraCenterX: Float = WORLD_SIZE / 2f,
    val cameraCenterY: Float = WORLD_SIZE / 2f,
    val cameraZoom: Float = 1.25f,
    val vfxEvents: List<VfxEvent> = emptyList(),
    val boats: List<BoatEntity> = emptyList(),
    val toast: BannerToast? = null,
    val showGeneratorSheet: Boolean = false,
    val showStoriesSheet: Boolean = false,
    val showCodexSheet: Boolean = false,
    val showSavedWorldsSheet: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val showAudienceDialog: Boolean = false,
    val showFirstFloodDialog: Boolean = false,
    val showGoalDialog: Boolean = false,
    val showDynastyTreeDialog: Boolean = false,
    val showBranchComparatorDialog: Boolean = false,
    val exportedJsonPreview: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WorldStorage(application)
    val soundScape = SoundScape(application)

    private val _uiState = MutableStateFlow(MilMargensUiState())
    val uiState: StateFlow<MilMargensUiState> = _uiState.asStateFlow()
    private var toastAutoDismissJob: kotlinx.coroutines.Job? = null

    init {
        val prefs = storage.loadPrefs()
        soundScape.audioEnabled = prefs.audioEnabled
        soundScape.hapticsEnabled = prefs.hapticsEnabled
        val saved = storage.listSavedWorlds()
        val codex = storage.loadCodex()
        val branches = storage.loadBranches()
        val initialWorld = saved.firstOrNull()?.let { storage.loadWorld(it.worldId) }
            ?: WorldFactory.createDefaultSandbox()

        _uiState.value = MilMargensUiState(
            screen = AppScreen.HOME_HUB,
            prefs = prefs,
            world = initialWorld,
            savedWorlds = saved,
            branches = branches,
            unlockedCodex = codex,
            cameraCenterX = initialWorld.plazaX.toFloat(),
            cameraCenterY = initialWorld.plazaY.toFloat(),
            cameraZoom = 1.25f,
            boats = spawnInitialBoats(initialWorld)
        )

        startSimulationLoop()
    }

    private fun startSimulationLoop() {
        viewModelScope.launch {
            var tickCounter = 0
            while (isActive) {
                val state = _uiState.value
                val baseDelay = when (state.world.speedMultiplier) {
                    4 -> 130L
                    2 -> 260L
                    else -> 500L
                }
                delay(baseDelay)

                // Prune expired VFX & animate boats gently even when paused in Hub
                val now = System.currentTimeMillis()
                if (state.screen == AppScreen.GAME_WORLD && !state.world.paused) {
                    val result = WorldSimulation.advanceTurn(state.world, now)
                    applySimulationResult(result, now)
                    tickCounter++
                    if (tickCounter % 16 == 0) {
                        storage.saveWorld(_uiState.value.world)
                    }
                } else {
                    _uiState.update { st ->
                        val activeVfx = st.vfxEvents.filter { now - it.createdAtMs < it.durationMs }
                        st.copy(vfxEvents = activeVfx, boats = stepBoats(st.world, st.boats))
                    }
                }
            }
        }
    }

    private fun applySimulationResult(result: SimulationStepResult, now: Long) {
        val prevCodex = _uiState.value.unlockedCodex
        val mergedCodex = if (result.unlockedCodexIds.isNotEmpty()) {
            val next = prevCodex + result.unlockedCodexIds
            if (next.size > prevCodex.size) storage.saveCodex(next)
            next
        } else prevCodex

        soundScape.playCue(result.soundCue)

        val newToast = if (result.bannerPt != null && result.bannerEn != null) {
            BannerToast(now, result.bannerPt, result.bannerEn)
        } else null

        _uiState.update { st ->
            val followTarget = st.followingResidentId?.let { id -> result.snapshot.residents.find { it.id == id && it.isAlive } }
            val nextVfx = (st.vfxEvents.filter { now - it.createdAtMs < it.durationMs } + result.vfx).takeLast(14)

            st.copy(
                world = result.snapshot,
                unlockedCodex = mergedCodex,
                vfxEvents = nextVfx,
                boats = stepBoats(result.snapshot, st.boats),
                toast = newToast ?: st.toast,
                cameraCenterX = followTarget?.worldX ?: st.cameraCenterX,
                cameraCenterY = followTarget?.worldY ?: st.cameraCenterY
            )
        }
        if (newToast != null) scheduleToastDismiss(newToast.id)
    }

    private fun scheduleToastDismiss(toastId: Long) {
        toastAutoDismissJob?.cancel()
        toastAutoDismissJob = viewModelScope.launch {
            delay(2200L)
            _uiState.update { if (it.toast?.id == toastId) it.copy(toast = null) else it }
        }
    }

    private fun showBriefToast(pt: String, en: String) {
        val now = System.currentTimeMillis()
        val t = BannerToast(now, pt, en)
        _uiState.update { it.copy(toast = t) }
        scheduleToastDismiss(now)
    }

    fun openCurrentWorld() {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_WORLD,
                world = it.world.copy(paused = false),
                cameraCenterX = it.world.plazaX.toFloat(),
                cameraCenterY = it.world.plazaY.toFloat(),
                cameraZoom = 1.25f,
                activeDockTab = DockTab.MAP
            )
        }
    }

    fun returnToHub() {
        val w = _uiState.value.world
        storage.saveWorld(w)
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME_HUB,
                world = w.copy(paused = true),
                savedWorlds = storage.listSavedWorlds(),
                activeDockTab = DockTab.MAP,
                selectedPower = null,
                selectedBuildType = null,
                selectedResidentId = null,
                followingResidentId = null
            )
        }
    }

    fun pauseForLifecycle() {
        val state = _uiState.value
        if (state.screen == AppScreen.GAME_WORLD) {
            val pausedWorld = state.world.copy(paused = true)
            storage.saveWorld(pausedWorld)
            _uiState.update { it.copy(world = pausedWorld, savedWorlds = storage.listSavedWorlds()) }
        }
    }

    fun startNewWorld(
        worldName: String,
        cityName: String,
        mode: GameMode,
        params: TerrainGenParams,
        startType: WorldStartType,
        family: CustomFamilyDraft?
    ) {
        val world = WorldFactory.createNewWorld(worldName, cityName, mode, params, startType, family)
        storage.saveWorld(world)
        soundScape.playCue("era")
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_WORLD,
                world = world,
                savedWorlds = storage.listSavedWorlds(),
                boats = spawnInitialBoats(world),
                cameraCenterX = world.plazaX.toFloat(),
                cameraCenterY = world.plazaY.toFloat(),
                cameraZoom = 1.25f,
                activeDockTab = DockTab.MAP,
                selectedPower = null,
                selectedBuildType = null,
                selectedResidentId = null,
                followingResidentId = null,
                showGeneratorSheet = false,
                toast = null
            )
        }
        showBriefToast(
            "${world.cityName} · ${world.geoFormat.titlePt}",
            "${world.cityName} · ${world.geoFormat.titleEn}"
        )
    }

    fun startStory(storyId: String) {
        val world = WorldFactory.createStory(storyId)
        storage.saveWorld(world)
        soundScape.playCue("era")
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_WORLD,
                world = world,
                savedWorlds = storage.listSavedWorlds(),
                boats = spawnInitialBoats(world),
                cameraCenterX = world.plazaX.toFloat(),
                cameraCenterY = world.plazaY.toFloat(),
                cameraZoom = 1.25f,
                activeDockTab = DockTab.MAP,
                selectedPower = null,
                selectedBuildType = null,
                selectedResidentId = null,
                followingResidentId = null,
                showStoriesSheet = false
            )
        }
    }

    fun loadSavedWorld(worldId: String) {
        val loaded = storage.loadWorld(worldId) ?: return
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                screen = AppScreen.GAME_WORLD,
                world = loaded,
                boats = spawnInitialBoats(loaded),
                cameraCenterX = loaded.plazaX.toFloat(),
                cameraCenterY = loaded.plazaY.toFloat(),
                cameraZoom = 1.25f,
                showSavedWorldsSheet = false
            )
        }
    }

    fun deleteSavedWorld(worldId: String) {
        storage.deleteWorld(worldId)
        _uiState.update { it.copy(savedWorlds = storage.listSavedWorlds()) }
    }

    fun createTimelineBranch(customLabel: String? = null) {
        val current = _uiState.value.world
        val now = System.currentTimeMillis()
        // Save current world summary & create paused clone
        val parentSummary = current.toBranchSummary(current.worldName, current.day, now)
        storage.saveBranchSummary(parentSummary)
        storage.saveWorld(current)

        val branchId = "br-${UUID.randomUUID().toString().take(6)}"
        val branchName = customLabel?.ifBlank { null } ?: "${current.worldName} · Futuro D${current.day}"
        val branched = current.copy(
            worldId = branchId,
            parentWorldId = current.parentWorldId ?: current.worldId,
            worldName = branchName,
            paused = true,
            chronicle = (listOf(
                ChronicleEntry(
                    current.nextEntityId, current.day, current.season, current.era, "world",
                    "Linha do tempo ramificada a partir de ${current.worldName} no Dia ${current.day}!",
                    "Timeline branched from ${current.worldName} on Day ${current.day}!",
                    current.plazaX, current.plazaY
                )
            ) + current.chronicle).take(40),
            nextEntityId = current.nextEntityId + 1
        )
        storage.saveWorld(branched)
        val branchSummary = branched.toBranchSummary(branchName, current.day, now + 1)
        storage.saveBranchSummary(branchSummary)
        val nextCodex = _uiState.value.unlockedCodex + "react_branch"
        storage.saveCodex(nextCodex)
        soundScape.playCue("era")

        _uiState.update {
            it.copy(
                world = branched,
                savedWorlds = storage.listSavedWorlds(),
                branches = storage.loadBranches(),
                unlockedCodex = nextCodex
            )
        }
        showBriefToast("Outro Futuro: $branchName", "Branched: $branchName")
    }

    fun recordCurrentWorldForComparator() {
        val w = _uiState.value.world
        storage.saveBranchSummary(w.toBranchSummary(w.worldName, w.day, System.currentTimeMillis()))
        _uiState.update { it.copy(branches = storage.loadBranches(), showBranchComparatorDialog = true) }
    }

    // Time controls
    fun togglePause() {
        soundScape.playCue("click")
        _uiState.update { it.copy(world = it.world.copy(paused = !it.world.paused)) }
    }

    fun setSpeed(mult: Int) {
        soundScape.playCue("click")
        _uiState.update { it.copy(world = it.world.copy(speedMultiplier = mult.coerceIn(1, 4), paused = false)) }
    }

    fun stepOneDay() {
        val now = System.currentTimeMillis()
        var w = _uiState.value.world.copy(paused = true)
        var lastRes = SimulationStepResult(w)
        repeat(4) {
            lastRes = WorldSimulation.advanceTurn(w, now)
            w = lastRes.snapshot
        }
        applySimulationResult(lastRes.copy(snapshot = w.copy(paused = true)), now)
    }

    // F01 Flood Decision
    fun decideFirstFlood(decision: String) {
        val res = WorldSimulation.decideFirstFlood(_uiState.value.world, decision)
        applySimulationResult(res, System.currentTimeMillis())
        _uiState.update { it.copy(showFirstFloodDialog = false) }
    }

    // Dock, Camera, Tools & Lenses
    fun selectDockTab(tab: DockTab) {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                activeDockTab = if (it.activeDockTab == tab && tab != DockTab.MAP) DockTab.MAP else tab,
                selectedPower = if (tab != DockTab.POWERS) null else it.selectedPower,
                selectedBuildType = if (tab != DockTab.BUILD) null else it.selectedBuildType
            )
        }
    }

    fun setDataLens(lens: DataLens) {
        soundScape.playCue("click")
        _uiState.update { it.copy(activeLens = lens) }
    }

    fun selectPower(tool: PowerTool?) {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                selectedPower = tool,
                selectedBuildType = null,
                paintModeActive = tool != null,
                // Auto-minimize drawer when picking a tool so 90% of the 3D world is immediately paintable!
                activeDockTab = if (tool != null) DockTab.MAP else it.activeDockTab
            )
        }
    }

    fun setPowerRadius(r: Int) {
        soundScape.hapticSliderStep()
        _uiState.update { it.copy(powerBrushRadius = r.coerceIn(1, 9)) }
    }

    fun togglePaintMode() {
        soundScape.playCue("click")
        _uiState.update { it.copy(paintModeActive = !it.paintModeActive) }
    }

    fun selectBuildType(type: StructureType?) {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                selectedBuildType = type,
                selectedPower = null,
                paintModeActive = type != null,
                activeDockTab = if (type != null) DockTab.MAP else it.activeDockTab
            )
        }
    }

    fun clearActiveTool() {
        _uiState.update { it.copy(selectedPower = null, selectedBuildType = null, paintModeActive = false) }
    }

    fun setCamera(cx: Float, cy: Float, zoom: Float) {
        _uiState.update {
            it.copy(
                cameraCenterX = cx.coerceIn(0f, WORLD_SIZE.toFloat()),
                cameraCenterY = cy.coerceIn(0f, WORLD_SIZE.toFloat()),
                cameraZoom = zoom.coerceIn(0.45f, 4.2f),
                followingResidentId = null
            )
        }
    }

    fun setCameraScale(scale: CameraScale) {
        soundScape.playCue("click")
        _uiState.update { it.copy(cameraZoom = scale.zoom) }
    }

    fun focusCell(x: Int, y: Int, zoom: Float = 2.1f) {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                cameraCenterX = x.toFloat().coerceIn(0f, WORLD_SIZE.toFloat()),
                cameraCenterY = y.toFloat().coerceIn(0f, WORLD_SIZE.toFloat()),
                cameraZoom = zoom,
                activeDockTab = DockTab.MAP
            )
        }
    }

    fun onTileTappedOrPainted(gx: Int, gy: Int, isDrag: Boolean) {
        val st = _uiState.value
        val now = System.currentTimeMillis()
        if (st.selectedPower != null && st.paintModeActive) {
            val power = st.selectedPower
            // In Journey mode, block divine sandbox-only powers with friendly hint
            if (st.world.mode == GameMode.JOURNEY && power.isDivineSandboxOnly) {
                showBriefToast(
                    "Jornada: use Modo Livre para poderes divinos",
                    "Journey: use Sandbox for divine powers"
                )
                return
            }
            val res = WorldSimulation.applyPower(st.world, power, gx, gy, st.powerBrushRadius, now)
            applySimulationResult(res, now)
            return
        }

        if (st.selectedBuildType != null && st.paintModeActive && !isDrag) {
            val res = WorldSimulation.placeStructure(st.world, st.selectedBuildType, gx, gy, now)
            applySimulationResult(res, now)
            return
        }

        if (!isDrag) {
            // Inspect nearest living resident within 2.5 cells
            val nearest = st.world.livingResidents()
                .minByOrNull { r -> (r.worldX - gx) * (r.worldX - gx) + (r.worldY - gy) * (r.worldY - gy) }
            val distSq = nearest?.let { (it.worldX - gx) * (it.worldX - gx) + (it.worldY - gy) * (it.worldY - gy) } ?: 999f
            if (nearest != null && distSq <= 6.25f) {
                soundScape.playCue("click")
                _uiState.update { it.copy(selectedResidentId = nearest.id, activeDockTab = DockTab.MAP) }
            } else {
                // Tapping a neighbor kingdom opens Diplomacy or shows its live status!
                val tappedKingdom = st.world.neighbors.minByOrNull { n -> (n.x - gx) * (n.x - gx) + (n.y - gy) * (n.y - gy) }
                val kDistSq = tappedKingdom?.let { (it.x - gx) * (it.x - gx) + (it.y - gy) * (it.y - gy) } ?: 999
                if (tappedKingdom != null && kDistSq <= 25) {
                    soundScape.playCue("click")
                    val statusPt = if (tappedKingdom.hasDispute) "Em disputa" else if (tappedKingdom.isAllied) "Aliado" else "Relação ${tappedKingdom.relation}"
                    val statusEn = if (tappedKingdom.hasDispute) "At war" else if (tappedKingdom.isAllied) "Allied" else "Relation ${tappedKingdom.relation}"
                    _uiState.update { it.copy(selectedResidentId = null) }
                    showBriefToast(
                        "${tappedKingdom.name} · Era ${tappedKingdom.era} · $statusPt",
                        "${tappedKingdom.name} · Era ${tappedKingdom.era} · $statusEn"
                    )
                } else {
                    _uiState.update { it.copy(selectedResidentId = null) }
                }
            }
        }
    }

    fun selectResident(residentId: Int?) {
        soundScape.playCue("click")
        val target = residentId?.let { id -> _uiState.value.world.residents.find { it.id == id } }
        _uiState.update {
            it.copy(
                selectedResidentId = residentId,
                cameraCenterX = target?.worldX ?: it.cameraCenterX,
                cameraCenterY = target?.worldY ?: it.cameraCenterY
            )
        }
    }

    fun followResident(residentId: Int) {
        soundScape.playCue("click")
        val target = _uiState.value.world.residents.find { it.id == residentId } ?: return
        _uiState.update {
            it.copy(
                followingResidentId = if (it.followingResidentId == residentId) null else residentId,
                cameraCenterX = target.worldX,
                cameraCenterY = target.worldY,
                cameraZoom = CameraScale.PERSON.zoom
            )
        }
    }

    fun performResidentAction(residentId: Int, action: String) {
        val res = WorldSimulation.performResidentAction(_uiState.value.world, residentId, action, System.currentTimeMillis())
        applySimulationResult(res, System.currentTimeMillis())
    }

    // Taxes, Budget, Laws, Regime, Festivals, Diplomacy
    fun updateCraftTax(rate: Int) {
        val snapped = (rate / 5) * 5
        if (snapped != _uiState.value.world.craftTaxRate) soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(craftTaxRate = snapped.coerceIn(0, 40), taxAdjustedOnce = true)) }
    }

    fun updateMarketTariff(rate: Int) {
        val snapped = (rate / 5) * 5
        if (snapped != _uiState.value.world.marketTariffRate) soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(marketTariffRate = snapped.coerceIn(0, 30), taxAdjustedOnce = true)) }
    }

    fun updatePropertyTax(coins: Int) {
        soundScape.hapticSliderStep()
        val next = coins.coerceIn(0, 5)
        _uiState.update { it.copy(world = it.world.copy(propertyTax = next, taxAdjustedOnce = true)) }
    }

    fun setExemptVocation(vocation: Vocation?) {
        soundScape.playCue("click")
        _uiState.update { it.copy(world = it.world.copy(exemptVocation = vocation)) }
    }

    fun updateBudget(budget: BudgetAllocation) {
        soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(budget = budget)) }
    }

    fun setRegime(regime: GovernmentRegime) {
        soundScape.playCue("click")
        _uiState.update { it.copy(world = it.world.copy(regime = regime)) }
    }

    fun setMunicipalLaw(law: MunicipalLaw, optionIndex: Int) {
        soundScape.playCue("click")
        _uiState.update { st ->
            st.copy(world = st.world.copy(laws = st.world.laws + (law.name to optionIndex)))
        }
    }

    fun updateConstitution(constitution: WorldConstitution) {
        soundScape.playCue("click")
        _uiState.update { st ->
            val updatedNeighbors = if (constitution.permanentPeace) {
                st.world.neighbors.map { it.copy(hasDispute = false) }
            } else st.world.neighbors
            st.copy(world = st.world.copy(constitution = constitution, neighbors = updatedNeighbors))
        }
    }

    fun holdFestival(kind: String) {
        val now = System.currentTimeMillis()
        val res = WorldSimulation.holdFestival(_uiState.value.world, kind, now)
        applySimulationResult(res, now)
    }

    fun resolveAudience(optionId: String) {
        val now = System.currentTimeMillis()
        val res = WorldSimulation.resolveAudience(_uiState.value.world, optionId, now)
        applySimulationResult(res, now)
        _uiState.update { it.copy(showAudienceDialog = false) }
    }

    fun diplomacyAction(cityId: Int, action: String) {
        val now = System.currentTimeMillis()
        val res = WorldSimulation.performDiplomacyAction(_uiState.value.world, cityId, action, now)
        applySimulationResult(res, now)
    }

    fun foundNeighborColony() {
        val now = System.currentTimeMillis()
        val res = WorldSimulation.foundNeighborColony(_uiState.value.world, now)
        applySimulationResult(res, now)
    }

    fun switchToSandboxCopy() {
        val cur = _uiState.value.world
        val copy = cur.copy(
            worldId = "sb-${UUID.randomUUID().toString().take(6)}",
            mode = GameMode.FREE_SANDBOX,
            worldName = "${cur.worldName} (Livre)"
        )
        storage.saveWorld(copy)
        soundScape.playCue("era")
        _uiState.update {
            it.copy(
                world = copy,
                savedWorlds = storage.listSavedWorlds()
            )
        }
        showBriefToast("Modo Livre aberto!", "Free Sandbox opened!")
    }

    // Preferences & Modals
    fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        val next = transform(_uiState.value.prefs)
        storage.savePrefs(next)
        soundScape.audioEnabled = next.audioEnabled
        soundScape.hapticsEnabled = next.hapticsEnabled
        _uiState.update { it.copy(prefs = next) }
    }

    fun toggleDarkTheme() = updatePrefs { it.copy(darkTheme = !it.darkTheme) }
    fun toggleLanguage() = updatePrefs { it.copy(languagePt = !it.languagePt) }
    fun cycleLightMode() {
        val all = LightMode.entries
        val next = all[(all.indexOf(_uiState.value.prefs.lightMode) + 1) % all.size]
        updatePrefs { it.copy(lightMode = next) }
        showBriefToast("Luz: ${next.namePt}", "Lighting: ${next.nameEn}")
    }

    fun setShowGenerator(show: Boolean) = _uiState.update { it.copy(showGeneratorSheet = show) }
    fun setShowStories(show: Boolean) = _uiState.update { it.copy(showStoriesSheet = show) }
    fun setShowCodex(show: Boolean) = _uiState.update { it.copy(showCodexSheet = show) }
    fun setShowSavedWorlds(show: Boolean) = _uiState.update { it.copy(showSavedWorldsSheet = show, savedWorlds = storage.listSavedWorlds()) }
    fun setShowSettings(show: Boolean) = _uiState.update { it.copy(showSettingsDialog = show, exportedJsonPreview = null) }
    fun setShowAudience(show: Boolean) = _uiState.update { it.copy(showAudienceDialog = show) }
    fun setShowFirstFlood(show: Boolean) = _uiState.update { it.copy(showFirstFloodDialog = show) }
    fun setShowGoal(show: Boolean) = _uiState.update { it.copy(showGoalDialog = show) }
    fun setShowDynastyTree(show: Boolean) = _uiState.update { it.copy(showDynastyTreeDialog = show) }
    fun setShowBranchComparator(show: Boolean) = _uiState.update { it.copy(showBranchComparatorDialog = show) }
    fun dismissToast() = _uiState.update { it.copy(toast = null) }

    fun exportWorldJsonBackup() {
        val json = storage.exportWorldJson(_uiState.value.world)
        _uiState.update { it.copy(exportedJsonPreview = json) }
    }

    fun importWorldJsonBackup(raw: String): Boolean {
        val imported = storage.importWorldJson(raw) ?: return false
        storage.saveWorld(imported)
        _uiState.update {
            it.copy(
                world = imported,
                screen = AppScreen.GAME_WORLD,
                savedWorlds = storage.listSavedWorlds(),
                showSettingsDialog = false
            )
        }
        showBriefToast("Backup importado!", "Backup imported!")
        return true
    }

    private fun WorldSnapshot.toBranchSummary(label: String, createdDay: Int, savedAtMs: Long) =
        BranchComparisonSummary(
            id = worldId,
            label = label,
            parentWorldId = parentWorldId ?: worldId,
            createdDay = createdDay,
            currentDay = day,
            era = era,
            population = livingResidents().size,
            treasury = treasury,
            craftTaxRate = craftTaxRate,
            trust = trust,
            sobradoCount = households.count { it.houseLevel >= 3 },
            monumentCount = structures.count { it.type.isMonument && it.isComplete },
            avgMood = avgMood(),
            savedAtMs = savedAtMs
        )

    private fun spawnInitialBoats(w: WorldSnapshot): List<BoatEntity> {
        val boats = mutableListOf<BoatEntity>()
        var id = 1
        for (y in 8 until WORLD_SIZE - 8 step 9) {
            for (x in 8 until WORLD_SIZE - 8 step 13) {
                if (w.elevation[w.idx(x, y)] <= 1 && boats.size < 10) {
                    boats += BoatEntity(
                        id = id++,
                        x = x.toFloat(),
                        y = y.toFloat(),
                        dx = if (id % 2 == 0) 0.18f else -0.18f,
                        dy = if (id % 3 == 0) 0.08f else -0.06f,
                        isTradeBarge = id % 3 == 0
                    )
                }
            }
        }
        return boats
    }

    private fun stepBoats(w: WorldSnapshot, boats: List<BoatEntity>): List<BoatEntity> {
        return boats.map { b ->
            val nx = b.x + b.dx
            val ny = b.y + b.dy
            val gx = nx.toInt()
            val gy = ny.toInt()
            if (w.inBounds(gx, gy) && w.elevation[w.idx(gx, gy)] <= 1) {
                b.copy(x = nx, y = ny)
            } else {
                b.copy(dx = -b.dx, dy = -b.dy)
            }
        }
    }
}
