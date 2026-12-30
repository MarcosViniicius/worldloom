package com.milmargens.sim

import kotlinx.serialization.Serializable

const val CLASSIC_GRID_SIZE = 96
const val LARGE_GRID_SIZE = 128
const val SAVE_SCHEMA_VERSION = 4

@Serializable
enum class GameMode {
    FREE_SANDBOX,
    JOURNEY,
    STORY
}

@Serializable
enum class GeoFormat(val titlePt: String, val titleEn: String, val descPt: String, val descEn: String) {
    VALLEY("Grande Vale", "Grand Valley", "Rios sinuosos, várzeas férteis e serras ricas", "Winding rivers, fertile floodplains and rich ridges"),
    ARCHIPELAGO("Arquipélago", "Archipelago", "Múltiplas ilhas, enseadas e rotas de frotas", "Multiple islands, coves and fleet routes"),
    PLATEAU("Planalto", "Plateau", "Terraços altos, desfiladeiros e jazidas de cobre", "High terraces, gorges and copper deposits"),
    DELTA("Grande Delta", "Great Delta", "Malha ramificada de canais e ilhotas férteis", "Branching channel network and lush islets")
}

@Serializable
enum class WorldStartType(val titlePt: String, val titleEn: String) {
    CONTESTED_BASIN("Bacia Viva (3 Reinos)", "Living Basin (3 Kingdoms)"),
    FIRST_VILLAGE("Primeira Vila", "First Village"),
    VIRGIN_LAND("Terra Virgem", "Virgin Land"),
    SPONTANEOUS("Mundo Autônomo", "Autonomous World")
}

@Serializable
enum class Biome(val id: Int, val namePt: String, val nameEn: String) {
    FLOODPLAIN(0, "Várzea", "Floodplain"),
    MEADOW(1, "Campo", "Meadow"),
    DENSE_FOREST(2, "Mata Densa", "Dense Forest"),
    ORCHARD(3, "Pomar Silvestre", "Wild Orchard"),
    ROCKY_HIGHLAND(4, "Serra Rochosa", "Rocky Highland"),
    MARSH(5, "Brejo", "Marsh"),
    COAST_MANGROVE(6, "Costa e Praia", "Coast & Beach"),
    ARID_STEPPE(7, "Estepe Árida", "Arid Steppe");

    companion object {
        fun fromId(id: Int): Biome = entries.getOrElse(id) { MEADOW }
    }
}

@Serializable
enum class Season(val namePt: String, val nameEn: String) {
    WATERS("Águas", "Waters"),
    FLOWERS("Flores", "Flowers"),
    SUN("Sol", "Sun"),
    MIST("Bruma", "Mist")
}

@Serializable
enum class TurnPhase(val namePt: String, val nameEn: String) {
    DAWN("Amanhecer", "Dawn"),
    WORK("Trabalho", "Work"),
    DISTRIBUTION("Distribuição", "Distribution"),
    CLOSING("Fechamento", "Closing")
}

@Serializable
enum class LightMode(val namePt: String, val nameEn: String) {
    AUTO_CYCLE("Ciclo Automático", "Auto Cycle"),
    MORNING_SUN("Sol da Manhã", "Morning Sun"),
    LANTERN_DUSK("Entardecer das Lanternas", "Lantern Dusk")
}

@Serializable
enum class CameraScale(val namePt: String, val nameEn: String, val zoom: Float) {
    ATLAS("Mundo", "World", 0.38f),
    CITY("Reino", "Kingdom", 1.25f),
    STREET("Cidade", "City", 2.25f),
    PERSON("Rua", "Street", 3.4f)
}

@Serializable
enum class DataLens(val namePt: String, val nameEn: String, val legendPt: String, val legendEn: String) {
    NORMAL("Natural", "Natural", "Biomas, relevo e clima", "Biomes, relief and weather"),
    WEALTH_TAX("Economia e comércio", "Economy and trade", "Ouro: patrimônio · Hachuras: falta · Pulsos: cargas", "Gold: assets · Hatching: shortage · Pulses: shipments"),
    FOOD_WATER("Comida & Água", "Food & Water", "Verde: Fértil · Coral: Seca/Cheia", "Green: Fertile · Coral: Drought/Flood"),
    HAPPINESS("Humor & Lealdade", "Mood & Trust", "Esmeralda: Feliz · Âmbar: Tensão", "Emerald: Happy · Amber: Tension"),
    SERVICES("Serviços", "Services", "Azul: Cobertura de poço, escola e clínica", "Blue: Well, school & clinic reach"),
    BORDERS_ROUTES("Política e cultura", "Politics and culture", "Cores por cultura · capitais, vassalos e rebeldes", "Culture colors · capitals, vassals and rebels"),
    HAZARD_RISK("Risco Cheia/Fogo", "Flood/Fire Risk", "Azul: Cheia · Laranja: Incêndio", "Blue: Flood · Orange: Fire"),
    POPULATION("População", "Population", "Claros: densidade · Anéis: nascimentos · Pontos: migração", "Lighter: density · Rings: births · Dots: migration"),
    CLIMATE("Clima e temperatura", "Climate and temperature", "Azul: −10 °C · Âmbar: 45 °C · Hachuras: frentes úmidas e secas", "Blue: −10 °C · Amber: 45 °C · Hatching: wet and dry fronts"),
    ECOLOGY("Ecologia e riscos", "Ecology and risk", "Azul: menor risco · Laranja: erosão, poluição ou desastre", "Blue: lower risk · Orange: erosion, pollution or disaster")
}

@Serializable
enum class Vocation(val namePt: String, val nameEn: String) {
    NONE("Jovem", "Youth"),
    GROWER("Agricultura", "Grower"),
    FISHER("Pesca", "Fisher"),
    BOATER("Barqueiro", "Boater"),
    BUILDER("Obras", "Builder"),
    MINER_SMITH("Forja", "Smith"),
    MERCHANT("Mercado", "Merchant"),
    HEALER("Clínica", "Healer"),
    SCHOLAR("Ensino", "Scholar"),
    GUARD("Guarda", "Guard")
}

@Serializable
enum class ResidentTrait(val namePt: String, val nameEn: String) {
    CURIOUS("Curioso", "Curious"),
    DEDICATED("Dedicado", "Dedicated"),
    SOCIABLE("Sociável", "Sociable"),
    PRUDENT("Prudente", "Prudent"),
    SUPPORTIVE("Solidário", "Supportive"),
    AMBITIOUS("Ambicioso", "Ambitious"),
    BRAVE("Valente", "Brave"),
    ARTISAN("Artífice", "Artisan"),
    FRUGAL("Austero", "Frugal"),
    REBEL("Rebelde", "Rebel")
}

