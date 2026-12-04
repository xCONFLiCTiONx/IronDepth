package com.xfalloutbunker.irondepth.data

import kotlinx.serialization.Serializable

enum class StatType(val code: String, val label: String) {
    VITALITY("V", "Vitality"),
    AGILITY("A", "Agility"),
    LOGIC("L", "Logic"),
    OPTICS("O", "Optics"),
    RESOLVE("R", "Resolve"),
    SAVVY("S", "Savvy")
}

enum class Department(val title: String, val shortTitle: String, val accentHex: Long) {
    ENERGY("Energy & Power", "Power", 0xFFFAAD3F),
    HYDRO("Hydro & Water", "Water", 0xFF38BDF8),
    AGRI("Aero-Farms & Food", "Food", 0xFF22C55E),
    LIFE_SUPPORT("Atmo & Medical", "Life", 0xFF2DD4BF),
    SECURITY_OPS("Defense & Forge", "Ops", 0xFFF38020)
}

enum class CommandRank(val title: String, val badge: String, val colorHex: Long) {
    DIRECTOR("Director", "BOSS", 0xFFFACC15),
    DEPUTY("Deputy Director", "DEPUTY", 0xFFFAAD3F),
    DEPT_CHIEF("Dept. Chief", "CHIEF", 0xFF38BDF8),
    OPERATIVE("Operative", "", 0xFFA1A1AA)
}

enum class RoomType(
    val title: String,
    val subtitle: String,
    val department: Department?,
    val primaryStat: StatType?,
    val baseCost: Int,
    val powerDrain: Float,
    val canMerge: Boolean,
    val maxLevel: Int = 3,
    val baseCapacityPerTile: Int = 2,
    val drawableKey: String
) {
    BLAST_GATE(
        title = "Blast Gate",
        subtitle = "Armored Surface Airlock",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.RESOLVE,
        baseCost = 0,
        powerDrain = 0.15f,
        canMerge = false,
        maxLevel = 3,
        baseCapacityPerTile = 2,
        drawableKey = "room_gate"
    ),
    ELEVATOR(
        title = "Lift Shaft",
        subtitle = "Vertical Transit",
        department = null,
        primaryStat = null,
        baseCost = 120,
        powerDrain = 0.05f,
        canMerge = false,
        maxLevel = 1,
        baseCapacityPerTile = 0,
        drawableKey = "elevator"
    ),
    POWER_TURBINE(
        title = "Turbine Bay",
        subtitle = "Generates Power (kW)",
        department = Department.ENERGY,
        primaryStat = StatType.RESOLVE,
        baseCost = 140,
        powerDrain = 0f,
        canMerge = true,
        drawableKey = "room_power"
    ),
    WATER_PURIFIER(
        title = "Hydro-Purifier",
        subtitle = "Purifies Water (L)",
        department = Department.HYDRO,
        primaryStat = StatType.OPTICS,
        baseCost = 140,
        powerDrain = 0.28f,
        canMerge = true,
        drawableKey = "room_water"
    ),
    HYDRO_FARM(
        title = "Aero-Farm",
        subtitle = "Grows Rations (Food)",
        department = Department.AGRI,
        primaryStat = StatType.AGILITY,
        baseCost = 140,
        powerDrain = 0.28f,
        canMerge = true,
        drawableKey = "room_food"
    ),
    ATMO_SCRUBBER(
        title = "Atmo-Scrubber",
        subtitle = "Purifies Air (O2)",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.VITALITY,
        baseCost = 180,
        powerDrain = 0.30f,
        canMerge = true,
        drawableKey = "room_comms"
    ),
    BUNK_QUARTERS(
        title = "Bunk Quarters",
        subtitle = "Housing & Morale",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.SAVVY,
        baseCost = 160,
        powerDrain = 0.16f,
        canMerge = true,
        drawableKey = "room_living"
    ),
    MED_BAY(
        title = "Med-Bay",
        subtitle = "Synthesizes Med-Gel",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.LOGIC,
        baseCost = 260,
        powerDrain = 0.35f,
        canMerge = true,
        drawableKey = "room_medbay"
    ),
    BIO_LAB(
        title = "Isotope Lab",
        subtitle = "Rad-Flush & Tech",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.LOGIC,
        baseCost = 320,
        powerDrain = 0.38f,
        canMerge = true,
        drawableKey = "room_medbay"
    ),
    FORGE_WORKSHOP(
        title = "Forge Workshop",
        subtitle = "Crafts Gear & Alloy",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.RESOLVE,
        baseCost = 360,
        powerDrain = 0.42f,
        canMerge = true,
        drawableKey = "room_workshop"
    ),
    COMMS_ARRAY(
        title = "Comms Array",
        subtitle = "Recruits & Morale",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.SAVVY,
        baseCost = 340,
        powerDrain = 0.38f,
        canMerge = true,
        drawableKey = "room_comms"
    ),
    STORAGE_VAULT(
        title = "Cargo Vault",
        subtitle = "Expands Storage Caps",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.VITALITY,
        baseCost = 220,
        powerDrain = 0.12f,
        canMerge = true,
        drawableKey = "room_workshop"
    ),
    GEO_REACTOR(
        title = "Geo-Reactor",
        subtitle = "Massive Deep Power",
        department = Department.ENERGY,
        primaryStat = StatType.RESOLVE,
        baseCost = 620,
        powerDrain = 0f,
        canMerge = true,
        drawableKey = "room_power"
    )
}

