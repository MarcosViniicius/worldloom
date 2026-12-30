package com.milmargens.sim

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class FamilyMemberInput(
    val name: String,
    val age: Int,
    val vocation: Vocation,
    val trait1: ResidentTrait = ResidentTrait.DEDICATED,
    val trait2: ResidentTrait = ResidentTrait.CURIOUS,
    val outfitHex: Long = 0xFF00685FL,
    val relationRole: String = "founder" // "founder", "partner", "child", "elder"
)

object SocietyAndRivalsEngine {

    /**
     * Checks whether a bright/inspired citizen discovers a real, permanent technology from
     * InventionCatalog matching the current Era (16 concrete inventions across Eras 1–6).
     */
    fun tryDiscoverInvention(
        w: WorldSnapshot,
        resident: Resident,
        rng: DeterministicRng,
        nowMs: Long
    ): Pair<InventionDefinition, InventionRecord>? {
        if (w.firstFlood.active) return null
        val discoveredIds = w.inventions.map { it.inventionId }.toSet()
        val eligible = InventionCatalog.all.filter { it.era <= w.era && it.id !in discoveredIds }
        if (eligible.isEmpty()) return null

        val hasSchool = w.structures.any {
            (it.type == StructureType.SCHOOL || it.type == StructureType.LIBRARY || it.type == StructureType.MONUMENT_ACADEMY) &&
                it.isComplete && it.ownerCityId == 0
        }
        val chance = when {
            resident.inspiredDays > 0 && resident.intelligence >= 64 -> 0.28f
            resident.intelligence >= 84 -> 0.12f
            resident.intelligence >= 74 && (hasSchool || resident.trait1 == ResidentTrait.CURIOUS || resident.trait2 == ResidentTrait.CURIOUS) -> 0.06f
            else -> 0f
        }
        if (chance <= 0f || rng.nextFloat() >= chance) return null

        val vocationMatches = eligible.filter { it.vocation == resident.vocation }
        val pool = if (vocationMatches.isNotEmpty()) vocationMatches else eligible
        val chosen = pool[rng.nextInt(pool.size)]
        val record = InventionRecord(
            inventionId = chosen.id,
            inventorName = resident.name,
            inventorId = resident.id,
            dayDiscovered = w.day,
            era = w.era
        )
        return chosen to record
    }

    /**
     * Evolves organic friendships, mentorships, and rivalries between citizens who live,
     * work, or protest near each other.
     */
    fun evolveSocialBonds(
        residents: List<Resident>,
        protestActive: Boolean,
        day: Int,
        rng: DeterministicRng
    ): List<Resident> {
        val living = residents.filter { it.isAlive }
        if (living.size < 2 || day % 2 != 0) return residents

        val map = residents.associateBy { it.id }.toMutableMap()
        val pairCount = min(3, living.size / 2)
        repeat(pairCount) {
            val a = living[rng.nextInt(living.size)]
            val b = living.filter { it.id != a.id }
                .minByOrNull { abs(it.worldX - a.worldX) + abs(it.worldY - a.worldY) } ?: return@repeat
            val dist = abs(a.worldX - b.worldX) + abs(a.worldY - b.worldY)
            if (dist > 14f) return@repeat

            val curA = map[a.id] ?: return@repeat
            val curB = map[b.id] ?: return@repeat
            val clash = protestActive && (curA.trait1 == ResidentTrait.REBEL || curB.trait1 == ResidentTrait.REBEL)
            val mentor = abs(curA.age - curB.age) >= 16 && curA.vocation == curB.vocation && curA.vocation != Vocation.NONE
            val kind = when {
                curA.partnerId == curB.id -> "partner"
                clash -> "rival"
                mentor -> "mentor"
                else -> "friend"
            }
            val delta = if (clash) -14 else +12

            fun mergeBond(owner: Resident, other: Resident): Resident {
                val existing = owner.bonds.find { it.otherId == other.id }
                val updatedBond = if (existing != null) {
                    existing.copy(kind = kind, affinity = (existing.affinity + delta).coerceIn(-100, 100))
                } else {
                    SocialBond(other.id, other.name, kind, if (clash) -25 else 35)
                }
                val newBonds = (listOf(updatedBond) + owner.bonds.filterNot { it.otherId == other.id }).take(6)
                val addMem = existing == null && (kind == "friend" || kind == "mentor" || kind == "rival")
                val memPt = when (kind) {
                    "mentor" -> "Dia $day: trocou ofício com ${other.name}"
                    "rival" -> "Dia $day: discordou de ${other.name} na praça"
                    else -> "Dia $day: firmou amizade com ${other.name}"
                }
                val memEn = when (kind) {
                    "mentor" -> "Day $day: shared craft mastery with ${other.name}"
                    "rival" -> "Day $day: clashed with ${other.name} at the plaza"
                    else -> "Day $day: became friends with ${other.name}"
                }
                return owner.copy(
                    bonds = newBonds,
                    memoriesPt = if (addMem) (listOf(memPt) + owner.memoriesPt).take(8) else owner.memoriesPt,
                    memoriesEn = if (addMem) (listOf(memEn) + owner.memoriesEn).take(8) else owner.memoriesEn
                )
            }

            map[curA.id] = mergeBond(curA, curB)
            map[curB.id] = mergeBond(curB, curA)
        }
        return residents.map { map[it.id] ?: it }
    }

