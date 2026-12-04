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
    AGRI("Kitchen & Foraging", "Food", 0xFF22C55E),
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
    val drawableKey: String,
    val shutdownPriority: Int = 5,
    val minPopulation: Int = 0,
    val minCrewLevel: Int = 1
) {
    BLAST_GATE(
        title = "Blast Gate",
        subtitle = "Armored Surface Airlock",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.RESOLVE,
        baseCost = 0,
        powerDrain = 0.25f,
        canMerge = false,
        maxLevel = 3,
        baseCapacityPerTile = 2,
        drawableKey = "room_gate",
        shutdownPriority = 10
    ),
    ELEVATOR(
        title = "Lift Shaft",
        subtitle = "Vertical Transit",
        department = null,
        primaryStat = null,
        baseCost = 120,
        powerDrain = 0.10f,
        canMerge = false,
        maxLevel = 1,
        baseCapacityPerTile = 0,
        drawableKey = "elevator",
        shutdownPriority = 11
    ),
    POWER_TURBINE(
        title = "Turbine Bay",
        subtitle = "Generates Power (kW)",
        department = Department.ENERGY,
        primaryStat = StatType.RESOLVE,
        baseCost = 150,
        powerDrain = 0f,
        canMerge = true,
        drawableKey = "room_power",
        shutdownPriority = 99
    ),
    WATER_PURIFIER(
        title = "Hydro-Purifier",
        subtitle = "Purifies Water (L)",
        department = Department.HYDRO,
        primaryStat = StatType.OPTICS,
        baseCost = 150,
        powerDrain = 0.58f,
        canMerge = true,
        drawableKey = "room_water",
        shutdownPriority = 8
    ),
    HYDRO_FARM(
        title = "Bunker Kitchen",
        subtitle = "Cooks Raw Food -> Rations",
        department = Department.AGRI,
        primaryStat = StatType.AGILITY,
        baseCost = 150,
        powerDrain = 0.52f,
        canMerge = true,
        drawableKey = "room_food",
        shutdownPriority = 7
    ),
    ATMO_SCRUBBER(
        title = "Atmo-Scrubber",
        subtitle = "Purifies Air (O2)",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.VITALITY,
        baseCost = 190,
        powerDrain = 0.62f,
        canMerge = true,
        drawableKey = "room_comms",
        shutdownPriority = 9
    ),
    BUNK_QUARTERS(
        title = "Bunk Quarters",
        subtitle = "Housing & Morale",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.SAVVY,
        baseCost = 170,
        powerDrain = 0.28f,
        canMerge = true,
        drawableKey = "room_living",
        shutdownPriority = 6
    ),
    MED_BAY(
        title = "Med-Bay",
        subtitle = "Synthesizes Med-Gel",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.LOGIC,
        baseCost = 280,
        powerDrain = 0.68f,
        canMerge = true,
        drawableKey = "room_medbay",
        shutdownPriority = 4,
        minPopulation = 8,
        minCrewLevel = 2
    ),
    BIO_LAB(
        title = "Isotope Lab",
        subtitle = "Rad-Flush & Tech",
        department = Department.LIFE_SUPPORT,
        primaryStat = StatType.LOGIC,
        baseCost = 340,
        powerDrain = 0.78f,
        canMerge = true,
        drawableKey = "room_medbay",
        shutdownPriority = 3,
        minPopulation = 10,
        minCrewLevel = 3
    ),
    FORGE_WORKSHOP(
        title = "Forge Workshop",
        subtitle = "Crafts Gear & Alloy",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.RESOLVE,
        baseCost = 380,
        powerDrain = 0.85f,
        canMerge = true,
        drawableKey = "room_workshop",
        shutdownPriority = 1,
        minPopulation = 11,
        minCrewLevel = 4
    ),
    COMMS_ARRAY(
        title = "Comms Array",
        subtitle = "Recruits & Morale",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.SAVVY,
        baseCost = 360,
        powerDrain = 0.65f,
        canMerge = true,
        drawableKey = "room_comms",
        shutdownPriority = 2,
        minPopulation = 9,
        minCrewLevel = 3
    ),
    STORAGE_VAULT(
        title = "Cargo Vault",
        subtitle = "Expands Storage Caps",
        department = Department.SECURITY_OPS,
        primaryStat = StatType.VITALITY,
        baseCost = 240,
        powerDrain = 0.22f,
        canMerge = true,
        drawableKey = "room_workshop",
        shutdownPriority = 5,
        minPopulation = 7,
        minCrewLevel = 2
    ),
    GEO_REACTOR(
        title = "Geo-Reactor",
        subtitle = "Massive Deep Power",
        department = Department.ENERGY,
        primaryStat = StatType.RESOLVE,
        baseCost = 680,
        powerDrain = 0f,
        canMerge = true,
        drawableKey = "room_power",
        shutdownPriority = 99,
        minPopulation = 13,
        minCrewLevel = 5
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
    IDLE_WAITING,
    WALKING,
    RIDING_ELEVATOR,
    FIGHTING,
    REPAIRING,
    WAITING_AT_GATE,
    EXPLORING,
    CRYOSLEEP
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
    val roomLevels: Map<RoomType, Int> = emptyMap(),
    val roomXp: Map<RoomType, Float> = emptyMap(),
    val statXp: Map<StatType, Float> = emptyMap(),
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

    fun xpForNextLevel(): Float = 140f + level * 95f

    fun trainCost(): Int = 75 + level * 35

    fun roomLevelFor(type: RoomType): Int = roomLevels[type] ?: 0

    fun roomXpForNext(type: RoomType): Float = 45f + roomLevelFor(type) * 35f

    fun statXpForNext(stat: StatType): Float = 65f + stats.get(stat) * 45f

    fun roomFitScore(type: RoomType): Float {
        val statVal = type.primaryStat?.let { effectiveStats().get(it) } ?: 2
        val mastery = roomLevelFor(type)
        return statVal * 2.2f + mastery * 2.5f + level * 0.45f
    }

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
    val isClosed: Boolean = false,
    val efficiencyPct: Int = 100,
    val rushRiskBonus: Float = 0f,
    val incident: RoomIncident? = null
) {
    val endColExclusive: Int get() = startCol + width
    val maxWorkers: Int get() = if (type == RoomType.ELEVATOR) 0 else type.baseCapacityPerTile * width
    val activeWorkstations: Int
        get() = when (type) {
            RoomType.ELEVATOR -> 0
            RoomType.BUNK_QUARTERS -> 0
            RoomType.BLAST_GATE -> width
            else -> (width * level.coerceAtMost(2)).coerceAtMost(maxWorkers)
        }
    val needsRepair: Boolean get() = integrity < 99.5f

    fun rawFoodPerCycle(): Float = if (type == RoomType.HYDRO_FARM) 8f * width else 0f

    fun recommendedStatPerWorker(): Int = when (level) {
        1 -> 3
        2 -> 5
        else -> 7
    }

    fun recommendedRoomLevel(): Int = when (level) {
        1 -> 0
        2 -> 2
        else -> 4
    }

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

enum class ExpeditionMission(val title: String, val subtitle: String) {
    HUNT_GATHER("Hunt & Gather", "Raw Food & Water"),
    SCAVENGE("Scavenge", "Scrap, Alloy & Gear")
}

@Serializable
data class WastelandExpedition(
    val id: String,
    val survivorId: String,
    val mission: ExpeditionMission = ExpeditionMission.SCAVENGE,
    val elapsedSeconds: Float = 0f,
    val returning: Boolean = false,
    val returnSecondsRemaining: Float = 0f,
    val medGelCount: Int = 2,
    val radFlushCount: Int = 1,
    val foundRawFood: Int = 0,
    val foundWater: Int = 0,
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
    val power: Float = 68f,
    val maxPower: Float = 140f,
    val water: Float = 62f,
    val maxWater: Float = 120f,
    val food: Float = 60f,
    val maxFood: Float = 120f,
    val rawFood: Float = 26f,
    val maxRawFood: Float = 90f,
    val oxygen: Float = 74f,
    val maxOxygen: Float = 130f,
    val scrap: Int = 210,
    val alloy: Int = 8,
    val techParts: Int = 4,
    val medGel: Int = 3,
    val maxMedGel: Int = 12,
    val radFlush: Int = 2,
    val maxRadFlush: Int = 12,
    val supplyCrates: Int = 0,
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
    val recruitTimer: Float = 95f,
    val soundEnabled: Boolean = true,
    // Autonomous leadership standing orders (run via your Director + Dept Chiefs!)
    val autoSustainEnabled: Boolean = false,
    val autoAcceptAway: Boolean = true,
    val autoCollectAway: Boolean = true,
    val designatedHunterId: String? = null,
    val designatedScavengerId: String? = null,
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
        get() = rooms.sumOf { (it.type.powerDrain * it.width * (1f + (it.level - 1) * 0.28f)).toDouble() }.toFloat()

    val activePowerDemandPerSec: Float
        get() = rooms.filter { it.powered && !it.isClosed }
            .sumOf { (it.type.powerDrain * it.width * (1f + (it.level - 1) * 0.28f)).toDouble() }.toFloat()

    val awakeSurvivors: List<Survivor>
        get() = activeSurvivors.filter { it.state != SurvivorState.CRYOSLEEP }

    val cryosleepSurvivors: List<Survivor>
        get() = activeSurvivors.filter { it.state == SurvivorState.CRYOSLEEP }

    val inBunkerAwakeSurvivors: List<Survivor>
        get() = activeSurvivors.filter {
            it.state != SurvivorState.CRYOSLEEP && it.state != SurvivorState.EXPLORING
        }

    val foodDemandPerSec: Float
        get() = inBunkerAwakeSurvivors.size * 0.11f

    val waterDemandPerSec: Float
        get() = inBunkerAwakeSurvivors.size * 0.12f

    val oxygenDemandPerSec: Float
        get() = inBunkerAwakeSurvivors.size * 0.09f + rooms.count { it.incident?.type == IncidentType.FIRE } * 1.1f

    val highestCrewLevel: Int
        get() = activeSurvivors.maxOfOrNull { it.level } ?: 1

    fun isRoomUnlocked(type: RoomType): Boolean {
        val popOk = activeSurvivors.size >= type.minPopulation
        val lvlOk = type.minCrewLevel <= 1 || highestCrewLevel >= type.minCrewLevel
        return popOk && lvlOk
    }

    fun roomLockReason(type: RoomType): String? {
        if (isRoomUnlocked(type)) return null
        val parts = buildList {
            if (activeSurvivors.size < type.minPopulation) add("${type.minPopulation} Crew (have ${activeSurvivors.size})")
            if (highestCrewLevel < type.minCrewLevel) add("Lvl ${type.minCrewLevel}+ Crew (max Lvl $highestCrewLevel)")
        }
        return "Needs " + parts.joinToString(" & ")
    }

    fun nextBuildSuggestion(): BuildSuggestion? {
        val ownedTypes = rooms.map { it.type }.toSet()
        val progressionOrder = listOf(
            RoomType.POWER_TURBINE,
            RoomType.WATER_PURIFIER,
            RoomType.HYDRO_FARM,
            RoomType.ATMO_SCRUBBER,
            RoomType.BUNK_QUARTERS,
            RoomType.STORAGE_VAULT,
            RoomType.MED_BAY,
            RoomType.COMMS_ARRAY,
            RoomType.BIO_LAB,
            RoomType.FORGE_WORKSHOP,
            RoomType.GEO_REACTOR
        )

        val unowned = progressionOrder.filter { it !in ownedTypes }
        val nextUnlockedUnowned = unowned.firstOrNull { isRoomUnlocked(it) }
        if (nextUnlockedUnowned != null) {
            val reason = when (nextUnlockedUnowned) {
                RoomType.STORAGE_VAULT -> "Expands Power, Water, Food & Raw Food storage caps."
                RoomType.MED_BAY -> "Synthesizes Med-Gel and trains crew Logic (smartness)."
                RoomType.COMMS_ARRAY -> "Attracts new wasteland recruits faster & raises morale."
                RoomType.BIO_LAB -> "Produces Rad-Flush & Tech-Parts and trains Logic."
                RoomType.FORGE_WORKSHOP -> "Produces Alloy so you can craft stronger weapons & rigs."
                RoomType.GEO_REACTOR -> "Generates massive deep power to prevent late-game blackouts."
                else -> nextUnlockedUnowned.subtitle
            }
            return BuildSuggestion.BuildNew(nextUnlockedUnowned, reason, unlocked = true)
        }

        // If unowned rooms exist but are all locked, show the next unlock milestone!
        val nextLocked = unowned.minByOrNull { it.minPopulation * 10 + it.minCrewLevel }
        if (nextLocked != null) {
            // If player also lacks housing capacity to reach the required population, note it clearly
            val extraHint = if (maxPopulation < nextLocked.minPopulation) {
                " Build/upgrade Bunk Quarters to fit ${nextLocked.minPopulation} crew."
            } else {
                " Keep crew working to level up and recruit more survivors."
            }
            return BuildSuggestion.BuildNew(
                roomType = nextLocked,
                reason = (roomLockReason(nextLocked) ?: "") + extraHint,
                unlocked = false,
                lockReason = roomLockReason(nextLocked)
            )
        }

        // Player owns every room type -> suggest upgrading the highest-impact upgradeable room!
        val upgradePriority = listOf(
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR,
            RoomType.HYDRO_FARM, RoomType.WATER_PURIFIER,
            RoomType.ATMO_SCRUBBER, RoomType.BUNK_QUARTERS,
            RoomType.MED_BAY, RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP,
            RoomType.COMMS_ARRAY, RoomType.STORAGE_VAULT, RoomType.BLAST_GATE
        )
        val candidate = rooms
            .filter { it.level < it.type.maxLevel && it.upgradeCost() > 0 }
            .sortedWith(compareBy<BunkerRoom> { it.level }.thenBy { upgradePriority.indexOf(it.type).let { i -> if (i < 0) 99 else i } })
            .firstOrNull()

        if (candidate != null) {
            val nextLvl = candidate.level + 1
            val reason = "You own all room types! Upgrade to Lvl $nextLvl for higher output & more workstations."
            return BuildSuggestion.UpgradeExisting(candidate, reason)
        }
        return null
    }
}

sealed class BuildSuggestion {
    data class BuildNew(
        val roomType: RoomType,
        val reason: String,
        val unlocked: Boolean,
        val lockReason: String? = null
    ) : BuildSuggestion()

    data class UpgradeExisting(
        val room: BunkerRoom,
        val reason: String
    ) : BuildSuggestion()
}
