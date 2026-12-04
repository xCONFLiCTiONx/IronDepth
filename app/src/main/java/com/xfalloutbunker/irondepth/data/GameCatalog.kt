package com.xfalloutbunker.irondepth.data

import java.util.UUID
import kotlin.random.Random

data class TechNode(
    val id: String,
    val title: String,
    val description: String,
    val costScrap: Int,
    val costTech: Int,
    val costAlloy: Int
)

data class CraftRecipe(
    val id: String,
    val templateId: String,
    val name: String,
    val kind: GearKind,
    val rarity: ItemRarity,
    val costScrap: Int,
    val costAlloy: Int,
    val costTech: Int,
    val minDamage: Int = 0,
    val maxDamage: Int = 0,
    val statBonuses: Map<StatType, Int> = emptyMap(),
    val outfitColorHex: Long = 0xFF3F4652
)

object GameCatalog {

    const val GRID_COLS = 8
    const val GRID_FLOORS = 9
    const val ELEVATOR_DEFAULT_COL = 2

    val techNodes: List<TechNode> = listOf(
        TechNode(
            id = "auto_drones",
            title = "Overclocked Conduits",
            description = "Boosts all room production speed by +25% and harvest Scrap by +20%.",
            costScrap = 320,
            costTech = 6,
            costAlloy = 10
        ),
        TechNode(
            id = "reinforced_bulkheads",
            title = "Reinforced Bulkheads",
            description = "Slows incident spread by 45% and boosts Blast Gate armor.",
            costScrap = 280,
            costTech = 5,
            costAlloy = 14
        ),
        TechNode(
            id = "solar_surface_array",
            title = "Surface Solar Array",
            description = "Passive +1.8 kW/s Power trickle from canyon collectors.",
            costScrap = 360,
            costTech = 8,
            costAlloy = 16
        ),
        TechNode(
            id = "rad_resistant_crops",
            title = "Bio-Shielded Crops",
            description = "Aero-Farms & Hydro-Purifiers produce +25% more resources.",
            costScrap = 400,
            costTech = 9,
            costAlloy = 12
        ),
        TechNode(
            id = "exo_fabrication",
            title = "Exo-Frame Fabrication",
            description = "All survivors deal +25% combat damage and gain +15% XP.",
            costScrap = 480,
            costTech = 12,
            costAlloy = 20
        ),
        TechNode(
            id = "deep_ventilation",
            title = "Deep Scrubbers",
            description = "Reduces Oxygen drain by 35% and raises base morale +8%.",
            costScrap = 340,
            costTech = 7,
            costAlloy = 14
        )
    )

    val craftRecipes: List<CraftRecipe> = listOf(
        CraftRecipe(
            id = "craft_arc_pistol",
            templateId = "w_arc_pistol",
            name = "Voltaic Arc Pistol",
            kind = GearKind.WEAPON,
            rarity = ItemRarity.COMMON,
            costScrap = 120,
            costAlloy = 6,
            costTech = 1,
            minDamage = 6,
            maxDamage = 9
        ),
        CraftRecipe(
            id = "craft_rail_carbine",
            templateId = "w_rail_carbine",
            name = "Kestrel Rail Carbine",
            kind = GearKind.WEAPON,
            rarity = ItemRarity.RARE,
            costScrap = 260,
            costAlloy = 12,
            costTech = 4,
            minDamage = 11,
            maxDamage = 16
        ),
        CraftRecipe(
            id = "craft_plasma_lance",
            templateId = "w_plasma_lance",
            name = "Helios Plasma Lance",
            kind = GearKind.WEAPON,
            rarity = ItemRarity.EPIC,
            costScrap = 460,
            costAlloy = 20,
            costTech = 9,
            minDamage = 18,
            maxDamage = 25
        ),
        CraftRecipe(
            id = "craft_mech_rig",
            templateId = "o_mech_rig",
            name = "Turbine Mechanic Rig",
            kind = GearKind.OUTFIT,
            rarity = ItemRarity.COMMON,
            costScrap = 110,
            costAlloy = 5,
            costTech = 1,
            statBonuses = mapOf(StatType.RESOLVE to 2, StatType.LOGIC to 1),
            outfitColorHex = 0xFFB45309
        ),
        CraftRecipe(
            id = "craft_hazmat_suit",
            templateId = "o_hazmat_suit",
            name = "Aegis Hazmat Shell",
            kind = GearKind.OUTFIT,
            rarity = ItemRarity.RARE,
            costScrap = 240,
            costAlloy = 10,
            costTech = 4,
            statBonuses = mapOf(StatType.VITALITY to 3, StatType.OPTICS to 2),
            outfitColorHex = 0xFF0E7490
        ),
        CraftRecipe(
            id = "craft_vanguard_exo",
            templateId = "o_vanguard_exo",
            name = "Vanguard Exo-Coat",
            kind = GearKind.OUTFIT,
            rarity = ItemRarity.EPIC,
            costScrap = 440,
            costAlloy = 18,
            costTech = 8,
            statBonuses = mapOf(StatType.RESOLVE to 3, StatType.AGILITY to 2, StatType.SAVVY to 2),
            outfitColorHex = 0xFFEA580C
        )
    )

