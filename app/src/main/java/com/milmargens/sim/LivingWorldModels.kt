package com.milmargens.sim

import kotlinx.serialization.Serializable

@Serializable
enum class AgentAction(val pt: String, val en: String) {
    IDLE("Descansando", "Resting"), WORK("Trabalhando", "Working"),
    EAT("Comendo", "Eating"), SLEEP("Dormindo", "Sleeping"),
    BUILD("Construindo", "Building"), FISH("Pescando", "Fishing"),
    HUNT("Caçando", "Hunting"), TRADE("Negociando", "Trading"),
    SOCIALIZE("Conversando", "Socializing"), COURT("Cortejando", "Courting"),
    STUDY("Estudando", "Studying"), EXPLORE("Explorando", "Exploring"),
    COMMIT_CRIME("Furtando", "Stealing"), PATROL("Patrulhando", "Patrolling"),
    FLEE("Fugindo", "Fleeing"), FIGHT("Lutando", "Fighting"), HEAL("Em tratamento", "Receiving care")
}

@Serializable
enum class ResidentEmotion(val pt: String, val en: String) {
    JOY("Alegria", "Joy"), CONTENT("Contentamento", "Contentment"),
    ANXIOUS("Ansiedade", "Anxiety"), ANGRY("Raiva", "Anger"),
    GRIEVING("Luto", "Grief"), INSPIRED("Inspiração", "Inspiration")
}

@Serializable
enum class LifeGoal(val pt: String, val en: String) {
    WORKSHOP("Fundar uma oficina", "Found a workshop"),
    FAMILY("Formar uma família", "Start a family"),
    EXPLORE("Explorar novas margens", "Explore new shores"),
    LEAD("Liderar uma cidade", "Lead a city"),
    INVENT("Inventar uma técnica", "Invent a technique")
}

@Serializable
enum class MemoryKind(val pt: String, val en: String, val valence: Int) {
    HUNGER("Passou fome", "Went hungry", -1),
    HAZARD("Escapou de um desastre", "Escaped a disaster", -1),
    LOSS("Perdeu alguém próximo", "Lost someone close", -1),
    FRIENDSHIP("Fortaleceu um vínculo", "Strengthened a bond", 1),
    COURTSHIP("Cortejou alguém", "Courted someone", 1),
    APPRENTICESHIP("Aprendeu com a família", "Learned from family", 1),
    MILESTONE("Alcançou uma meta", "Reached a goal", 1),
    CRIME("Foi punido por furto", "Was punished for theft", -1),
    MIGRATION("Mudou de comunidade", "Moved to a new community", 1)
}

@Serializable
data class EpisodicMemory(
    val day: Int,
    val minute: Int,
    val kind: MemoryKind,
    val subjectId: Int? = null
)

@Serializable
enum class ArchitecturalStyle(val pt: String, val en: String, val bannerHex: Long) {
    RIVERINE("Ribeirinha", "Riverine", 0xFF0072B2L),
    HIGHLAND("Serrana", "Highland", 0xFFCC79A7L),
    MERCANTILE("Mercantil", "Mercantile", 0xFFE69F00L),
    BOREAL("Nômade", "Boreal", 0xFF009E73L)
}

@Serializable
data class CityStock(
    val food: Int = 36,
    val wood: Int = 20,
    val ore: Int = 9,
    val tools: Int = 5
) {
    fun quantity(good: CargoGood): Int = when (good) {
        CargoGood.FOOD -> food
        CargoGood.WOOD -> wood
        CargoGood.ORE -> ore
        CargoGood.TOOLS -> tools
    }

    fun add(good: CargoGood, amount: Int): CityStock = when (good) {
        CargoGood.FOOD -> copy(food = food + amount)
        CargoGood.WOOD -> copy(wood = wood + amount)
        CargoGood.ORE -> copy(ore = ore + amount)
        CargoGood.TOOLS -> copy(tools = tools + amount)
    }
}

@Serializable
data class EconomicSample(
    val day: Int,
    val priceIndex: Float,
    val inflationRate: Float,
    val giniIndex: Float,
    val averageWage: Float,
    val population: Int,
    val treasury: Int,
    val crimes: Int
)

