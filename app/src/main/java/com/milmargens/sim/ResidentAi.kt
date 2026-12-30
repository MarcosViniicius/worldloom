package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

internal object ResidentAi {
    data class Region(
        val x: Int,
        val y: Int,
        val residents: List<Resident>,
        val households: List<Household>,
        val profile: CivilizationProfile,
        val buildings: List<Structure>,
        val food: Int,
        val hostile: Boolean = false
    )

    data class Outcome(val residents: List<Resident>, val food: Int)

    fun step(world: WorldSnapshot): WorldSnapshot {
        val buildings = world.structures.groupBy { it.ownerCityId }
        val mine = stepRegion(world, Region(world.plazaX, world.plazaY, world.residents, world.households,
            world.profile, buildings[0].orEmpty(), world.foodFree, world.squads.any { it.isClashing }))
        val cities = world.neighbors.map { city ->
            val result = stepRegion(world, Region(city.x, city.y, city.residents, city.households, city.profile,
                buildings[city.id].orEmpty(), city.profile.stock.food, city.hasDispute))
            city.copy(residents = result.residents, profile = city.profile.copy(stock = city.profile.stock.copy(food = result.food)))
        }
        val nomads = world.nomads.map { band ->
            val result = stepRegion(world, Region(band.siteX, band.siteY, band.residents, band.households, band.culture,
                emptyList(), band.stock))
            band.copy(residents = result.residents, stock = result.food)
        }
        return world.copy(residents = mine.residents, foodFree = mine.food, neighbors = cities, nomads = nomads)
    }