    private val firstNames = listOf(
        "Elena", "Marcus", "Sora", "Dante", "Nadia", "Kael", "Tessa", "Vance",
        "Mira", "Orin", "Lyra", "Caleb", "Rhea", "Jaxon", "Freya", "Gideon",
        "Zara", "Rowan", "Iris", "Bram", "Kira", "Silas", "Nova", "Cole"
    )

    private val lastNames = listOf(
        "Voss", "Mercer", "Kovac", "Hale", "Sterling", "Sato", "Reyes", "Thorne",
        "Keller", "Cross", "Lindqvist", "Marrow", "Vane", "Okafor", "Briggs", "Solis"
    )

    private val skinTones = listOf(
        0xFFF1C29B, 0xFFE0AC82, 0xFFC68A5E, 0xFF9C6644, 0xFF7B4B2A
    )

    private val hairColors = listOf(
        0xFF1F1A17, 0xFF4A3122, 0xFF7C4D2B, 0xFFB48342, 0xFF8E2B25, 0xFF6B7280
    )

    val wastelandEncounters = listOf(
        "Scouted a collapsed solar substation in the red canyon.",
        "Bypassed a rusted blast hatch using a magnetic crowbar.",
        "Avoided an ash squall inside an abandoned rail tunnel.",
        "Traded clean water filters with a passing ridge nomad.",
        "Dismantled a derelict relay beacon for intact capacitors.",
        "Spotted dust crawlers on the mesa rim and kept low.",
        "Found a sealed logistics locker under a highway overpass.",
        "Mapped a fresh geothermal fissure for Sector Command."
    )

    val buildableRooms: List<RoomType> = listOf(
        RoomType.ELEVATOR,
        RoomType.POWER_TURBINE,
        RoomType.WATER_PURIFIER,
        RoomType.HYDRO_FARM,
        RoomType.ATMO_SCRUBBER,
        RoomType.BUNK_QUARTERS,
        RoomType.MED_BAY,
        RoomType.BIO_LAB,
        RoomType.FORGE_WORKSHOP,
        RoomType.COMMS_ARRAY,
        RoomType.STORAGE_VAULT,
        RoomType.GEO_REACTOR
    )