@Serializable
enum class StructureType(
    val era: Int,
    val namePt: String,
    val nameEn: String,
    val descPt: String,
    val descEn: String,
    val wood: Int,
    val stone: Int,
    val metal: Int = 0,
    val tools: Int = 0,
    val coins: Int = 0,
    val workDays: Int = 2,
    val onWater: Boolean = false,
    val isMonument: Boolean = false
) {
    PLAZA(1, "Praça e Despensa", "Plaza & Pantry", "Coração cívico, audiências e festivais", "Civic heart, audiences & festivals", 0, 0, 0, 0, 0, 1),
    HOUSE(1, "Casa", "House", "Abriga 4–8 moradores; evolui para Sobrado", "Houses 4–8 people; evolves to Estate", 4, 0, 0, 0, 0, 2),
    GARDEN(1, "Horta", "Garden", "8–12 porções/dia (12 na várzea)", "8–12 food/day (12 in floodplain)", 2, 0, 0, 0, 0, 2),
    WELL(1, "Poço", "Well", "16 doses diárias de água limpa", "16 clean water doses daily", 2, 2, 0, 0, 0, 2),
    FOREST_CAMP(1, "Bosque", "Timber Camp", "Extrai até 3 madeiras/dia", "Gathers up to 3 wood/day", 1, 0, 0, 0, 0, 1),
    QUARRY(1, "Pedreira", "Quarry", "Extrai até 2 pedras/dia", "Quarries up to 2 stone/day", 3, 0, 0, 0, 0, 3),
    ROAD(1, "Estrada", "Road", "Liga bairros e acelera moradores", "Links districts and speeds travel", 0, 1, 0, 0, 0, 1),
    FISHERY(1, "Pesqueiro", "Fishery", "4–6 porções/dia junto à água", "4–6 food/day near water", 3, 0, 0, 0, 0, 2),

    GRANARY(2, "Celeiro Protegido", "Granary", "Guarda 96 porções estratégicas", "Stores 96 reserve portions", 6, 2, 0, 0, 0, 4),
    CORRAL(2, "Curral", "Corral", "5 porções/dia estáveis até na Bruma", "5 stable food/day even in Mist", 5, 0, 0, 0, 0, 3),
    WORKSHOP(2, "Olaria / Oficina", "Workshop", "Produz Ferramentas e Conforto", "Crafts Tools and Comfort Goods", 4, 2, 0, 0, 0, 3),
    BRIDGE(2, "Ponte", "Bridge", "Travessia sobre rios e canais", "Crossing over rivers and channels", 2, 1, 0, 0, 0, 2, onWater = true),
    LEVEE(2, "Dique de Margem", "Levee", "Protege várzeas contra cheias", "Protects floodplains from floods", 0, 2, 0, 0, 0, 2),

    MARKET(3, "Mercado Local", "Local Market", "Habilita compras privadas e Tarifa", "Enables private market & Tariff", 8, 4, 0, 0, 0, 6),
    DOCK(3, "Cais Ribeirinho", "River Dock", "Barcos, comércio e rotas fluviais", "Boats, trade and river routes", 6, 2, 0, 0, 0, 4),
    SCHOOL(3, "Escola", "School", "Educa jovens e acelera maestria", "Educates youth and boosts mastery", 6, 4, 0, 0, 0, 5),
    PALISADE(3, "Paliçada & Vigia", "Palisade Tower", "Defende fronteiras e afasta pragas", "Defends borders and repels pests", 3, 1, 0, 0, 0, 2),

    MINE_FORGE(4, "Mina e Forja", "Mine & Forge", "Extrai cobre/ferro e forja ferramentas", "Mines copper/iron & forges tools", 6, 6, 0, 0, 0, 6),
    CISTERN(4, "Cisterna & Canal", "Cistern", "Reserva água contra grandes secas", "Stores water against long droughts", 2, 6, 0, 0, 0, 4),
    CLINIC(4, "Clínica Herbal", "Herbal Clinic", "Cura doenças rapidamente", "Heals sick residents rapidly", 6, 6, 0, 0, 10, 6),
    TAVERN(4, "Taverna", "Tavern", "+12 humor noturno e viajantes", "+12 evening mood & travelers", 6, 4, 0, 0, 12, 5),
    GUARD_POST(4, "Posto da Guarda", "Guard Post", "Coíbe contrabando e defende a cidade", "Prevents smuggling & guards city", 4, 8, 0, 0, 15, 5),

    CUSTOMS_FERRY(5, "Balsa & Alfândega", "Customs Ferry", "Balsas grandes e receita aduaneira", "Large ferries & customs income", 8, 4, 0, 2, 25, 6),
    TRADE_SCHOOL(5, "Escola de Ofícios", "Trade School", "Forma Mestres em metade do tempo", "Trains Masters twice as fast", 4, 4, 0, 2, 20, 6),
    LIBRARY(5, "Biblioteca", "Library", "Prestígio cultural e avanço à Era 6", "Cultural prestige & Era 6 unlock", 8, 8, 0, 0, 30, 8),

    MONUMENT_FLOODGATE(6, "Grande Comporta", "Great Floodgate", "Zera dano de cheias na bacia", "Eliminates flood damage basin-wide", 8, 20, 10, 4, 120, 10, onWater = true, isMonument = true),
    MONUMENT_LIGHTHOUSE(6, "Farol das Mil Margens", "Mil Margens Lighthouse", "Ilumina à noite e atrai frotas raras", "Lights dusk waters & attracts fleets", 6, 24, 6, 4, 120, 10, isMonument = true),
    MONUMENT_ACADEMY(6, "Academia Fluvial", "River Academy", "+15 confiança eterna e Mestres", "+15 permanent trust & Masters", 20, 24, 4, 6, 150, 12, isMonument = true),
    MONUMENT_BRIDGE(6, "Ponte Monumental", "Monumental Bridge", "Arco eterno que dobra o comércio", "Grand arch doubling river trade", 12, 22, 8, 4, 130, 10, onWater = true, isMonument = true)
}

enum class PowerCategory(val namePt: String, val nameEn: String) {
    TERRAIN("Terra & Água", "Land & Water"),
    BIOMES("Biomas & Vida", "Biomes & Life"),
    CLIMATE("Clima & Cosmos", "Climate & Sky"),
    PEOPLE("Reinos & Pessoas", "Kingdoms & People"),
    DIPLOMACY("Paz & Guerra", "Peace & War")
}