    private fun stepRegion(world: WorldSnapshot, region: Region): Outcome {
        if (region.residents.isEmpty()) return Outcome(region.residents, region.food)
        val homes = region.households.associateBy { it.id }
        val people = region.residents.associateBy { it.id }
        val stations = region.buildings.groupBy { it.type }
        val crossings = region.buildings.asSequence().filter {
            it.isComplete && (it.type == StructureType.BRIDGE || it.type == StructureType.MONUMENT_BRIDGE)
        }.map { world.idx(it.x, it.y) }.toHashSet()
        val minute = SolarClock.minuteOfDay(world)
        val stamp = (world.day - 1) * 1440 + minute
        val hour = minute / 60
        var food = region.food

        val residents = region.residents.map { resident ->
            if (!resident.isAlive) return@map resident
            val x = resident.worldX.roundToInt().coerceIn(0, world.gridSize - 1)
            val y = resident.worldY.roundToInt().coerceIn(0, world.gridSize - 1)
            val i = world.idx(x, y)
            val home = homes[resident.householdId]
            val risk = world.fireTimer[i] > 0 || world.lava.getOrElse(i) { 0 } > 0 || world.floodTimer[i] > 2
            val rng = DeterministicRng(world.seed + resident.id * 1499L + stamp * 101L)
            val goal = resident.lifeGoal ?: initialGoal(resident)
            var bonds = resident.bonds
            val socialTarget = resident.partnerId?.let(people::get)?.takeIf { it.isAlive }
                ?: bonds.firstNotNullOfOrNull { people[it.otherId]?.takeIf { peer -> peer.isAlive && peer.id != resident.id } }
                ?: region.residents.getOrNull(rng.nextInt(region.residents.size))?.takeIf { it.id != resident.id && it.isAlive }
            val prey = if (resident.vocation in hunterVocations || resident.food < 35) world.faunaGroups.firstOrNull { herd ->
                !herd.species.predator && herd.count > 0 && abs(herd.x - x) + abs(herd.y - y) < 9 &&
                    herd.species.aquatic == (resident.vocation == Vocation.FISHER || resident.vocation == Vocation.BOATER)
            } else null
            val nearHazardMemory = resident.episodicMemories.any { it.kind == MemoryKind.HAZARD && world.day - it.day < 4 }
            val lowFood = (100 - resident.food).toFloat()
            val lowRest = (100 - resident.rest).toFloat()
            val night = hour < 6 || hour >= 21
            val guard = resident.vocation == Vocation.GUARD
            val traits = resident.trait1 to resident.trait2
            fun has(trait: ResidentTrait): Boolean = trait == traits.first || trait == traits.second

            var task = AgentAction.IDLE
            var utility = 5f
            // Urgent needs run on every tick. Stable regions stagger their decisions by resident ID,
            // then continue the selected routine between evaluations regardless of the camera.
            val decisionStride = when {
                risk || region.hostile || resident.food < 38 || resident.health < 45 -> 1
                region.profile.unrest > 0.35f || region.buildings.isEmpty() -> 2
                else -> 4
            }
            val seek = resident.lastActionMinute < 0 || resident.action == AgentAction.FLEE ||
                stamp / 15 % decisionStride == resident.id % decisionStride
            fun consider(action: AgentAction, score: Float) {
                val incentive = if (resident.action == action && stamp - resident.lastActionMinute < 60) 7f else 0f
                val adjustedScore = score + incentive + emotionalBias(resident.emotion, action)
                if (adjustedScore > utility) {
                    task = action
                    utility = adjustedScore
                }
            }

            if (seek) {
                if (risk) consider(AgentAction.FLEE, 160f + if (nearHazardMemory) 12f else 0f)
                if (food > 0) consider(AgentAction.EAT, lowFood * 1.13f + if (hour in 11..13 || hour == 18) 14f else 0f)
                consider(AgentAction.SLEEP, lowRest + if (night) 58f else -30f)
                if (resident.health < 65 && stations[StructureType.CLINIC] != null) {
                    consider(AgentAction.HEAL, (100 - resident.health) * 1.4f)
                }
                if (resident.age >= 14 && !night) {
                    consider(AgentAction.WORK, 39f + if (has(ResidentTrait.DEDICATED)) 15f else 0f)
                    if (prey != null) {
                        val hunting = if (prey.species.aquatic) AgentAction.FISH else AgentAction.HUNT
                        consider(hunting, 48f + lowFood * 0.33f + if (food < region.residents.size) 10f else 0f)
                    }
                    if (resident.vocation == Vocation.BUILDER && region.buildings.any { !it.isComplete }) {
                        consider(AgentAction.BUILD, 62f + if (goal == LifeGoal.WORKSHOP) 8f else 0f)
                    }
                    if (resident.vocation == Vocation.MERCHANT && stations[StructureType.MARKET] != null) {
                        consider(AgentAction.TRADE, 50f + if (region.profile.priceIndex > 1.2f) 9f else 0f)
                    }
                }
                if (socialTarget != null && !night) {
                    consider(AgentAction.SOCIALIZE, (100 - resident.social) * 0.90f + if (has(ResidentTrait.SOCIABLE)) 20f else 0f)
                    if (goal == LifeGoal.FAMILY && resident.partnerId == null && resident.age in 18..50 &&
                        socialTarget.age in 18..58 && socialTarget.partnerId == null && socialTarget.householdId != resident.householdId) {
                        consider(AgentAction.COURT, 46f + (100 - resident.social) * 0.5f)
                    }
                }
                if (hour in 7..16 && (resident.age < 16 || goal == LifeGoal.INVENT || resident.vocation == Vocation.SCHOLAR)) {
                    consider(AgentAction.STUDY, 37f + if (stations[StructureType.SCHOOL] != null || has(ResidentTrait.CURIOUS)) 19f else 0f)
                }
                if (hour in 6..17 && (goal == LifeGoal.EXPLORE || region.buildings.isEmpty())) {
                    consider(AgentAction.EXPLORE, 49f - if (nearHazardMemory) 18f else 0f)
                }
                if (guard) {
                    consider(AgentAction.PATROL, 57f + region.profile.crimeRate * 25f)
                    if (region.hostile) consider(AgentAction.FIGHT, 105f)
                } else if (resident.age >= 16 && resident.food < 47 && food > 0) {
                    val desperation = region.profile.giniIndex * 25f + region.profile.inflationRate.coerceAtLeast(0f) * 18f
                    consider(AgentAction.COMMIT_CRIME, lowFood * 0.85f + desperation + if (has(ResidentTrait.REBEL)) 21f else -16f)
                }
            } else task = resident.action

            fun site(kind: StructureType): Pair<Int, Int>? =
                stations[kind]?.firstOrNull { it.isComplete }?.let { it.x to it.y }
            val plaza = region.x to region.y
            val abode = home?.let { it.homeX to it.homeY } ?: plaza
            val retainDestination = task == resident.action && abs(resident.targetX - x) + abs(resident.targetY - y) > 1
            val destination = when (task) {
                AgentAction.FLEE -> destination(world, x, y, 6, rng, safe = true)
                AgentAction.SLEEP, AgentAction.IDLE -> abode
                AgentAction.HEAL -> site(StructureType.CLINIC) ?: abode
                AgentAction.EAT -> site(StructureType.GRANARY) ?: plaza
                AgentAction.BUILD -> region.buildings.firstOrNull { !it.isComplete }?.let { it.x to it.y } ?: plaza
                AgentAction.STUDY -> site(StructureType.SCHOOL) ?: site(StructureType.LIBRARY) ?: abode
                AgentAction.FISH, AgentAction.HUNT -> prey?.let { it.x.roundToInt() to it.y.roundToInt() } ?: plaza
                AgentAction.TRADE, AgentAction.COMMIT_CRIME -> site(StructureType.MARKET) ?: plaza
                AgentAction.SOCIALIZE, AgentAction.COURT -> socialTarget?.let { it.worldX.roundToInt() to it.worldY.roundToInt() } ?: plaza
                AgentAction.PATROL, AgentAction.FIGHT, AgentAction.EXPLORE ->
                    if (retainDestination) resident.targetX.roundToInt() to resident.targetY.roundToInt()
                    else destination(world, region.x, region.y, if (task == AgentAction.EXPLORE) 13 else 6, rng)
                AgentAction.WORK -> site(workplace(resident.vocation)) ?: plaza
            }
            val orderedX = resident.orderTargetX?.takeIf { resident.activeOrder != null && task != AgentAction.FLEE }
            val orderedY = resident.orderTargetY?.takeIf { orderedX != null }
            val tx = (orderedX ?: destination.first).coerceIn(0, world.gridSize - 1)
            val ty = (orderedY ?: destination.second).coerceIn(0, world.gridSize - 1)
            val arrived = abs(x - tx) + abs(y - ty) <= if (task == AgentAction.FISH) 2 else 1
            val completedOrder = arrived && orderedX != null
            val step = if (arrived) i else nextTile(world, x, y, tx, ty, crossings, rng)
            val newX = (step % world.gridSize).toFloat()
            val newY = (step / world.gridSize).toFloat()

                var hunger = resident.food - if (stamp / 15 % 4 == resident.id % 4) 2 else 0
            var rest = resident.rest - if (night || stamp / 15 % 2 == 0) 2 else 0
            var social = resident.social - if (stamp / 15 % 3 == resident.id % 3) 2 else 0
            val chronicStress = (pollutionAt(world, i) > 60 || resident.food < 12) && stamp / 15 % 4 == resident.id % 4
            var health = resident.health - when {
                risk -> 4
                chronicStress -> 2
                else -> 0
            }
            var records = resident.episodicMemories
            fun record(kind: MemoryKind, subject: Int? = null) {
                if (records.none { it.day == world.day && it.kind == kind && it.subjectId == subject }) {
                    records = (listOf(EpisodicMemory(world.day, minute, kind, subject)) + records).take(18)
                }
            }
            if (risk) record(MemoryKind.HAZARD)
            if (resident.food < 26) record(MemoryKind.HUNGER)
            val deceased = resident.partnerId?.let(people::get)?.takeIf { !it.isAlive }
            if (deceased != null) record(MemoryKind.LOSS, deceased.id)
            var xp = resident.skills
            var crimes = resident.criminalRecord
            var workTicks = resident.workTicksToday
            val targetId = if (task == AgentAction.COURT || task == AgentAction.SOCIALIZE) socialTarget?.id else prey?.id
            if (arrived && orderedX == null) when (task) {
                AgentAction.EAT -> if (food > 0 && hunger < 65) { food--; hunger += 44 }
                AgentAction.SLEEP -> {
                    rest += 11
                    if (!risk && hunger >= 40 && pollutionAt(world, i) <= 60) health += 2
                }
                AgentAction.HEAL -> health += 9
                AgentAction.SOCIALIZE, AgentAction.COURT -> {
                    social += 9
                    record(if (task == AgentAction.COURT) MemoryKind.COURTSHIP else MemoryKind.FRIENDSHIP, targetId)
                    if (socialTarget != null) {
                        val previous = bonds.firstOrNull { it.otherId == targetId }
                        val affinity = ((previous?.affinity ?: 0) + 4).coerceAtMost(100)
                        val kind = if (resident.partnerId == targetId) "partner" else "friend"
                        bonds = (listOf(SocialBond(socialTarget.id, socialTarget.name, kind, affinity)) + bonds.filterNot {
                            it.otherId == targetId
                        }).take(16)
                    }
                }
                AgentAction.FISH, AgentAction.HUNT -> if (prey != null && hunger < 80 && stamp / 15 % 4 == resident.id % 4) {
                    hunger += 12
                    food++
                }
                AgentAction.COMMIT_CRIME -> if (stamp / 15 % 4 == resident.id % 4 && food > 0) {
                    val caught = stations[StructureType.GUARD_POST] != null || region.residents.any { it.vocation == Vocation.GUARD && it.action == AgentAction.PATROL }
                    if (caught) {
                        crimes++
                        record(MemoryKind.CRIME)
                    } else {
                        food--
                        hunger += 22
                        crimes++
                    }
                }
                AgentAction.WORK, AgentAction.BUILD, AgentAction.STUDY, AgentAction.TRADE -> {
                    val parent = resident.parentId?.let(people::get)
                    val skill = if (task == AgentAction.STUDY && parent != null && resident.age < 20) parent.vocation else resident.vocation
                    val mentoring = parent != null && parent.isAlive && (parent.skills[skill] ?: parent.masteryXp) >= 20
                    if (stamp / 15 % 4 == resident.id % 4) {
                        xp = xp + (skill to ((xp[skill] ?: resident.masteryXp) + if (mentoring) 3 else 1).coerceAtMost(999))
                        if (mentoring) record(MemoryKind.APPRENTICESHIP, parent.id)
                    }
                    if (task != AgentAction.STUDY && resident.age >= 16) workTicks++
                }
                else -> Unit
            }
            val reachedGoal = when (goal) {
                LifeGoal.FAMILY -> resident.partnerId != null && region.residents.any { it.parentId == resident.id }
                LifeGoal.WORKSHOP -> region.buildings.any { it.type == StructureType.WORKSHOP && it.builderName == resident.name }
                LifeGoal.EXPLORE -> abs(x - region.x) + abs(y - region.y) >= 15 && !risk
                LifeGoal.INVENT -> resident.inventionsCount > 0
                LifeGoal.LEAD -> resident.id == region.profile.leaderId
            }
            if (reachedGoal) record(MemoryKind.MILESTONE)
            val emotion = when {
                records.any { it.kind == MemoryKind.LOSS && world.day - it.day <= 3 } -> ResidentEmotion.GRIEVING
                risk || hunger < 30 || health < 40 -> ResidentEmotion.ANXIOUS
                region.profile.unrest > 0.68f && resident.mood < 48 -> ResidentEmotion.ANGRY
                reachedGoal || task == AgentAction.STUDY && resident.intelligence > 70 -> ResidentEmotion.INSPIRED
                social >= 81 && hunger >= 67 -> ResidentEmotion.JOY
                else -> ResidentEmotion.CONTENT
            }
            resident.copy(
                food = hunger.coerceIn(0, 100), rest = rest.coerceIn(0, 100), social = social.coerceIn(0, 100),
                health = health.coerceIn(0, 100), emotion = emotion, skills = xp,
                bonds = bonds,
                lifeGoal = if (reachedGoal) LifeGoal.entries[(goal.ordinal + 1 + rng.nextInt(4)) % LifeGoal.entries.size] else goal,
                episodicMemories = records, action = task, actionTargetId = targetId,
                lastActionMinute = if (task != resident.action || resident.lastActionMinute < 0) stamp else resident.lastActionMinute,
                workTicksToday = workTicks, criminalRecord = crimes, previousX = resident.worldX, previousY = resident.worldY,
                worldX = newX, worldY = newY, targetX = tx.toFloat(), targetY = ty.toFloat(),
                activeOrder = if (completedOrder) null else resident.activeOrder,
                orderTargetX = if (completedOrder) null else resident.orderTargetX,
                orderTargetY = if (completedOrder) null else resident.orderTargetY,
                facingYaw = if (newX == resident.worldX && newY == resident.worldY) resident.facingYaw
                    else atan2(newX - resident.worldX, newY - resident.worldY),
                statusPt = task.pt, statusEn = task.en
            )
        }
        return Outcome(residents, food)
    }

