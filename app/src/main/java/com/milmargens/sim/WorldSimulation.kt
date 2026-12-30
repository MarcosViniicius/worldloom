package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class SimulationStepResult(
    val snapshot: WorldSnapshot,
    val vfx: List<VfxEvent> = emptyList(),
    val unlockedCodexIds: Set<String> = emptySet(),
    val bannerPt: String? = null,
    val bannerEn: String? = null,
    val soundCue: String? = null
) {
    fun followedBy(step: SimulationStepResult): SimulationStepResult = SimulationStepResult(
        snapshot = step.snapshot,
        vfx = vfx + step.vfx,
        unlockedCodexIds = unlockedCodexIds + step.unlockedCodexIds,
        bannerPt = step.bannerPt ?: bannerPt,
        bannerEn = step.bannerEn ?: bannerEn,
        soundCue = step.soundCue ?: soundCue
    )
}

data class TaxPreview(
    val estimatedSeasonRevenue: Int,
    val estimatedTrustDelta: Int,
    val riskLabelPt: String,
    val riskLabelEn: String,
    val isWarning: Boolean
)

object WorldSimulation {

    fun computeTaxPreview(w: WorldSnapshot): TaxPreview {
        val workingAdults = w.livingResidents().count { it.age in 18..64 && it.sickDays == 0 }
        val projectedPayroll = if (w.mode == GameMode.STORY) workingAdults * 10 else {
            w.residents.filter { it.isAlive && it.age in 16..64 && it.vocation != w.exemptVocation }
                .sumOf { if (w.profile.history.isNotEmpty()) it.dailyWage else 3 + it.workTicksToday / 5 }
        }
        val incomePerDay = (projectedPayroll * w.craftTaxRate) / 100
        val marketFactor = if (w.structures.any { it.type == StructureType.MARKET && it.isComplete && it.ownerCityId == 0 }) 1 else 0
        val hasGuard = w.structures.any { (it.type == StructureType.GUARD_POST || it.type == StructureType.PALISADE) && it.isComplete && it.ownerCityId == 0 }
        val evasionPct = if (w.craftTaxRate + w.marketTariffRate >= 30 && !hasGuard) 25 else 0
        val marketPerDay = (w.households.size * 4 * marketFactor * w.marketTariffRate * (100 - evasionPct)) / 10000
        val estates = w.households.count { it.houseLevel >= 2 }
        val seasonRevenue = (incomePerDay + marketPerDay) * 15 + estates * w.propertyTax

        val combined = w.craftTaxRate + (w.marketTariffRate / 2)
        val (trustDelta, pt, en, warn) = when {
            combined <= 5 -> Quad(+4, "Paraíso Ribeirinho · Atrai imigrantes", "River Haven · Attracts immigrants", false)
            combined <= 15 -> Quad(+2, "Equilíbrio Cívico · Consumo saudável", "Civic Balance · Healthy market", false)
            combined <= 25 -> Quad(-3, "Esforço de Obras · Enche o cofre", "Public Works Push · Builds treasury", false)
            combined <= 32 -> Quad(-8, "Pressão Fiscal · Risco de contrabando", "Tax Pressure · Smuggling risk", true)
            else -> Quad(-14, "Tributo Extorsivo · Protesto e êxodo!", "Extortionate Tax · Protest & exodus!", true)
        }
        return TaxPreview(seasonRevenue, trustDelta, pt, en, warn)
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun advanceTurn(w: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val result = when (w.turnPhase) {
            TurnPhase.DAWN -> stepDawn(w, nowMs)
            TurnPhase.WORK -> stepWork(w, nowMs)
            TurnPhase.DISTRIBUTION -> stepDistribution(w)
            TurnPhase.CLOSING -> stepClosing(w, nowMs)
        }
        val next = result.snapshot
        val clocked = next.copy(solarMillis = next.turnPhase.ordinal * SolarClock.MILLIS_PER_QUARTER)
        var updated = result.copy(snapshot = clocked)
        if (w.mode == GameMode.STORY) return updated
        updated = updated.followedBy(EcosystemEngine.update(clocked, nowMs))
        if (updated.snapshot.faunaGroups.isEmpty() && w.forestDensity.isEmpty()) {
            updated = updated.copy(snapshot = EcosystemEngine.populate(updated.snapshot, false, 1f))
        }
        if (w.turnPhase == TurnPhase.CLOSING) {
            val capital = EconomyEngine.settleCapital(updated.snapshot)
            updated = updated.followedBy(CivilizationEngine.advanceDay(capital, nowMs))
            val beforeTrade = updated.snapshot
            val afterTrade = EconomyEngine.dispatch(beforeTrade)
            updated = updated.copy(snapshot = afterTrade, unlockedCodexIds = updated.unlockedCodexIds +
                if (afterTrade.caravans.size > beforeTrade.caravans.size) setOf("react_trade_convoy") else emptySet())
        }
        return updated
    }

    private fun stepDawn(w: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val vfx = mutableListOf<VfxEvent>()
        var terrainChanged = false
        val hasFloodgate = w.structures.any { it.type == StructureType.MONUMENT_FLOODGATE && it.isComplete }

        // Only allocate/copy arrays if there are active timers! Huge GC win on 96x96!
        var fire = w.fireTimer
        var flood = w.floodTimer
        var frost = w.frostTimer
        var moist = w.moisture

        var anyTimer = false
        for (i in fire.indices) {
            if (fire[i] > 0 || flood[i] > 0 || frost[i] > 0) {
                anyTimer = true; break
            }
        }
        if (anyTimer) {
            fire = w.fireTimer.copyOf()
            flood = w.floodTimer.copyOf()
            frost = w.frostTimer.copyOf()
            moist = w.moisture.copyOf()
            for (i in fire.indices) {
                if (fire[i] > 0) { fire[i]--; moist[i] = max(5, moist[i] - 8); terrainChanged = true }
                if (flood[i] > 0) { flood[i] = if (hasFloodgate && !w.firstFlood.active) 0 else flood[i] - 1; moist[i] = min(100, moist[i] + 6); terrainChanged = true }
                if (frost[i] > 0) { frost[i]--; terrainChanged = true }
            }
        }

        var firstFlood = w.firstFlood
        var structures = w.structures
        val chronicle = w.chronicle.toMutableList()
        var nextId = w.nextEntityId
        val rng = DeterministicRng(w.seed + w.day * 7919L)

        if (firstFlood.active && w.day == 7 && firstFlood.lowGardenFlooded) {
            firstFlood = firstFlood.copy(lowGardenFlooded = false)
            structures = structures.map { if (it.id == 102) it.copy(damaged = false) else it }
            chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "world", "Dia 7: as águas recuaram e a horta baixa voltou a produzir 16 porções/dia!", "Day 7: floodwaters receded and the low garden resumed 16 portions/day!", 44, 48))
        }