enum class PowerTool(
    val category: PowerCategory,
    val namePt: String,
    val nameEn: String,
    val descPt: String,
    val descEn: String,
    val isCatastrophe: Boolean = false,
    val isDivineSandboxOnly: Boolean = false
) {
    // 1. Geography & Water
    RAISE_TERRAIN(PowerCategory.TERRAIN, "Elevar Terra", "Raise Land", "Ergue ilhas, colinas e serras", "Raises islands, hills and peaks", false, true),
    LOWER_TERRAIN(PowerCategory.TERRAIN, "Baixar Relevo", "Lower Land", "Escava vales e oceanos", "Carves valleys and oceans", false, true),
    FLATTEN_TERRACE(PowerCategory.TERRAIN, "Nivelar", "Flatten", "Prepara terraço plano", "Levels flat buildable land", false, true),
    DIG_CANAL(PowerCategory.TERRAIN, "Cavar Rio", "Dig River", "Abre rio ou canal navegável", "Carves navigable river canal", false, true),
    OPEN_SPRING(PowerCategory.TERRAIN, "Nascente", "Spring", "Cria fonte de água doce", "Opens freshwater spring", false, true),
    BUILD_LEVEE_BRUSH(PowerCategory.TERRAIN, "Erguer Dique", "Raise Levee", "Barreira contra cheias", "Flood barrier bank", false, false),

    // 2. Biomes, Flora & Fauna
    BIOME_FLOODPLAIN(PowerCategory.BIOMES, "Várzea", "Floodplain", "Solo aluvial fértil (+50%)", "Fertile alluvial soil (+50%)", false, true),
    BIOME_MEADOW(PowerCategory.BIOMES, "Campo", "Meadow", "Campo verde aberto", "Open green grassland", false, true),
    BIOME_FOREST(PowerCategory.BIOMES, "Plantar Mata", "Plant Forest", "Florestas densas e madeira", "Dense woods and timber", false, true),
    BIOME_ORCHARD(PowerCategory.BIOMES, "Pomar", "Orchard", "Árvores frutíferas e flores", "Fruit trees and blossoms", false, true),
    BIOME_HIGHLAND(PowerCategory.BIOMES, "Serra", "Highland", "Rochas e veios de cobre", "Stone and copper veins", false, true),
    BIOME_MARSH(PowerCategory.BIOMES, "Brejo", "Marsh", "Ervas medicinais", "Medicinal herbs", false, true),
    BIOME_COAST(PowerCategory.BIOMES, "Praia", "Beach", "Areia dourada costeira", "Golden coastal sand", false, true),
    BIOME_STEPPE(PowerCategory.BIOMES, "Deserto", "Steppe", "Estepe árida ocre", "Ochre arid steppe", false, true),
    SPAWN_FISH(PowerCategory.BIOMES, "Cardumes", "Fish Schools", "Aumenta pesca na água", "Boosts water fishing", false, true),
    SPAWN_POLLINATORS(PowerCategory.BIOMES, "Abelhas", "Pollinators", "Impulsiona hortas e pomares", "Boosts gardens & orchards", false, true),
    SPAWN_BOARS(PowerCategory.BIOMES, "Javalis", "Wild Boars", "Solta javalis selvagens", "Spawns wild boars", true, true),

    // 3. Climate, Blessings & Catastrophes
    FERTILE_RAIN(PowerCategory.CLIMATE, "Chuva Fértil", "Fertile Rain", "Apaga fogo e faz brotar verde", "Quenches fire and greens land", false, true),
    GOLDEN_SUN(PowerCategory.CLIMATE, "Sol Dourado", "Golden Sun", "Abençoa colheitas e humor", "Blesses crops and mood", false, true),
    PURE_SPRING(PowerCategory.CLIMATE, "Fonte Pura", "Pure Spring", "Cura doenças e limpa pragas", "Cures sickness & pests", false, true),
    DROUGHT(PowerCategory.CLIMATE, "Seca", "Drought", "Resseca terras e matas", "Dries land and woods", true, true),
    MONSOON_FLOOD(PowerCategory.CLIMATE, "Cheia Súbita", "Flash Flood", "Eleva águas nas várzeas", "Floods low banks", true, true),
    LIGHTNING(PowerCategory.CLIMATE, "Raio Certeiro", "Lightning", "Clarão que incendeia a mata", "Bolt igniting dry timber", true, true),
    FROST(PowerCategory.CLIMATE, "Geada", "Frost", "Congela a região tocada", "Freezes touched region", true, true),
    EARTHQUAKE(PowerCategory.CLIMATE, "Tremor", "Earthquake", "Ergue serras e expõe minério", "Cracks ridges & exposes ore", true, true),
    VOLCANIC_ERUPTION(PowerCategory.CLIMATE, "Erupção Vulcânica", "Volcanic Eruption", "Abre um vulcão, libera lava e resfria a bacia", "Opens a volcano, releases lava and cools the basin", true, true),
    ORE_METEORITE(PowerCategory.CLIMATE, "Meteorito", "Ore Meteorite", "Cratera ardente cheia de cobre!", "Blazing crater rich in copper!", true, true),

    // 4. Kingdoms & People (WorldBox style!)
    FOUND_KINGDOM(PowerCategory.PEOPLE, "Fundar Reino", "Spawn Kingdom", "Cria uma nova cidade viva ali!", "Founds a new living kingdom there!", false, true),
    SPAWN_RESIDENT(PowerCategory.PEOPLE, "Criar Pessoas", "Spawn People", "Solta novos moradores no local", "Spawns new villagers there", false, true),
    INSPIRE_IDEA(PowerCategory.PEOPLE, "Inspirar Gênio", "Inspire Genius", "+30 maestria e +20 humor", "+30 mastery and +20 mood", false, true),
    HEAL_VIGOR(PowerCategory.PEOPLE, "Curar & Vigor", "Heal & Vigor", "Cura doenças e restaura 100%", "Cures illness & restores 100%", false, true),
    BOND_FRIENDSHIP(PowerCategory.PEOPLE, "Bênção Cívica", "Civic Blessing", "Sobe confiança e prosperidade", "Boosts trust and prosperity", false, true),

    // 5. Peace & War
    GOLDEN_PEACE(PowerCategory.DIPLOMACY, "Paz Dourada", "Golden Peace", "Sela paz e aliança em toda a bacia", "Seals peace across the basin", false, false),
    SPARK_DISPUTE(PowerCategory.DIPLOMACY, "Guerra / Rixa", "Spark War", "Inicia disputa entre reinos!", "Triggers rivalry between kingdoms!", true, true)
}

@Serializable
enum class GovernmentRegime(val namePt: String, val nameEn: String, val descPt: String, val descEn: String) {
    ASSEMBLY("Assembleia da Praça", "Plaza Assembly", "Alta legitimidade (+confiança), voto comunitário", "High legitimacy (+trust), community vote"),
    ELECTED_COUNCIL("Conselho Eleito", "Elected Council", "3 conselheiros eleitos; equilíbrio ágil", "3 elected councilors; balanced rule"),
    DYNASTY("Dinastia Regente", "Ruling Dynasty", "Liderança hereditária rápida", "Fast hereditary leadership"),
    DIRECT_ADMIN("Administração Direta", "Direct Rule", "Controle total imediato", "Immediate total control")
}