    /**
     * Autonomous Rival AI: advances rival economies, dispatches physical TradeConvoys,
     * spawns/clashes MilitarySquads during border disputes, and handles siege territory shifts
     * while preserving families (zero family deletion).
     */
    fun stepRivalsSquadsAndConvoys(
        w: WorldSnapshot,
        nowMs: Long
    ): SimulationStepResult {
        if (w.firstFlood.active || w.neighbors.isEmpty()) return SimulationStepResult(w)

        val rng = DeterministicRng(w.seed + w.day * 9431L + 7L)
        val neighbors = w.neighbors.toMutableList()
        val squads = w.squads.toMutableList()
        val convoys = w.convoys.toMutableList()
        val chronicle = w.chronicle.toMutableList()
        val vfx = mutableListOf<VfxEvent>()
        val unlocked = mutableSetOf<String>()
        var nextId = w.nextEntityId
        var treasury = w.treasury
        var coinsEmitted = w.coinsEmitted
        var territoryR = w.playerTerritoryRadius
        var bannerPt: String? = null
        var bannerEn: String? = null
        var soundCue: String? = null

        val playerHasShieldWall = w.hasInvention("inv_shield_wall")
        val playerGuardCount = w.structures.count {
            (it.type == StructureType.GUARD_POST || it.type == StructureType.PALISADE) && it.isComplete && it.ownerCityId == 0
        }
        val compassMult = if (w.hasInvention("inv_river_compass")) 1.35f else 1.0f
        val craneMult = if (w.hasInvention("inv_harbor_crane")) 1.45f else 1.0f

        // 1. Update rival personalities, passive relations & spawn convoys / squads
        for (i in neighbors.indices) {
            var city = neighbors[i]
            val treasuryGain = (city.population / 3) + (if (city.hasTradeRoute) 6 else 2)
            if (w.mode == GameMode.STORY) city = city.copy(treasury = min(999, city.treasury + treasuryGain))

            // Autonomous expansionist diplomacy tension if peace is not forced
            if (!w.constitution.permanentPeace && !city.isAllied && !city.federationMember && !city.hasDispute) {
                if (city.personality == "expansionist" && city.relation <= -25 && w.day % 19 == 0 && rng.nextFloat() < 0.35f) {
                    city = city.copy(hasDispute = true, relation = max(-100, city.relation - 15))
                    bannerPt = "${city.name} iniciou disputa de fronteira!"
                    bannerEn = "${city.name} launched a border dispute!"
                    soundCue = "clash"
                    chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "diplomacy", bannerPt, bannerEn, city.x, city.y))
                }
            }
            if (w.constitution.permanentPeace && city.hasDispute) {
                city = city.copy(hasDispute = false)
            }

            // Spawn physical Trade Convoy if trade route active
            if (w.mode == GameMode.STORY && city.hasTradeRoute && !city.isEmbargoed && !city.hasDispute) {
                val activeConvoysForCity = convoys.count { it.toCityId == city.id || it.fromCityId == city.id }
                if (activeConvoysForCity == 0 && w.day % 4 == 0) {
                    val value = ((10 + city.era * 3 + if (city.jointBridgeBuilt) 8 else 0) * compassMult * craneMult).toInt()
                    convoys += TradeConvoy(
                        id = nextId++,
                        fromCityId = 0,
                        toCityId = city.id,
                        cargoPt = city.specialtyPt,
                        cargoEn = city.specialtyEn,
                        escrowCoins = value,
                        bannerHex = city.bannerColorHex,
                        x = w.plazaX.toFloat(),
                        y = w.plazaY.toFloat(),
                        targetX = city.x.toFloat(),
                        targetY = city.y.toFloat(),
                        returning = false
                    )
                    unlocked += "react_trade_convoy"
                }
            }