    fun randomGear(rarity: ItemRarity, rng: Random = Random.Default): GearItem {
        val isWeapon = rng.nextBoolean()
        val id = UUID.randomUUID().toString().take(8)
        return if (isWeapon) {
            when (rarity) {
                ItemRarity.COMMON -> GearItem(
                    id = id, templateId = "w_wrench", name = "Pneumatic Wrench",
                    kind = GearKind.WEAPON, rarity = rarity, minDamage = 4, maxDamage = 7, scrapValue = 25
                )
                ItemRarity.RARE -> GearItem(
                    id = id, templateId = "w_carbine", name = "Kestrel Rail Carbine",
                    kind = GearKind.WEAPON, rarity = rarity, minDamage = 11, maxDamage = 16, scrapValue = 70
                )
                ItemRarity.EPIC -> GearItem(
                    id = id, templateId = "w_plasma", name = "Helios Plasma Lance",
                    kind = GearKind.WEAPON, rarity = rarity, minDamage = 18, maxDamage = 25, scrapValue = 140
                )
                ItemRarity.LEGENDARY -> GearItem(
                    id = id, templateId = "w_nova", name = "IronDepth Nova Cannon",
                    kind = GearKind.WEAPON, rarity = rarity, minDamage = 26, maxDamage = 36, scrapValue = 280
                )
            }
        } else {
            when (rarity) {
                ItemRarity.COMMON -> GearItem(
                    id = id, templateId = "o_jumpsuit", name = "Utility Coveralls",
                    kind = GearKind.OUTFIT, rarity = rarity,
                    statBonuses = mapOf(StatType.RESOLVE to 1, StatType.AGILITY to 1),
                    outfitColorHex = 0xFF475569, scrapValue = 25
                )
                ItemRarity.RARE -> GearItem(
                    id = id, templateId = "o_hazmat", name = "Aegis Hazmat Shell",
                    kind = GearKind.OUTFIT, rarity = rarity,
                    statBonuses = mapOf(StatType.VITALITY to 3, StatType.OPTICS to 2),
                    outfitColorHex = 0xFF0E7490, scrapValue = 70
                )
                ItemRarity.EPIC -> GearItem(
                    id = id, templateId = "o_vanguard", name = "Vanguard Exo-Coat",
                    kind = GearKind.OUTFIT, rarity = rarity,
                    statBonuses = mapOf(StatType.RESOLVE to 3, StatType.AGILITY to 2, StatType.SAVVY to 2),
                    outfitColorHex = 0xFFEA580C, scrapValue = 140
                )
                ItemRarity.LEGENDARY -> GearItem(
                    id = id, templateId = "o_commander", name = "Citadel Commander Rig",
                    kind = GearKind.OUTFIT, rarity = rarity,
                    statBonuses = mapOf(
                        StatType.VITALITY to 3, StatType.RESOLVE to 3,
                        StatType.LOGIC to 3, StatType.SAVVY to 3
                    ),
                    outfitColorHex = 0xFFD97706, scrapValue = 280
                )
            }
        }
    }

    fun generateSurvivor(
        rng: Random = Random.Default,
        legendary: Boolean = false,
        waitingAtGate: Boolean = false
    ): Survivor {
        val name = "${firstNames.random(rng)} ${lastNames.random(rng)}"
        val baseMin = if (legendary) 5 else 1
        val baseMax = if (legendary) 9 else 5
        val stats = ValorsStats(
            vitality = rng.nextInt(baseMin, baseMax + 1),
            agility = rng.nextInt(baseMin, baseMax + 1),
            logic = rng.nextInt(baseMin, baseMax + 1),
            optics = rng.nextInt(baseMin, baseMax + 1),
            resolve = rng.nextInt(baseMin, baseMax + 1),
            savvy = rng.nextInt(baseMin, baseMax + 1)
        )
        val level = if (legendary) rng.nextInt(5, 9) else 1
        val maxHp = 95f + stats.vitality * 12f + (level - 1) * 10f
        return Survivor(
            id = UUID.randomUUID().toString().take(8),
            name = name,
            level = level,
            hp = maxHp,
            maxHp = maxHp,
            morale = if (legendary) 92f else rng.nextInt(76, 88).toFloat(),
            stats = stats,
            weapon = if (legendary) randomGear(ItemRarity.EPIC, rng).copy(kind = GearKind.WEAPON, name = "Helios Plasma Lance", minDamage = 18, maxDamage = 24) else null,
            outfit = if (legendary) randomGear(ItemRarity.RARE, rng).copy(kind = GearKind.OUTFIT, name = "Ranger Dustcoat", outfitColorHex = 0xFFC2410C, statBonuses = mapOf(StatType.RESOLVE to 2, StatType.SAVVY to 2)) else null,
            skinToneHex = skinTones.random(rng),
            hairColorHex = hairColors.random(rng),
            hairStyle = rng.nextInt(0, 4),
            worldX = if (waitingAtGate) -0.9f else 1.2f,
            worldFloor = 0f,
            targetX = if (waitingAtGate) -0.9f else 1.2f,
            targetFloor = 0,
            state = if (waitingAtGate) SurvivorState.WAITING_AT_GATE else SurvivorState.WORKING
        )
    }