@Serializable
enum class MunicipalLaw(
    val titlePt: String,
    val titleEn: String,
    val optionsPt: List<String>,
    val optionsEn: List<String>
) {
    GRANARY_RESERVE("Reserva do Celeiro", "Granary Reserve", listOf("Fechada", "Socorro Automático", "Aberta sob demanda"), listOf("Closed", "Auto Relief", "Open on demand")),
    FOOD_PRIORITY("Prioridade Alimentar", "Food Priority", listOf("Rodízio igualitário", "Maior privação", "Crianças e idosos"), listOf("Equal rotation", "Most hungry first", "Children & elders")),
    WORK_SHIFT("Jornada de Trabalho", "Work Shift", listOf("Ritmo Leve", "Jornada Normal", "Mutirão (+25%)"), listOf("Light Pace", "Normal Shift", "Push (+25%)")),
    HOUSING_ALLOC("Alocação de Moradia", "Housing Policy", listOf("Ordem de espera", "Desabrigados", "Perto do ofício"), listOf("Waitlist", "Homeless first", "Near craft")),
    PLAZA_LIFE("Vida na Praça", "Plaza Life", listOf("Praça livre", "Noite silenciosa", "Feira noturna"), listOf("Open plaza", "Quiet nights", "Night market")),
    EDUCATION_ACCESS("Acesso ao Ensino", "Education Access", listOf("Ordem de chegada", "Sem tutor", "Ofícios escassos"), listOf("First come", "No mentor first", "Scarce crafts")),
    MIGRATION("Política Migratória", "Migration Policy", listOf("Fronteiras abertas", "Com abrigo", "Seletiva"), listOf("Open borders", "With shelter", "Skilled only")),
    ENVIRONMENT("Proteção Ambiental", "Environment", listOf("Extração livre", "Rodízio florestal", "Mata ciliar"), listOf("Free harvest", "Forest rotation", "Protected banks")),
    SUCCESSION("Sucessão e Herança", "Inheritance", listOf("Cotas iguais", "Primogênito", "Taxa cívica"), listOf("Equal shares", "Eldest keeps home", "Civic estate tax")),
    EXTERNAL_TRADE("Comércio Externo", "External Trade", listOf("Porto livre", "Preferir aliados", "Protecionismo"), listOf("Free port", "Favor allies", "Protectionism")),
    GUARD_SERVICE("Serviço de Guarda", "Guard Service", listOf("Vigília voluntária", "Guarda paga", "Mobilização"), listOf("Volunteer watch", "Paid guard", "Border watch"))
}

@Serializable
enum class SpecializationBranch(
    val namePt: String,
    val nameEn: String,
    val tier1Pt: String,
    val tier1En: String,
    val tier2Pt: String,
    val tier2En: String
) {
    WATER_ENG("Água & Engenharia", "Water & Engineering", "Canais reduzem perda de seca pela metade", "Canals halve drought losses", "Comportas protegem várzeas", "Floodgates shield floodplains"),
    PORTS_RIVER("Travessia & Portos", "Crossings & Ports", "Barcos levam +50% de carga", "Boats carry +50% cargo", "Frota Ribeirinha regional", "Long-range River Fleet"),
    METAL_CRAFT("Metal & Ofícios", "Metal & Crafts", "Obras consomem -20% jornadas", "Builds cost -20% workdays", "Mestres Artífices e sobrados", "Master Artisans & estates"),
    TRADE_FINANCE("Comércio & Finanças", "Trade & Finance", "Feiras rendem +20% giro fiscal", "Markets yield +20% turnover", "Entreposto Regional de frotas", "Regional Hub attracts fleets"),
    CARE_WISDOM("Cuidado & Sabedoria", "Care & Wisdom", "Jovens aprendem 2×; cura -1 dia", "2× learning; -1d healing", "Centro de Saberes imune", "Wisdom Center resists illness"),
    DEFENSE_ORDER("Defesa & Ordem", "Defense & Order", "Reduz contrabando e rixas", "Cuts smuggling & feuds", "Guardiões da Margem", "Bank Guardians & prestige")
}

@Serializable
data class WorldConstitution(
    val autonomousCities: Boolean = true,
    val agingEnabled: Boolean = true,
    val peacefulNeeds: Boolean = true,
    val naturalHazardsLevel: Int = 1,
    val permanentPeace: Boolean = false
)

@Serializable
data class BudgetAllocation(
    val foodSubsidy: Int = 20,
    val publicWorks: Int = 25,
    val healthEducation: Int = 20,
    val guardDefense: Int = 15,
    val festivals: Int = 20
)

@Serializable
enum class GraphicsQuality(val namePt: String, val nameEn: String) {
    HIGH("Alto (60 FPS · Detalhes 3D)", "High (60 FPS · Full 3D)"),
    BALANCED("Equilibrado", "Balanced"),
    ECONOMY("Econômico (Bateria)", "Battery Saver")
}

@Serializable
data class SocialBond(
    val otherId: Int,
    val otherName: String,
    val kind: String, // "friend", "partner", "mentor", "rival"
    val affinity: Int // -100..100
)

@Serializable
data class InventionDefinition(
    val id: String,
    val era: Int,
    val vocation: Vocation,
    val namePt: String,
    val nameEn: String,
    val effectPt: String,
    val effectEn: String
)