        var audience = w.activeAudience
        if (audience != null) {
            if (audience.daysLeft <= 1) {
                chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "fiscal", "O conselho encerrou a audiência '${audience.titlePt}'.", "Council resolved audience '${audience.titleEn}'.", w.plazaX, w.plazaY))
                audience = null
            } else {
                audience = audience.copy(daysLeft = audience.daysLeft - 1)
            }
        } else if (!firstFlood.active && w.day > 4 && w.day % 11 == 0 && w.era >= 2) {
            audience = SocietyAndRivalsEngine.generateRichAudience(w, rng)
        }

        // Apply WorldConstitution naturalHazardsLevel (only spawn organic storms/lightning if enabled!)
        if (!firstFlood.active && w.constitution.naturalHazardsLevel > 0 && w.day > 3 && w.day % 13 == 0) {
            if (!anyTimer) {
                fire = w.fireTimer.copyOf()
                flood = w.floodTimer.copyOf()
                frost = w.frostTimer.copyOf()
                moist = w.moisture.copyOf()
            }
            val hx = rng.nextInt(8, w.gridSize - 9)
            val hy = rng.nextInt(8, w.gridSize - 9)
            val idx = w.idx(hx, hy)
            when (w.season) {
                Season.WATERS -> {
                    for (dy in -2..2) for (dx in -2..2) {
                        val tx = hx + dx; val ty = hy + dy
                        if (w.inBounds(tx, ty) && w.elevation[w.idx(tx, ty)] == 2) {
                            flood[w.idx(tx, ty)] = 3; terrainChanged = true
                        }
                    }
                    vfx += VfxEvent(nextId++, "flood", hx.toFloat(), hy.toFloat(), 3f, nowMs)
                }
                Season.SUN -> {
                    if (w.elevation[idx] >= 2) {
                        fire[idx] = 3; terrainChanged = true
                        vfx += VfxEvent(nextId++, "lightning", hx.toFloat(), hy.toFloat(), 2.5f, nowMs)
                    }
                }
                Season.MIST -> {
                    for (dy in -2..2) for (dx in -2..2) {
                        val tx = hx + dx; val ty = hy + dy
                        if (w.inBounds(tx, ty) && w.elevation[w.idx(tx, ty)] >= 2) {
                            frost[w.idx(tx, ty)] = 2; terrainChanged = true
                        }
                    }
                    vfx += VfxEvent(nextId++, "frost", hx.toFloat(), hy.toFloat(), 3f, nowMs)
                }
                Season.FLOWERS -> {
                    for (dy in -3..3) for (dx in -3..3) {
                        val tx = hx + dx; val ty = hy + dy
                        if (w.inBounds(tx, ty)) moist[w.idx(tx, ty)] = min(100, moist[w.idx(tx, ty)] + 25)
                    }
                    vfx += VfxEvent(nextId++, "rain", hx.toFloat(), hy.toFloat(), 3.5f, nowMs)
                }
            }
        }

        val dawnResidents = if (w.mode == GameMode.STORY) {
            assignResidentRoutines(
                w = w.copy(structures = structures, firstFlood = firstFlood),
                phase = TurnPhase.DAWN,
                rng = rng,
                newDay = w.day
            )
        } else w.residents

        val updated = w.copy(
            turnPhase = TurnPhase.WORK,
            terrainRevision = if (terrainChanged) w.terrainRevision + 1 else w.terrainRevision,
            fireTimer = fire,
            floodTimer = flood,
            frostTimer = frost,
            moisture = moist,
            firstFlood = firstFlood,
            structures = structures,
            residents = dawnResidents,
            activeAudience = audience,
            chronicle = chronicle.take(40),
            nextEntityId = nextId
        )
        return SimulationStepResult(updated, vfx)
    }

    private fun stepWork(w: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val rng = DeterministicRng(w.seed + w.day * 3571L + 11L)
        val living = w.livingResidents()
        val workingAdults = living.filter { it.age in 18..64 && it.sickDays == 0 }
        val workShiftLaw = w.lawOption(MunicipalLaw.WORK_SHIFT)
        val housingLaw = w.lawOption(MunicipalLaw.HOUSING_ALLOC)
        val plazaLaw = w.lawOption(MunicipalLaw.PLAZA_LIFE)
        val eduLaw = w.lawOption(MunicipalLaw.EDUCATION_ACCESS)
        val guardLaw = w.lawOption(MunicipalLaw.GUARD_SERVICE)
        val extTradeLaw = w.lawOption(MunicipalLaw.EXTERNAL_TRADE)
        val workBonus = (when (workShiftLaw) { 0 -> 0.85f; 2 -> 1.25f; else -> 1.0f }) *
            (if (housingLaw == 2) 1.15f else 1.0f)

        if (w.firstFlood.active && w.day <= 6) {
            val movedResidents = assignResidentRoutines(w, TurnPhase.WORK, rng, w.day)
            return SimulationStepResult(
                w.copy(turnPhase = TurnPhase.DISTRIBUTION, foodFree = w.foodFree + 8, lastDailyFoodProduced = 8, residents = movedResidents)
            )
        }

        var producedFood = 0
        var producedWater = 12
        var producedWood = 0
        var producedStone = 0
        var producedHerbs = 0
        var producedMetal = 0
        var producedTools = 0
        var producedComfort = 0

        val waterEngMarks = w.specializationMarks[SpecializationBranch.WATER_ENG.name] ?: 0
        val metalMarks = w.specializationMarks[SpecializationBranch.METAL_CRAFT.name] ?: 0
        val envLaw = w.lawOption(MunicipalLaw.ENVIRONMENT)

        val hasStonePlow = w.hasInvention("inv_stone_plow")
        val hasWovenNets = w.hasInvention("inv_woven_nets")
        val hasKilnBrick = w.hasInvention("inv_kiln_brick")
        val hasGranarySeal = w.hasInvention("inv_granary_seal")
        val hasWaterBellows = w.hasInvention("inv_water_bellows")
        val hasDoubleLedger = w.hasInvention("inv_double_ledger")
        val hasGuildCharter = w.hasInvention("inv_guild_charter")

        val structures = w.structures.toMutableList()
        val activeBuilders = workingAdults.count { it.vocation == Vocation.BUILDER }
        val incompleteIdx = structures.indexOfFirst { !it.isComplete && it.ownerCityId == 0 }
        if (incompleteIdx >= 0 && workingAdults.isNotEmpty()) {
            val st = structures[incompleteIdx]
            val regimeBuildBonus = if (w.regime == GovernmentRegime.DIRECT_ADMIN || w.regime == GovernmentRegime.ELECTED_COUNCIL) 1 else 0
            val builderHelp = min(2, activeBuilders)
            val step = 1 + builderHelp + (if (workShiftLaw == 2) 1 else 0) + (if (w.budget.publicWorks >= 30) 1 else 0) + (if (metalMarks >= 2) 1 else 0) + (if (hasKilnBrick) 1 else 0) + regimeBuildBonus
            structures[incompleteIdx] = st.copy(buildProgress = min(st.maxProgress, st.buildProgress + step))
        }

        for (st in structures) {
            if (!st.isComplete || st.ownerCityId != 0) continue
            val cellIdx = w.idx(st.x, st.y)
            val isFlooded = w.floodTimer[cellIdx] > 0 && waterEngMarks < 5 && envLaw != 2
            val isFrosted = w.frostTimer[cellIdx] > 0
            val biome = Biome.fromId(w.biomeIds[cellIdx])
            val dryPenalty = if (w.moisture[cellIdx] < 25) (if (waterEngMarks >= 2 || hasGranarySeal) 0.80f else 0.5f) else 1f
            val mistPenalty = if (w.season == Season.MIST) 0.8f else 1f

            when (st.type) {
                StructureType.GARDEN -> if (!isFlooded && !isFrosted) {
                    val base = (if (biome == Biome.FLOODPLAIN) 12 else if (biome == Biome.ORCHARD) 10 else 8) + (if (hasStonePlow) 2 else 0)
                    val ecosystem = if (w.mode == GameMode.STORY) 1f else CivilizationEngine.cropYield(w, st.x, st.y)
                    producedFood += (base * dryPenalty * mistPenalty * workBonus * ecosystem).toInt()
                        .coerceAtLeast(if (w.mode == GameMode.STORY) 2 else 0)
                }
                StructureType.FISHERY -> {
                    val capacity = if (hasWovenNets) 7 else 5
                    producedFood += if (w.mode == GameMode.STORY) capacity else EcosystemEngine.fisheryYield(w, st.x, st.y, capacity)
                }
                StructureType.CORRAL -> if (w.mode == GameMode.STORY) producedFood += 5 else producedFood += EcosystemEngine.corralYield(w, st)
                StructureType.WELL -> producedWater += 16
                StructureType.CISTERN -> producedWater += 28
                StructureType.FOREST_CAMP -> {
                    val capacity = when (envLaw) { 0 -> 5; 2 -> 2; else -> 3 }
                    producedWood += if (w.mode == GameMode.STORY) capacity else EcosystemEngine.timberYield(w, st.x, st.y, capacity)
                }
                StructureType.QUARRY -> producedStone += 2
                StructureType.WORKSHOP -> { producedTools += 1; producedComfort += 2 }
                StructureType.MINE_FORGE -> { producedMetal += 1 + w.oreRichness[cellIdx] + (if (hasWaterBellows) 2 else 0); producedTools += 1 + (if (hasWaterBellows) 1 else 0) }
                StructureType.CLINIC -> producedHerbs += 1
                else -> {}
            }
        }
        if (producedWood == 0 && workingAdults.isNotEmpty()) {
            val capacity = if (envLaw == 0) 3 else 2
            producedWood = if (w.mode == GameMode.STORY) capacity else EcosystemEngine.timberYield(w, w.plazaX, w.plazaY, capacity)
        }
        if (producedStone == 0 && workingAdults.isNotEmpty() && w.day % 2 == 0) producedStone = 1

        var treasury = w.treasury
        var coinsEmitted = w.coinsEmitted
        var firmsCash = w.profile.firmsCash
        val households = w.households.toMutableList()
        var dailyTaxIncome = 0

        // Night Market Plaza Law (+1 coin per household) & Protectionism workshop bonus
        if (w.mode == GameMode.STORY && plazaLaw == 2) treasury += min(6, households.size)
        if (w.mode == GameMode.STORY && extTradeLaw == 2) treasury += 2

        // Collect Property Tax on Lv.2+ estates!
        if (w.propertyTax > 0 && w.day % 5 == 0) {
            if (w.mode == GameMode.STORY) {
                val pTax = households.count { it.houseLevel >= 2 } * w.propertyTax
                treasury += pTax
                dailyTaxIncome += pTax
            } else for (i in households.indices) {
                val household = households[i]
                if (household.houseLevel < 2) continue
                val tax = min(household.coins, w.propertyTax)
                households[i] = household.copy(coins = household.coins - tax)
                treasury += tax
                dailyTaxIncome += tax
            }
        }

        // Guard Service upkeep & Smuggling prevention
        val guardUpkeep = when (guardLaw) { 1 -> 2; 2 -> 4; else -> 0 }
        if (w.mode != GameMode.STORY) firmsCash += min(treasury, guardUpkeep)
        treasury = max(0, treasury - guardUpkeep)

        // Food Subsidy Budget: buys emergency rations if food is tight
        var bonusSubsidyFood = 0
        if (w.budget.foodSubsidy >= 30 && w.foodFree < living.size * 2 && treasury >= 6) {
            treasury -= 6
            if (w.mode != GameMode.STORY) firmsCash += 6
            bonusSubsidyFood = 6
        }

        if (w.mode == GameMode.STORY && w.era >= 3 && workingAdults.isNotEmpty()) {
            val regimeTaxMult = when (w.regime) {
                GovernmentRegime.ASSEMBLY -> 0.90f
                GovernmentRegime.DYNASTY -> 1.15f
                else -> 1.0f
            }
            val guardStopsSmuggling = guardLaw >= 1 || w.budget.guardDefense >= 25
            val evasionDiv = if (w.craftTaxRate + w.marketTariffRate >= 30 && !guardStopsSmuggling) 0.75f else 1.0f
            for (person in workingAdults) {
                if (w.protestActive && person.trait1 == ResidentTrait.REBEL) continue
                val wage = 10 + (if (person.masteryXp >= 120) 5 else if (person.masteryXp >= 30) 2 else 0)
                val exempt = w.exemptVocation != null && person.vocation == w.exemptVocation
                val rawTax = if (exempt) 0 else ((wage * w.craftTaxRate) / 100f * regimeTaxMult * evasionDiv).toInt()
                coinsEmitted += wage
                treasury += rawTax
                dailyTaxIncome += rawTax
                val hIdx = households.indexOfFirst { it.id == person.householdId }
                if (hIdx >= 0) households[hIdx] = households[hIdx].copy(coins = households[hIdx].coins + (wage - rawTax))
            }
        }

        if (w.mode == GameMode.STORY && hasDoubleLedger && dailyTaxIncome > 0) {
            val bonusLedger = max(1, (dailyTaxIncome * 0.15f).toInt())
            treasury += bonusLedger
            dailyTaxIncome += bonusLedger
        }

        val hasSchool = structures.any { (it.type == StructureType.SCHOOL || it.type == StructureType.TRADE_SCHOOL || it.type == StructureType.LIBRARY) && it.isComplete && it.ownerCityId == 0 }
        val baseXp = 1 + (if (hasSchool) 1 else 0) + (if (w.budget.healthEducation >= 30) 1 else 0)
        var knowledgeGain = 0
        var inventionPt: String? = null
        var inventionEn: String? = null
        val inventionVfx = mutableListOf<VfxEvent>()
        val unlocked = mutableSetOf<String>()
        val inventions = w.inventions.toMutableList()
        var trust = w.trust
        var neighbors = w.neighbors
        val chronicle = w.chronicle.toMutableList()
        var nextId = w.nextEntityId
        val routedResidents = if (w.mode == GameMode.STORY) {
            assignResidentRoutines(w.copy(structures = structures), TurnPhase.WORK, rng, w.day)
        } else w.residents
        val updatedResidents = routedResidents.map { r ->
            if (!r.isAlive) r else {
                val extraXp = when {
                    eduLaw == 1 && r.masteryXp < 30 -> 2
                    eduLaw == 2 && (r.vocation == Vocation.BUILDER || r.vocation == Vocation.MINER_SMITH || r.vocation == Vocation.HEALER) -> 2
                    else -> 0
                } + (if (hasGuildCharter && r.age < 26) 2 else 0)
                val studyBonus = if ((r.vocation == Vocation.SCHOLAR || r.age in 6..17 || hasSchool) && rng.nextFloat() < (if (hasGuildCharter) 0.45f else 0.28f)) 1 else 0
                val nextInt = min(100, r.intelligence + studyBonus + (if (r.inspiredDays > 0) 1 else 0))
                val nextMastery = if (r.age >= 13 && r.sickDays == 0) r.masteryXp + baseXp + extraXp else r.masteryXp
                if (nextMastery >= 120) unlocked += "react_master_craft"

                // Concrete Catalog Invention Breakthrough Check!
                var nextInv = r.inventionsCount
                var nextActivity = r.activityCode
                var nextStatusPt = r.statusPt
                var nextStatusEn = r.statusEn
                var nextCarry = r.carriedGood
                var memPt = r.memoriesPt
                var memEn = r.memoriesEn

                if (inventionPt == null) {
                    val discovered = SocietyAndRivalsEngine.tryDiscoverInvention(
                        w.copy(inventions = inventions, structures = structures),
                        r.copy(intelligence = nextInt),
                        rng,
                        nowMs
                    )
                    if (discovered != null) {
                        val (def, rec) = discovered
                        inventions += rec
                        nextInv++
                        knowledgeGain += 18
                        producedTools += 1
                        producedComfort += 1
                        if (def.id == "inv_solar_clock") trust = min(100, trust + 10)
                        if (def.id == "inv_basin_treaty") neighbors = neighbors.map { it.copy(relation = min(100, it.relation + 20)) }
                        unlocked += "react_first_invention"
                        if (inventions.size >= 5) unlocked += "react_five_inventions"
                        nextActivity = "invent"
                        nextCarry = "scroll"
                        nextStatusPt = "Inventou: ${def.namePt}!"
                        nextStatusEn = "Invented: ${def.nameEn}!"
                        memPt = (listOf("Dia ${w.day}: inventou '${def.namePt}'") + memPt).take(8)
                        memEn = (listOf("Day ${w.day}: invented '${def.nameEn}'") + memEn).take(8)
                        inventionPt = "${r.name} inventou '${def.namePt}' (${def.effectPt})!"
                        inventionEn = "${r.name} invented '${def.nameEn}' (${def.effectEn})!"
                        inventionVfx += VfxEvent(nextId++, "inspire", r.worldX, r.worldY, 3.4f, nowMs, 2000L)
                        chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "world", inventionPt!!, inventionEn!!, r.worldX.toInt(), r.worldY.toInt()))
                    }
                }

                r.copy(
                    masteryXp = nextMastery,
                    intelligence = nextInt,
                    inventionsCount = nextInv,
                    inspiredDays = max(0, r.inspiredDays - 1),
                    activityCode = nextActivity,
                    carriedGood = nextCarry,
                    statusPt = nextStatusPt,
                    statusEn = nextStatusEn,
                    memoriesPt = memPt,
                    memoriesEn = memEn
                )
            }
        }

        return SimulationStepResult(
            snapshot = w.copy(
                turnPhase = TurnPhase.DISTRIBUTION,
                foodFree = min(260, w.foodFree + producedFood + bonusSubsidyFood),
                waterSupply = producedWater,
                wood = min(240, w.wood + producedWood),
                stone = min(240, w.stone + producedStone),
                herbs = min(80, w.herbs + producedHerbs),
                metal = min(140, w.metal + producedMetal),
                tools = min(90, w.tools + producedTools),
                comfortGoods = min(90, w.comfortGoods + producedComfort),
                treasury = treasury,
                profile = w.profile.copy(firmsCash = firmsCash),
                trust = trust,
                coinsEmitted = coinsEmitted,
                knowledgePoints = w.knowledgePoints + knowledgeGain + (if (hasSchool) 1 else 0),
                inventions = inventions,
                lastSeasonRevenue = w.lastSeasonRevenue + dailyTaxIncome,
                lastDailyFoodProduced = producedFood + bonusSubsidyFood,
                households = households,
                structures = structures,
                residents = updatedResidents,
                neighbors = neighbors,
                chronicle = chronicle.take(45),
                nextEntityId = nextId
            ),
            vfx = inventionVfx,
            unlockedCodexIds = unlocked,
            bannerPt = inventionPt,
            bannerEn = inventionEn,
            soundCue = if (inventionPt != null) "invention" else null
        )
    }

    private fun stepDistribution(w: WorldSnapshot): SimulationStepResult {
        val unlocked = mutableSetOf<String>()
        val living = w.livingResidents()
        val demand = living.size
        var foodFree = w.foodFree
        var foodReserve = w.foodReserve
        val granaryLaw = w.lawOption(MunicipalLaw.GRANARY_RESERVE)
        val allowReserve = if (w.firstFlood.active) w.firstFlood.decision == "open" || w.firstFlood.decision == "delegated" else granaryLaw >= 1

        val hhList = w.households
        val hhCount = hhList.size
        val received = IntArray(hhCount)
        val fromReserve = IntArray(hhCount)
        val needs = IntArray(hhCount) { idx -> living.count { it.householdId == hhList[idx].id } }
        var remainingDemand = needs.sum()
        var totalDelivered = 0
        val startOffset = if (hhCount > 0) (w.day - 1) % hhCount else 0

        var safety = 0
        while (remainingDemand > 0 && (foodFree > 0 || (allowReserve && foodReserve > 0)) && safety < 500) {
            safety++
            var progress = false
            for (step in 0 until hhCount) {
                val idx = (startOffset + step) % hhCount
                if (received[idx] < needs[idx]) {
                    if (foodFree > 0) { foodFree--; received[idx]++; totalDelivered++; remainingDemand--; progress = true }
                    else if (allowReserve && foodReserve > 0) { foodReserve--; received[idx]++; fromReserve[idx]++; totalDelivered++; remainingDemand--; progress = true }
                }
            }
            if (!progress) break
        }
        val totalShortfall = max(0, demand - totalDelivered)

        var treasury = w.treasury
        var comfort = w.comfortGoods
        var firmsCash = w.profile.firmsCash
        var tools = w.tools
        var wood = w.wood
        var stone = w.stone
        val structures = w.structures.toMutableList()
        val hasMarket = structures.any { it.type == StructureType.MARKET && it.isComplete && it.ownerCityId == 0 }
        var upgradedPt: String? = null
        var upgradedEn: String? = null

        val hasLimeMortar = w.hasInvention("inv_lime_mortar")
        val hasHerbalDistill = w.hasInvention("inv_herbal_distill")
        val upgradeLv2Threshold = if (hasLimeMortar) 18 else 25

        val updatedHouseholds = hhList.mapIndexed { idx, h ->
            var coins = h.coins
            var hLevel = h.houseLevel
            if (!w.firstFlood.active && w.era >= 3 && hasMarket && coins > 12) {
                if (comfort > 0 && coins >= 16) {
                    comfort--
                    coins -= 4
                    val tariff = max(1, (4 * w.marketTariffRate) / 100)
                    treasury += tariff
                    if (w.mode != GameMode.STORY) firmsCash += 4 - tariff
                }
                if (hLevel == 1 && coins >= upgradeLv2Threshold && wood >= 2) {
                    coins -= 10; treasury += 10; wood -= 2; hLevel = 2
                    val sIdx = structures.indexOfFirst { it.type == StructureType.HOUSE && it.x == h.homeX && it.y == h.homeY }
                    if (sIdx >= 0) structures[sIdx] = structures[sIdx].copy(level = 2)
                    upgradedPt = "${h.name} evoluiu para Casa Caiada (Nv.2)!"
                    upgradedEn = "${h.name} upgraded to Whitewashed Home (Lv.2)!"
                } else if (hLevel == 2 && w.era >= 4 && coins >= 60 && stone >= 2 && tools >= 1) {
                    coins -= 20; treasury += 20; stone -= 2; tools -= 1; hLevel = 3
                    val sIdx = structures.indexOfFirst { it.type == StructureType.HOUSE && it.x == h.homeX && it.y == h.homeY }
                    if (sIdx >= 0) structures[sIdx] = structures[sIdx].copy(level = 3)
                    unlocked += "react_sobrado"
                    upgradedPt = "${h.name} ergueu um Sobrado Ribeirinho (Nv.3)!"
                    upgradedEn = "${h.name} built a Two-Story Estate (Lv.3)!"
                }
            }
            h.copy(coins = coins, houseLevel = hLevel, foodReceivedToday = received[idx], foodShortfallToday = max(0, needs[idx] - received[idx]), fromReserveToday = fromReserve[idx])
        }

        val hasClinic = structures.any { it.type == StructureType.CLINIC && it.isComplete && it.ownerCityId == 0 }
        val waterOk = w.waterSupply >= demand
        val festivalBonus = if (w.festivalDaysLeft > 0) 6 else 0
        val taxMoodDelta = when { w.craftTaxRate <= 5 -> +3; w.craftTaxRate <= 15 -> +1; w.craftTaxRate <= 25 -> -1; w.craftTaxRate <= 30 -> -4; else -> -7 }
        var herbs = w.herbs

        val distRng = DeterministicRng(w.seed + w.day * 5113L + 3L)
        val routedForMeals = if (w.mode == GameMode.STORY) {
            assignResidentRoutines(w.copy(households = updatedHouseholds, structures = structures), TurnPhase.DISTRIBUTION, distRng, w.day)
        } else w.residents
        val updatedResidents = routedForMeals.map { r ->
            if (!r.isAlive) r else {
                val h = updatedHouseholds.find { it.id == r.householdId }
                val fed = (h?.foodShortfallToday ?: 0) == 0
                val newFood = if (fed) min(100, r.food + 16) else max(0, r.food - 22)
                val newWater = if (waterOk) min(100, r.water + 18) else max(0, r.water - 18)
                var sick = r.sickDays
                if (sick > 0) {
                    val healRate = when {
                        hasClinic && hasHerbalDistill -> { herbs = max(0, herbs - 1); 99 }
                        (hasClinic && herbs > 0) || w.budget.healthEducation >= 30 -> { herbs = max(0, herbs - 1); 2 }
                        else -> 1
                    }
                    sick = max(0, sick - healRate)
                } else if (!w.firstFlood.active && !w.constitution.peacefulNeeds && !hasHerbalDistill && (newFood <= 15 || newWater <= 15)) {
                    sick = 3
                }
                val aliveNow = w.constitution.peacefulNeeds || (r.health > 8 || fed)
                val regimeMood = if (w.regime == GovernmentRegime.ASSEMBLY) 2 else 0
                val lawMood = (if (w.lawOption(MunicipalLaw.WORK_SHIFT) == 0) 2 else if (w.lawOption(MunicipalLaw.WORK_SHIFT) == 2) -2 else 0) +
                    (if (w.lawOption(MunicipalLaw.PLAZA_LIFE) == 2) 2 else 0) +
                    (if (w.lawOption(MunicipalLaw.FOOD_PRIORITY) == 2 && (r.age < 14 || r.age >= 60)) 3 else 0)
                val budgetMood = if (w.budget.festivals >= 30) 1 else 0
                val moodShift = (if (fed) 2 else -10) + (if (waterOk) 1 else -6) + taxMoodDelta + festivalBonus + regimeMood + lawMood + budgetMood
                r.copy(
                    food = newFood, water = newWater,
                    health = if (sick > 0) max(35, r.health - 5) else min(100, r.health + 5),
                    sickDays = sick,
                    isAlive = aliveNow,
                    mood = (r.mood + moodShift).coerceIn(10, 100)
                )
            }
        }

        val nextFirstFlood = if (w.firstFlood.active && w.day <= 6) {
            w.firstFlood.copy(totalDelivered = w.firstFlood.totalDelivered + totalDelivered, totalShortfall = w.firstFlood.totalShortfall + totalShortfall)
        } else w.firstFlood

        return SimulationStepResult(
            snapshot = w.copy(
                turnPhase = TurnPhase.CLOSING,
                foodFree = foodFree, foodReserve = foodReserve, wood = wood, stone = stone, herbs = herbs, tools = tools, comfortGoods = comfort,
                treasury = treasury, lastDailyFoodConsumed = demand, households = updatedHouseholds, structures = structures,
                residents = updatedResidents, firstFlood = nextFirstFlood, profile = w.profile.copy(firmsCash = firmsCash)
            ),
            unlockedCodexIds = unlocked, bannerPt = upgradedPt, bannerEn = upgradedEn, soundCue = if (upgradedPt != null) "coin" else null
        )
    }

    private fun stepClosing(w: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val unlocked = mutableSetOf<String>()
        val vfx = mutableListOf<VfxEvent>()
        var bannerPt: String? = null
        var bannerEn: String? = null
        var cue: String? = null

        val chronicle = w.chronicle.toMutableList()
        var nextId = w.nextEntityId
        var trust = w.trust
        var protest = w.protestActive
        var era = w.era
        var treasury = w.treasury
        var coinsEmitted = w.coinsEmitted
        var households = w.households.toMutableList()
        var residents = w.residents.toMutableList()
        var structures = w.structures.toMutableList()
        var neighbors = w.neighbors.toMutableList()
        var territoryR = w.playerTerritoryRadius
        val specMarks = w.specializationMarks.toMutableMap()
        var firstFlood = w.firstFlood
        var paused = w.paused
        var storyCompleted = w.storyCompleted

        if (firstFlood.active && w.day == 6 && !firstFlood.completed) {
            firstFlood = firstFlood.copy(completed = true)
            paused = true
            val ok = firstFlood.totalShortfall == 0
            storyCompleted = ok
            if (ok) unlocked += "react_story_f01"
            bannerPt = if (ok) "Primeira Cheia superada! 72/72 porções entregues (12 na reserva)." else "Fim do Dia 6: ${firstFlood.totalDelivered} entregues, ${firstFlood.totalShortfall} em falta."
            bannerEn = if (ok) "First Flood overcome! 72/72 portions delivered (12 in reserve)." else "End of Day 6: ${firstFlood.totalDelivered} delivered, ${firstFlood.totalShortfall} short."
            cue = if (ok) "era" else "click"
            chronicle.add(0, ChronicleEntry(nextId++, 6, w.season, w.era, "world", bannerPt, bannerEn, w.plazaX, w.plazaY))
        }

        val nextDay = w.day + 1
        val nextSeason = Season.entries[((nextDay - 1) / 15) % 4]
        val nextYear = 1 + (nextDay - 1) / 60
        val isNewSeason = nextSeason != w.season
        val isNewYear = nextYear != w.year
        val nextFestivalDays = max(0, w.festivalDaysLeft - 1)

        // Autonomous WorldBox-style living expansion & societal life!
        val expandPeriod = if (w.regime == GovernmentRegime.DYNASTY) 5 else 7
        if (!firstFlood.active && (!w.isSpontaneous || residents.isNotEmpty()) &&
            w.constitution.autonomousCities && nextDay % expandPeriod == 0) {
            val rng = DeterministicRng(w.seed + nextDay * 211L)
            val migLaw = w.lawOption(MunicipalLaw.MIGRATION)
            val canImmigrate = when (migLaw) {
                0 -> residents.count { it.isAlive } < 48
                1 -> residents.count { it.isAlive } < households.size * 5
                else -> residents.count { it.isAlive } < 36
            }
            if (structures.count { it.ownerCityId == 0 } < 46 && households.size < 20) {
                val spot = findEmptyLandNear(w, structures, w.plazaX, w.plazaY, territoryR - 2, rng)
                if (spot != null) {
                    val hasSchool = structures.any { it.type == StructureType.SCHOOL && it.ownerCityId == 0 }
                    val hasClinic = structures.any { it.type == StructureType.CLINIC && it.ownerCityId == 0 }
                    val hasTavern = structures.any { it.type == StructureType.TAVERN && it.ownerCityId == 0 }
                    val hasLibrary = structures.any { it.type == StructureType.LIBRARY && it.ownerCityId == 0 }
                    val hasForge = structures.any { it.type == StructureType.MINE_FORGE && it.ownerCityId == 0 }
                    val hasDock = structures.any { it.type == StructureType.DOCK && it.ownerCityId == 0 }
                    val coastDockSpot = if (era >= 3 && !hasDock) findCoastLandNear(w, structures, w.plazaX, w.plazaY, territoryR) else null
                    val finalSpot = coastDockSpot ?: spot
                    val newType = when {
                        coastDockSpot != null -> StructureType.DOCK
                        era >= 3 && !hasSchool -> StructureType.SCHOOL
                        era >= 4 && !hasClinic -> StructureType.CLINIC
                        era >= 4 && !hasTavern -> StructureType.TAVERN
                        era >= 4 && !hasForge -> StructureType.MINE_FORGE
                        era >= 5 && !hasLibrary -> StructureType.LIBRARY
                        nextDay % 21 == 0 -> StructureType.GARDEN
                        nextDay % 14 == 0 -> StructureType.HOUSE
                        era >= 3 && rng.nextInt(4) == 0 -> StructureType.MARKET
                        era >= 2 && rng.nextInt(3) == 0 -> StructureType.WORKSHOP
                        else -> StructureType.HOUSE
                    }
                    structures += Structure(nextId++, newType, finalSpot.first, finalSpot.second, newType.workDays, newType.workDays, builderName = w.cityName, builtDay = nextDay)
                    if (newType == StructureType.HOUSE) {
                        val householdId = if (w.mode == GameMode.STORY) households.size + 1 else nextId++
                        val hh = Household(householdId, "Casa ${households.size + 1}", finalSpot.first, finalSpot.second,
                            coins = if (w.mode == GameMode.STORY) 12 else 0)
                        households += hh
                        if (canImmigrate) {
                            val immigrant = WorldFactory.randomResident(nextId++, hh, rng)
                            residents += if (migLaw == 2) immigrant.copy(masteryXp = 45, intelligence = min(98, immigrant.intelligence + 12)) else immigrant
                        }
                        territoryR = min(24, territoryR + 1)
                    } else {
                        chronicle.add(0, ChronicleEntry(nextId++, nextDay, nextSeason, era, "world", "${w.cityName} ergueu ${newType.namePt} por iniciativa cívica.", "${w.cityName} built ${newType.nameEn} through civic initiative.", finalSpot.first, finalSpot.second))
                    }
                }
            }
            if (w.mode == GameMode.STORY) neighbors = neighbors.map { city ->
                if (structures.count { it.ownerCityId == city.id } < 22) {
                    val spot = findEmptyLandNear(w, structures, city.x, city.y, city.territoryRadius - 1, rng)
                    if (spot != null) {
                        val pool = listOf(
                            StructureType.HOUSE, StructureType.HOUSE, StructureType.GARDEN,
                            StructureType.WORKSHOP, StructureType.MARKET, StructureType.GUARD_POST,
                            StructureType.TAVERN, StructureType.WELL
                        )
                        val t = pool[rng.nextInt(pool.size)]
                        structures += Structure(nextId++, t, spot.first, spot.second, t.workDays, t.workDays, level = min(3, city.era), builderName = city.name, builtDay = nextDay, ownerCityId = city.id)
                    }
                }
                val cleanCity = if (w.constitution.permanentPeace) city.copy(hasDispute = false) else city
                cleanCity.copy(
                    population = min(72, cleanCity.population + rng.nextInt(1, 3)),
                    territoryRadius = min(20, cleanCity.territoryRadius + if (nextDay % 16 == 0) 1 else 0),
                    era = min(6, cleanCity.era + if (nextDay % 36 == 0) 1 else 0)
                )
            }.toMutableList()
        }

        // Social evening life: marriages & new families when thriving!
        if (!firstFlood.active && nextDay % 10 == 0 && residents.count { it.isAlive } < households.size * 5) {
            val srng = DeterministicRng(w.seed + nextDay * 617L)
            val singles = residents.filter { it.isAlive && it.age in 19..42 && it.partnerId == null && it.mood >= 72 }
            if (singles.size >= 2) {
                val p1 = singles[0]
                val p2 = singles.firstOrNull { it.id != p1.id && it.householdId != p1.householdId } ?: singles[1]
                residents = residents.map { r ->
                    when (r.id) {
                        p1.id -> r.copy(partnerId = p2.id, mood = min(100, r.mood + 12))
                        p2.id -> r.copy(partnerId = p1.id, householdId = p1.householdId, mood = min(100, r.mood + 12))
                        else -> r
                    }
                }.toMutableList()
                chronicle.add(0, ChronicleEntry(nextId++, nextDay, nextSeason, era, "world", "${p1.name} e ${p2.name} formaram família!", "${p1.name} and ${p2.name} formed a household!", p1.worldX.toInt(), p1.worldY.toInt()))
            } else {
                val couple = residents.firstOrNull { it.isAlive && it.age in 22..40 && it.partnerId != null && it.mood >= 75 }
                val home = couple?.let { c -> households.find { it.id == c.householdId } }
                if (couple != null && home != null && residents.count { it.householdId == home.id } < 5) {
                    val child = WorldFactory.randomResident(nextId++, home, srng).copy(
                        age = 1, vocation = Vocation.NONE, parentId = couple.id,
                        intelligence = min(98, (couple.intelligence + srng.nextInt(5, 22))),
                        statusPt = "Crescendo em ${home.name}", statusEn = "Growing up in ${home.name}"
                    )
                    residents += child
                    val category = if (w.mode == GameMode.STORY) "world" else "birth"
                    chronicle.add(0, ChronicleEntry(nextId++, nextDay, nextSeason, era, category,
                        "Nasceu ${child.name} em ${home.name}!", "${child.name} was born in ${home.name}!", home.homeX, home.homeY))
                }
            }
        }

        val preview = computeTaxPreview(w)
        if (isNewSeason && !firstFlood.active) {
            val regimeTrust = when (w.regime) {
                GovernmentRegime.ASSEMBLY -> +2
                GovernmentRegime.ELECTED_COUNCIL -> +1
                GovernmentRegime.DIRECT_ADMIN -> if (w.craftTaxRate >= 20) -1 else 0
                else -> 0
            }
            val delta = preview.estimatedTrustDelta + regimeTrust + (if (w.avgMood() >= 72) 2 else -2)
            trust = (trust + delta).coerceIn(5, 100)
            protest = w.craftTaxRate >= 35 || trust < 30

            val extTradeLaw = w.lawOption(MunicipalLaw.EXTERNAL_TRADE)
            if (w.mode == GameMode.STORY) for (n in neighbors) {
                if (n.hasTradeRoute && !n.isEmbargoed && !n.hasDispute) {
                    val baseGain = if (structures.any { it.type == StructureType.MONUMENT_BRIDGE && it.isComplete }) 20 else 12
                    val gain = when {
                        extTradeLaw == 0 -> baseGain + 4
                        extTradeLaw == 1 && n.isAllied -> baseGain + 8
                        extTradeLaw == 2 -> (baseGain * 0.8f).toInt()
                        else -> baseGain
                    }
                    treasury += gain; coinsEmitted += gain
                }
            }
            if (structures.any { (it.type == StructureType.WELL || it.type == StructureType.CISTERN) && it.ownerCityId == 0 }) specMarks[SpecializationBranch.WATER_ENG.name] = min(5, (specMarks[SpecializationBranch.WATER_ENG.name] ?: 0) + 1)
            if (structures.any { it.type == StructureType.DOCK && it.ownerCityId == 0 }) specMarks[SpecializationBranch.PORTS_RIVER.name] = min(5, (specMarks[SpecializationBranch.PORTS_RIVER.name] ?: 0) + 1)
            if (structures.any { (it.type == StructureType.WORKSHOP || it.type == StructureType.MINE_FORGE) && it.ownerCityId == 0 }) specMarks[SpecializationBranch.METAL_CRAFT.name] = min(5, (specMarks[SpecializationBranch.METAL_CRAFT.name] ?: 0) + 1)
            if (structures.any { it.type == StructureType.MARKET && it.ownerCityId == 0 } && treasury > 0) specMarks[SpecializationBranch.TRADE_FINANCE.name] = min(5, (specMarks[SpecializationBranch.TRADE_FINANCE.name] ?: 0) + 1)
            if (structures.any { (it.type == StructureType.SCHOOL || it.type == StructureType.CLINIC || it.type == StructureType.LIBRARY) && it.ownerCityId == 0 }) specMarks[SpecializationBranch.CARE_WISDOM.name] = min(5, (specMarks[SpecializationBranch.CARE_WISDOM.name] ?: 0) + 1)
            if (structures.any { (it.type == StructureType.GUARD_POST || it.type == StructureType.PALISADE) && it.ownerCityId == 0 }) specMarks[SpecializationBranch.DEFENSE_ORDER.name] = min(5, (specMarks[SpecializationBranch.DEFENSE_ORDER.name] ?: 0) + 1)

            val newEra = evaluateEraAdvance(w.copy(era = era, treasury = treasury, households = households, trust = trust, structures = structures))
            if (newEra > era) {
                era = newEra
                unlocked += "era_$era"
                bannerPt = "Nova Era alcançada: ${w.copy(era = era).eraNamePt()}!"
                bannerEn = "New Era reached: ${w.copy(era = era).eraNameEn()}!"
                cue = "era"
                vfx += VfxEvent(nextId++, "festival", w.plazaX.toFloat(), w.plazaY.toFloat(), 6f, nowMs, 2200L)
                chronicle.add(0, ChronicleEntry(nextId++, nextDay, nextSeason, era, "world", bannerPt, bannerEn, w.plazaX, w.plazaY))
            }
        } else if (!firstFlood.active) {
            val gentleDelta = when { w.craftTaxRate <= 10 && w.avgMood() >= 70 -> 1; w.craftTaxRate >= 35 -> -2; w.craftTaxRate >= 30 -> -1; else -> 0 }
            trust = (trust + gentleDelta).coerceIn(5, 100)
            protest = w.craftTaxRate >= 35 || trust < 30
        }

        if (isNewYear && w.constitution.agingEnabled && !firstFlood.active) {
            val rng = DeterministicRng(w.seed + nextYear * 997L)
            if (w.mode == GameMode.STORY && w.lawOption(MunicipalLaw.SUCCESSION) == 2) treasury += 6
            residents = residents.map { r ->
                if (!r.isAlive) r else {
                    val newAge = r.age + 1
                    if (newAge >= 84 && rng.nextFloat() < 0.25f) r.copy(age = newAge, isAlive = false)
                    else r.copy(age = newAge, vocation = if (newAge == 18 && r.vocation == Vocation.NONE) Vocation.GROWER else r.vocation)
                }
            }.toMutableList()
        }

        val closeRng = DeterministicRng(w.seed + nextDay * 313L)
        val preBondResidents = if (w.mode == GameMode.STORY) {
            assignResidentRoutines(
                w.copy(households = households, structures = structures, residents = residents, trust = trust, protestActive = protest),
                TurnPhase.CLOSING,
                closeRng,
                nextDay
            )
        } else residents
        residents = SocietyAndRivalsEngine.evolveSocialBonds(
            preBondResidents,
            protest,
            nextDay,
            closeRng
        ).toMutableList()

        if (!firstFlood.active && w.craftTaxRate <= 5 && w.avgMood() >= 82) {
            unlocked += "react_tax_haven"
        }

        val updatedHistory = if (isNewSeason || w.history.isEmpty()) {
            (w.history + SeasonHistoryPoint(
                day = nextDay,
                year = nextYear,
                era = era,
                population = residents.count { it.isAlive },
                treasury = treasury,
                trust = trust,
                inventions = w.inventions.size
            )).takeLast(32)
        } else w.history

        val candidateBase = w.copy(
            day = nextDay, turnPhase = TurnPhase.DAWN, season = nextSeason, year = nextYear, era = era, paused = paused,
            terrainRevision = if (isNewSeason) w.terrainRevision + 1 else w.terrainRevision,
            playerTerritoryRadius = territoryR,
            trust = trust, protestActive = protest, treasury = treasury, coinsEmitted = coinsEmitted,
            lastSeasonRevenue = if (isNewSeason) 0 else w.lastSeasonRevenue, festivalDaysLeft = nextFestivalDays,
            specializationMarks = specMarks, history = updatedHistory,
            households = households, residents = residents, structures = structures, neighbors = neighbors,
            firstFlood = firstFlood, storyCompleted = storyCompleted, chronicle = chronicle.take(45), nextEntityId = nextId
        )

        val rivalStep = SocietyAndRivalsEngine.stepRivalsSquadsAndConvoys(candidateBase, nowMs)
        val candidate = rivalStep.snapshot
        val allVfx = vfx + rivalStep.vfx
        val allUnlocked = unlocked + rivalStep.unlockedCodexIds
        val finalBannerPt = bannerPt ?: rivalStep.bannerPt
        val finalBannerEn = bannerEn ?: rivalStep.bannerEn
        val finalCue = cue ?: rivalStep.soundCue

        if (!storyCompleted && candidate.storyId != null && candidate.storyId != "first_flood" && evaluateStoryGoal(candidate)) {
            val meta = LaunchStoryCatalog.stories.find { it.id == candidate.storyId }
            return SimulationStepResult(
                candidate.copy(storyCompleted = true),
                vfx = allVfx + VfxEvent(candidate.nextEntityId, "festival", candidate.plazaX.toFloat(), candidate.plazaY.toFloat(), 8f, nowMs, 2400L),
                unlockedCodexIds = allUnlocked,
                bannerPt = "História concluída: ${meta?.titlePt ?: ""}!",
                bannerEn = "Story completed: ${meta?.titleEn ?: ""}!",
                soundCue = "era"
            )
        }

        return SimulationStepResult(candidate, allVfx, allUnlocked, finalBannerPt, finalBannerEn, finalCue)
    }

    private fun findEmptyLandNear(w: WorldSnapshot, structures: List<Structure>, cx: Int, cy: Int, maxR: Int, rng: DeterministicRng): Pair<Int, Int>? {
        val r = maxR.coerceIn(3, 18)
        repeat(18) {
            val tx = (cx + rng.nextInt(-r, r)).coerceIn(3, w.gridSize - 4)
            val ty = (cy + rng.nextInt(-r, r)).coerceIn(3, w.gridSize - 4)
            if (w.elevation[w.idx(tx, ty)] in 2..3 && structures.none { abs(it.x - tx) <= 1 && abs(it.y - ty) <= 1 }) {
                return tx to ty
            }
        }
        return null
    }

    private fun findCoastLandNear(w: WorldSnapshot, structures: List<Structure>, cx: Int, cy: Int, maxR: Int): Pair<Int, Int>? {
        val r = maxR.coerceIn(3, 18)
        for (rad in 2..r) {
            for (dy in -rad..rad) {
                for (dx in -rad..rad) {
                    val tx = (cx + dx).coerceIn(2, w.gridSize - 3)
                    val ty = (cy + dy).coerceIn(2, w.gridSize - 3)
                    if (w.elevation[w.idx(tx, ty)] in 2..3 && structures.none { it.x == tx && it.y == ty }) {
                        val touchesWater = (-1..1).any { wy ->
                            (-1..1).any { wx -> w.inBounds(tx + wx, ty + wy) && w.elevation[w.idx(tx + wx, ty + wy)] <= 1 }
                        }
                        if (touchesWater) return tx to ty
                    }
                }
            }
        }
        return null
    }

    fun evaluateStoryGoal(w: WorldSnapshot): Boolean = when (w.storyId) {
        "first_flood" -> w.firstFlood.completed && w.firstFlood.totalShortfall == 0
        "two_wells" -> w.structures.count { (it.type == StructureType.WELL || it.type == StructureType.CISTERN) && it.isComplete && it.ownerCityId == 0 } >= 2 && w.day >= 31
        "two_cities_bridge" -> w.structures.any { (it.type == StructureType.BRIDGE || it.type == StructureType.MONUMENT_BRIDGE) && it.isComplete } && w.neighbors.any { it.hasTradeRoute } && w.neighbors.none { it.hasDispute }
        "tariff_revolt" -> w.trust >= 70 && w.treasury >= 0
        "copper_star" -> w.era >= 4 && w.households.size >= 3
        else -> false
    }

    private fun evaluateEraAdvance(w: WorldSnapshot): Int {
        val houses = w.structures.count { it.type == StructureType.HOUSE && it.isComplete && it.ownerCityId == 0 }
        val hasMarket = w.structures.any { (it.type == StructureType.WORKSHOP || it.type == StructureType.MARKET) && it.isComplete && it.ownerCityId == 0 }
        val hasForge = w.structures.any { it.type == StructureType.MINE_FORGE && it.isComplete && it.ownerCityId == 0 }
        val hasClinic = w.structures.any { it.type == StructureType.CLINIC && it.isComplete && it.ownerCityId == 0 }
        val hasSchool = w.structures.any { (it.type == StructureType.SCHOOL || it.type == StructureType.TRADE_SCHOOL) && it.isComplete && it.ownerCityId == 0 }
        val hasLibrary = w.structures.any { it.type == StructureType.LIBRARY && it.isComplete && it.ownerCityId == 0 }
        val hasExternal = w.neighbors.any { it.hasTradeRoute || it.isAllied }
        return when (w.era) {
            1 -> if (houses >= 3 && w.foodFree > 0) 2 else 1
            2 -> if (houses >= 4 && hasMarket) 3 else 2
            3 -> if (houses >= 5 && (hasForge || w.treasury >= 60)) 4 else 3
            4 -> if (houses >= 6 && hasClinic && hasSchool && hasExternal) 5 else 4
            5 -> if (houses >= 7 && hasLibrary && w.trust >= 65) 6 else 5
            else -> 6
        }
    }

    fun decideFirstFlood(w: WorldSnapshot, decision: String): SimulationStepResult {
        val lawOpt = when (decision) { "open" -> 2; "delegated" -> 1; else -> 0 }
        val msgPt = when (decision) {
            "open" -> "Reserva do celeiro aberta para cobrir o déficit de 4 porções/dia."
            "delegated" -> "Conselho ativou socorro automático da reserva."
            else -> "Reserva mantida fechada (24 porções preservadas)."
        }
        val msgEn = when (decision) {
            "open" -> "Granary reserve opened to cover the 4 portions/day shortfall."
            "delegated" -> "Council activated automatic reserve relief."
            else -> "Reserve kept closed (24 portions preserved)."
        }
        val updated = w.copy(
            paused = false,
            laws = w.laws + (MunicipalLaw.GRANARY_RESERVE.name to lawOpt),
            firstFlood = w.firstFlood.copy(decision = decision),
            chronicle = (listOf(ChronicleEntry(w.nextEntityId, w.day, w.season, w.era, "fiscal", msgPt, msgEn, w.plazaX, w.plazaY)) + w.chronicle).take(40),
            nextEntityId = w.nextEntityId + 1
        )
        return SimulationStepResult(updated, bannerPt = msgPt, bannerEn = msgEn, soundCue = "click")
    }

    fun applyPower(w: WorldSnapshot, tool: PowerTool, cx: Int, cy: Int, radius: Int, nowMs: Long): SimulationStepResult {
        if (!w.inBounds(cx, cy)) return SimulationStepResult(w)
        val elev = w.elevation.copyOf()
        val biomes = w.biomeIds.copyOf()
        val moist = w.moisture.copyOf()
        val ore = w.oreRichness.copyOf()
        val fire = w.fireTimer.copyOf()
        val flood = w.floodTimer.copyOf()
        val frost = w.frostTimer.copyOf()
        val fauna = w.faunaKind.copyOf()
        val forest = w.forestDensity.takeUnless { it.isEmpty() }?.copyOf()
        val freshWater = if (tool == PowerTool.PURE_SPRING) w.waterPollution.copyOf() else w.waterPollution
        var groups = w.faunaGroups
        var volcanoes = w.volcanoSites
        var ashUntil = w.ashUntilDay
        var lava = w.lava
        var residents = w.residents.toMutableList()
        var households = w.households.toMutableList()
        var structures = w.structures.toMutableList()
        var neighbors = w.neighbors.toMutableList()
        var trust = w.trust
        var nextId = w.nextEntityId
        val unlocked = mutableSetOf<String>()
        val chronicle = w.chronicle.toMutableList()

        val r = radius.coerceIn(0, 9)
        val targetElev = elev[w.idx(cx, cy)]
        var vfxKind = "sculpt"
        var sound = "click"
        var toastPt: String? = null
        var toastEn: String? = null

        fun forEachInBrush(block: (Int, Int, Int) -> Unit) {
            for (dy in -r..r) {
                for (dx in -r..r) {
                    if (dx * dx + dy * dy <= r * r + 1) {
                        val x = cx + dx
                        val y = cy + dy
                        if (w.inBounds(x, y)) block(x, y, w.idx(x, y))
                    }
                }
            }
        }

        when (tool) {
            PowerTool.RAISE_TERRAIN -> {
                forEachInBrush { _, _, i ->
                    elev[i] = min(5, elev[i] + 1)
                    if (elev[i] >= 4) biomes[i] = Biome.ROCKY_HIGHLAND.id
                    else if (elev[i] == 2 && biomes[i] == Biome.COAST_MANGROVE.id) biomes[i] = Biome.MEADOW.id
                }
                toastPt = "Terreno elevado!"; toastEn = "Terrain raised!"
            }
            PowerTool.LOWER_TERRAIN -> {
                forEachInBrush { _, _, i ->
                    elev[i] = max(0, elev[i] - 1)
                    if (elev[i] <= 1) biomes[i] = Biome.COAST_MANGROVE.id
                }
                toastPt = "Terreno rebaixado!"; toastEn = "Terrain lowered!"
            }
            PowerTool.FLATTEN_TERRACE -> {
                forEachInBrush { _, _, i -> elev[i] = targetElev.coerceAtLeast(2) }
                toastPt = "Terraço nivelado!"; toastEn = "Terrace flattened!"
            }
            PowerTool.DIG_CANAL -> {
                vfxKind = "flood"; sound = "rain"
                forEachInBrush { _, _, i -> elev[i] = 1; biomes[i] = Biome.COAST_MANGROVE.id; moist[i] = 100; fire[i] = 0 }
                toastPt = "Canal fluvial escavado!"; toastEn = "River canal carved!"
            }
            PowerTool.OPEN_SPRING -> {
                vfxKind = "rain"; sound = "rain"
                elev[w.idx(cx, cy)] = 1
                forEachInBrush { _, _, i -> moist[i] = 100; fire[i] = 0 }
                toastPt = "Nascente aberta — terra umedecida!"; toastEn = "Fresh spring opened!"
            }
            PowerTool.BUILD_LEVEE_BRUSH -> {
                var built = 0
                forEachInBrush { x, y, i ->
                    if (elev[i] >= 2 && structures.none { it.x == x && it.y == y }) {
                        structures += Structure(nextId++, StructureType.LEVEE, x, y, 2, 2, builderName = w.cityName, builtDay = w.day)
                        flood[i] = 0
                        built++
                    }
                }
                toastPt = if (built > 0) "$built dique(s) de pedra erguidos!" else "Toque em terra livre para erguer diques."
                toastEn = if (built > 0) "$built stone levee(s) built!" else "Tap open land to raise levees."
            }
            PowerTool.BIOME_FLOODPLAIN -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) { biomes[i] = Biome.FLOODPLAIN.id; moist[i] = max(moist[i], 75) } }; toastPt = "Bioma: Várzea Fértil"; toastEn = "Biome: Fertile Floodplain" }
            PowerTool.BIOME_MEADOW -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) biomes[i] = Biome.MEADOW.id }; toastPt = "Bioma: Campo Verde"; toastEn = "Biome: Green Meadow" }
            PowerTool.BIOME_FOREST -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) biomes[i] = Biome.DENSE_FOREST.id }; toastPt = "Bioma: Floresta Densa"; toastEn = "Biome: Dense Forest" }
            PowerTool.BIOME_ORCHARD -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) biomes[i] = Biome.ORCHARD.id }; toastPt = "Bioma: Pomar em Flor"; toastEn = "Biome: Blooming Orchard" }
            PowerTool.BIOME_HIGHLAND -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) { biomes[i] = Biome.ROCKY_HIGHLAND.id; elev[i] = max(elev[i], 4) } }; toastPt = "Bioma: Serra Rochosa"; toastEn = "Biome: Rocky Highland" }
            PowerTool.BIOME_MARSH -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) { biomes[i] = Biome.MARSH.id; moist[i] = 90 } }; toastPt = "Bioma: Brejo das Águas"; toastEn = "Biome: Marshland" }
            PowerTool.BIOME_COAST -> { forEachInBrush { _, _, i -> biomes[i] = Biome.COAST_MANGROVE.id }; toastPt = "Bioma: Costa & Mangue"; toastEn = "Biome: Coast & Mangrove" }
            PowerTool.BIOME_STEPPE -> { forEachInBrush { _, _, i -> if (elev[i] >= 2) { biomes[i] = Biome.ARID_STEPPE.id; moist[i] = 20 } }; toastPt = "Bioma: Estepe Árida"; toastEn = "Biome: Arid Steppe" }
            PowerTool.SPAWN_FISH -> {
                vfxKind = "rain"; sound = "rain"
                var placed = 0
                forEachInBrush { _, _, i -> if (elev[i] <= 1) { fauna[i] = 1; placed++ } }
                if (w.mode != GameMode.STORY) forEachInBrush { x, y, i ->
                    if (elev[i] <= 1 && groups.none { it.species.aquatic && abs(it.x - x) + abs(it.y - y) < 4 }) {
                        groups = groups + FaunaGroup(nextId++, FaunaSpecies.FISH_SHOAL, 12, x.toFloat(), y.toFloat(), x, y)
                    }
                }
                toastPt = if (placed > 0) "Cardume solto nas águas!" else "Toque na água para soltar peixes."
                toastEn = if (placed > 0) "Fish shoal released in water!" else "Tap water to spawn fish."
            }
            PowerTool.SPAWN_POLLINATORS -> {
                vfxKind = "sun"; sound = "heal"
                var placed = 0
                forEachInBrush { _, _, i -> if (elev[i] >= 2) { fauna[i] = 2; placed++ } }
                toastPt = if (placed > 0) "Borboletas polinizadoras soltas!" else "Toque em terra firme para polinizadores."
                toastEn = if (placed > 0) "Pollinators released!" else "Tap dry land for pollinators."
            }
            PowerTool.SPAWN_BOARS -> {
                vfxKind = "sculpt"; sound = "click"
                var placed = 0
                forEachInBrush { _, _, i -> if (elev[i] >= 2) { fauna[i] = 3; placed++ } }
                if (w.mode != GameMode.STORY) forEachInBrush { x, y, i ->
                    if (elev[i] >= 2 && groups.none { it.species == FaunaSpecies.BOAR && abs(it.x - x) + abs(it.y - y) < 4 }) {
                        groups = groups + FaunaGroup(nextId++, FaunaSpecies.BOAR, 7, x.toFloat(), y.toFloat(), x, y)
                    }
                }
                toastPt = if (placed > 0) "Javalis selvagens soltos na mata!" else "Toque em terra firme para fauna."
                toastEn = if (placed > 0) "Wild boars released!" else "Tap dry land for boars."
            }
            PowerTool.FERTILE_RAIN -> {
                vfxKind = "rain"; sound = "rain"
                var quenched = false
                forEachInBrush { _, _, i ->
                    if (fire[i] > 0 || moist[i] < 35) quenched = true
                    fire[i] = 0; moist[i] = min(100, moist[i] + 45)
                    if (elev[i] >= 2 && biomes[i] == Biome.ARID_STEPPE.id) biomes[i] = Biome.MEADOW.id
                }
                if (quenched) unlocked += "react_rain_fire"
                toastPt = "Chuva Fértil regou a região!"; toastEn = "Fertile Rain nourished the land!"
            }
            PowerTool.GOLDEN_SUN -> {
                vfxKind = "sun"; sound = "heal"
                forEachInBrush { _, _, i -> frost[i] = 0; flood[i] = 0 }
                residents = residents.map { res ->
                    if (abs(res.worldX - cx) <= r + 8 && abs(res.worldY - cy) <= r + 8) res.copy(mood = min(100, res.mood + 15)) else res
                }.toMutableList()
                toastPt = "Sol Dourado aqueceu terras e moradores!"; toastEn = "Golden Sun warmed lands & citizens!"
            }
            PowerTool.PURE_SPRING -> {
                vfxKind = "heal"; sound = "heal"
                forEachInBrush { _, _, i -> if (fauna[i] == 3) fauna[i] = 0; moist[i] = max(moist[i], 70); fire[i] = 0 }
                if (freshWater.isNotEmpty()) forEachInBrush { _, _, i -> freshWater[i] = 0 }
                residents = residents.map { res ->
                    if (abs(res.worldX - cx) <= r + 10 && abs(res.worldY - cy) <= r + 10) res.copy(sickDays = 0, health = 100, water = 100) else res
                }.toMutableList()
                toastPt = "Água Pura limpou e curou a região!"; toastEn = "Pure Spring cleansed & healed!"
            }
            PowerTool.DROUGHT -> {
                vfxKind = "sun"; sound = "storm"
                forEachInBrush { _, _, i ->
                    moist[i] = 8; flood[i] = 0
                    if (elev[i] >= 2 && biomes[i] == Biome.MEADOW.id) biomes[i] = Biome.ARID_STEPPE.id
                }
                toastPt = "Seca intensa ressecou o solo!"; toastEn = "Severe drought parched the soil!"
            }
            PowerTool.MONSOON_FLOOD -> {
                vfxKind = "flood"; sound = "storm"
                forEachInBrush { _, _, i -> if (elev[i] <= 3) { flood[i] = 4; moist[i] = 100; fire[i] = 0 } }
                toastPt = "Enchente das Monções cobriu a bacia!"; toastEn = "Monsoon Flood surged across the basin!"
            }
            PowerTool.LIGHTNING -> {
                vfxKind = "lightning"; sound = "storm"
                val boltR = r.coerceIn(1, 3)
                for (dy in -boltR..boltR) for (dx in -boltR..boltR) {
                    if (dx * dx + dy * dy <= boltR * boltR) {
                        val tx = cx + dx; val ty = cy + dy
                        if (w.inBounds(tx, ty)) {
                            val idx = w.idx(tx, ty)
                            if (elev[idx] >= 2) fire[idx] = 5
                        }
                    }
                }
                toastPt = "Relâmpago atingiu a terra!"; toastEn = "Lightning struck the earth!"
            }
            PowerTool.FROST -> {
                vfxKind = "frost"; sound = "storm"
                forEachInBrush { _, _, i -> if (elev[i] >= 2) { frost[i] = 4; fire[i] = 0 } }
                toastPt = "Geada congelou a região!"; toastEn = "Frost froze the region!"
            }
            PowerTool.EARTHQUAKE -> {
                vfxKind = "quake"; sound = "storm"; unlocked += "react_quake_ore"
                forEachInBrush { _, _, i ->
                    if (elev[i] >= 2) {
                        elev[i] = min(5, elev[i] + 1); ore[i] = min(3, ore[i] + 1); biomes[i] = Biome.ROCKY_HIGHLAND.id
                    }
                }
                toastPt = "Terremoto ergueu montanhas e minérios!"; toastEn = "Earthquake raised peaks & ore!"
            }
            PowerTool.VOLCANIC_ERUPTION -> {
                val center = w.idx(cx, cy)
                if (elev[center] < 2 || w.mode == GameMode.STORY) return SimulationStepResult(w,
                    bannerPt = "Escolha terra firme em um mundo livre.", bannerEn = "Choose dry land in a sandbox world.")
                vfxKind = "lava"
                sound = "eruption"
                elev[center] = max(4, elev[center])
                biomes[center] = Biome.ROCKY_HIGHLAND.id
                lava = if (lava.isEmpty()) IntArray(elev.size) else lava.copyOf()
                lava[center] = 100
                volcanoes = volcanoes.filterNot { it.x == cx && it.y == cy } + VolcanoSite(cx, cy, 90, erupting = true)
                ashUntil = max(w.day + 14, ashUntil)
                toastPt = "Erupção: a lava desce pelas encostas e as cinzas resfriam a bacia."
                toastEn = "Eruption: lava descends the slopes and ash cools the basin."
                chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "ecology", toastPt, toastEn, cx, cy))
            }
            PowerTool.ORE_METEORITE -> {
                vfxKind = "meteor"; sound = "storm"; unlocked += "react_meteor_forge"
                for (dy in -3..3) for (dx in -3..3) {
                    val tx = cx + dx; val ty = cy + dy
                    if (w.inBounds(tx, ty) && dx * dx + dy * dy <= 9) {
                        val idx = w.idx(tx, ty)
                        elev[idx] = if (dx * dx + dy * dy <= 1) max(2, elev[idx] - 1) else min(4, max(3, elev[idx]))
                        biomes[idx] = Biome.ROCKY_HIGHLAND.id; ore[idx] = 3; fire[idx] = 3
                    }
                }
                toastPt = "Meteorito de Cobre atingiu o mapa! Rica jazida criada!"
                toastEn = "Copper Meteorite struck! Rich ore crater created!"
                chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "world", toastPt, toastEn, cx, cy))
            }
            PowerTool.FOUND_KINGDOM -> {
                if (elev[w.idx(cx, cy)] <= 1) {
                    return SimulationStepResult(w, bannerPt = "Toque em terra firme para fundar um reino!", bannerEn = "Tap dry land to found a kingdom!")
                }
                vfxKind = "festival"; sound = "era"
                val names = listOf("Vila Bruma", "Cais Dourado", "Ilha Serena", "Vale do Sol", "Ponte Nova", "Costa Verde", "Pedra Viva")
                val name = names.firstOrNull { n -> neighbors.none { it.name == n } } ?: "Reino ${neighbors.size + 1}"
                val palette = listOf(0xFF7C3AEDL, 0xFF2563EBL, 0xFFD97706L, 0xFFDC2626L, 0xFF059669L, 0xFFDB2777L)
                val cId = nextId++
                neighbors += NeighborCity(cId, name, cx, cy, era = 2, population = 14, territoryRadius = 10, relation = 20, bannerColorHex = palette[neighbors.size % palette.size])
                structures += Structure(nextId++, StructureType.PLAZA, cx, cy, 1, 1, builderName = name, builtDay = w.day, ownerCityId = cId)
                listOf(-2 to 0, 2 to 0, 0 to 2).forEach { (dx, dy) ->
                    val hx = (cx + dx).coerceIn(2, w.gridSize - 3); val hy = (cy + dy).coerceIn(2, w.gridSize - 3)
                    if (elev[w.idx(hx, hy)] >= 2) structures += Structure(nextId++, StructureType.HOUSE, hx, hy, 2, 2, builderName = name, builtDay = w.day, ownerCityId = cId)
                }
                toastPt = "Novo Reino fundado: $name!"
                toastEn = "New Kingdom founded: $name!"
                chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "diplomacy", toastPt, toastEn, cx, cy))
            }
            PowerTool.SPAWN_RESIDENT -> {
                vfxKind = "inspire"; sound = "heal"
                val rng = DeterministicRng(w.seed xor nextId.toLong())
                if (households.isEmpty()) {
                    val h = Household(if (w.mode == GameMode.STORY) 1 else nextId++, "Casa Nova", cx, cy,
                        coins = if (w.mode == GameMode.STORY) 12 else 0)
                    households += h
                    structures += Structure(nextId++, StructureType.HOUSE, cx, cy, 2, 2, builderName = w.cityName)
                }
                val hh = households[rng.nextInt(households.size)]
                val newcomer = WorldFactory.randomResident(nextId++, hh, rng).copy(worldX = cx.toFloat(), worldY = cy.toFloat())
                residents += newcomer
                toastPt = "${newcomer.name} chegou ao vale!"; toastEn = "${newcomer.name} arrived!"
            }
            PowerTool.INSPIRE_IDEA -> {
                vfxKind = "inspire"; sound = "era"
                var hits = 0
                residents = residents.map { res ->
                    if (abs(res.worldX - cx) <= r + 10 && abs(res.worldY - cy) <= r + 10) {
                        hits++
                        res.copy(
                            masteryXp = res.masteryXp + 30,
                            intelligence = min(100, res.intelligence + 14),
                            mood = min(100, res.mood + 20),
                            inspiredDays = 5,
                            activityCode = "invent",
                            carriedGood = "scroll",
                            statusPt = "Inspirado a inventar!",
                            statusEn = "Inspired to invent!"
                        )
                    } else res
                }.toMutableList()
                if (hits == 0 && residents.isNotEmpty()) {
                    val targetIdx = residents.indexOfFirst { it.isAlive }
                    if (targetIdx >= 0) {
                        val res = residents[targetIdx]
                        residents[targetIdx] = res.copy(masteryXp = res.masteryXp + 30, intelligence = min(100, res.intelligence + 14), mood = min(100, res.mood + 20), inspiredDays = 5, activityCode = "invent", carriedGood = "scroll", statusPt = "Inspirado a inventar!", statusEn = "Inspired to invent!")
                        hits = 1
                    }
                }
                toastPt = "Inspiração lançada em $hits morador(es) (+14 Int)!"; toastEn = "Inspired $hits citizen(s) (+14 Int)!"
            }
            PowerTool.HEAL_VIGOR -> {
                vfxKind = "heal"; sound = "heal"
                var healed = 0
                residents = residents.map { res ->
                    if (abs(res.worldX - cx) <= r + 10 && abs(res.worldY - cy) <= r + 10) {
                        healed++
                        res.copy(sickDays = 0, health = 100, food = 100, water = 100, rest = 100, mood = min(100, res.mood + 12))
                    } else res
                }.toMutableList()
                if (healed == 0) {
                    residents = residents.map { if (it.isAlive) it.copy(sickDays = 0, health = 100, mood = min(100, it.mood + 8)) else it }.toMutableList()
                    healed = residents.count { it.isAlive }
                }
                toastPt = "Vigor & Cura restauraram $healed morador(es)!"; toastEn = "Heal & Vigor restored $healed citizen(s)!"
            }
            PowerTool.BOND_FRIENDSHIP -> {
                vfxKind = "heal"; sound = "heal"
                trust = min(100, trust + 6)
                neighbors = neighbors.map { it.copy(relation = min(100, it.relation + 8)) }.toMutableList()
                toastPt = "Laço de Amizade! +6 Confiança e +8 Relação!"; toastEn = "Friendship Bond! +6 Trust & +8 Relations!"
            }
            PowerTool.GOLDEN_PEACE -> {
                vfxKind = "peace"; sound = "era"; unlocked += "react_golden_peace"; trust = min(100, trust + 12)
                neighbors = neighbors.map { it.copy(hasDispute = false, isEmbargoed = false, relation = min(100, it.relation + 25)) }.toMutableList()
                toastPt = "Paz Dourada selada entre todos os reinos!"; toastEn = "Golden Peace sealed across all kingdoms!"
                chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "diplomacy", toastPt, toastEn, cx, cy))
            }
            PowerTool.SPARK_DISPUTE -> {
                if (w.constitution.permanentPeace) {
                    return SimulationStepResult(
                        w,
                        bannerPt = "Paz Permanente ativa! Desative na Constituição (Gov & $) para iniciar guerras.",
                        bannerEn = "Permanent Peace is active! Disable it in Constitution (Gov & $) to spark wars."
                    )
                }
                vfxKind = "lightning"; sound = "storm"
                val nearestIdx = neighbors.indices.minByOrNull { idx -> abs(neighbors[idx].x - cx) + abs(neighbors[idx].y - cy) }
                if (nearestIdx != null) {
                    neighbors[nearestIdx] = neighbors[nearestIdx].copy(hasDispute = true, isAllied = false, relation = max(-100, neighbors[nearestIdx].relation - 40))
                    toastPt = "Guerra fronteiriça acesa contra ${neighbors[nearestIdx].name}!"
                    toastEn = "Border war sparked against ${neighbors[nearestIdx].name}!"
                } else {
                    toastPt = "Funde um reino vizinho primeiro para acender disputas!"; toastEn = "Found a neighbor kingdom first!"
                }
            }
        }

        val emitted = VfxEvent(nextId++, vfxKind, cx.toFloat(), cy.toFloat(), max(2f, r.toFloat()), nowMs)
        if (forest != null) forEachInBrush { _, _, i ->
            if (elev[i] <= 1) forest[i] = 0
            else if (biomes[i] != w.biomeIds[i] || tool == PowerTool.BIOME_FOREST || tool == PowerTool.BIOME_ORCHARD) {
                forest[i] = when (Biome.fromId(biomes[i])) {
                    Biome.DENSE_FOREST -> 86
                    Biome.ORCHARD -> 62
                    Biome.MEADOW, Biome.FLOODPLAIN -> 16
                    else -> 6
                }
            }
        }
        val baseSnapshot = w.copy(
            terrainRevision = w.terrainRevision + 1,
            elevation = elev, biomeIds = biomes, moisture = moist, oreRichness = ore,
            fireTimer = fire, floodTimer = flood, frostTimer = frost, faunaKind = fauna,
            forestDensity = forest ?: w.forestDensity, faunaGroups = groups, waterPollution = freshWater,
            volcanoSites = volcanoes, lava = lava, ashUntilDay = ashUntil,
            residents = residents, households = households, structures = structures, neighbors = neighbors,
            trust = trust, powersUsedCount = w.powersUsedCount + 1, chronicle = chronicle.take(40), nextEntityId = nextId
        )
        val finalSnapshot = if (tool == PowerTool.FOUND_KINGDOM && w.mode != GameMode.STORY) {
            CivilizationEngine.initializeUnpopulated(baseSnapshot)
        } else baseSnapshot
        return SimulationStepResult(
            snapshot = finalSnapshot,
            vfx = listOf(emitted), unlockedCodexIds = unlocked, bannerPt = toastPt, bannerEn = toastEn, soundCue = sound
        )
    }

    fun placeStructure(w: WorldSnapshot, type: StructureType, x: Int, y: Int, nowMs: Long): SimulationStepResult {
        if (!w.inBounds(x, y)) return SimulationStepResult(w)
        val isWater = w.elevation[w.idx(x, y)] <= 1
        val isCoastAccess = type == StructureType.DOCK || type == StructureType.FISHERY || type == StructureType.CUSTOMS_FERRY
        val nearWater = (-1..1).any { dy -> (-1..1).any { dx -> w.inBounds(x + dx, y + dy) && w.elevation[w.idx(x + dx, y + dy)] <= 1 } }
        if (isCoastAccess) {
            if (!isWater && !nearWater) {
                return SimulationStepResult(w, bannerPt = "${type.namePt} precisa ficar na água ou margem!", bannerEn = "${type.nameEn} must be on water or shoreline!")
            }
        } else if (type.onWater && !isWater) {
            return SimulationStepResult(w, bannerPt = "${type.namePt} deve ficar sobre a água.", bannerEn = "${type.nameEn} must be placed on water.")
        } else if (!type.onWater && isWater) {
            return SimulationStepResult(w, bannerPt = "Escolha terra firme para ${type.namePt}.", bannerEn = "Pick dry land for ${type.nameEn}.")
        }
        if (w.structures.any { it.x == x && it.y == y }) {
            return SimulationStepResult(w, bannerPt = "Lote já ocupado.", bannerEn = "Tile already occupied.")
        }
        val freeBuild = w.mode == GameMode.FREE_SANDBOX
        if (!freeBuild) {
            if (type.era > w.era) {
                return SimulationStepResult(w, bannerPt = "Requer Era ${type.era} (atual Era ${w.era}).", bannerEn = "Requires Era ${type.era} (current Era ${w.era}).")
            }
            val missing = buildList {
                if (w.wood < type.wood) add("${type.wood - w.wood}M")
                if (w.stone < type.stone) add("${type.stone - w.stone}P")
                if (w.metal < type.metal) add("${type.metal - w.metal}Fe")
                if (w.tools < type.tools) add("${type.tools - w.tools}F")
                if (w.treasury < type.coins) add("$${type.coins - w.treasury}")
            }
            if (missing.isNotEmpty()) {
                return SimulationStepResult(w, bannerPt = "Falta: ${missing.joinToString(" ")}", bannerEn = "Need: ${missing.joinToString(" ")}")
            }
        }

        var nextId = w.nextEntityId
        val builder = w.livingResidents().firstOrNull { it.vocation == Vocation.BUILDER }?.name ?: w.cityName
        val newStructure = Structure(nextId++, type, x, y, if (freeBuild) type.workDays else 1, type.workDays, builderName = builder, builtDay = w.day)
        val households = w.households.toMutableList()
        if (type == StructureType.HOUSE) {
            val householdId = if (w.mode == GameMode.STORY) households.size + 1 else nextId++
            households += Household(householdId, "Casa ${households.size + 1}", x, y,
                coins = if (w.mode == GameMode.STORY) 10 else 0)
        }
        val unlocked = if (type.isMonument) setOf("react_monument") else emptySet()
        val chronicle = (listOf(ChronicleEntry(nextId++, w.day, w.season, w.era, "world", "${type.namePt} erguida em ($x, $y).", "${type.nameEn} built at ($x, $y).", x, y)) + w.chronicle).take(40)

        return SimulationStepResult(
            snapshot = w.copy(
                wood = if (freeBuild) w.wood else w.wood - type.wood,
                stone = if (freeBuild) w.stone else w.stone - type.stone,
                metal = if (freeBuild) w.metal else w.metal - type.metal,
                tools = if (freeBuild) w.tools else w.tools - type.tools,
                treasury = if (freeBuild) w.treasury else w.treasury - type.coins,
                households = households,
                structures = w.structures + newStructure,
                buildingsPlacedCount = w.buildingsPlacedCount + 1,
                chronicle = chronicle,
                nextEntityId = nextId
            ),
            vfx = listOf(VfxEvent(nextId, if (type.isMonument) "festival" else "sculpt", x.toFloat(), y.toFloat(), if (type.isMonument) 5f else 2f, nowMs)),
            unlockedCodexIds = unlocked,
            bannerPt = if (type.isMonument) "Grande Monumento: ${type.namePt}!" else "${type.namePt} construída!",
            bannerEn = if (type.isMonument) "Great Monument: ${type.nameEn}!" else "${type.nameEn} built!",
            soundCue = if (type.isMonument) "era" else "click"
        )
    }

    fun holdFestival(w: WorldSnapshot, kind: String, nowMs: Long): SimulationStepResult {
        val costCoins = if (kind == "waters") 15 else 20
        val costFood = if (kind == "waters") 12 else 18
        val free = w.mode == GameMode.FREE_SANDBOX
        if (!free && (w.treasury < costCoins || w.foodFree < costFood)) {
            return SimulationStepResult(w, bannerPt = "Requer $costCoins moedas e $costFood porções.", bannerEn = "Requires $costCoins coins and $costFood food.")
        }
        val titlePt = if (kind == "waters") "Festival das Águas" else "Grande Feira da Colheita"
        val titleEn = if (kind == "waters") "Waters Festival" else "Grand Harvest Fair"
        val updated = w.copy(
            treasury = if (free) w.treasury else w.treasury - costCoins,
            foodFree = if (free) w.foodFree else w.foodFree - costFood,
            trust = min(100, w.trust + 10),
            protestActive = false,
            festivalDaysLeft = 4,
            festivalNamePt = titlePt,
            festivalNameEn = titleEn,
            residents = w.residents.map { it.copy(mood = min(100, it.mood + 20)) },
            chronicle = (listOf(ChronicleEntry(w.nextEntityId, w.day, w.season, w.era, "fiscal", "$titlePt iluminou a cidade e o rio!", "$titleEn lit up the city and river!", w.plazaX, w.plazaY)) + w.chronicle).take(40),
            nextEntityId = w.nextEntityId + 1
        )
        return SimulationStepResult(updated, listOf(VfxEvent(updated.nextEntityId, "festival", w.plazaX.toFloat(), w.plazaY.toFloat(), 8f, nowMs, 2400L)), setOf("react_festival_heal"), "$titlePt começou!", "$titleEn started!", "festival")
    }

    fun resolveAudience(w: WorldSnapshot, optionId: String, nowMs: Long): SimulationStepResult {
        return SocietyAndRivalsEngine.resolveRichAudience(w, optionId, nowMs)
    }

    fun performResidentAction(w: WorldSnapshot, residentId: Int, action: String, nowMs: Long): SimulationStepResult {
        val target = w.residents.find { it.id == residentId } ?: return SimulationStepResult(w)
        var treasury = w.treasury
        val households = w.households.toMutableList()
        var vfxKind = "inspire"; var sound = "heal"; var msgPt = ""; var msgEn = ""
        val buildSite = w.structures.firstOrNull { !it.isComplete && it.ownerCityId == 0 }
        val updatedResidents = w.residents.map { r ->
            if (r.id != residentId) r else when (action) {
                "inspire" -> {
                    msgPt = "${r.name} inspirado (+14 Int, +30 Maestria)!"; msgEn = "${r.name} inspired (+14 Int, +30 Mastery)!"
                    r.copy(masteryXp = r.masteryXp + 30, intelligence = min(100, r.intelligence + 14), mood = min(100, r.mood + 20), inspiredDays = 5, activityCode = "invent", carriedGood = "scroll", statusPt = "Inspirado a criar!", statusEn = "Inspired to invent!")
                }
                "heal" -> {
                    vfxKind = "heal"; msgPt = "${r.name} curado!"; msgEn = "${r.name} healed!"
                    r.copy(sickDays = 0, health = 100, food = 100, water = 100, rest = 100, mood = min(100, r.mood + 10), activityCode = "heal", statusPt = "Revigorado e saudável", statusEn = "Restored & healthy")
                }
                "grant" -> {
                    vfxKind = "sculpt"; sound = "coin"
                    val gift = if (w.mode == GameMode.FREE_SANDBOX) 15 else min(10, treasury)
                    if (gift > 0) {
                        if (w.mode != GameMode.FREE_SANDBOX) treasury -= gift
                        val hIdx = households.indexOfFirst { it.id == r.householdId }
                        if (hIdx >= 0) households[hIdx] = households[hIdx].copy(coins = households[hIdx].coins + gift)
                        msgPt = "Auxílio de $$gift entregue!"; msgEn = "Grant of $$gift delivered!"
                        r.copy(mood = min(100, r.mood + 14))
                    } else r
                }
                "favorite" -> { sound = "click"; r.copy(favorited = !r.favorited) }
                "order_work" -> {
                    sound = "click"
                    val tx = buildSite?.x ?: w.plazaX
                    val ty = buildSite?.y ?: w.plazaY
                    msgPt = "${r.name} partiu para ${buildSite?.type?.namePt ?: "a Praça"}!"; msgEn = "${r.name} headed to ${buildSite?.type?.nameEn ?: "Plaza"}!"
                    r.copy(activeOrder = "Obras", orderTargetX = tx, orderTargetY = ty, targetX = tx.toFloat(), targetY = ty.toFloat(), activityCode = "build", carriedGood = "wood", statusPt = "Em missão de obras", statusEn = "On build mission")
                }
                else -> r
            }
        }
        val emittedCoins = if (action == "grant" && w.mode == GameMode.FREE_SANDBOX) {
            (households.sumOf { it.coins } - w.households.sumOf { it.coins }).coerceAtLeast(0)
        } else 0
        val updated = w.copy(treasury = treasury, households = households, residents = updatedResidents,
            coinsEmitted = w.coinsEmitted + emittedCoins)
        val emitted = if (action in listOf("inspire", "heal", "grant", "order_work")) listOf(VfxEvent(w.nextEntityId, vfxKind, target.worldX, target.worldY, 2.5f, nowMs)) else emptyList()
        return SimulationStepResult(updated, emitted, bannerPt = msgPt.ifBlank { null }, bannerEn = msgEn.ifBlank { null }, soundCue = sound)
    }

    fun performDiplomacyAction(w: WorldSnapshot, cityId: Int, action: String, nowMs: Long): SimulationStepResult {
        return SocietyAndRivalsEngine.performExtendedDiplomacy(w, cityId, action, nowMs)
    }

    fun foundNeighborColony(w: WorldSnapshot, nowMs: Long): SimulationStepResult {
        val rng = DeterministicRng(w.seed + w.neighbors.size * 137L + w.day)
        var bx = 72; var by = 68
        for (attempt in 0..100) {
            val tx = rng.nextInt(10, w.gridSize - 11); val ty = rng.nextInt(10, w.gridSize - 11)
            if (w.elevation[w.idx(tx, ty)] in 2..3 && abs(tx - w.plazaX) + abs(ty - w.plazaY) >= 22 && w.neighbors.none { abs(it.x - tx) + abs(it.y - ty) < 18 }) {
                bx = tx; by = ty; break
            }
        }
        return applyPower(w, PowerTool.FOUND_KINGDOM, bx, by, 1, nowMs)
    }

    private fun generateContextualAudience(w: WorldSnapshot, rng: DeterministicRng): AudienceEvent {
        val speaker = w.livingResidents().firstOrNull()?.name ?: "Lia Moura"
        return when (rng.nextInt(3)) {
            0 -> AudienceEvent("guild_dock", speaker, "Guilda dos Barqueiros", "Boaters Guild", "Isenção no Cais por Madeira", "Dock Tariff Break for Timber", "Os barqueiros trazem +20 madeira se a Tarifa cair para 0%.", "Boaters offer +20 wood if Market Tariff drops to 0%.", options = listOf(AudienceOption("accept", "Aceitar (+20 Mad)", "Accept (+20 Wood)", "Tarifa → 0% · +6 Confiança", "Tariff → 0% · +6 Trust"), AudienceOption("compromise", "Meio-termo (+8 Mad)", "Compromise (+8 Wood)", "Mantém tarifa · +3 Confiança", "Keep tariff · +3 Trust"), AudienceOption("deny", "Recusar", "Decline", "+8$ · -4 Confiança", "+8$ · -4 Trust")))
            1 -> AudienceEvent("forge_bellows", speaker, "Mestre da Forja", "Master Smith", "Fole Hidráulico Experimental", "Experimental Water Bellows", "Pede 25 moedas do cofre para acelerar Metal & Ofícios.", "Requests 25 treasury coins to boost Metal & Crafts.", options = listOf(AudienceOption("accept", "Financiar (-25$)", "Fund (-25$)", "+1 Marca Metal & Ofícios", "+1 Metal & Crafts Mark"), AudienceOption("compromise", "Apoiar parcial", "Partial support", "+3 Confiança", "+3 Trust"), AudienceOption("deny", "Guardar cofre", "Save coins", "+8$ · -4 Confiança", "+8$ · -4 Trust")))
            else -> AudienceEvent("refugee_caravan", "Caravana do Sul", "Viajantes da Seca", "Drought Travelers", "Acolhimento na Margem", "Shelter on the Bank", "Viajantes oferecem 10 pedras em troca de 12 porções de comida.", "Travelers offer 10 stone in exchange for 12 portions of food.", options = listOf(AudienceOption("accept", "Acolher (-12 Comida)", "Welcome (-12 Food)", "+10 Pedra · +8 Confiança", "+10 Stone · +8 Trust"), AudienceOption("compromise", "Troca parcial", "Partial trade", "+8 Madeira · +3 Confiança", "+8 Wood · +3 Trust"), AudienceOption("deny", "Fechar portões", "Close gates", "+8$ · -4 Confiança", "+8$ · -4 Trust")))
        }
    }

    /**
     * Assigns each living citizen a realistic daily destination, carried goods, and activity status
     * without snapping worldX/worldY — the 30fps visual loop walks them smoothly across the terrain!
     */
    private fun assignResidentRoutines(
        w: WorldSnapshot,
        phase: TurnPhase,
        rng: DeterministicRng,
        newDay: Int
    ): List<Resident> {
        val cityStructures = w.structures.filter { it.ownerCityId == 0 }
        val incomplete = cityStructures.filter { !it.isComplete }
        fun findNearest(types: Set<StructureType>, rx: Float, ry: Float): Structure? =
            cityStructures
                .filter { it.isComplete && it.type in types }
                .minByOrNull { (it.x - rx) * (it.x - rx) + (it.y - ry) * (it.y - ry) }

        return w.residents.map { r ->
            if (!r.isAlive) r else {
                val home = w.households.find { it.id == r.householdId }
                val homeX = (home?.homeX ?: w.plazaX).toFloat()
                val homeY = (home?.homeY ?: w.plazaY).toFloat()

                // Direct manual player order takes precedence until reached
                if (r.orderTargetX != null && r.orderTargetY != null) {
                    val dist = abs(r.worldX - r.orderTargetX) + abs(r.worldY - r.orderTargetY)
                    if (dist > 1.2f) {
                        return@map r.copy(targetX = r.orderTargetX.toFloat(), targetY = r.orderTargetY.toFloat())
                    }
                }

                // Sick residents seek Clinic or Home
                if (r.sickDays > 0) {
                    val clinic = findNearest(setOf(StructureType.CLINIC), r.worldX, r.worldY)
                    val destX = (clinic?.x?.toFloat() ?: homeX)
                    val destY = (clinic?.y?.toFloat() ?: homeY)
                    return@map r.copy(
                        targetX = destX, targetY = destY,
                        activityCode = "heal", carriedGood = "",
                        statusPt = if (clinic != null) "Descansando na Clínica" else "Recuperando em casa",
                        statusEn = if (clinic != null) "Resting at Clinic" else "Recovering at home",
                        orderTargetX = null, orderTargetY = null
                    )
                }

                when (phase) {
                    TurnPhase.DAWN -> {
                        val dest = if (r.age < 15) {
                            findNearest(setOf(StructureType.SCHOOL, StructureType.LIBRARY), r.worldX, r.worldY)
                        } else {
                            findNearest(setOf(StructureType.WELL, StructureType.CISTERN, StructureType.PLAZA), r.worldX, r.worldY)
                        }
                        val ox = (rng.nextFloat() - 0.5f) * 1.6f
                        val oy = (rng.nextFloat() - 0.5f) * 1.6f
                        r.copy(
                            targetX = (dest?.x?.toFloat() ?: w.plazaX.toFloat()) + ox,
                            targetY = (dest?.y?.toFloat() ?: w.plazaY.toFloat()) + oy,
                            activityCode = if (r.age < 15) "study" else "eat",
                            carriedGood = if (r.age < 15) "scroll" else "",
                            statusPt = if (r.age < 15) "Indo à escola matinal" else "Buscando água fresca",
                            statusEn = if (r.age < 15) "Heading to morning school" else "Fetching morning water",
                            orderTargetX = null, orderTargetY = null
                        )
                    }
                    TurnPhase.WORK -> {
                        if (w.protestActive && r.trait1 == ResidentTrait.REBEL) {
                            return@map r.copy(
                                targetX = w.plazaX.toFloat() + (rng.nextFloat() - 0.5f) * 2f,
                                targetY = w.plazaY.toFloat() + (rng.nextFloat() - 0.5f) * 2f,
                                activityCode = "social", carriedGood = "",
                                statusPt = "Protestando na Praça!", statusEn = "Protesting at Plaza!"
                            )
                        }
                        val (site, act, good, pt, en) = when (r.vocation) {
                            Vocation.GROWER -> Quad5(findNearest(setOf(StructureType.GARDEN, StructureType.CORRAL), r.worldX, r.worldY), "work", "food", "Colhendo na horta", "Tending crops")
                            Vocation.FISHER -> Quad5(findNearest(setOf(StructureType.FISHERY, StructureType.DOCK), r.worldX, r.worldY), "work", "fish", "Pescando no canal", "Fishing along bank")
                            Vocation.BOATER -> Quad5(findNearest(setOf(StructureType.DOCK, StructureType.CUSTOMS_FERRY, StructureType.BRIDGE), r.worldX, r.worldY), "work", "fish", "Guiando barcas", "Piloting riverboats")
                            Vocation.BUILDER -> {
                                val site = incomplete.firstOrNull() ?: findNearest(setOf(StructureType.WORKSHOP, StructureType.FOREST_CAMP), r.worldX, r.worldY)
                                Quad5(site, "build", "wood", if (incomplete.isNotEmpty()) "Ergue ${site?.type?.namePt ?: "obra"}" else "Carpintaria e reparos", if (incomplete.isNotEmpty()) "Building ${site?.type?.nameEn ?: "site"}" else "Carpentry & upkeep")
                            }
                            Vocation.MINER_SMITH -> Quad5(findNearest(setOf(StructureType.MINE_FORGE, StructureType.QUARRY, StructureType.WORKSHOP), r.worldX, r.worldY), "craft", "ore", "Fundindo cobre e pedra", "Smelting ore & stone")
                            Vocation.MERCHANT -> Quad5(findNearest(setOf(StructureType.MARKET, StructureType.GRANARY), r.worldX, r.worldY), "craft", "food", "Negociando no mercado", "Trading at market")
                            Vocation.HEALER -> Quad5(findNearest(setOf(StructureType.CLINIC, StructureType.GARDEN), r.worldX, r.worldY), "heal", "food", "Colhendo ervas curativas", "Gathering healing herbs")
                            Vocation.SCHOLAR -> Quad5(findNearest(setOf(StructureType.LIBRARY, StructureType.SCHOOL, StructureType.TRADE_SCHOOL, StructureType.MONUMENT_ACADEMY), r.worldX, r.worldY), if (r.intelligence >= 76) "invent" else "study", "scroll", "Pesquisando e ensinando", "Researching & teaching")
                            Vocation.GUARD -> Quad5(findNearest(setOf(StructureType.GUARD_POST, StructureType.PALISADE, StructureType.PLAZA), r.worldX, r.worldY), "work", "", "Patrulhando fronteiras", "Patrolling borders")
                            Vocation.NONE -> {
                                val school = findNearest(setOf(StructureType.SCHOOL, StructureType.LIBRARY), r.worldX, r.worldY)
                                Quad5(school, if (school != null) "study" else "social", if (school != null) "scroll" else "", if (school != null) "Estudando na escola" else "Brincando na praça", if (school != null) "Studying at school" else "Playing at plaza")
                            }
                        }
                        val ox = (rng.nextFloat() - 0.5f) * 1.4f
                        val oy = (rng.nextFloat() - 0.5f) * 1.4f
                        val tx = ((site?.x ?: (w.plazaX + ((r.id * 3 + newDay) % 5) - 2))).toFloat() + ox
                        val ty = ((site?.y ?: (w.plazaY + ((r.id * 5 + newDay) % 5) - 2))).toFloat() + oy
                        r.copy(targetX = tx, targetY = ty, activityCode = act, carriedGood = good, statusPt = pt, statusEn = en)
                    }
                    TurnPhase.DISTRIBUTION -> {
                        val hub = findNearest(setOf(StructureType.MARKET, StructureType.GRANARY, StructureType.PLAZA), r.worldX, r.worldY)
                        r.copy(
                            targetX = (hub?.x?.toFloat() ?: homeX) + (rng.nextFloat() - 0.5f) * 1.3f,
                            targetY = (hub?.y?.toFloat() ?: homeY) + (rng.nextFloat() - 0.5f) * 1.3f,
                            activityCode = "eat", carriedGood = "food",
                            statusPt = "Pegando provisões", statusEn = "Collecting rations"
                        )
                    }
                    TurnPhase.CLOSING -> {
                        val socialSpot = if ((r.id + newDay) % 2 == 0) findNearest(setOf(StructureType.TAVERN, StructureType.PLAZA), r.worldX, r.worldY) else null
                        if (socialSpot != null && r.age >= 16) {
                            r.copy(
                                targetX = socialSpot.x.toFloat() + (rng.nextFloat() - 0.5f) * 1.8f,
                                targetY = socialSpot.y.toFloat() + (rng.nextFloat() - 0.5f) * 1.8f,
                                activityCode = "social", carriedGood = "",
                                statusPt = "Conversando à noite", statusEn = "Evening socializing"
                            )
                        } else {
                            r.copy(
                                targetX = homeX + (rng.nextFloat() - 0.5f) * 0.9f,
                                targetY = homeY + (rng.nextFloat() - 0.5f) * 0.9f,
                                activityCode = "sleep", carriedGood = "",
                                statusPt = "Recolhido para descansar", statusEn = "Resting at home"
                            )
                        }
                    }
                }
            }
        }
    }

    private data class Quad5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
}