    fun initialObjectives(): List<BunkerObjective> = listOf(
        BunkerObjective(
            id = "obj_power_1",
            kind = ObjectiveKind.COLLECT_POWER,
            title = "Harvest Power 3 times",
            target = 3,
            rewardScrap = 160
        ),
        BunkerObjective(
            id = "obj_build_1",
            kind = ObjectiveKind.BUILD_ROOM,
            title = "Build a new Bunker Room",
            target = 1,
            rewardScrap = 180
        ),
        BunkerObjective(
            id = "obj_rush_1",
            kind = ObjectiveKind.RUSH_SUCCESS,
            title = "Succeed at 1 Room Rush",
            target = 1,
            rewardScrap = 200,
            rewardCrate = true
        )
    )

    fun createNewBunker(rng: Random = Random.Default): BunkerState {
        val gate = BunkerRoom(id = "r_gate", type = RoomType.BLAST_GATE, floor = 0, startCol = 0, width = 2, level = 1)
        val elev0 = BunkerRoom(id = "r_e0", type = RoomType.ELEVATOR, floor = 0, startCol = ELEVATOR_DEFAULT_COL, width = 1)
        val elev1 = BunkerRoom(id = "r_e1", type = RoomType.ELEVATOR, floor = 1, startCol = ELEVATOR_DEFAULT_COL, width = 1)
        val power = BunkerRoom(id = "r_pow", type = RoomType.POWER_TURBINE, floor = 0, startCol = 3, width = 2, productionProgress = 1f, readyToCollect = true)
        val bunks = BunkerRoom(id = "r_bunk", type = RoomType.BUNK_QUARTERS, floor = 0, startCol = 5, width = 1)
        val water = BunkerRoom(id = "r_wat", type = RoomType.WATER_PURIFIER, floor = 1, startCol = 0, width = 2, productionProgress = 0.65f)
        val farm = BunkerRoom(id = "r_farm", type = RoomType.HYDRO_FARM, floor = 1, startCol = 3, width = 2, productionProgress = 0.55f)
        val scrubber = BunkerRoom(id = "r_air", type = RoomType.ATMO_SCRUBBER, floor = 1, startCol = 5, width = 1, productionProgress = 0.60f)

        val rooms = listOf(gate, elev0, elev1, power, bunks, water, farm, scrubber)

        // Scatter deep bedrock boulders on lower floors for excavation
        val rocks = mutableListOf<RockCell>()
        for (f in 2 until GRID_FLOORS) {
            for (c in 0 until GRID_COLS) {
                if (c != ELEVATOR_DEFAULT_COL && rng.nextFloat() < 0.34f) {
                    rocks += RockCell(floor = f, col = c, clearCost = 60 + f * 35)
                }
            }
        }

        val starters = listOf(
            generateSurvivor(rng).copy(
                name = "Elena Voss",
                rank = CommandRank.DIRECTOR,
                ledDepartment = Department.ENERGY,
                stats = ValorsStats(vitality = 5, agility = 4, logic = 5, optics = 4, resolve = 7, savvy = 6),
                assignedRoomId = power.id,
                worldX = 3.7f, targetX = 3.7f, worldFloor = 0f, targetFloor = 0,
                weapon = randomGear(ItemRarity.RARE, rng).copy(kind = GearKind.WEAPON, name = "Kestrel Rail Carbine", minDamage = 11, maxDamage = 16),
                outfit = randomGear(ItemRarity.EPIC, rng).copy(kind = GearKind.OUTFIT, name = "Director Coat", outfitColorHex = 0xFFB45309, statBonuses = mapOf(StatType.RESOLVE to 2, StatType.SAVVY to 2))
            ),
            generateSurvivor(rng).copy(
                name = "Marcus Hale",
                rank = CommandRank.DEPUTY,
                ledDepartment = Department.ENERGY,
                stats = ValorsStats(vitality = 5, agility = 4, logic = 4, optics = 5, resolve = 6, savvy = 5),
                assignedRoomId = power.id,
                worldX = 4.4f, targetX = 4.4f, worldFloor = 0f, targetFloor = 0,
                weapon = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.WEAPON, name = "Voltaic Arc Pistol", minDamage = 6, maxDamage = 9)
            ),
            generateSurvivor(rng).copy(
                name = "Sora Sato",
                rank = CommandRank.DEPT_CHIEF,
                ledDepartment = Department.HYDRO,
                stats = ValorsStats(vitality = 4, agility = 4, logic = 5, optics = 7, resolve = 3, savvy = 5),
                assignedRoomId = water.id,
                worldX = 0.9f, targetX = 0.9f, worldFloor = 1f, targetFloor = 1,
                weapon = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.WEAPON, name = "Voltaic Arc Pistol", minDamage = 6, maxDamage = 9),
                outfit = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.OUTFIT, name = "Hydro Coat", outfitColorHex = 0xFF0E7490, statBonuses = mapOf(StatType.OPTICS to 2))
            ),
            generateSurvivor(rng).copy(
                name = "Dante Reyes",
                rank = CommandRank.DEPT_CHIEF,
                ledDepartment = Department.AGRI,
                stats = ValorsStats(vitality = 4, agility = 7, logic = 3, optics = 4, resolve = 4, savvy = 4),
                assignedRoomId = farm.id,
                worldX = 3.9f, targetX = 3.9f, worldFloor = 1f, targetFloor = 1,
                weapon = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.WEAPON, name = "Pneumatic Wrench", minDamage = 5, maxDamage = 8)
            ),
            generateSurvivor(rng).copy(
                name = "Nadia Keller",
                rank = CommandRank.DEPT_CHIEF,
                ledDepartment = Department.LIFE_SUPPORT,
                stats = ValorsStats(vitality = 7, agility = 4, logic = 5, optics = 3, resolve = 4, savvy = 5),
                assignedRoomId = scrubber.id,
                worldX = 5.45f, targetX = 5.45f, worldFloor = 1f, targetFloor = 1,
                weapon = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.WEAPON, name = "Voltaic Arc Pistol", minDamage = 6, maxDamage = 9)
            ),
            generateSurvivor(rng).copy(
                name = "Cole Mercer",
                rank = CommandRank.DEPT_CHIEF,
                ledDepartment = Department.SECURITY_OPS,
                stats = ValorsStats(vitality = 6, agility = 5, logic = 3, optics = 5, resolve = 6, savvy = 4),
                assignedRoomId = gate.id,
                worldX = 1.0f, targetX = 1.0f, worldFloor = 0f, targetFloor = 0,
                weapon = randomGear(ItemRarity.RARE, rng).copy(kind = GearKind.WEAPON, name = "Kestrel Rail Carbine", minDamage = 11, maxDamage = 16),
                outfit = randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.OUTFIT, name = "Bastion Armor", outfitColorHex = 0xFF334155, statBonuses = mapOf(StatType.RESOLVE to 2))
            ),
            generateSurvivor(rng, waitingAtGate = true).copy(
                name = "Kael Thorne",
                stats = ValorsStats(vitality = 5, agility = 5, logic = 4, optics = 4, resolve = 5, savvy = 5)
            )
        )

        return BunkerState(
            rooms = rooms,
            rocks = rocks,
            survivors = starters,
            inventory = listOf(
                randomGear(ItemRarity.RARE, rng).copy(kind = GearKind.WEAPON, name = "Kestrel Rail Carbine", minDamage = 11, maxDamage = 16),
                randomGear(ItemRarity.COMMON, rng).copy(kind = GearKind.OUTFIT, name = "Aegis Field Vest", outfitColorHex = 0xFF334155, statBonuses = mapOf(StatType.VITALITY to 2))
            ),
            objectives = initialObjectives(),
            lastSavedEpochMs = System.currentTimeMillis()
        )
    }
}