object InventionCatalog {
    val all: List<InventionDefinition> = listOf(
        InventionDefinition("inv_stone_plow", 1, Vocation.GROWER, "Arado de Pedra", "Stone Plow", "+2 porções/dia em cada horta", "+2 food/day per garden"),
        InventionDefinition("inv_woven_nets", 1, Vocation.FISHER, "Redes de Junco", "Reed Nets", "+2 peixes/dia nos pesqueiros", "+2 fish/day at fisheries"),
        InventionDefinition("inv_kiln_brick", 2, Vocation.BUILDER, "Tijolo Cozido", "Fired Brick", "+20% velocidade nas obras", "+20% construction speed"),
        InventionDefinition("inv_granary_seal", 2, Vocation.GROWER, "Selo de Celeiro", "Granary Seal", "Reduz perdas de alimento e seca", "Cuts food & drought losses"),
        InventionDefinition("inv_river_compass", 3, Vocation.BOATER, "Bússola Fluvial", "River Compass", "+35% lucro nas rotas de barcos", "+35% trade boat profit"),
        InventionDefinition("inv_lime_mortar", 3, Vocation.BUILDER, "Alvenaria de Cal", "Lime Mortar", "Casas evoluem para Caiadas mais rápido", "Faster upgrade to Whitewashed Homes"),
        InventionDefinition("inv_double_ledger", 3, Vocation.MERCHANT, "Livro Contábil", "Double Ledger", "+15% arrecadação comercial sem irritar o povo", "+15% market yield without anger"),
        InventionDefinition("inv_water_bellows", 4, Vocation.MINER_SMITH, "Fole Hidráulico", "Hydraulic Bellows", "+2 barras de metal e +1 ferramenta na Forja", "+2 metal & +1 tool at Forge"),
        InventionDefinition("inv_herbal_distill", 4, Vocation.HEALER, "Destilação Herbal", "Herbal Distillation", "Clínicas curam em 1 dia e bloqueiam surtos", "Clinics heal in 1 day & stop outbreaks"),
        InventionDefinition("inv_shield_wall", 4, Vocation.GUARD, "Formação de Escudos", "Shield Wall", "+35% força dos esquadrões da Guarda", "+35% Guard squad combat strength"),
        InventionDefinition("inv_harbor_crane", 5, Vocation.BOATER, "Guindaste de Cais", "Harbor Crane", "Balsas dobram volume de comércio regional", "Ferries double regional trade volume"),
        InventionDefinition("inv_guild_charter", 5, Vocation.SCHOLAR, "Carta das Guildas", "Guild Charter", "Jovens dobram ganho de maestria e inteligência", "Youth double mastery & intelligence gain"),
        InventionDefinition("inv_arch_bridge", 5, Vocation.BUILDER, "Ponte em Arco", "Arch Bridge", "Pontes resistem a tremores e cheias", "Bridges resist quakes and floods"),
        InventionDefinition("inv_solar_clock", 6, Vocation.SCHOLAR, "Relógio Solar", "Solar Clock", "+10 confiança permanente e previsões precisas", "+10 permanent trust & sharp forecasts"),
        InventionDefinition("inv_steel_alloys", 6, Vocation.MINER_SMITH, "Ligas de Aço", "Steel Alloys", "Monumentos e armas consomem menos metal", "Monuments & gear need less metal"),
        InventionDefinition("inv_basin_treaty", 6, Vocation.MERCHANT, "Pacto das Margens", "Basin Charter", "+20 relação diplomática com todos os reinos", "+20 diplomatic relation with all realms")
    )

    fun byId(id: String): InventionDefinition? = all.find { it.id == id }
}

@Serializable
data class InventionRecord(
    val inventionId: String,
    val inventorName: String,
    val inventorId: Int,
    val dayDiscovered: Int,
    val era: Int
)

@Serializable
data class MilitarySquad(
    val id: Int,
    val ownerCityId: Int, // 0 = Player, >0 = NeighborCity.id
    val targetCityId: Int,
    val bannerHex: Long,
    val strength: Int = 100,
    val x: Float,
    val y: Float,
    val targetX: Float,
    val targetY: Float,
    val isClashing: Boolean = false,
    val siegeDays: Int = 0
)

@Serializable
data class TradeConvoy(
    val id: Int,
    val fromCityId: Int,
    val toCityId: Int,
    val cargoPt: String,
    val cargoEn: String,
    val escrowCoins: Int,
    val bannerHex: Long,
    val x: Float,
    val y: Float,
    val targetX: Float,
    val targetY: Float,
    val returning: Boolean = false
)

@Serializable
data class SeasonHistoryPoint(
    val day: Int,
    val year: Int,
    val era: Int,
    val population: Int,
    val treasury: Int,
    val trust: Int,
    val inventions: Int
)

@Serializable
data class Resident(
    val id: Int,
    val name: String,
    val title: String = "",
    val age: Int,
    val householdId: Int,
    val vocation: Vocation,
    val masteryXp: Int = 0,
    val intelligence: Int = 55,
    val inventionsCount: Int = 0,
    val trait1: ResidentTrait = ResidentTrait.DEDICATED,
    val trait2: ResidentTrait = ResidentTrait.PRUDENT,
    val food: Int = 85,
    val water: Int = 90,
    val rest: Int = 85,
    val health: Int = 95,
    val mood: Int = 78,
    val sickDays: Int = 0,
    val favorited: Boolean = false,
    val partnerId: Int? = null,
    val parentId: Int? = null,
    val isAlive: Boolean = true,
    val outfitHex: Long = 0xFF00685FL,
    val activeOrder: String? = null,
    val orderTargetX: Int? = null,
    val orderTargetY: Int? = null,
    val inspiredDays: Int = 0,
    val activityCode: String = "work", // sleep, eat, work, craft, build, study, invent, social, heal, protest, patrol
    val carriedGood: String = "", // "", wood, stone, food, ore, fish, scroll
    val statusPt: String = "Construindo e colhendo",
    val statusEn: String = "Building & harvesting",
    val worldX: Float = 48f,
    val worldY: Float = 44f,
    val targetX: Float = 48f,
    val targetY: Float = 44f,
    val bonds: List<SocialBond> = emptyList(),
    val memoriesPt: List<String> = emptyList(),
    val memoriesEn: List<String> = emptyList(),
    val social: Int = 75,
    val emotion: ResidentEmotion = ResidentEmotion.CONTENT,
    val skills: Map<Vocation, Int> = emptyMap(),
    val lifeGoal: LifeGoal? = null,
    val episodicMemories: List<EpisodicMemory> = emptyList(),
    val personalCoins: Int = 0,
    val dailyWage: Int = 0,
    val criminalRecord: Int = 0,
    val settledOffenses: Int = 0,
    val workTicksToday: Int = 0,
    val action: AgentAction = AgentAction.IDLE,
    val actionTargetId: Int? = null,
    val lastActionMinute: Int = -1,
    val facingYaw: Float = 0f,
    val appearanceSeed: Int = id,
    val previousX: Float = worldX,
    val previousY: Float = worldY
) {
    fun masteryRankPt(): String = when {
        intelligence >= 82 || inventionsCount >= 1 -> "Gênio"
        masteryXp >= 120 -> "Mestre"
        masteryXp >= 30 -> "Praticante"
        else -> "Iniciante"
    }

    fun masteryRankEn(): String = when {
        intelligence >= 82 || inventionsCount >= 1 -> "Genius"
        masteryXp >= 120 -> "Master"
        masteryXp >= 30 -> "Journeyman"
        else -> "Novice"
    }
}

@Serializable
data class Household(
    val id: Int,
    val name: String,
    val homeX: Int,
    val homeY: Int,
    val coins: Int = 12,
    val houseLevel: Int = 1,
    val foodReceivedToday: Int = 0,
    val foodShortfallToday: Int = 0,
    val fromReserveToday: Int = 0
)

@Serializable
data class Structure(
    val id: Int,
    val type: StructureType,
    val x: Int,
    val y: Int,
    val buildProgress: Int = 2,
    val maxProgress: Int = 2,
    val damaged: Boolean = false,
    val level: Int = 1,
    val builderName: String = "Figueira",
    val builtDay: Int = 1,
    val ownerCityId: Int = 0 // 0 = Player's main city, >0 = Neighbor Kingdom ID
) {
    val isComplete: Boolean get() = buildProgress >= maxProgress
}