enum class ItemRarity(val label: String, val colorHex: Long) {
    COMMON("Common", 0xFFA1A1AA),
    RARE("Rare", 0xFF38BDF8),
    EPIC("Epic", 0xFFF38020),
    LEGENDARY("Legendary", 0xFFFACC15)
}

enum class GearKind { WEAPON, OUTFIT }

@Serializable
data class GearItem(
    val id: String,
    val templateId: String,
    val name: String,
    val kind: GearKind,
    val rarity: ItemRarity,
    val minDamage: Int = 0,
    val maxDamage: Int = 0,
    val statBonuses: Map<StatType, Int> = emptyMap(),
    val outfitColorHex: Long = 0xFF3F4652,
    val scrapValue: Int = 25
)

@Serializable
data class ValorsStats(
    val vitality: Int = 2,
    val agility: Int = 2,
    val logic: Int = 2,
    val optics: Int = 2,
    val resolve: Int = 2,
    val savvy: Int = 2
) {
    fun get(stat: StatType): Int = when (stat) {
        StatType.VITALITY -> vitality
        StatType.AGILITY -> agility
        StatType.LOGIC -> logic
        StatType.OPTICS -> optics
        StatType.RESOLVE -> resolve
        StatType.SAVVY -> savvy
    }

    fun plus(bonuses: Map<StatType, Int>): ValorsStats = ValorsStats(
        vitality = (vitality + (bonuses[StatType.VITALITY] ?: 0)).coerceAtMost(15),
        agility = (agility + (bonuses[StatType.AGILITY] ?: 0)).coerceAtMost(15),
        logic = (logic + (bonuses[StatType.LOGIC] ?: 0)).coerceAtMost(15),
        optics = (optics + (bonuses[StatType.OPTICS] ?: 0)).coerceAtMost(15),
        resolve = (resolve + (bonuses[StatType.RESOLVE] ?: 0)).coerceAtMost(15),
        savvy = (savvy + (bonuses[StatType.SAVVY] ?: 0)).coerceAtMost(15)
    )
}

enum class SurvivorState {
    WORKING,
    WALKING,
    RIDING_ELEVATOR,
    FIGHTING,
    REPAIRING,
    WAITING_AT_GATE,
    EXPLORING
}