            // Spawn Military Squads when in active dispute
            if (city.hasDispute && !w.constitution.permanentPeace) {
                val midX = (w.plazaX + city.x) * 0.5f
                val midY = (w.plazaY + city.y) * 0.5f
                val hasPlayerSquad = squads.any { it.ownerCityId == 0 && it.targetCityId == city.id }
                val hasRivalSquad = squads.any { it.ownerCityId == city.id }
                if (!hasPlayerSquad) {
                    val baseStr = 85 + playerGuardCount * 18 + (if (playerHasShieldWall) 35 else 0)
                    squads += MilitarySquad(
                        id = nextId++,
                        ownerCityId = 0,
                        targetCityId = city.id,
                        bannerHex = 0xFF00685FL,
                        strength = baseStr,
                        x = w.plazaX.toFloat(),
                        y = w.plazaY.toFloat(),
                        targetX = midX,
                        targetY = midY
                    )
                }
                if (!hasRivalSquad) {
                    val rivalStr = 78 + city.era * 12 + (if (city.personality == "expansionist") 20 else 0)
                    squads += MilitarySquad(
                        id = nextId++,
                        ownerCityId = city.id,
                        targetCityId = 0,
                        bannerHex = city.bannerColorHex,
                        strength = rivalStr,
                        x = city.x.toFloat(),
                        y = city.y.toFloat(),
                        targetX = midX,
                        targetY = midY
                    )
                }
            }
            neighbors[i] = city
        }

        // 2. Resolve Trade Convoy arrivals (round-trip profit delivery)
        val updatedConvoys = mutableListOf<TradeConvoy>()
        for (c in convoys) {
            val city = neighbors.find { it.id == c.toCityId || it.id == c.fromCityId }
            if (city == null || !city.hasTradeRoute || city.isEmbargoed || city.hasDispute) continue
            val dist = hypot((c.targetX - c.x).toDouble(), (c.targetY - c.y).toDouble()).toFloat()
            if (dist < 2.2f) {
                if (!c.returning) {
                    updatedConvoys += c.copy(targetX = w.plazaX.toFloat(), targetY = w.plazaY.toFloat(), returning = true)
                } else {
                    treasury += c.escrowCoins
                    coinsEmitted += c.escrowCoins
                    vfx += VfxEvent(nextId++, "inspire", w.plazaX.toFloat(), w.plazaY.toFloat(), 2.2f, nowMs, 1100L)
                    if (soundCue == null) soundCue = "coin"
                }
            } else {
                updatedConvoys += c
            }
        }

        // 3. Resolve Military Squad clashes & border sieges (non-destructive to families)
        val activeDisputeCityIds = neighbors.filter { it.hasDispute }.map { it.id }.toSet()
        val survivingSquads = squads.filter { s ->
            if (s.ownerCityId == 0) s.targetCityId in activeDisputeCityIds
            else s.ownerCityId in activeDisputeCityIds
        }.toMutableList()

        val playerSquads = survivingSquads.filter { it.ownerCityId == 0 }
        val rivalSquads = survivingSquads.filter { it.ownerCityId != 0 }
        val toRemove = mutableSetOf<Int>()

        for (ps in playerSquads) {
            val rs = rivalSquads.find { it.ownerCityId == ps.targetCityId && it.id !in toRemove }
            val cityIdx = neighbors.indexOfFirst { it.id == ps.targetCityId }
            if (cityIdx < 0) { toRemove += ps.id; continue }
            val rivalCity = neighbors[cityIdx]

            if (rs != null && hypot((ps.x - rs.x).toDouble(), (ps.y - rs.y).toDouble()) < 4.5) {
                unlocked += "react_border_siege"
                val dmgToRival = rng.nextInt(18, 34) + (ps.strength / 12)
                val dmgToPlayer = rng.nextInt(16, 30) + (rs.strength / 12)
                val pIdx = survivingSquads.indexOfFirst { it.id == ps.id }
                val rIdx = survivingSquads.indexOfFirst { it.id == rs.id }
                val newPStr = ps.strength - dmgToPlayer
                val newRStr = rs.strength - dmgToRival
                vfx += VfxEvent(nextId++, "clash", (ps.x + rs.x) * 0.5f, (ps.y + rs.y) * 0.5f, 3.2f, nowMs, 1500L)
                soundCue = "clash"

                if (newPStr <= 0) toRemove += ps.id else if (pIdx >= 0) survivingSquads[pIdx] = ps.copy(strength = newPStr, isClashing = true)
                if (newRStr <= 0) {
                    toRemove += rs.id
                    if (pIdx >= 0 && ps.id !in toRemove) {
                        survivingSquads[pIdx] = survivingSquads[pIdx].copy(
                            targetX = rivalCity.x.toFloat(),
                            targetY = rivalCity.y.toFloat(),
                            isClashing = false,
                            siegeDays = ps.siegeDays + 1
                        )
                    }
                } else if (rIdx >= 0) {
                    survivingSquads[rIdx] = rs.copy(strength = newRStr, isClashing = true)
                }
            } else if (rs == null) {
                // Player squad advancing on rival border -> 3 siege days wins border strip & truce!
                val dToRival = hypot((ps.x - rivalCity.x).toDouble(), (ps.y - rivalCity.y).toDouble())
                val pIdx = survivingSquads.indexOfFirst { it.id == ps.id }
                if (dToRival < 6.5 && pIdx >= 0) {
                    val nextSiege = ps.siegeDays + 1
                    if (nextSiege >= 3) {
                        territoryR = min(26, territoryR + 2)
                        neighbors[cityIdx] = rivalCity.copy(
                            hasDispute = false,
                            territoryRadius = max(7, rivalCity.territoryRadius - 2),
                            relation = max(-60, rivalCity.relation + 10)
                        )
                        toRemove += ps.id
                        bannerPt = "Fronteira conquistada contra ${rivalCity.name}! Trégua firmada (+2 raio)."
                        bannerEn = "Border secured against ${rivalCity.name}! Truce signed (+2 radius)."
                        soundCue = "era"
                        vfx += VfxEvent(nextId++, "peace", rivalCity.x.toFloat(), rivalCity.y.toFloat(), 5f, nowMs, 1800L)
                        chronicle.add(0, ChronicleEntry(nextId++, w.day, w.season, w.era, "diplomacy", bannerPt, bannerEn, rivalCity.x, rivalCity.y))
                    } else {
                        survivingSquads[pIdx] = ps.copy(siegeDays = nextSiege, targetX = rivalCity.x.toFloat(), targetY = rivalCity.y.toFloat())
                    }
                }
            }
        }

        val finalSquads = survivingSquads.filterNot { it.id in toRemove }

        return SimulationStepResult(
            snapshot = w.copy(
                neighbors = neighbors,
                squads = finalSquads,
                convoys = updatedConvoys,
                treasury = treasury,
                coinsEmitted = coinsEmitted,
                playerTerritoryRadius = territoryR,
                chronicle = chronicle.take(45),
                nextEntityId = nextId
            ),
            vfx = vfx,
            unlockedCodexIds = unlocked,
            bannerPt = bannerPt,
            bannerEn = bannerEn,
            soundCue = soundCue
        )
    }

    /**
     * Smooth 60 FPS continuous spatial stepping for physical MilitarySquads and TradeConvoys.
     */
    fun stepSquadsAndConvoysRealtime(w: WorldSnapshot, dtSec: Float, speedMult: Int): WorldSnapshot {
        if (w.squads.isEmpty() && w.convoys.isEmpty()) return w
        val squadStep = 2.4f * dtSec * (0.7f + speedMult * 0.25f)
        val convoyStep = 3.1f * dtSec * (0.7f + speedMult * 0.25f)

        val movedSquads = w.squads.map { s ->
            val dx = s.targetX - s.x
            val dy = s.targetY - s.y
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist > 0.15f) {
                val move = min(dist, squadStep)
                s.copy(x = s.x + (dx / dist) * move, y = s.y + (dy / dist) * move)
            } else s
        }
        val movedConvoys = w.convoys.map { c ->
            val dx = c.targetX - c.x
            val dy = c.targetY - c.y
            val dist = hypot(dx.toDouble(), dy.toDouble()).toFloat()
            if (dist > 0.15f) {
                val move = min(dist, convoyStep)
                c.copy(x = c.x + (dx / dist) * move, y = c.y + (dy / dist) * move)
            } else c
        }
        return w.copy(squads = movedSquads, convoys = movedConvoys)
    }

    /**
     * 15+ contextual Plaza Audiences responding to current taxes, trade, era, and citizens.
     */
    fun generateRichAudience(w: WorldSnapshot, rng: DeterministicRng): AudienceEvent {
        val people = w.livingResidents()
        val speaker = people.getOrNull(DeterministicRng(w.seed + w.day * 313L).nextInt(people.size))?.name ?: "Lia Moura"
        val rivalName = w.neighbors.firstOrNull()?.name ?: "Porto Pedra"
        val pool = listOf(
            AudienceEvent("guild_dock", speaker, "Guilda dos Barqueiros", "Boaters Guild", "Isenção no Cais por Madeira", "Dock Tariff Break for Timber", "Os barqueiros trazem +20 madeira se a Tarifa cair para 0%.", "Boaters offer +20 wood if Market Tariff drops to 0%.", options = listOf(
                AudienceOption("accept", "Aceitar (+20 Mad)", "Accept (+20 Wood)", "Tarifa → 0% · +6 Confiança", "Tariff → 0% · +6 Trust"),
                AudienceOption("compromise", "Meio-termo (+8 Mad)", "Compromise (+8 Wood)", "Mantém tarifa · +3 Confiança", "Keep tariff · +3 Trust"),
                AudienceOption("deny", "Recusar", "Decline", "+8$ · -4 Confiança", "+8$ · -4 Trust")
            )),
            AudienceEvent("forge_bellows", speaker, "Mestre da Forja", "Master Smith", "Fole Hidráulico Experimental", "Experimental Water Bellows", "Pede 25 moedas do cofre para acelerar Metal & Ofícios.", "Requests 25 treasury coins to boost Metal & Crafts.", options = listOf(
                AudienceOption("accept", "Financiar (-25$)", "Fund (-25$)", "+1 Marca Metal · +4 Metal", "+1 Metal Mark · +4 Metal"),
                AudienceOption("compromise", "Apoiar parcial", "Partial support", "+3 Confiança · +1 Ferram.", "+3 Trust · +1 Tool"),
                AudienceOption("deny", "Guardar cofre", "Save coins", "+8$ · -4 Confiança", "+8$ · -4 Trust")
            )),
            AudienceEvent("refugee_caravan", "Caravana do Sul", "Viajantes da Seca", "Drought Travelers", "Acolhimento na Margem", "Shelter on the Bank", "Viajantes trazem 12 pedras e 1 artesão em troca de 12 porções.", "Travelers offer 12 stone & 1 artisan for 12 portions of food.", options = listOf(
                AudienceOption("accept", "Acolher (-12 Com.)", "Welcome (-12 Food)", "+12 Pedra · +8 Confiança", "+12 Stone · +8 Trust"),
                AudienceOption("compromise", "Troca parcial", "Partial trade", "+8 Madeira · +3 Confiança", "+8 Wood · +3 Trust"),
                AudienceOption("deny", "Fechar portões", "Close gates", "+8$ · -4 Confiança", "+8$ · -4 Trust")
            )),
            AudienceEvent("scholar_grant", speaker, "Círculo de Sábios", "Scholars Circle", "Bolsa de Inventores", "Inventors Stipend", "Investir 18 moedas na Biblioteca eleva a inteligência de todos.", "Investing 18 coins boosts intelligence across the city.", options = listOf(
                AudienceOption("accept", "Patrocinar (-18$)", "Sponsor (-18$)", "+8 Int geral · +20 Saber", "+8 City Int · +20 Knowledge"),
                AudienceOption("compromise", "Doar pergaminhos", "Donate scrolls", "+10 Saber · +3 Confiança", "+10 Knowledge · +3 Trust"),
                AudienceOption("deny", "Adiar verba", "Defer budget", "+6$ · -3 Confiança", "+6$ · -3 Trust")
            )),
            AudienceEvent("tax_petition", speaker, "Assembleia dos Ofícios", "Crafts Assembly", "Petição de Alívio Fiscal", "Tax Relief Petition", "Os artesãos pedem redução de 5% no imposto de ofício.", "Artisans ask for a 5% cut to the craft tax rate.", options = listOf(
                AudienceOption("accept", "Reduzir -5%", "Cut -5%", "+10 Confiança · +8 Humor", "+10 Trust · +8 Mood"),
                AudienceOption("compromise", "Isentar obras", "Grant relief", "+4 Confiança · +6 Madeira", "+4 Trust · +6 Wood"),
                AudienceOption("deny", "Manter imposto", "Hold rate", "+12$ · -6 Confiança", "+12$ · -6 Trust")
            )),
            AudienceEvent("rival_envoy", "Emissário de $rivalName", "Diplomacia da Bacia", "Basin Envoy", "Tratado de Navegação Livre", "Free Navigation Charter", "$rivalName propõe abrir canais fluviais compartilhados.", "$rivalName proposes opening shared river channels.", options = listOf(
                AudienceOption("accept", "Assinar Pacto", "Sign Charter", "+18 Relação · +14$", "+18 Relation · +14$"),
                AudienceOption("compromise", "Tarifa moderada", "Moderate toll", "+8 Relação · +8$", "+8 Relation · +8$"),
                AudienceOption("deny", "Fechar margem", "Close bank", "-10 Relação · +10 Pedra", "-10 Relation · +10 Stone")
            )),
            AudienceEvent("herb_harvest", speaker, "Curandeiros do Vale", "Valley Healers", "Colheita das Ervas Raras", "Rare Herb Harvest", "Expedição nas margens úmidas pede 10 moedas para abastecer a clínica.", "Wetland expedition asks 10 coins to stock clinic herbs.", options = listOf(
                AudienceOption("accept", "Equipar (-10$)", "Equip (-10$)", "+14 Ervas · Cura geral", "+14 Herbs · Heal all"),
                AudienceOption("compromise", "Voluntários", "Volunteers", "+6 Ervas · +3 Confiança", "+6 Herbs · +3 Trust"),
                AudienceOption("deny", "Recusar", "Decline", "+5$ · -3 Confiança", "+5$ · -3 Trust")
            )),
            AudienceEvent("night_lanterns", speaker, "Taverna da Margem", "Riverside Tavern", "Noite das Lanternas", "Night of Lanterns", "Pede 10 moedas e 8 comidas para acender lanternas no rio.", "Asks 10 coins & 8 food to light floating river lanterns.", options = listOf(
                AudienceOption("accept", "Celebrar!", "Celebrate!", "+12 Humor · +6 Confiança", "+12 Mood · +6 Trust"),
                AudienceOption("compromise", "Velas simples", "Simple candles", "+5 Humor · +2 Confiança", "+5 Mood · +2 Trust"),
                AudienceOption("deny", "Economizar", "Save funds", "+6$ · -4 Confiança", "+6$ · -4 Trust")
            )),
            AudienceEvent("quarry_vein", speaker, "Pedreiros da Serra", "Hill Masons", "Veio de Basalto & Cobre", "Basalt & Copper Seam", "Encontraram jazida profunda; precisam de ferramentas e madeira.", "Deep seam found; requires wood to brace tunnels.", options = listOf(
                AudienceOption("accept", "Escorar (-10 Mad)", "Brace (-10 Wood)", "+22 Pedra · +8 Metal", "+22 Stone · +8 Metal"),
                AudienceOption("compromise", "Extração leve", "Light dig", "+10 Pedra · +3 Metal", "+10 Stone · +3 Metal"),
                AudienceOption("deny", "Interditar", "Seal tunnel", "+4 Confiança", "+4 Trust")
            )),
            AudienceEvent("militia_drills", speaker, "Capitão da Guarda", "Guard Captain", "Treino de Escudos", "Shield Drills", "Treinar a guarda custa 15 moedas mas fortalece a defesa.", "Drilling the guard costs 15 coins but strengthens defense.", options = listOf(
                AudienceOption("accept", "Treinar (-15$)", "Drill (-15$)", "+1 Marca Defesa · +4 Conf.", "+1 Defense Mark · +4 Trust"),
                AudienceOption("compromise", "Ronda leve", "Light patrol", "+2 Confiança", "+2 Trust"),
                AudienceOption("deny", "Desmobilizar", "Stand down", "+10$ · -3 Confiança", "+10$ · -3 Trust")
            )),
            AudienceEvent("seed_exchange", speaker, "Hortelões da Várzea", "Floodplain Growers", "Sementes Resistentes", "Hardy Seeds", "Troca de sementes com ribeirinhos aumenta a colheita.", "Seed swap with riverfolk boosts seasonal harvest.", options = listOf(
                AudienceOption("accept", "Trocar (-8$)", "Swap (-8$)", "+24 Comida · +5 Confiança", "+24 Food · +5 Trust"),
                AudienceOption("compromise", "Amostra grátis", "Free sample", "+10 Comida", "+10 Food"),
                AudienceOption("deny", "Usar reserva", "Use local", "+4$", "+4$")
            )),
            AudienceEvent("fishermen_nets", speaker, "Pescadores do Canal", "Canal Fishers", "Cardume Migratório", "Migratory Shoal", "Um grande cardume passou; pedem 6 madeiras para novas jangadas.", "A huge shoal arrived; fishers ask 6 wood for rafts.", options = listOf(
                AudienceOption("accept", "Ceder (-6 Mad)", "Give (-6 Wood)", "+28 Comida · +10$", "+28 Food · +10$"),
                AudienceOption("compromise", "Emprestar barcos", "Loan boats", "+14 Comida", "+14 Food"),
                AudienceOption("deny", "Guardar madeira", "Keep timber", "-3 Confiança", "-3 Trust")
            )),
            AudienceEvent("bridge_toll", speaker, "Engenheiros de Ponte", "Bridge Engineers", "Pedágio da Ponte", "Bridge Toll Debate", "Cobrar pedágio enche o cofre, mas ponte livre agrada viajantes.", "Bridge tolls fill the treasury; free crossing delights travelers.", options = listOf(
                AudienceOption("accept", "Ponte Livre", "Free Crossing", "+10 Confiança · +10 Rel.", "+10 Trust · +10 Rel."),
                AudienceOption("compromise", "Pedágio leve", "Light toll", "+14$ · +2 Confiança", "+14$ · +2 Trust"),
                AudienceOption("deny", "Pedágio alto", "Heavy toll", "+26$ · -7 Confiança", "+26$ · -7 Trust")
            )),
            AudienceEvent("master_fair", speaker, "Oficina Central", "Central Workshop", "Feira de Ferramentas", "Toolmakers Fair", "Artesãos querem exportar excedente de ferramentas.", "Artisans want to export surplus tools for silver.", options = listOf(
                AudienceOption("accept", "Exportar (-2 Ferr.)", "Export (-2 Tools)", "+28$ · +6 Confiança", "+28$ · +6 Trust"),
                AudienceOption("compromise", "Vender local", "Sell locally", "+12$ · +4 Conforto", "+12$ · +4 Comfort"),
                AudienceOption("deny", "Estocar", "Stockpile", "+3 Ferramentas", "+3 Tools")
            )),
            AudienceEvent("youth_festival", speaker, "Escola das Margens", "Riverside School", "Torneio de Barcos", "Boat Regatta", "Os jovens organizaram uma regata de remo no rio.", "Youth organized a rowing regatta across the river.", options = listOf(
                AudienceOption("accept", "Premiar (-10$)", "Award (-10$)", "+15 Humor · +12 Saber", "+15 Mood · +12 Knowledge"),
                AudienceOption("compromise", "Aplaudir", "Cheer", "+6 Humor · +4 Saber", "+6 Mood · +4 Knowledge"),
                AudienceOption("deny", "Manter turno", "Keep shift", "+8 Madeira · -4 Humor", "+8 Wood · -4 Mood")
            ))
        )
        return pool[rng.nextInt(pool.size)]
    }

    fun resolveRichAudience(w: WorldSnapshot, optionId: String, nowMs: Long): SimulationStepResult {
        val aud = w.activeAudience ?: return SimulationStepResult(w)
        var treasury = w.treasury
        var wood = w.wood
        var stone = w.stone
        var food = w.foodFree
        var herbs = w.herbs
        var metal = w.metal
        var tools = w.tools
        var comfort = w.comfortGoods
        var knowledge = w.knowledgePoints
        var trust = w.trust
        var craftTax = w.craftTaxRate
        var tariff = w.marketTariffRate
        val spec = w.specializationMarks.toMutableMap()
        var residents = w.residents
        var neighbors = w.neighbors

        val msgPt: String
        val msgEn: String
        when (optionId) {
            "accept" -> {
                when (aud.id) {
                    "guild_dock" -> { tariff = 0; wood += 20; trust = min(100, trust + 6) }
                    "forge_bellows" -> { treasury = max(0, treasury - 25); metal += 4; spec[SpecializationBranch.METAL_CRAFT.name] = min(5, (spec[SpecializationBranch.METAL_CRAFT.name] ?: 0) + 1); trust = min(100, trust + 4) }
                    "refugee_caravan" -> { food = max(0, food - 12); stone += 12; trust = min(100, trust + 8) }
                    "scholar_grant" -> { treasury = max(0, treasury - 18); knowledge += 20; residents = residents.map { if (it.isAlive) it.copy(intelligence = min(100, it.intelligence + 8)) else it } }
                    "tax_petition" -> { craftTax = max(0, craftTax - 5); trust = min(100, trust + 10); residents = residents.map { if (it.isAlive) it.copy(mood = min(100, it.mood + 8)) else it } }
                    "rival_envoy" -> { treasury += 14; neighbors = neighbors.map { it.copy(relation = min(100, it.relation + 18)) } }
                    "herb_harvest" -> { treasury = max(0, treasury - 10); herbs += 14; residents = residents.map { if (it.isAlive) it.copy(sickDays = 0, health = 100) else it } }
                    "night_lanterns" -> { treasury = max(0, treasury - 10); food = max(0, food - 8); trust = min(100, trust + 6); residents = residents.map { if (it.isAlive) it.copy(mood = min(100, it.mood + 12)) else it } }
                    "quarry_vein" -> { wood = max(0, wood - 10); stone += 22; metal += 8 }
                    "militia_drills" -> { treasury = max(0, treasury - 15); spec[SpecializationBranch.DEFENSE_ORDER.name] = min(5, (spec[SpecializationBranch.DEFENSE_ORDER.name] ?: 0) + 1); trust = min(100, trust + 4) }
                    "seed_exchange" -> { treasury = max(0, treasury - 8); food += 24; trust = min(100, trust + 5) }
                    "fishermen_nets" -> { wood = max(0, wood - 6); food += 28; treasury += 10 }
                    "bridge_toll" -> { trust = min(100, trust + 10); neighbors = neighbors.map { it.copy(relation = min(100, it.relation + 10)) } }
                    "master_fair" -> { tools = max(0, tools - 2); treasury += 28; trust = min(100, trust + 6) }
                    "youth_festival" -> { treasury = max(0, treasury - 10); knowledge += 12; residents = residents.map { if (it.isAlive) it.copy(mood = min(100, it.mood + 15)) else it } }
                    else -> { food = max(0, food - 10); stone += 10; trust = min(100, trust + 6) }
                }
                msgPt = "Audiência aprovada: ${aud.titlePt}."
                msgEn = "Audience approved: ${aud.titleEn}."
            }
            "compromise" -> {
                wood += 8; food += 6; knowledge += 5; comfort += 2; trust = min(100, trust + 3)
                msgPt = "Acordo equilibrado em '${aud.titlePt}'."
                msgEn = "Balanced compromise on '${aud.titleEn}'."
            }
            else -> {
                trust = max(10, trust - 4); treasury += 10
                msgPt = "Pedido recusado em '${aud.titlePt}'."
                msgEn = "Request declined in '${aud.titleEn}'."
            }
        }
        val updated = w.copy(
            activeAudience = null, treasury = treasury, wood = wood, stone = stone, foodFree = food,
            herbs = herbs, metal = metal, tools = tools, comfortGoods = comfort, knowledgePoints = knowledge,
            trust = trust, craftTaxRate = craftTax, marketTariffRate = tariff, specializationMarks = spec,
            residents = residents, neighbors = neighbors,
            chronicle = (listOf(ChronicleEntry(w.nextEntityId, w.day, w.season, w.era, "fiscal", msgPt, msgEn, w.plazaX, w.plazaY)) + w.chronicle).take(45),
            nextEntityId = w.nextEntityId + 1
        )
        return SimulationStepResult(updated, listOf(VfxEvent(updated.nextEntityId, "inspire", w.plazaX.toFloat(), w.plazaY.toFloat(), 4f, nowMs)), bannerPt = msgPt, bannerEn = msgEn, soundCue = "coin")
    }

    /**
     * Full diplomatic action suite: Trade, Alliance, Dynastic Marriage, Joint Bridge,
     * Basin Federation (Era 5+), Embargo, Dispute (War), and Truce.
     */
    fun performExtendedDiplomacy(w: WorldSnapshot, cityId: Int, action: String, nowMs: Long): SimulationStepResult {
        val idx = w.neighbors.indexOfFirst { it.id == cityId }
        if (idx < 0) return SimulationStepResult(w)
        val city = w.neighbors[idx]
        val list = w.neighbors.toMutableList()
        var treasury = w.treasury
        var stone = w.stone
        val unlocked = mutableSetOf<String>()
        var msgPt = ""
        var msgEn = ""
        var cue = "coin"
        var vfxKind = "peace"

        when (action) {
            "trade" -> {
                val toggle = !city.hasTradeRoute
                val escrow = if (toggle) min(10, treasury) else 0
                if (toggle) treasury -= escrow else treasury += city.tradeEscrowCoins
                list[idx] = city.copy(hasTradeRoute = toggle, tradeEscrowCoins = escrow, isEmbargoed = false, relation = min(100, city.relation + if (toggle) 12 else -4))
                msgPt = if (toggle) "Frota comercial aberta com ${city.name}!" else "Rota encerrada com ${city.name}."
                msgEn = if (toggle) "Trade fleet opened with ${city.name}!" else "Route closed with ${city.name}."
            }
            "alliance" -> {
                unlocked += "react_golden_peace"
                list[idx] = city.copy(isAllied = true, hasDispute = false, isEmbargoed = false, relation = min(100, city.relation + 25))
                msgPt = "Aliança selada com ${city.name}!"
                msgEn = "Alliance sealed with ${city.name}!"
                cue = "era"
            }
            "marriage" -> {
                unlocked += "react_dynastic_marriage"
                list[idx] = city.copy(dynasticTie = true, relation = min(100, city.relation + 22))
                msgPt = "Casamento dinástico celebrado com ${city.name}!"
                msgEn = "Dynastic marriage celebrated with ${city.name}!"
                cue = "festival"
            }
            "joint_bridge" -> {
                val free = w.mode == GameMode.FREE_SANDBOX
                if (!free && (treasury < 25 || stone < 8)) {
                    return SimulationStepResult(w, bannerPt = "Ponte Conjunta requer 25 moedas e 8 pedras.", bannerEn = "Joint Bridge requires 25 coins & 8 stone.")
                }
                if (!free) { treasury -= 25; stone -= 8 }
                list[idx] = city.copy(jointBridgeBuilt = true, hasTradeRoute = true, isEmbargoed = false, relation = min(100, city.relation + 20))
                msgPt = "Ponte Conjunta inaugurada ligando ${w.cityName} a ${city.name}!"
                msgEn = "Joint Bridge opened linking ${w.cityName} & ${city.name}!"
                cue = "build"
            }
            "federation" -> {
                if (w.era < 5 && w.mode != GameMode.FREE_SANDBOX) {
                    return SimulationStepResult(w, bannerPt = "Federação da Bacia libera na Era 5.", bannerEn = "Basin Federation unlocks in Era 5.")
                }
                if (!city.isAllied) {
                    return SimulationStepResult(w, bannerPt = "Sele Aliança com ${city.name} antes da Federação.", bannerEn = "Seal an Alliance with ${city.name} first.")
                }
                unlocked += "react_federation"
                list[idx] = city.copy(federationMember = true, hasTradeRoute = true, hasDispute = false, relation = 100)
                msgPt = "${city.name} integrou a Federação da Bacia!"
                msgEn = "${city.name} joined the Basin Federation!"
                cue = "era"
            }
            "embargo" -> {
                val emb = !city.isEmbargoed
                if (emb) treasury += city.tradeEscrowCoins
                list[idx] = city.copy(isEmbargoed = emb, hasTradeRoute = if (emb) false else city.hasTradeRoute, tradeEscrowCoins = 0, relation = max(-100, city.relation - 18))
                msgPt = if (emb) "Embargo imposto a ${city.name}." else "Embargo levantado."
                msgEn = if (emb) "Embargo placed on ${city.name}." else "Embargo lifted."
            }
            "dispute" -> {
                if (w.constitution.permanentPeace) {
                    return SimulationStepResult(w, bannerPt = "Paz Permanente está ativa na Constituição.", bannerEn = "Permanent Peace is active in Constitution.")
                }
                list[idx] = city.copy(hasDispute = true, isAllied = false, federationMember = false, hasTradeRoute = false, relation = max(-100, city.relation - 40))
                msgPt = "Disputa fronteiriça declarada contra ${city.name}! Esquadrões mobilizados!"
                msgEn = "Border conflict declared against ${city.name}! Squads mobilized!"
                cue = "clash"
                vfxKind = "clash"
            }
            "truce" -> {
                unlocked += "react_golden_peace"
                list[idx] = city.copy(hasDispute = false, relation = min(100, city.relation + 18))
                msgPt = "Trégua assinada com ${city.name}!"
                msgEn = "Truce signed with ${city.name}!"
            }
        }

        val updated = w.copy(
            treasury = treasury,
            stone = stone,
            neighbors = list,
            chronicle = (listOf(ChronicleEntry(w.nextEntityId, w.day, w.season, w.era, "diplomacy", msgPt, msgEn, city.x, city.y)) + w.chronicle).take(45),
            nextEntityId = w.nextEntityId + 1
        )
        return SimulationStepResult(updated, listOf(VfxEvent(updated.nextEntityId, vfxKind, city.x.toFloat(), city.y.toFloat(), 5f, nowMs)), unlocked, msgPt, msgEn, cue)
    }

    /**
     * Full Family Creator (1–8 members) with atomic validation:
     * - Non-empty family name & member names
     * - Partners must be >= 18 years old
     * - Children must be at least 16 years younger than the founding head (acyclic)
     */
    fun createCustomFamily(
        w: WorldSnapshot,
        familyName: String,
        members: List<FamilyMemberInput>,
        nowMs: Long
    ): SimulationStepResult {
        val cleanFamily = familyName.trim().ifBlank { "Casa Nova" }
        if (members.isEmpty() || members.size > 8) {
            return SimulationStepResult(w, bannerPt = "Escolha entre 1 e 8 integrantes.", bannerEn = "Choose between 1 and 8 members.")
        }
        val founder = members.first()
        for (m in members) {
            if (m.name.trim().isBlank()) {
                return SimulationStepResult(w, bannerPt = "Todo integrante precisa de um nome.", bannerEn = "Every member needs a name.")
            }
            if (m.relationRole == "partner" && m.age < 18) {
                return SimulationStepResult(w, bannerPt = "Parceiro(a) precisa ter 18 anos ou mais.", bannerEn = "Partner must be at least 18 years old.")
            }
            if (m.relationRole == "child" && founder.age - m.age < 16) {
                return SimulationStepResult(w, bannerPt = "Filho(a) deve ser ao menos 16 anos mais novo que o fundador.", bannerEn = "Child must be at least 16 years younger than founder.")
            }
        }

        // Find open dry tile near Plaza
        val rng = DeterministicRng(nowMs xor w.seed)
        var homeX = w.plazaX + 2
        var homeY = w.plazaY + 2
        outer@ for (rad in 2..14) {
            for (dy in -rad..rad) {
                for (dx in -rad..rad) {
                    val tx = (w.plazaX + dx).coerceIn(3, w.gridSize - 4)
                    val ty = (w.plazaY + dy).coerceIn(3, w.gridSize - 4)
                    if (w.elevation[w.idx(tx, ty)] in 2..3 && w.structures.none { it.x == tx && it.y == ty }) {
                        homeX = tx; homeY = ty; break@outer
                    }
                }
            }
        }

        var nextId = w.nextEntityId
        val hhId = (w.households.maxOfOrNull { it.id } ?: 0) + 1
        val household = Household(hhId, cleanFamily, homeX, homeY, coins = 18, houseLevel = 1)
        val houseStruct = Structure(nextId++, StructureType.HOUSE, homeX, homeY, 2, 2, builderName = founder.name.trim(), builtDay = w.day)

        val founderId = nextId++
        val created = mutableListOf<Resident>()
        var partnerId: Int? = null

        members.forEachIndexed { idx, draft ->
            val rid = if (idx == 0) founderId else nextId++
            if (idx > 0 && draft.relationRole == "partner" && partnerId == null) partnerId = rid
            val ox = (rng.nextFloat() - 0.5f) * 1.6f
            val oy = (rng.nextFloat() - 0.5f) * 1.6f
            val pLink = when {
                idx == 0 -> null
                draft.relationRole == "partner" -> founderId
                else -> null
            }
            val parentLink = if (idx > 0 && draft.relationRole == "child") founderId else null
            created += Resident(
                id = rid,
                name = draft.name.trim(),
                title = if (idx == 0) "Fundador(a)" else "",
                age = draft.age.coerceIn(1, 80),
                householdId = hhId,
                vocation = if (draft.age < 14) Vocation.NONE else draft.vocation,
                intelligence = 62 + rng.nextInt(0, 26),
                trait1 = draft.trait1,
                trait2 = draft.trait2,
                partnerId = pLink,
                parentId = parentLink,
                outfitHex = draft.outfitHex,
                worldX = homeX.toFloat() + ox,
                worldY = homeY.toFloat() + oy,
                targetX = homeX.toFloat(),
                targetY = homeY.toFloat(),
                statusPt = "Chegou em $cleanFamily",
                statusEn = "Settled in $cleanFamily",
                memoriesPt = listOf("Dia ${w.day}: fundou a linhagem $cleanFamily"),
                memoriesEn = listOf("Day ${w.day}: founded the $cleanFamily lineage")
            )
        }
        // Back-link founder's partnerId if a partner was included
        if (partnerId != null && created.isNotEmpty()) {
            created[0] = created[0].copy(partnerId = partnerId)
        }

        val msgPt = "Família $cleanFamily fundada com ${created.size} integrante(s)!"
        val msgEn = "$cleanFamily family founded with ${created.size} member(s)!"
        val updated = w.copy(
            households = w.households + household,
            structures = w.structures + houseStruct,
            residents = w.residents + created,
            chronicle = (listOf(ChronicleEntry(nextId++, w.day, w.season, w.era, "world", msgPt, msgEn, homeX, homeY)) + w.chronicle).take(45),
            nextEntityId = nextId
        )
        return SimulationStepResult(
            snapshot = updated,
            vfx = listOf(VfxEvent(nextId, "festival", homeX.toFloat(), homeY.toFloat(), 4f, nowMs, 1800L)),
            unlockedCodexIds = setOf("react_custom_family"),
            bannerPt = msgPt,
            bannerEn = msgEn,
            soundCue = "era"
        )
    }

    /**
     * Direct interactive map order: sends a specific resident directly to (gx, gy).
     */
    fun assignDirectMapOrder(w: WorldSnapshot, residentId: Int, gx: Int, gy: Int, nowMs: Long): SimulationStepResult {
        if (!w.inBounds(gx, gy)) return SimulationStepResult(w)
        val resident = w.residents.find { it.id == residentId } ?: return SimulationStepResult(w)
        val structAtSpot = w.structures.find { abs(it.x - gx) <= 1 && abs(it.y - gy) <= 1 }
        val labelPt = structAtSpot?.type?.namePt ?: "($gx, $gy)"
        val labelEn = structAtSpot?.type?.nameEn ?: "($gx, $gy)"

        val updatedResidents = w.residents.map { r ->
            if (r.id != residentId) r else r.copy(
                activeOrder = labelPt,
                orderTargetX = gx,
                orderTargetY = gy,
                targetX = gx.toFloat(),
                targetY = gy.toFloat(),
                activityCode = if (structAtSpot != null && !structAtSpot.isComplete) "build" else "work",
                statusPt = "Indo para $labelPt",
                statusEn = "Heading to $labelEn",
                memoriesPt = (listOf("Dia ${w.day}: recebeu missão em $labelPt") + r.memoriesPt).take(8),
                memoriesEn = (listOf("Day ${w.day}: dispatched to $labelEn") + r.memoriesEn).take(8)
            )
        }
        val msgPt = "${resident.name} partiu para $labelPt!"
        val msgEn = "${resident.name} dispatched to $labelEn!"
        return SimulationStepResult(
            snapshot = w.copy(residents = updatedResidents),
            vfx = listOf(VfxEvent(w.nextEntityId, "inspire", gx.toFloat(), gy.toFloat(), 2.5f, nowMs, 1300L)),
            unlockedCodexIds = setOf("react_direct_order"),
            bannerPt = msgPt,
            bannerEn = msgEn,
            soundCue = "click"
        )
    }

    /**
     * Resident visual & identity customization (rename, title, tunic outfit color).
     */
    fun customizeResident(
        w: WorldSnapshot,
        residentId: Int,
        newName: String,
        newTitle: String,
        newOutfitHex: Long
    ): SimulationStepResult {
        val cleanName = newName.trim()
        if (cleanName.isBlank()) return SimulationStepResult(w)
        val updated = w.copy(
            residents = w.residents.map { r ->
                if (r.id != residentId) r else r.copy(
                    name = cleanName,
                    title = newTitle.trim(),
                    outfitHex = newOutfitHex
                )
            }
        )
        return SimulationStepResult(
            snapshot = updated,
            bannerPt = "$cleanName atualizado(a)!",
            bannerEn = "$cleanName updated!",
            soundCue = "click"
        )
    }
}