@Serializable
data class NeighborCity(
    val id: Int,
    val name: String,
    val x: Int,
    val y: Int,
    val era: Int = 2,
    val population: Int = 16,
    val territoryRadius: Int = 10,
    val relation: Int = 25,
    val hasTradeRoute: Boolean = false,
    val tradeEscrowCoins: Int = 0,
    val isAllied: Boolean = false,
    val isEmbargoed: Boolean = false,
    val hasDispute: Boolean = false,
    val dynasticTie: Boolean = false,
    val jointBridgeBuilt: Boolean = false,
    val federationMember: Boolean = false,
    val treasury: Int = 55,
    val personality: String = "mercantile", // "peaceful", "mercantile", "expansionist"
    val bannerColorHex: Long = 0xFFD97706L,
    val specialtyPt: String = "Pedra & Cobre",
    val specialtyEn: String = "Stone & Copper",
    val profile: CivilizationProfile = CivilizationProfile(),
    val households: List<Household> = emptyList(),
    val residents: List<Resident> = emptyList(),
    val administration: CityAdministration = CityAdministration()
)

@Serializable
data class AudienceOption(
    val id: String,
    val labelPt: String,
    val labelEn: String,
    val effectPt: String,
    val effectEn: String
)

@Serializable
data class AudienceEvent(
    val id: String,
    val speakerName: String,
    val speakerRolePt: String,
    val speakerRoleEn: String,
    val titlePt: String,
    val titleEn: String,
    val descPt: String,
    val descEn: String,
    val daysLeft: Int = 3,
    val options: List<AudienceOption>
)

@Serializable
data class ChronicleEntry(
    val id: Int,
    val day: Int,
    val season: Season,
    val era: Int,
    val category: String,
    val textPt: String,
    val textEn: String,
    val focusX: Int = CLASSIC_GRID_SIZE / 2,
    val focusY: Int = CLASSIC_GRID_SIZE / 2
)

@Serializable
data class BoatEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val dx: Float,
    val dy: Float,
    val isTradeBarge: Boolean = false,
    val hasLantern: Boolean = true,
    val bannerHex: Long = 0xFF00685FL
)

@Serializable
data class VfxEvent(
    val id: Int,
    val kind: String,
    val x: Float,
    val y: Float,
    val radius: Float,
    val createdAtMs: Long,
    val durationMs: Long = 1400L
)

@Serializable
data class GuidedGoal(
    val step: Int,
    val titlePt: String,
    val titleEn: String,
    val hintPt: String,
    val hintEn: String,
    val suggestedTab: String // "powers", "build", "gov", "chronicle", "map"
)

@Serializable
data class StoryMeta(
    val id: String,
    val titlePt: String,
    val titleEn: String,
    val subtitlePt: String,
    val subtitleEn: String,
    val goalPt: String,
    val goalEn: String,
    val format: GeoFormat,
    val seed: Long
)

object LaunchStoryCatalog {
    val stories: List<StoryMeta> = listOf(
        StoryMeta("first_flood", "A Primeira Cheia (F01)", "The First Flood (F01)", "Vale da Amora · 12 moradores · 6 dias de horta baixa alagada", "Amora Valley · 12 residents · 6 days of flooded low garden", "Zero porções em falta até o fechamento do Dia 6", "Zero food shortfall through end of Day 6", GeoFormat.VALLEY, 4106L),
        StoryMeta("two_wells", "A Ilha dos Dois Poços", "Island of Two Wells", "Arquipélago sob seca — pedra curta para manter a água", "Archipelago under drought — scarce stone for water", "Manter 2 poços ou cisterna ativos até o Dia 31", "Keep 2 wells or a cistern active through Day 31", GeoFormat.ARCHIPELAGO, 104L),
        StoryMeta("two_cities_bridge", "A Ponte de Duas Cidades", "Bridge of Two Cities", "Delta em paz obrigatória — una Figueira a Porto Pedra", "Delta in mandatory peace — link Figueira & Porto Pedra", "Abrir rota comercial e construir ponte sem disputas", "Open trade route & build bridge without disputes", GeoFormat.DELTA, 208L),
        StoryMeta("tariff_revolt", "A Revolta da Tarifa", "The Tariff Revolt", "Cofre vazio e povo furioso com imposto antigo de 35%", "Empty treasury and angry town under a 35% legacy tax", "Recuperar Confiança ≥ 70 sem falir o município", "Restore Trust ≥ 70 without bankrupting the city", GeoFormat.VALLEY, 315L),
        StoryMeta("copper_star", "A Estrela de Cobre", "The Copper Star", "Um meteorito abriu jazida na fronteira com Serra Alta", "A meteorite opened a copper vein on Serra Alta's border", "Alcançar a Era 4 (Pedra e Metal) preservando os lares", "Reach Era 4 (Stone & Metal) keeping all founding homes", GeoFormat.PLATEAU, 422L)
    )
}

@Serializable
data class CodexDefinition(
    val id: String,
    val categoryPt: String,
    val categoryEn: String,
    val titlePt: String,
    val titleEn: String,
    val hintPt: String,
    val hintEn: String
)