@Serializable
data class CivilizationProfile(
    val style: ArchitecturalStyle = ArchitecturalStyle.RIVERINE,
    val languageSeed: Long = 0,
    val languagePrefix: String = "Mar",
    val traditions: List<String> = emptyList(),
    val leaderId: Int? = null,
    val government: GovernmentRegime = GovernmentRegime.DIRECT_ADMIN,
    val laws: Map<String, Int> = emptyMap(),
    val taxRate: Int = 10,
    val stock: CityStock = CityStock(),
    val firmsCash: Int = 0,
    val priceIndex: Float = 1f,
    val inflationRate: Float = 0f,
    val giniIndex: Float = 0f,
    val averageWage: Float = 0f,
    val crimeRate: Float = 0f,
    val unrest: Float = 0f,
    val rebellionRisk: Float = 0f,
    val diplomacy: Map<Int, Int> = emptyMap(),
    val history: List<EconomicSample> = emptyList(),
    val protectorCityId: Int? = null,
    val rebelOriginId: Int? = null
)

@Serializable
data class CityAdministration(
    val reserves: Int = 0,
    val water: Int = 40,
    val stone: Int = 18,
    val herbs: Int = 6,
    val comfort: Int = 0,
    val trust: Int = 75,
    val tariff: Int = 5,
    val propertyTax: Int = 1,
    val exemptVocation: Vocation? = null,
    val budget: BudgetAllocation = BudgetAllocation(),
    val constitution: WorldConstitution = WorldConstitution(),
    val inventions: List<InventionRecord> = emptyList(),
    val knowledge: Int = 0,
    val specialization: Map<String, Int> = emptyMap()
)

@Serializable
data class NomadBand(
    val id: Int,
    val siteX: Int,
    val siteY: Int,
    val daysSettled: Int,
    val stock: Int,
    val culture: CivilizationProfile,
    val households: List<Household>,
    val residents: List<Resident>
)

@Serializable
enum class FaunaSpecies(val pt: String, val en: String, val predator: Boolean = false, val aquatic: Boolean = false) {
    DEER("Cervo", "Deer"), BOAR("Javali", "Boar"), WOLF("Lobo", "Wolf", predator = true),
    BEAR("Urso", "Bear", predator = true), CATTLE("Gado", "Cattle"),
    FISH_SHOAL("Cardume", "Fish shoal", aquatic = true), EAGLE("Águia", "Eagle", predator = true)
}

@Serializable
enum class FaunaState(val pt: String, val en: String) {
    GRAZE("Forrageando", "Feeding"), HUNT("Caçando", "Hunting"), FLEE("Fugindo", "Fleeing"),
    MIGRATE("Migrando", "Migrating"), REPRODUCE("Reproduzindo", "Breeding")
}

@Serializable
data class FaunaGroup(
    val id: Int,
    val species: FaunaSpecies,
    val count: Int,
    val x: Float,
    val y: Float,
    val targetX: Int,
    val targetY: Int,
    val hunger: Int = 20,
    val state: FaunaState = FaunaState.GRAZE,
    val ownerCityId: Int? = null
)

@Serializable
data class VolcanoSite(
    val x: Int,
    val y: Int,
    val pressure: Int,
    val erupting: Boolean = false
)

@Serializable
enum class WeatherKind(val pt: String, val en: String) {
    CLEAR("Céu limpo", "Clear"), RAIN("Chuva", "Rain"), STORM("Tempestade", "Storm"),
    SNOW("Neve", "Snow"), DROUGHT("Seca", "Drought"), ASH("Cinzas", "Ash")
}

@Serializable
data class WeatherFront(
    val kind: WeatherKind = WeatherKind.CLEAR,
    val x: Int = 0,
    val y: Int = 0,
    val radius: Int = 0,
    val directionX: Int = 1
)

@Serializable
enum class CargoGood(val pt: String, val en: String, val price: Int) {
    FOOD("Comida", "Food", 2), WOOD("Madeira", "Wood", 3), ORE("Minério", "Ore", 4),
    TOOLS("Ferramentas", "Tools", 6)
}

@Serializable
data class TradeCaravan(
    val id: Int,
    val fromCityId: Int,
    val toCityId: Int,
    val cargo: CargoGood,
    val quantity: Int,
    val payment: Int,
    val byWater: Boolean,
    val route: List<Int>,
    val progress: Float = 0f
) {
    fun mapPosition(gridSize: Int): Pair<Float, Float>? {
        if (route.isEmpty()) return null
        val i = progress.toInt().coerceIn(route.indices)
        val from = route[i]
        val to = route[(i + 1).coerceAtMost(route.lastIndex)]
        val blend = (progress - i).coerceIn(0f, 1f)
        return (from % gridSize + (to % gridSize - from % gridSize) * blend) to
            (from / gridSize + (to / gridSize - from / gridSize) * blend)
    }
}