    private fun initialGoal(resident: Resident): LifeGoal = when {
        resident.trait1 == ResidentTrait.AMBITIOUS || resident.trait2 == ResidentTrait.AMBITIOUS -> LifeGoal.LEAD
        resident.trait1 == ResidentTrait.ARTISAN -> LifeGoal.WORKSHOP
        resident.trait1 == ResidentTrait.CURIOUS -> LifeGoal.INVENT
        resident.trait2 == ResidentTrait.SOCIABLE -> LifeGoal.FAMILY
        else -> LifeGoal.entries[resident.id.mod(LifeGoal.entries.size)]
    }

    private fun emotionalBias(emotion: ResidentEmotion, action: AgentAction): Float = when (emotion) {
        ResidentEmotion.JOY -> if (action == AgentAction.SOCIALIZE || action == AgentAction.COURT) 10f else 0f
        ResidentEmotion.ANXIOUS -> when (action) {
            AgentAction.FLEE, AgentAction.HEAL -> 12f
            AgentAction.EXPLORE, AgentAction.HUNT -> -16f
            else -> 0f
        }
        ResidentEmotion.ANGRY -> if (action == AgentAction.FIGHT || action == AgentAction.COMMIT_CRIME) 14f else 0f
        ResidentEmotion.GRIEVING -> when (action) {
            AgentAction.SLEEP -> 9f
            AgentAction.COURT, AgentAction.TRADE -> -14f
            else -> 0f
        }
        ResidentEmotion.INSPIRED -> if (action == AgentAction.STUDY || action == AgentAction.BUILD) 12f else 0f
        ResidentEmotion.CONTENT -> 0f
    }