@Serializable
data class Survivor(
    val id: String,
    val name: String,
    val level: Int = 1,
    val xp: Float = 0f,
    val pendingLevelUp: Boolean = false,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val radiation: Float = 0f,
    val morale: Float = 84f,
    val stats: ValorsStats = ValorsStats(),
    val assignedRoomId: String? = null,
    val emergencyRoomId: String? = null, // Temporary room during all-hands incident response
    val rank: CommandRank = CommandRank.OPERATIVE,
    val ledDepartment: Department? = null,
    val weapon: GearItem? = null,
    val outfit: GearItem? = null,
    val skinToneHex: Long = 0xFFD9A689,
    val hairColorHex: Long = 0xFF2B211B,
    val hairStyle: Int = 0,
    val worldX: Float = 1.0f,
    val worldFloor: Float = 0f,
    val targetX: Float = 1.0f,
    val targetFloor: Int = 0,
    val facingRight: Boolean = true,
    val animPhase: Float = 0f,
    val state: SurvivorState = SurvivorState.WORKING,
    val speechBubble: String? = null,
    val speechTimer: Float = 0f
) {
    fun effectiveStats(): ValorsStats {
        val bonuses = outfit?.statBonuses ?: emptyMap()
        return stats.plus(bonuses)
    }

    fun effectiveMaxHp(): Float = (maxHp - radiation).coerceAtLeast(maxHp * 0.25f)

    fun averageDamage(): Float {
        val rankBonus = when (rank) {
            CommandRank.DIRECTOR -> 4.0f
            CommandRank.DEPUTY -> 2.5f
            CommandRank.DEPT_CHIEF -> 1.8f
            CommandRank.OPERATIVE -> 0f
        }
        val w = weapon ?: return 3.2f + effectiveStats().resolve * 0.45f + rankBonus
        return (w.minDamage + w.maxDamage) * 0.5f + effectiveStats().resolve * 0.35f + effectiveStats().optics * 0.2f + rankBonus
    }

    fun xpForNextLevel(): Float = 100f + level * 65f

    fun trainCost(): Int = 45 + level * 20

    fun spriteKey(): String = when {
        rank == CommandRank.DIRECTOR -> "char_director"
        ledDepartment == Department.ENERGY -> "char_engineer"
        ledDepartment == Department.HYDRO -> "char_hydro"
        ledDepartment == Department.AGRI -> "char_agri"
        ledDepartment == Department.LIFE_SUPPORT -> "char_medic"
        ledDepartment == Department.SECURITY_OPS -> "char_security"
        else -> when ((id.hashCode() and 0x7FFFFFFF) % 5) {
            0 -> "char_engineer"
            1 -> "char_hydro"
            2 -> "char_agri"
            3 -> "char_security"
            else -> "char_medic"
        }
    }
}

enum class IncidentType(val title: String, val iconLabel: String) {
    FIRE("Thermal Fire", "FIRE"),
    CRAWLERS("Tunnel Crawlers", "BREACH"),
    RAIDERS("Surface Raiders", "RAID"),
    SURGE("Arc Surge", "SURGE")
}

@Serializable
data class RoomIncident(
    val type: IncidentType,
    val hp: Float,
    val maxHp: Float,
    val spreadTimer: Float = 38f,
    val enemyCount: Int = 2
)

@Serializable
data class BunkerRoom(
    val id: String,
    val type: RoomType,
    val floor: Int,
    val startCol: Int,
    val width: Int = 1,
    val level: Int = 1,
    val integrity: Float = 100f, // 0..100 structural health (auto-repaired by crew or 1-tap Repair)
    val productionProgress: Float = 0f,
    val readyToCollect: Boolean = false,
    val powered: Boolean = true,
    val rushRiskBonus: Float = 0f,
    val incident: RoomIncident? = null
) {
    val endColExclusive: Int get() = startCol + width
    val maxWorkers: Int get() = if (type == RoomType.ELEVATOR) 0 else type.baseCapacityPerTile * width
    val needsRepair: Boolean get() = integrity < 99.5f

    fun repairCost(): Int = ((100f - integrity) * 0.6f * width).toInt().coerceAtLeast(10)

    fun upgradeCost(): Int {
        if (level >= type.maxLevel) return 0
        val base = if (type == RoomType.BLAST_GATE) 320 else type.baseCost
        return (base * width * (level + 1) * 0.85f).toInt()
    }
}

@Serializable
data class RockCell(
    val floor: Int,
    val col: Int,
    val clearCost: Int
)

@Serializable
data class ExpeditionLogEntry(
    val elapsedMinutes: Int,
    val text: String,
    val isLoot: Boolean = false
)

@Serializable
data class WastelandExpedition(
    val id: String,
    val survivorId: String,
    val elapsedSeconds: Float = 0f,
    val returning: Boolean = false,
    val returnSecondsRemaining: Float = 0f,
    val medGelCount: Int = 2,
    val radFlushCount: Int = 1,
    val foundScrap: Int = 0,
    val foundAlloy: Int = 0,
    val foundTech: Int = 0,
    val foundGear: List<GearItem> = emptyList(),
    val logs: List<ExpeditionLogEntry> = emptyList(),
    val nextEventTimer: Float = 10f
)