object CodexCatalog {
    val entries: List<CodexDefinition> = listOf(
        CodexDefinition("era_2", "Eras", "Eras", "Era 2 · Barro e Semente", "Era 2 · Clay & Seed", "Cresça para 3 lares sem fome", "Grow to 3 fed households"),
        CodexDefinition("era_3", "Eras", "Eras", "Era 3 · Remo e Ofício", "Era 3 · Oar & Craft", "Ative Mercado ou Oficina com 6 lares", "Activate Market or Workshop with 6 homes"),
        CodexDefinition("era_4", "Eras", "Eras", "Era 4 · Pedra e Metal", "Era 4 · Stone & Metal", "Construa Forja e alcance tesouro positivo", "Build Forge with positive treasury"),
        CodexDefinition("era_5", "Eras", "Eras", "Era 5 · Rotas e Guildas", "Era 5 · Routes & Guilds", "Abra rota externa com Escola e Clínica", "Open external route with School & Clinic"),
        CodexDefinition("era_6", "Eras", "Eras", "Era 6 · Grande Bacia", "Era 6 · Great Basin", "Alcance estabilidade com Biblioteca e aliados", "Reach stability with Library and allies"),
        CodexDefinition("react_meteor_forge", "Reações", "Reactions", "Corrida Metalúrgica", "Metallurgy Rush", "Lance um Meteorito de Minério em terra firme", "Drop an Ore Meteorite on dry land"),
        CodexDefinition("react_festival_heal", "Reações", "Reactions", "Reconciliação na Praça", "Plaza Reconciliation", "Celebre um Festival para animar a cidade", "Hold a Festival to lift city mood"),
        CodexDefinition("react_rain_fire", "Reações", "Reactions", "Chuva Salvadora", "Saving Rain", "Apague fogo ou seca com Chuva Fértil", "Quench fire or drought with Fertile Rain"),
        CodexDefinition("react_quake_ore", "Reações", "Reactions", "Fenda Mineral", "Mineral Rift", "Abra uma serra rica em minério com Tremor", "Expose ore veins using Earthquake"),
        CodexDefinition("react_sobrado", "Sociedade", "Society", "Primeiro Sobrado", "First Two-Story Estate", "Deixe um lar prosperar até Casa Nível 3", "Let a household prosper to House Level 3"),
        CodexDefinition("react_first_invention", "Invenções", "Inventions", "Centelha de Gênio", "Spark of Genius", "Um morador inventou a primeira tecnologia da cidade", "A resident invented the city's first breakthrough"),
        CodexDefinition("react_five_inventions", "Invenções", "Inventions", "Renascença Ribeirinha", "River Renaissance", "Acumule 5 invenções nomeadas na mesma civilização", "Discover 5 named inventions in one civilization"),
        CodexDefinition("react_custom_family", "Sociedade", "Society", "Linhagem Fundadora", "Founding Lineage", "Crie uma família personalizada no Criador de Famílias", "Create a custom family in the Family Creator"),
        CodexDefinition("react_direct_order", "Sociedade", "Society", "Mão do Guardião", "Guardian's Hand", "Dê uma ordem direta no mapa a um morador", "Give a direct map order to a resident"),
        CodexDefinition("react_monument", "Monumentos", "Monuments", "Legado das Margens", "Legacy of the Banks", "Ergue qualquer Grande Monumento da Era 6", "Build any Era 6 Great Monument"),
        CodexDefinition("react_branch", "Multiverso", "Multiverse", "Outro Futuro", "Another Future", "Ramifique a linha do tempo para comparar futuros", "Branch the timeline to compare futures"),
        CodexDefinition("react_golden_peace", "Diplomacia", "Diplomacy", "Paz Dourada", "Golden Peace", "Sele aliança ou use Paz Dourada entre cidades", "Seal an alliance or cast Golden Peace"),
        CodexDefinition("react_dynastic_marriage", "Diplomacia", "Diplomacy", "Aliança de Sangue", "Dynastic Union", "Celebre casamento dinástico entre dois reinos", "Celebrate a dynastic marriage between kingdoms"),
        CodexDefinition("react_federation", "Diplomacia", "Diplomacy", "Federação da Bacia", "Basin Federation", "Una um reino aliado à Federação na Era 5+", "Bring an allied kingdom into Federation in Era 5+"),
        CodexDefinition("react_border_siege", "Conflitos", "Conflicts", "Fronteira em Disputa", "Contested Border", "Veja esquadrões disputarem fronteiras entre reinos", "Witness guard squads contesting kingdom borders"),
        CodexDefinition("react_tax_haven", "Economia", "Economy", "Paraíso Fiscal", "Tax Haven", "Mantenha impostos baixos (≤5%) com alto humor", "Keep low taxes (≤5%) with high happiness"),
        CodexDefinition("react_master_craft", "Sociedade", "Society", "Mestre das Margens", "Master of the Banks", "Forme um morador até o grau de Mestre", "Train a resident all the way to Master rank"),
        CodexDefinition("react_trade_convoy", "Economia", "Economy", "Frota Mercante", "Merchant Fleet", "Envie comboio comercial físico a um reino vizinho", "Dispatch a physical trade convoy to a neighbor"),
        CodexDefinition("react_story_f01", "Histórias", "Stories", "Guardião da Cheia", "Flood Guardian", "Conclua A Primeira Cheia (F01) sem nenhuma falta", "Finish The First Flood (F01) with zero shortfall")
    )
}

@Serializable
data class FirstFloodState(
    val active: Boolean = false,
    val decision: String = "pending",
    val completed: Boolean = false,
    val totalDelivered: Int = 0,
    val totalShortfall: Int = 0,
    val lowGardenFlooded: Boolean = true
)

@Serializable
data class BranchComparisonSummary(
    val id: String,
    val label: String,
    val parentWorldId: String,
    val createdDay: Int,
    val currentDay: Int,
    val era: Int,
    val population: Int,
    val treasury: Int,
    val craftTaxRate: Int,
    val trust: Int,
    val sobradoCount: Int,
    val monumentCount: Int,
    val avgMood: Int,
    val savedAtMs: Long,
    val inventionsCount: Int = 0,
    val featuredResidentName: String = "Lia Moura",
    val featuredResidentFatePt: String = "",
    val featuredResidentFateEn: String = ""
)

/**
 * High-performance primitive-backed terrain storage (no boxed List<Int> churn during simulation!).
 * Serializes compactly (GZIP) when saving to disk.
 */