    private fun workplace(vocation: Vocation): StructureType = when (vocation) {
        Vocation.GROWER -> StructureType.GARDEN
        Vocation.FISHER -> StructureType.FISHERY
        Vocation.BOATER -> StructureType.DOCK
        Vocation.BUILDER -> StructureType.WORKSHOP
        Vocation.MINER_SMITH -> StructureType.MINE_FORGE
        Vocation.MERCHANT -> StructureType.MARKET
        Vocation.HEALER -> StructureType.CLINIC
        Vocation.SCHOLAR -> StructureType.SCHOOL
        Vocation.GUARD -> StructureType.GUARD_POST
        Vocation.NONE -> StructureType.PLAZA
    }

    private fun destination(world: WorldSnapshot, x: Int, y: Int, range: Int, rng: DeterministicRng, safe: Boolean = false): Pair<Int, Int> {
        var bestX = x
        var bestY = y
        var best = Float.NEGATIVE_INFINITY
        repeat(12) {
            val tx = (x + rng.nextInt(-range, range)).coerceIn(1, world.gridSize - 2)
            val ty = (y + rng.nextInt(-range, range)).coerceIn(1, world.gridSize - 2)
            val i = world.idx(tx, ty)
            if (world.elevation[i] < 2 || world.fireTimer[i] > 0 || world.lava.getOrElse(i) { 0 } > 0) return@repeat
            val score = if (safe) -world.floodTimer[i] * 10f - pollutionAt(world, i) * 0.1f
            else rng.nextFloat() * 10f
            if (score > best) {
                best = score
                bestX = tx
                bestY = ty
            }
        }
        return bestX to bestY
    }

    private fun nextTile(world: WorldSnapshot, x: Int, y: Int, tx: Int, ty: Int, crossings: Set<Int>, rng: DeterministicRng): Int {
        var best = world.idx(x, y)
        var bestScore = Float.MAX_VALUE
        for (dy in -1..1) for (dx in -1..1) {
            if (dx == 0 && dy == 0 || !world.inBounds(x + dx, y + dy)) continue
            val i = world.idx(x + dx, y + dy)
            if (world.elevation[i] < 2 && i !in crossings || world.lava.getOrElse(i) { 0 } > 0) continue
            val score = hypot((tx - x - dx).toFloat(), (ty - y - dy).toFloat()) +
                (if (world.fireTimer[i] > 0) 50 else 0) + world.floodTimer[i] * 0.8f + rng.nextFloat() * 0.17f
            if (score < bestScore) {
                best = i
                bestScore = score
            }
        }
        return best
    }

    private fun pollutionAt(world: WorldSnapshot, i: Int): Int = EcosystemEngine.pollutionAt(world, i)

    private val hunterVocations = setOf(Vocation.FISHER, Vocation.BOATER, Vocation.GROWER)
}
