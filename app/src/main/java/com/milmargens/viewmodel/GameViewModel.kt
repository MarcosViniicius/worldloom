package com.milmargens.viewmodel

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.milmargens.audio.SoundScape
import com.milmargens.sim.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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

enum class InspectionKind { CITY, FAUNA, FAMILY, CARAVAN, BOAT, VOLCANO }

data class MapInspection(val kind: InspectionKind, val id: Int)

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
    val followingVessel: MapInspection? = null,
    val inspection: MapInspection? = null,
    val orderingResidentId: Int? = null,
    val editingResidentId: Int? = null,
    val cameraCenterX: Float = world.gridSize / 2f,
    val cameraCenterY: Float = world.gridSize / 2f,
    val cameraZoom: Float = 1.25f,
    val homeZoom: Float = 0.62f,
    val cameraYawDeg: Float = 45f,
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
    val showFamilyCreatorDialog: Boolean = false,
    val showPauseMenu: Boolean = false,
    val immersiveHudHidden: Boolean = false,
    val pendingCatastrophePower: PowerTool? = null,
    val exportedJsonPreview: String? = null
)

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = WorldStorage(application)
    @OptIn(ExperimentalCoroutinesApi::class)
    private val saveDispatcher = Dispatchers.IO.limitedParallelism(1)
    val soundScape = SoundScape(application)

    private val _uiState = MutableStateFlow(MilMargensUiState())
    val uiState: StateFlow<MilMargensUiState> = _uiState.asStateFlow()
    private var toastAutoDismissJob: kotlinx.coroutines.Job? = null
    private var worldGeneration: kotlinx.coroutines.Job? = null

    init {
        val prefs = storage.loadPrefs()
        soundScape.audioEnabled = prefs.audioEnabled
        soundScape.hapticsEnabled = prefs.hapticsEnabled
        soundScape.musicVolume = prefs.musicVolume
        soundScape.ambienceVolume = prefs.ambienceVolume
        soundScape.sfxVolume = prefs.sfxVolume
        val saved = storage.listSavedWorlds()
        val codex = storage.loadCodex()
        val branches = storage.loadBranches()
        val initialWorld = saved.firstOrNull()?.let { storage.loadWorld(it.worldId) }
            ?: _uiState.value.world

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

        startVisualAnimationLoop()
    }

    private fun startVisualAnimationLoop() {
        viewModelScope.launch {
            var animFrame = 0
            var checkpointsSinceSave = 0
            var lastRealtime = SystemClock.elapsedRealtime()
            var pendingSolarMillis = 0L
            var activeWorldId: String? = null
            var cachedRoadWorldId = ""
            var cachedRoadStructCount = -1
            var cachedRoadSet: HashSet<Int> = HashSet()

            while (isActive) {
                // ~7 Hz UI state update drastically reduces Jetpack Compose recompositions while keeping movement smooth!
                delay(140L)
                animFrame++
                val elapsed = SystemClock.elapsedRealtime() - lastRealtime
                lastRealtime += elapsed
                val initial = _uiState.value
                if (initial.screen != AppScreen.GAME_WORLD || initial.world.worldId != activeWorldId || initial.world.paused) {
                    pendingSolarMillis = 0
                    activeWorldId = if (initial.screen == AppScreen.GAME_WORLD) initial.world.worldId else null
                } else {
                    pendingSolarMillis += elapsed * initial.world.speedMultiplier.coerceIn(1, 16)
                }
                if (initial.screen != AppScreen.GAME_WORLD) continue

                val now = System.currentTimeMillis()
                if (pendingSolarMillis > 0) {
                    val boundary = SolarClock.nextMilestone(initial.world)
                    if (initial.world.solarMillis + pendingSolarMillis < boundary) {
                        val clock = initial.world.solarMillis + pendingSolarMillis.toInt()
                        pendingSolarMillis = 0
                        _uiState.update { it.copy(world = it.world.copy(solarMillis = clock)) }
                    } else {
                        val result = withContext(Dispatchers.Default) {
                            SolarClock.advance(initial.world, pendingSolarMillis, now)
                        }
                        val current = _uiState.value
                        if (current.world !== initial.world || current.screen != AppScreen.GAME_WORLD) continue
                        pendingSolarMillis = 0
                        applySimulationResult(result, now)
                        if ((result.snapshot.turnPhase != initial.world.turnPhase || result.snapshot.day != initial.world.day) &&
                            ++checkpointsSinceSave % 4 == 0) {
                            viewModelScope.launch(saveDispatcher) { storage.saveWorld(result.snapshot) }
                        }
                    }
                }
                val state = _uiState.value
                val activeVfx = state.vfxEvents.filter { now - it.createdAtMs < it.durationMs }

                if (state.world.paused) {
                    if (activeVfx.size != state.vfxEvents.size) {
                        _uiState.update { it.copy(vfxEvents = activeVfx) }
                    }
                    continue
                }

                val speed = state.world.speedMultiplier.coerceIn(1, 16)
                val baseStep = 0.11f * speed

                if (state.world.worldId != cachedRoadWorldId || state.world.structures.size != cachedRoadStructCount) {
                    cachedRoadWorldId = state.world.worldId
                    cachedRoadStructCount = state.world.structures.size
                    cachedRoadSet = state.world.structures
                        .asSequence()
                        .filter { it.type == StructureType.ROAD || it.type == StructureType.BRIDGE || it.type == StructureType.MONUMENT_BRIDGE }
                        .map { it.y * state.world.gridSize + it.x }
                        .toHashSet()
                }

                var anyMoved = false
                val walkedResidents = if (state.world.mode != GameMode.STORY) state.world.residents else state.world.residents.map { r ->
                    if (!r.isAlive) r else {
                        val dx = r.targetX - r.worldX
                        val dy = r.targetY - r.worldY
                        val distSq = dx * dx + dy * dy
                        if (distSq <= 0.0025f) {
                            if (r.activityCode != "sleep" && (animFrame + r.id * 7) % 24 == 0) {
                                anyMoved = true
                                val angle = ((animFrame * 0.65f + r.id * 1.9f) % 6.283f)
                                val nx = (r.targetX + kotlin.math.cos(angle) * 0.95f).coerceIn(2f, state.world.gridSize - 3f)
                                val ny = (r.targetY + kotlin.math.sin(angle) * 0.95f).coerceIn(2f, state.world.gridSize - 3f)
                                if (state.world.elevation[ny.toInt() * state.world.gridSize + nx.toInt()] >= 2) {
                                    r.copy(targetX = nx, targetY = ny)
                                } else r
                            } else r
                        } else {
                            anyMoved = true
                            val dist = kotlin.math.sqrt(distSq)
                            val gx = r.worldX.toInt().coerceIn(0, state.world.gridSize - 1)
                            val gy = r.worldY.toInt().coerceIn(0, state.world.gridSize - 1)
                            val onRoad = cachedRoadSet.contains(gy * state.world.gridSize + gx)
                            val step = baseStep * (if (onRoad) 1.50f else 1.0f)
                            if (dist <= step) {
                                r.copy(worldX = r.targetX, worldY = r.targetY)
                            } else {
                                r.copy(
                                    worldX = r.worldX + (dx / dist) * step,
                                    worldY = r.worldY + (dy / dist) * step
                                )
                            }
                        }
                    }
                }

                val nextBoats = stepBoats(state.world, state.boats, 0.65f * speed)
                val baseWorld = if (anyMoved) state.world.copy(residents = walkedResidents) else state.world
                val steppedWorld = if (baseWorld.mode == GameMode.STORY) {
                    SocietyAndRivalsEngine.stepSquadsAndConvoysRealtime(baseWorld, 0.14f, speed)
                } else baseWorld
                val followTarget = state.followingResidentId?.let { id ->
                    steppedWorld.residentWithId(id)?.takeIf { it.isAlive }
                }
                val followPoint = state.followingVessel?.let { vessel ->
                    when (vessel.kind) {
                        InspectionKind.CARAVAN -> steppedWorld.caravans.find { it.id == vessel.id }?.mapPosition(steppedWorld.gridSize)
                        InspectionKind.BOAT -> nextBoats.find { it.id == vessel.id }?.let { it.x to it.y }
                        else -> null
                    }
                }

                // Update adaptive audio environment every ~0.56s
                if (animFrame % 4 == 0) {
                    val dusk = when (state.prefs.lightMode) {
                        LightMode.MORNING_SUN -> 0f
                        LightMode.LANTERN_DUSK -> 0.85f
                        LightMode.AUTO_CYCLE -> SolarClock.darkness(steppedWorld.timeOfDay)
                    }
                    soundScape.updateEnvironment(
                        zoom = state.cameraZoom,
                        dusk = dusk,
                        season = steppedWorld.season,
                        isWar = steppedWorld.neighbors.any { it.hasDispute },
                        isFestival = steppedWorld.festivalDaysLeft > 0,
                        hasRain = steppedWorld.weather.kind in wetWeather || activeVfx.any { it.kind == "rain" || it.kind == "flood" }
                    )
                }

                _uiState.update { st ->
                    st.copy(
                        world = steppedWorld,
                        boats = nextBoats,
                        vfxEvents = activeVfx,
                        cameraCenterX = followCoordinate(st.cameraCenterX, followTarget?.worldX ?: followPoint?.first, st.prefs.reduceMotion),
                        cameraCenterY = followCoordinate(st.cameraCenterY, followTarget?.worldY ?: followPoint?.second, st.prefs.reduceMotion),
                        followingVessel = st.followingVessel.takeIf { followPoint != null }
                    )
                }
            }
        }
    }

    private fun followCoordinate(current: Float, target: Float?, reduceMotion: Boolean): Float =
        if (target == null) current else if (reduceMotion) target else current + (target - current) * 0.36f

    private fun applySimulationResult(result: SimulationStepResult, now: Long) {
        val prevCodex = _uiState.value.unlockedCodex
        val mergedCodex = if (result.unlockedCodexIds.isNotEmpty()) {
            val next = prevCodex + result.unlockedCodexIds
            if (next.size > prevCodex.size) viewModelScope.launch(saveDispatcher) { storage.saveCodex(next) }
            next
        } else prevCodex

        soundScape.playCue(result.soundCue)

        val newToast = if (result.bannerPt != null && result.bannerEn != null) {
            BannerToast(now, result.bannerPt, result.bannerEn)
        } else null

        _uiState.update { st ->
            val nextVfx = (st.vfxEvents.filter { now - it.createdAtMs < it.durationMs } + result.vfx).takeLast(14)

            st.copy(
                world = result.snapshot,
                unlockedCodex = mergedCodex,
                vfxEvents = nextVfx,
                toast = newToast ?: st.toast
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
                activeDockTab = DockTab.MAP,
                showPauseMenu = false,
                immersiveHudHidden = false
            )
        }
    }

    private var wasPausedBeforeMenu = false

    fun openPauseMenu() {
        soundScape.playCue("click")
        val w = _uiState.value.world
        wasPausedBeforeMenu = w.paused
        viewModelScope.launch(saveDispatcher) { storage.saveWorld(w) }
        _uiState.update {
            it.copy(
                showPauseMenu = true,
                world = w.copy(paused = true),
                activeDockTab = DockTab.MAP,
                immersiveHudHidden = false
            )
        }
    }

    fun closePauseMenu() {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(
                showPauseMenu = false,
                world = it.world.copy(paused = wasPausedBeforeMenu)
            )
        }
    }

    fun toggleImmersiveHud() {
        soundScape.playCue("click")
        _uiState.update {
            val hide = !it.immersiveHudHidden
            it.copy(
                immersiveHudHidden = hide,
                activeDockTab = if (hide) DockTab.MAP else it.activeDockTab,
                selectedResidentId = if (hide) null else it.selectedResidentId
            )
        }
    }

    fun spinHomeOrbit(deltaYawDeg: Float) {
        _uiState.update {
            it.copy(cameraYawDeg = (it.cameraYawDeg + deltaYawDeg + 360f) % 360f)
        }
    }

    fun setHomeZoom(zoom: Float) {
        _uiState.update {
            it.copy(homeZoom = zoom.coerceIn(0.30f, 1.85f))
        }
    }

    fun returnToHub() {
        val w = _uiState.value.world
        viewModelScope.launch(saveDispatcher) { storage.saveWorld(w) }
        _uiState.update {
            it.copy(
                screen = AppScreen.HOME_HUB,
                world = w.copy(paused = true),
                savedWorlds = storage.listSavedWorlds(),
                activeDockTab = DockTab.MAP,
                selectedPower = null,
                selectedBuildType = null,
                selectedResidentId = null,
                followingResidentId = null,
                followingVessel = null,
                inspection = null,
                showPauseMenu = false,
                immersiveHudHidden = false
            )
        }
    }

    fun pauseForLifecycle() {
        soundScape.pauseEngine()
        val state = _uiState.value
        if (state.screen == AppScreen.GAME_WORLD) {
            val pausedWorld = state.world.copy(paused = true)
            _uiState.update { it.copy(world = pausedWorld) }
            viewModelScope.launch {
                val worlds = withContext(saveDispatcher) {
                    storage.saveWorld(pausedWorld)
                    storage.listSavedWorlds()
                }
                _uiState.update { it.copy(savedWorlds = worlds) }
            }
        }
    }

    fun resumeForLifecycle() {
        soundScape.resumeEngine()
    }

    override fun onCleared() {
        super.onCleared()
        soundScape.release()
    }

    fun startNewWorld(
        worldName: String,
        cityName: String,
        mode: GameMode,
        params: TerrainGenParams,
        startType: WorldStartType,
        family: CustomFamilyDraft?
    ) {
        if (worldGeneration?.isActive == true) return
        worldGeneration = viewModelScope.launch {
            val world = withContext(Dispatchers.Default) {
                WorldFactory.createNewWorld(worldName, cityName, mode, params, startType, family)
            }
            if (!_uiState.value.showGeneratorSheet) return@launch
            val worlds = withContext(saveDispatcher) {
                storage.saveWorld(world)
                storage.listSavedWorlds()
            }
            soundScape.playCue("era")
            _uiState.update {
                it.copy(
                    screen = AppScreen.GAME_WORLD,
                    world = world,
                    savedWorlds = worlds,
                    boats = spawnInitialBoats(world),
                    cameraCenterX = if (world.isSpontaneous) world.gridSize / 2f else world.plazaX.toFloat(),
                    cameraCenterY = if (world.isSpontaneous) world.gridSize / 2f else world.plazaY.toFloat(),
                    cameraZoom = if (world.isSpontaneous) CameraScale.ATLAS.zoom else CameraScale.CITY.zoom,
                    activeDockTab = DockTab.MAP, selectedPower = null, selectedBuildType = null, selectedResidentId = null,
                    followingResidentId = null, followingVessel = null, inspection = null, showGeneratorSheet = false, toast = null
                )
            }
            showBriefToast(
                "${world.cityName} · ${world.geoFormat.titlePt}",
                "${world.cityName} · ${world.geoFormat.titleEn}"
            )
        }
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
                inspection = null,
                followingVessel = null,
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
            paused = current.paused,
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
                unlockedCodex = nextCodex,
                vfxEvents = it.vfxEvents + VfxEvent(current.nextEntityId, "festival", current.plazaX.toFloat(), current.plazaY.toFloat(), 5f, now)
            )
        }
        showBriefToast("Outro Futuro criado: $branchName", "Timeline branched: $branchName")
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
        _uiState.update { it.copy(world = it.world.copy(speedMultiplier = if (mult in SolarClock.speeds) mult else 1, paused = false)) }
    }

    private var dayJumpRequested = false
    private val wetWeather = setOf(WeatherKind.RAIN, WeatherKind.STORM)

    fun stepOneDay() {
        if (dayJumpRequested) return
        dayJumpRequested = true
        _uiState.update { it.copy(world = it.world.copy(paused = true)) }
        viewModelScope.launch {
            val before = _uiState.value.world
            try {
                val now = System.currentTimeMillis()
                val result = withContext(Dispatchers.Default) {
                    SolarClock.advance(before, SolarClock.MILLIS_PER_DAY.toLong(), now, manual = true)
                }
                if (_uiState.value.world === before && _uiState.value.screen == AppScreen.GAME_WORLD) {
                    applySimulationResult(result, now)
                    withContext(saveDispatcher) { storage.saveWorld(result.snapshot) }
                }
            } finally {
                dayJumpRequested = false
            }
        }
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
        val cur = _uiState.value
        var targetWorld = cur.world
        var governedCityToast: Pair<String, String>? = null
        if (targetWorld.isObserving && (tab == DockTab.BUILD || tab == DockTab.GOVERNMENT)) {
            val candidates = buildList {
                if (targetWorld.residents.isNotEmpty() || targetWorld.structures.any { it.ownerCityId == 0 }) {
                    add(Triple(0, targetWorld.plazaX, targetWorld.plazaY))
                }
                for (city in targetWorld.neighbors) {
                    add(Triple(city.id, city.x, city.y))
                }
            }
            val nearest = candidates.minByOrNull { (_, x, y) ->
                val dx = x - cur.cameraCenterX
                val dy = y - cur.cameraCenterY
                dx * dx + dy * dy
            }
            if (nearest != null) {
                targetWorld = CivilizationEngine.takeControl(targetWorld, nearest.first)
                governedCityToast = "Governando ${targetWorld.cityName}" to "Governing ${targetWorld.cityName}"
            }
        }
        _uiState.update {
            it.copy(
                world = targetWorld,
                activeDockTab = if (it.activeDockTab == tab && tab != DockTab.MAP) DockTab.MAP else tab,
                selectedPower = if (tab != DockTab.POWERS) null else it.selectedPower,
                selectedBuildType = if (tab != DockTab.BUILD) null else it.selectedBuildType
            )
        }
        if (governedCityToast != null) {
            showBriefToast(governedCityToast.first, governedCityToast.second)
        }
    }

    fun setDataLens(lens: DataLens) {
        soundScape.playCue("click")
        _uiState.update { it.copy(activeLens = lens) }
    }

    fun selectPower(tool: PowerTool?) {
        soundScape.playCue("click")
        if (tool != null && tool.isCatastrophe && _uiState.value.selectedPower != tool) {
            _uiState.update { it.copy(pendingCatastrophePower = tool) }
            return
        }
        activatePowerImmediate(tool)
    }

    fun confirmCatastrophePower(saveSafetyBranch: Boolean) {
        val tool = _uiState.value.pendingCatastrophePower ?: return
        if (saveSafetyBranch) {
            createTimelineBranch("Antes de ${tool.namePt} (D${_uiState.value.world.day})")
        }
        _uiState.update { it.copy(pendingCatastrophePower = null) }
        activatePowerImmediate(tool)
    }

    fun dismissCatastropheConfirm() {
        _uiState.update { it.copy(pendingCatastrophePower = null) }
    }

    private fun activatePowerImmediate(tool: PowerTool?) {
        _uiState.update {
            it.copy(
                selectedPower = tool,
                selectedBuildType = null,
                paintModeActive = tool != null,
                activeDockTab = if (tool != null) DockTab.MAP else it.activeDockTab
            )
        }
        if (tool != null) {
            showBriefToast("Toque no mapa: ${tool.namePt}", "Tap map: ${tool.nameEn}")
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
        val w = _uiState.value.world
        if (type != null && w.mode != GameMode.FREE_SANDBOX) {
            if (type.era > w.era) {
                showBriefToast(
                    "${type.namePt}: requer Era ${type.era} (atual Era ${w.era})",
                    "${type.nameEn}: needs Era ${type.era} (now Era ${w.era})"
                )
                return
            }
            val missing = buildList {
                if (w.wood < type.wood) add("${type.wood - w.wood}M")
                if (w.stone < type.stone) add("${type.stone - w.stone}P")
                if (w.metal < type.metal) add("${type.metal - w.metal}Fe")
                if (w.tools < type.tools) add("${type.tools - w.tools}F")
                if (w.treasury < type.coins) add("$${type.coins - w.treasury}")
            }
            if (missing.isNotEmpty()) {
                showBriefToast(
                    "${type.namePt} — falta ${missing.joinToString(" ")}",
                    "${type.nameEn} — need ${missing.joinToString(" ")}"
                )
                return
            }
        }
        _uiState.update {
            it.copy(
                selectedBuildType = type,
                selectedPower = null,
                paintModeActive = type != null,
                activeDockTab = if (type != null) DockTab.MAP else it.activeDockTab
            )
        }
        if (type != null) {
            showBriefToast("Toque no mapa para construir: ${type.namePt}", "Tap map to build: ${type.nameEn}")
        }
    }

    fun clearActiveTool() {
        _uiState.update {
            it.copy(
                selectedPower = null,
                selectedBuildType = null,
                orderingResidentId = null,
                paintModeActive = false
            )
        }
    }

    fun rotateCamera90() {
        soundScape.playCue("click")
        _uiState.update { it.copy(cameraYawDeg = (it.cameraYawDeg + 90f) % 360f) }
    }

    fun setCamera(cx: Float, cy: Float, zoom: Float) {
        _uiState.update {
            it.copy(
                cameraCenterX = cx.coerceIn(0f, it.world.gridSize.toFloat()),
                cameraCenterY = cy.coerceIn(0f, it.world.gridSize.toFloat()),
                cameraZoom = zoom.coerceIn(0.28f, 4.5f),
                followingResidentId = null,
                followingVessel = null
            )
        }
    }

    fun stepCameraZoom(factor: Float) {
        soundScape.playCue("click")
        _uiState.update {
            it.copy(cameraZoom = (it.cameraZoom * factor).coerceIn(0.28f, 4.5f))
        }
    }

    fun setCameraScale(scale: CameraScale) {
        soundScape.playCue("click")
        _uiState.update {
            if (scale != CameraScale.ATLAS) it.copy(cameraZoom = scale.zoom)
            else it.copy(cameraZoom = scale.zoom, cameraCenterX = it.world.gridSize / 2f,
                cameraCenterY = it.world.gridSize / 2f, followingResidentId = null, followingVessel = null)
        }
    }

    fun focusCell(x: Int, y: Int, zoom: Float = 2.1f) {
        soundScape.playCue("click")
        val now = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                cameraCenterX = x.toFloat().coerceIn(0f, it.world.gridSize.toFloat()),
                cameraCenterY = y.toFloat().coerceIn(0f, it.world.gridSize.toFloat()),
                cameraZoom = zoom,
                activeDockTab = DockTab.MAP,
                vfxEvents = (it.vfxEvents + VfxEvent(it.world.nextEntityId + 500, "inspire", x.toFloat(), y.toFloat(), 3.2f, now, 1600L)).takeLast(14)
            )
        }
    }

    fun onTileTappedOrPainted(gx: Int, gy: Int, isDrag: Boolean) {
        val st = _uiState.value
        val now = System.currentTimeMillis()
        if (st.orderingResidentId != null && !isDrag) {
            val res = SocietyAndRivalsEngine.assignDirectMapOrder(st.world, st.orderingResidentId, gx, gy, now)
            applySimulationResult(res, now)
            _uiState.update { it.copy(orderingResidentId = null) }
            return
        }
        if (st.selectedPower != null && st.paintModeActive) {
            val power = st.selectedPower
            val res = WorldSimulation.applyPower(st.world, power, gx, gy, st.powerBrushRadius, now)
            applySimulationResult(res, now)
            return
        }

        if (st.selectedBuildType != null && st.paintModeActive) {
            val dragPaintable = st.selectedBuildType == StructureType.ROAD ||
                st.selectedBuildType == StructureType.LEVEE ||
                st.selectedBuildType == StructureType.BRIDGE ||
                st.selectedBuildType == StructureType.GARDEN
            if (!isDrag || dragPaintable) {
                val baseWorld = if (st.world.isObserving && st.world.residents.isEmpty()) {
                    st.world.copy(isObserving = false, plazaX = gx, plazaY = gy)
                } else st.world
                val res = WorldSimulation.placeStructure(baseWorld, st.selectedBuildType, gx, gy, now)
                applySimulationResult(res, now)
            }
            return
        }

        if (!isDrag) {
            if (st.world.mode != GameMode.STORY && inspectLivingMap(st, gx, gy)) return
            // Inspect nearest living resident within 2.5 cells
            val nearest = st.world.livingResidents()
                .minByOrNull { r -> (r.worldX - gx) * (r.worldX - gx) + (r.worldY - gy) * (r.worldY - gy) }
            val distSq = nearest?.let { (it.worldX - gx) * (it.worldX - gx) + (it.worldY - gy) * (it.worldY - gy) } ?: 999f
            if (nearest != null && distSq <= 6.25f) {
                soundScape.playCue("click")
                _uiState.update { it.copy(selectedResidentId = nearest.id, activeDockTab = DockTab.MAP) }
            } else {
                val tappedStruct = st.world.structures.firstOrNull { kotlin.math.abs(it.x - gx) <= 1 && kotlin.math.abs(it.y - gy) <= 1 }
                val tappedKingdom = st.world.neighbors.minByOrNull { n -> (n.x - gx) * (n.x - gx) + (n.y - gy) * (n.y - gy) }
                val kDistSq = tappedKingdom?.let { (it.x - gx) * (it.x - gx) + (it.y - gy) * (it.y - gy) } ?: 999
                if (tappedStruct != null) {
                    soundScape.playCue("click")
                    val prog = if (tappedStruct.isComplete) "Nv.${tappedStruct.level}" else "${tappedStruct.buildProgress}/${tappedStruct.maxProgress}d"
                    _uiState.update { it.copy(selectedResidentId = null) }
                    showBriefToast(
                        "${tappedStruct.type.namePt} ($prog) · ${tappedStruct.builderName}",
                        "${tappedStruct.type.nameEn} ($prog) · ${tappedStruct.builderName}"
                    )
                } else if (tappedKingdom != null && kDistSq <= 25) {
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

    private fun inspectLivingMap(state: MilMargensUiState, x: Int, y: Int): Boolean {
        val world = state.world
        fun distance(px: Float, py: Float): Float = (px - x) * (px - x) + (py - y) * (py - y)
        if ((world.residents.isNotEmpty() || world.structures.any { it.ownerCityId == 0 && it.type == StructureType.PLAZA }) &&
            x == world.plazaX && y == world.plazaY) {
            openInspection(InspectionKind.CITY, 0)
            return true
        }
        val city = world.neighbors.minByOrNull { distance(it.x.toFloat(), it.y.toFloat()) }
        if (city != null && distance(city.x.toFloat(), city.y.toFloat()) <= 1f) {
            openInspection(InspectionKind.CITY, city.id)
            return true
        }
        val person = sequenceOf(world.residents.asSequence(),
            world.neighbors.asSequence().flatMap { it.residents.asSequence() },
            world.nomads.asSequence().flatMap { it.residents.asSequence() }).flatten()
            .filter { it.isAlive }.minByOrNull { distance(it.worldX, it.worldY) }
        if (person != null && distance(person.worldX, person.worldY) <= 2.25f) {
            selectResident(person.id)
            return true
        }
        val herd = world.faunaGroups.minByOrNull { distance(it.x, it.y) }
        if (herd != null && distance(herd.x, herd.y) <= 4f) {
            openInspection(InspectionKind.FAUNA, herd.id)
            return true
        }
        val caravan = world.caravans.mapNotNull { shipment -> shipment.mapPosition(world.gridSize)?.let { shipment to it } }
            .minByOrNull { (_, p) -> distance(p.first, p.second) }
        if (caravan != null && distance(caravan.second.first, caravan.second.second) <= 4f) {
            openInspection(InspectionKind.CARAVAN, caravan.first.id)
            return true
        }
        val boat = state.boats.minByOrNull { distance(it.x, it.y) }
        if (boat != null && distance(boat.x, boat.y) <= 4f) {
            openInspection(InspectionKind.BOAT, boat.id)
            return true
        }
        val volcanoIdx = world.volcanoSites.indices.minByOrNull { idx ->
            val v = world.volcanoSites[idx]
            distance(v.x.toFloat(), v.y.toFloat())
        }
        if (volcanoIdx != null) {
            val v = world.volcanoSites[volcanoIdx]
            if (distance(v.x.toFloat(), v.y.toFloat()) <= 6.25f) {
                openInspection(InspectionKind.VOLCANO, volcanoIdx)
                return true
            }
        }
        if (city != null && distance(city.x.toFloat(), city.y.toFloat()) <= 16f) {
            openInspection(InspectionKind.CITY, city.id)
            return true
        }
        return false
    }

    fun openInspection(kind: InspectionKind, id: Int) {
        soundScape.playCue("click")
        _uiState.update { it.copy(inspection = MapInspection(kind, id), selectedResidentId = null, activeDockTab = DockTab.MAP) }
    }

    fun dismissInspection() {
        _uiState.update { it.copy(inspection = null) }
    }

    fun manageCity(id: Int) {
        val world = CivilizationEngine.takeControl(_uiState.value.world, id)
        _uiState.update { it.copy(world = world, inspection = null, activeDockTab = DockTab.MAP,
            selectedResidentId = null, followingResidentId = null, followingVessel = null, selectedBuildType = null,
            cameraCenterX = world.plazaX.toFloat(), cameraCenterY = world.plazaY.toFloat()) }
        viewModelScope.launch(saveDispatcher) { storage.saveWorld(world) }
    }

    fun observeCities() {
        _uiState.update { it.copy(world = it.world.copy(isObserving = true), inspection = null, activeDockTab = DockTab.MAP,
            selectedBuildType = null) }
    }

    fun followVessel(inspection: MapInspection) {
        _uiState.update {
            val stopping = it.followingVessel == inspection
            it.copy(
                followingVessel = if (stopping) null else inspection,
                followingResidentId = null,
                inspection = null,
                cameraZoom = if (stopping) it.cameraZoom else CameraScale.STREET.zoom
            )
        }
    }

    fun selectResident(residentId: Int?) {
        soundScape.playCue("click")
        val target = residentId?.let(_uiState.value.world::residentWithId)
        _uiState.update {
            it.copy(
                selectedResidentId = residentId,
                inspection = null,
                activeDockTab = if (residentId != null) DockTab.MAP else it.activeDockTab,
                cameraCenterX = target?.worldX ?: it.cameraCenterX,
                cameraCenterY = target?.worldY ?: it.cameraCenterY
            )
        }
    }

    fun followResident(residentId: Int) {
        soundScape.playCue("click")
        val target = _uiState.value.world.residentWithId(residentId) ?: return
        _uiState.update {
            it.copy(
                followingResidentId = if (it.followingResidentId == residentId) null else residentId,
                followingVessel = null,
                selectedResidentId = if (it.world.mode == GameMode.STORY) it.selectedResidentId else null,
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

    fun startDirectOrderForResident(residentId: Int) {
        soundScape.playCue("click")
        val r = _uiState.value.world.residents.find { it.id == residentId } ?: return
        _uiState.update {
            it.copy(
                orderingResidentId = residentId,
                selectedPower = null,
                selectedBuildType = null,
                activeDockTab = DockTab.MAP
            )
        }
        showBriefToast("Toque no mapa para enviar ${r.name}!", "Tap the map to send ${r.name}!")
    }

    fun setEditingResident(residentId: Int?) {
        _uiState.update { it.copy(editingResidentId = residentId) }
    }

    fun customizeResident(residentId: Int, name: String, title: String, outfitHex: Long) {
        val res = SocietyAndRivalsEngine.customizeResident(_uiState.value.world, residentId, name, title, outfitHex)
        applySimulationResult(res, System.currentTimeMillis())
        _uiState.update { it.copy(editingResidentId = null) }
    }

    fun createCustomFamily(familyName: String, members: List<FamilyMemberInput>) {
        val now = System.currentTimeMillis()
        val res = SocietyAndRivalsEngine.createCustomFamily(_uiState.value.world, familyName, members, now)
        applySimulationResult(res, now)
        _uiState.update { it.copy(showFamilyCreatorDialog = false) }
    }

    // Taxes, Budget, Laws, Regime, Festivals, Diplomacy
    fun updateCraftTax(rate: Int) {
        val snapped = (((rate + 2) / 5) * 5).coerceIn(0, 40)
        if (snapped != _uiState.value.world.craftTaxRate) soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(craftTaxRate = snapped, taxAdjustedOnce = true)) }
    }

    fun updateMarketTariff(rate: Int) {
        val snapped = (((rate + 2) / 5) * 5).coerceIn(0, 30)
        if (snapped != _uiState.value.world.marketTariffRate) soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(marketTariffRate = snapped, taxAdjustedOnce = true)) }
    }

    fun updatePropertyTax(coins: Int) {
        soundScape.hapticSliderStep()
        val next = coins.coerceIn(0, 5)
        _uiState.update { it.copy(world = it.world.copy(propertyTax = next, taxAdjustedOnce = true)) }
        showBriefToast("Tributo de Sobrados: $$next", "Estate tax: $$next")
    }

    fun setExemptVocation(vocation: Vocation?) {
        soundScape.playCue("click")
        _uiState.update { it.copy(world = it.world.copy(exemptVocation = vocation)) }
        showBriefToast(
            if (vocation == null) "Nenhuma isenção fiscal" else "Ofício isento: ${vocation.namePt}",
            if (vocation == null) "No craft tax exemption" else "Tax exempt: ${vocation.nameEn}"
        )
    }

    fun updateBudget(budget: BudgetAllocation) {
        soundScape.hapticSliderStep()
        _uiState.update { it.copy(world = it.world.copy(budget = budget)) }
        showBriefToast("Prioridade de orçamento atualizada!", "Budget priority updated!")
    }

    fun setRegime(regime: GovernmentRegime) {
        soundScape.playCue("coin")
        _uiState.update { st ->
            val w = st.world
            val entry = ChronicleEntry(w.nextEntityId, w.day, w.season, w.era, "fiscal", "Regime alterado para ${regime.namePt}.", "Regime changed to ${regime.nameEn}.", w.plazaX, w.plazaY)
            st.copy(world = w.copy(regime = regime, chronicle = (listOf(entry) + w.chronicle).take(40), nextEntityId = w.nextEntityId + 1))
        }
        showBriefToast("Governo: ${regime.namePt}", "Regime: ${regime.nameEn}")
    }

    fun setMunicipalLaw(law: MunicipalLaw, optionIndex: Int) {
        soundScape.playCue("click")
        _uiState.update { st ->
            st.copy(world = st.world.copy(laws = st.world.laws + (law.name to optionIndex)))
        }
        showBriefToast("${law.titlePt}: ${law.optionsPt[optionIndex]}", "${law.titleEn}: ${law.optionsEn[optionIndex]}")
    }

    fun updateConstitution(constitution: WorldConstitution) {
        soundScape.playCue("click")
        _uiState.update { st ->
            val updatedNeighbors = if (constitution.permanentPeace) {
                st.world.neighbors.map { it.copy(hasDispute = false) }
            } else st.world.neighbors
            st.copy(world = st.world.copy(constitution = constitution, neighbors = updatedNeighbors))
        }
        showBriefToast("Constituição do mundo atualizada!", "World constitution updated!")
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
        soundScape.musicVolume = next.musicVolume
        soundScape.ambienceVolume = next.ambienceVolume
        soundScape.sfxVolume = next.sfxVolume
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
    fun setShowFamilyCreator(show: Boolean) = _uiState.update { it.copy(showFamilyCreatorDialog = show) }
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

    private fun WorldSnapshot.toBranchSummary(label: String, createdDay: Int, savedAtMs: Long): BranchComparisonSummary {
        val featured = residents.find { it.favorited } ?: residents.firstOrNull()
        val fatePt = if (featured == null) "—" else if (!featured.isAlive) "† Falecido(a) aos ${featured.age}a" else "${featured.age}a · ${featured.masteryRankPt()} ${featured.vocation.namePt} (${featured.inventionsCount} inv.)"
        val fateEn = if (featured == null) "—" else if (!featured.isAlive) "† Passed at age ${featured.age}" else "${featured.age}y · ${featured.masteryRankEn()} ${featured.vocation.nameEn} (${featured.inventionsCount} inv.)"
        return BranchComparisonSummary(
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
            savedAtMs = savedAtMs,
            inventionsCount = inventions.size,
            featuredResidentName = featured?.name ?: "Lia Moura",
            featuredResidentFatePt = fatePt,
            featuredResidentFateEn = fateEn
        )
    }

    private fun spawnInitialBoats(w: WorldSnapshot): List<BoatEntity> {
        val boats = mutableListOf<BoatEntity>()
        var id = 1
        for (y in 8 until w.gridSize - 8 step 9) {
            for (x in 8 until w.gridSize - 8 step 13) {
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

    private fun stepBoats(w: WorldSnapshot, boats: List<BoatEntity>, stepScale: Float = 1f): List<BoatEntity> {
        return boats.map { b ->
            val nx = b.x + b.dx * stepScale
            val ny = b.y + b.dy * stepScale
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