@Serializable
data class WorldSnapshot(
    val schemaVersion: Int = SAVE_SCHEMA_VERSION,
    val worldId: String,
    val parentWorldId: String? = null,
    val worldName: String,
    val cityName: String,
    val mode: GameMode,
    val storyId: String? = null,
    val storyCompleted: Boolean = false,
    val geoFormat: GeoFormat,
    val seed: Long,
    val day: Int = 1,
    val turnPhase: TurnPhase = TurnPhase.DAWN,
    val season: Season = Season.WATERS,
    val year: Int = 1,
    val era: Int = 1,
    val paused: Boolean = false,
    val speedMultiplier: Int = 1,
    val gridSize: Int = CLASSIC_GRID_SIZE,
    val solarMillis: Int = turnPhase.ordinal * SolarClock.MILLIS_PER_QUARTER,

    // Incremented when terrain/biome/weather tiles change.
    val terrainRevision: Int = 1,
    val playerTerritoryRadius: Int = 13,

    // Grid arrays are immutable once published and use gridSize as their row stride.
    val elevation: IntArray,
    val biomeIds: IntArray,
    val moisture: IntArray,
    val oreRichness: IntArray,
    val fireTimer: IntArray,
    val floodTimer: IntArray,
    val frostTimer: IntArray,
    val faunaKind: IntArray,

    // Resources & Coin-Conserving Economy
    val foodFree: Int = 48,
    val foodReserve: Int = 24,
    val waterSupply: Int = 40,
    val wood: Int = 36,
    val stone: Int = 24,
    val herbs: Int = 8,
    val metal: Int = 4,
    val tools: Int = 3,
    val comfortGoods: Int = 6,
    val treasury: Int = 60,
    val coinsEmitted: Int = 96,
    val lastSeasonRevenue: Int = 0,
    val lastDailyFoodProduced: Int = 16,
    val lastDailyFoodConsumed: Int = 12,

    // Government, Taxes, Budget & Laws
    val regime: GovernmentRegime = GovernmentRegime.DIRECT_ADMIN,
    val trust: Int = 78,
    val craftTaxRate: Int = 10,
    val marketTariffRate: Int = 5,
    val propertyTax: Int = 1,
    val exemptVocation: Vocation? = null,
    val budget: BudgetAllocation = BudgetAllocation(),
    val laws: Map<String, Int> = emptyMap(),
    val festivalDaysLeft: Int = 0,
    val festivalNamePt: String = "",
    val festivalNameEn: String = "",
    val protestActive: Boolean = false,
    val floodMarkLevel: Int = 0,
    val constitution: WorldConstitution = WorldConstitution(),

    val specializationMarks: Map<String, Int> = emptyMap(),
    val knowledgePoints: Int = 0,
    val inventions: List<InventionRecord> = emptyList(),
    val history: List<SeasonHistoryPoint> = emptyList(),

    // Entities
    val plazaX: Int = gridSize / 2,
    val plazaY: Int = gridSize / 2,
    val households: List<Household> = emptyList(),
    val residents: List<Resident> = emptyList(),
    val structures: List<Structure> = emptyList(),
    val neighbors: List<NeighborCity> = emptyList(),
    val squads: List<MilitarySquad> = emptyList(),
    val convoys: List<TradeConvoy> = emptyList(),
    val activeAudience: AudienceEvent? = null,
    val chronicle: List<ChronicleEntry> = emptyList(),
    val firstFlood: FirstFloodState = FirstFloodState(),
    val powersUsedCount: Int = 0,
    val buildingsPlacedCount: Int = 0,
    val taxAdjustedOnce: Boolean = false,
    val nextEntityId: Int = 200,
    val profile: CivilizationProfile = CivilizationProfile(),
    val isSpontaneous: Boolean = false,
    val isObserving: Boolean = false,
    val nomads: List<NomadBand> = emptyList(),
    val faunaGroups: List<FaunaGroup> = emptyList(),
    val forestDensity: IntArray = IntArray(0),
    val soilErosion: IntArray = IntArray(0),
    val airPollution: IntArray = IntArray(0),
    val waterPollution: IntArray = IntArray(0),
    val lava: IntArray = IntArray(0),
    val basalt: IntArray = IntArray(0),
    val volcanoSites: List<VolcanoSite> = emptyList(),
    val ashUntilDay: Int = 0,
    val weather: WeatherFront = WeatherFront(),
    val caravans: List<TradeCaravan> = emptyList()
) {
    val timeOfDay: Float get() = solarMillis.toFloat() / SolarClock.MILLIS_PER_DAY
    fun idx(x: Int, y: Int): Int = y * gridSize + x
    fun inBounds(x: Int, y: Int): Boolean = x in 0 until gridSize && y in 0 until gridSize
    fun livingResidents(): List<Resident> = residents.filter { it.isAlive }
    fun totalLivingPopulation(): Int =
        livingResidents().size +
            (if (isObserving || residents.isEmpty()) {
                neighbors.sumOf { city -> if (city.residents.isNotEmpty()) city.residents.count { it.isAlive } else city.population } +
                    nomads.sumOf { band -> band.residents.count { it.isAlive } }
            } else 0)

    fun displayTitle(atlasLabel: String = "Atlas"): String =
        if (isObserving && residents.isEmpty()) atlasLabel else cityName

    fun residentWithId(id: Int): Resident? = residents.firstOrNull { it.id == id }
        ?: neighbors.firstNotNullOfOrNull { city -> city.residents.firstOrNull { it.id == id } }
        ?: nomads.firstNotNullOfOrNull { band -> band.residents.firstOrNull { it.id == id } }
    fun hasInvention(id: String): Boolean = inventions.any { it.inventionId == id }
    fun avgMood(): Int {
        val living = livingResidents()
        return if (living.isEmpty()) 74 else living.sumOf { it.mood } / living.size
    }
    fun lawOption(law: MunicipalLaw): Int = laws[law.name] ?: 0
    fun eraNamePt(): String = when (era) {
        1 -> "Era 1 · Margem Bruta"
        2 -> "Era 2 · Barro e Semente"
        3 -> "Era 3 · Remo e Ofício"
        4 -> "Era 4 · Pedra e Metal"
        5 -> "Era 5 · Rotas e Guildas"
        else -> "Era 6 · Grande Bacia"
    }
    fun eraNameEn(): String = when (era) {
        1 -> "Era 1 · Raw Bank"
        2 -> "Era 2 · Clay & Seed"
        3 -> "Era 3 · Oar & Craft"
        4 -> "Era 4 · Stone & Metal"
        5 -> "Era 5 · Routes & Guilds"
        else -> "Era 6 · Great Basin"
    }

    fun currentGuidedGoal(): GuidedGoal = when {
        firstFlood.active && firstFlood.decision == "pending" -> GuidedGoal(
            1, "Decida sobre a Cheia!", "Decide on the Flood!",
            "Toque em 'Abrir reserva' ou 'Manter fechada' no cartão abaixo",
            "Tap 'Open reserve' or 'Keep closed' on the card below", "map"
        )
        powersUsedCount == 0 -> GuidedGoal(
            1, "Use um Poder no Planeta 3D!", "Cast a Power on the 3D Globe!",
            "Abra ⚡ Poderes abaixo → escolha Meteorito, Chuva ou Fundar Reino e toque na terra",
            "Open ⚡ Powers below → pick Meteorite, Rain or Spawn Kingdom and tap land", "powers"
        )
        buildingsPlacedCount == 0 -> GuidedGoal(
            2, "Expanda sua Cidade 3D!", "Expand Your 3D City!",
            "Abra 🏗 Obras → arraste o holograma de Mercado, Forja ou Ponte e solte no terreno",
            "Open 🏗 Build → aim the Market, Forge or Bridge hologram and release to build", "build"
        )
        !taxAdjustedOnce && festivalDaysLeft == 0 -> GuidedGoal(
            3, "Governe Impostos ou Festa!", "Rule Taxes or Festival!",
            "Abra ⚖ Gov & $ → ajuste o Imposto com prévia ao vivo ou celebre o Festival das Águas",
            "Open ⚖ Gov & $ → tune Taxes with live preview or launch the Waters Festival", "gov"
        )
        neighbors.none { it.hasTradeRoute || it.isAllied || it.hasDispute } -> GuidedGoal(
            4, "Diplomacia & Frotas!", "Diplomacy & Fleets!",
            "Em ⚖ Gov & $ → aba Diplomacia, envie frotas comerciais, sele aliança ou inicie disputa!",
            "In ⚖ Gov & $ → Diplomacy tab, launch trade fleets, ally, or spark border conflict!", "gov"
        )
        else -> GuidedGoal(
            5, "Alcance a Era ${minOf(6, era + 1)} e Invenções!", "Reach Era ${minOf(6, era + 1)} & Inventions!",
            "Inspire gênios, crie famílias personalizadas ou ramifique Outro Futuro na Crônica!",
            "Inspire geniuses, create custom families, or branch a New Future in Chronicle!", "chronicle"
        )
    }
}