enum class ObjectiveKind {
    COLLECT_POWER,
    COLLECT_WATER,
    COLLECT_FOOD,
    RUSH_SUCCESS,
    BUILD_ROOM,
    UPGRADE_ROOM,
    SEND_EXPEDITION,
    RESOLVE_INCIDENT,
    CRAFT_ITEM
}

@Serializable
data class BunkerObjective(
    val id: String,
    val kind: ObjectiveKind,
    val title: String,
    val target: Int,
    val progress: Int = 0,
    val rewardScrap: Int = 150,
    val rewardCrate: Boolean = false,
    val claimed: Boolean = false
) {
    val completed: Boolean get() = progress >= target
}

@Serializable
data class FloatingText(
    val id: String,
    val text: String,
    val worldX: Float,
    val worldFloor: Float,
    val colorHex: Long,
    val age: Float = 0f
)

enum class WeatherKind(val label: String) {
    AMBER_DUSK("Amber Dusk"),
    ASH_STORM("Ash Drift"),
    RAD_SQUALL("Rad Squall"),
    NIGHT_CLEAR("Starlight")
}

@Serializable
data class BunkerState(
    val bunkerCode: String = "CITADEL-09",
    val power: Float = 180f,
    val maxPower: Float = 240f,
    val water: Float = 160f,
    val maxWater: Float = 220f,
    val food: Float = 160f,
    val maxFood: Float = 220f,
    val oxygen: Float = 190f,
    val maxOxygen: Float = 220f,
    val scrap: Int = 560,
    val alloy: Int = 20,
    val techParts: Int = 10,
    val medGel: Int = 6,
    val maxMedGel: Int = 15,
    val radFlush: Int = 5,
    val maxRadFlush: Int = 15,
    val supplyCrates: Int = 1,
    val rooms: List<BunkerRoom> = emptyList(),
    val rocks: List<RockCell> = emptyList(),
    val survivors: List<Survivor> = emptyList(),
    val inventory: List<GearItem> = emptyList(),
    val expeditions: List<WastelandExpedition> = emptyList(),
    val unlockedTechIds: Set<String> = emptySet(),
    val objectives: List<BunkerObjective> = emptyList(),
    val dayTime: Float = 0.25f,
    val weather: WeatherKind = WeatherKind.AMBER_DUSK,
    val weatherTimer: Float = 75f,
    // Minimum 5 minutes (300s) real-time before first/next random threat!
    val incidentCooldown: Float = 320f,
    val recruitTimer: Float = 45f,
    val soundEnabled: Boolean = true,
    // Autonomous leadership standing orders (run via your Director + Dept Chiefs!)
    val autoSustainEnabled: Boolean = true,
    val autoAcceptAway: Boolean = true,
    val autoCollectAway: Boolean = true,
    val lastSavedEpochMs: Long = 0L,
    val totalPlaySeconds: Float = 0f,
    val incidentsResolved: Int = 0
) {
    val maxPopulation: Int
        get() {
            val bunkCap = rooms.filter { it.type == RoomType.BUNK_QUARTERS }
                .sumOf { it.width * (4 + it.level * 2) }
            return (6 + bunkCap).coerceAtLeast(8)
        }

    val activeSurvivors: List<Survivor>
        get() = survivors.filter { it.state != SurvivorState.WAITING_AT_GATE }

    val director: Survivor?
        get() = activeSurvivors.firstOrNull { it.rank == CommandRank.DIRECTOR }

    val deputy: Survivor?
        get() = activeSurvivors.firstOrNull { it.rank == CommandRank.DEPUTY }

    fun chiefFor(dept: Department): Survivor? =
        activeSurvivors.firstOrNull { it.rank == CommandRank.DEPT_CHIEF && it.ledDepartment == dept }

    val averageMorale: Int
        get() {
            val active = activeSurvivors
            if (active.isEmpty()) return 84
            return active.map { it.morale }.average().toInt().coerceIn(0, 100)
        }

    val powerDemandPerSec: Float
        get() = rooms.sumOf { (it.type.powerDrain * it.width * (1f + (it.level - 1) * 0.15f)).toDouble() }.toFloat()

    val foodDemandPerSec: Float
        get() = activeSurvivors.size * 0.17f

    val waterDemandPerSec: Float
        get() = activeSurvivors.size * 0.18f

    val oxygenDemandPerSec: Float
        get() = activeSurvivors.size * 0.13f + rooms.count { it.incident?.type == IncidentType.FIRE } * 0.9f
}
