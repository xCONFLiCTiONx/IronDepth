package com.xfalloutbunker.irondepth.engine

import com.xfalloutbunker.irondepth.data.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random

data class CrateRewardCard(
    val title: String,
    val subtitle: String,
    val rarity: ItemRarity
)

class BunkerEngine(
    initialState: BunkerState,
    initialOfflineReport: OfflineReport?,
    private val saveManager: SaveManager,
    val sound: SoundEngine
) {
    private val rng = Random(System.currentTimeMillis())

    private val _state = MutableStateFlow(recalculateCaps(initialState))
    val state: StateFlow<BunkerState> = _state.asStateFlow()

    private val _offlineReport = MutableStateFlow(initialOfflineReport)
    val offlineReport: StateFlow<OfflineReport?> = _offlineReport.asStateFlow()

    @Volatile
    var liveState: BunkerState = _state.value
        private set

    fun dismissOfflineReport() {
        _offlineReport.value = null
    }

    fun onResumeFromBackground() {
        val loaded = saveManager.load() ?: return
        if (loaded.offlineReport != null) {
            val recalc = recalculateCaps(loaded.state)
            liveState = recalc
            _state.value = recalc
            _offlineReport.value = loaded.offlineReport
        }
    }

    private val _floatingTexts = MutableStateFlow<List<FloatingText>>(emptyList())
    val floatingTexts: StateFlow<List<FloatingText>> = _floatingTexts.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private var saveAccumulator = 0f
    private var uiPublishAccumulator = 0f
    private var bannerTimer = 0f

    init {
        sound.enabled = initialState.soundEnabled
        // Ensure existing saves have a Director + initial Chiefs so leadership works immediately
        if (liveState.director == null && liveState.activeSurvivors.isNotEmpty()) {
            commitAction { ensureDefaultLeadership(it) }
        }
    }

    private fun ensureDefaultLeadership(s: BunkerState): BunkerState {
        val list = s.survivors.toMutableList()
        val activeIdx = list.indices.filter { list[it].state != SurvivorState.WAITING_AT_GATE }
        if (activeIdx.isEmpty()) return s
        if (list.none { it.rank == CommandRank.DIRECTOR }) {
            val bestBoss = activeIdx.maxByOrNull { list[it].stats.savvy + list[it].stats.resolve }!!
            list[bestBoss] = list[bestBoss].copy(rank = CommandRank.DIRECTOR, ledDepartment = Department.ENERGY)
        }
        if (list.none { it.rank == CommandRank.DEPUTY } && activeIdx.size >= 2) {
            val bestDep = activeIdx.filter { list[it].rank == CommandRank.OPERATIVE }
                .maxByOrNull { list[it].stats.logic + list[it].stats.savvy }
            if (bestDep != null) {
                list[bestDep] = list[bestDep].copy(rank = CommandRank.DEPUTY)
            }
        }
        for (dept in Department.entries) {
            if (list.none { it.ledDepartment == dept && it.rank != CommandRank.OPERATIVE }) {
                val cand = activeIdx.firstOrNull { list[it].rank == CommandRank.OPERATIVE }
                if (cand != null) {
                    list[cand] = list[cand].copy(rank = CommandRank.DEPT_CHIEF, ledDepartment = dept)
                }
            }
        }
        return s.copy(survivors = list)
    }

    private fun commitAction(transform: (BunkerState) -> BunkerState) {
        val next = transform(liveState)
        liveState = next
        _state.value = next
        uiPublishAccumulator = 0f
    }

    fun tick(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0.001f, 0.1f)
        saveAccumulator += dt
        uiPublishAccumulator += dt
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) _bannerMessage.value = null
        }

        // Advance floating popups
        if (_floatingTexts.value.isNotEmpty()) {
            _floatingTexts.update { list ->
                list.map { it.copy(age = it.age + dt, worldFloor = it.worldFloor - dt * 0.25f) }
                    .filter { it.age < 1.55f }
            }
        }

        liveState = simulateStep(liveState, dt)

        // Publish to Compose HUD/Sheets at 4Hz so LazyColumns & buttons never fight 60Hz recompositions
        if (uiPublishAccumulator >= 0.25f) {
            uiPublishAccumulator = 0f
            _state.value = liveState
        }

        if (saveAccumulator >= 12f) {
            saveAccumulator = 0f
            saveManager.save(liveState)
        }
    }

    fun saveNow() {
        saveManager.save(liveState)
    }

    private fun pushFloat(text: String, worldX: Float, worldFloor: Float, colorHex: Long) {
        val item = FloatingText(
            id = UUID.randomUUID().toString().take(6),
            text = text,
            worldX = worldX,
            worldFloor = worldFloor,
            colorHex = colorHex
        )
        _floatingTexts.update { (it + item).takeLast(24) }
    }

    private fun showBanner(msg: String) {
        _bannerMessage.value = msg
        bannerTimer = 4.2f
    }

    private fun simulateStep(s0: BunkerState, dt: Float): BunkerState {
        var s = s0.copy(
            totalPlaySeconds = s0.totalPlaySeconds + dt,
            dayTime = (s0.dayTime + dt / 240f) % 1f
        )

        // Weather transitions
        var weatherTimer = s.weatherTimer - dt
        var weather = s.weather
        if (weatherTimer <= 0f) {
            weather = WeatherKind.entries.random(rng)
            weatherTimer = rng.nextInt(55, 110).toFloat()
        }
        s = s.copy(weather = weather, weatherTimer = weatherTimer)

        // 1. Resource Consumption
        val hasSolar = "solar_surface_array" in s.unlockedTechIds
        val hasDeepVent = "deep_ventilation" in s.unlockedTechIds
        val hasRadCrops = "rad_resistant_crops" in s.unlockedTechIds
        val hasAutoDrones = "auto_drones" in s.unlockedTechIds
        val hasBulkheads = "reinforced_bulkheads" in s.unlockedTechIds
        val hasExo = "exo_fabrication" in s.unlockedTechIds

        val solarGain = if (hasSolar) 0.9f * dt else 0f
        val newPower = (s.power + solarGain - s.activePowerDemandPerSec * dt).coerceIn(0f, s.maxPower)
        val newWater = (s.water - s.waterDemandPerSec * dt).coerceIn(0f, s.maxWater)
        val newFood = (s.food - s.foodDemandPerSec * dt).coerceIn(0f, s.maxFood)
        val o2Mult = if (hasDeepVent) 0.65f else 1f
        val newOxygen = (s.oxygen - s.oxygenDemandPerSec * o2Mult * dt).coerceAtLeast(0f).coerceAtMost(s.maxOxygen)

        s = s.copy(power = newPower, water = newWater, food = newFood, oxygen = newOxygen)

        // 2. Progressive Power Allocation (rooms shut down in priority order when electricity is short)
        val updatedRooms = s.rooms.toMutableList()
        val powerCritThreshold = (s.maxPower * 0.20f).coerceAtLeast(16f)
        val nonPowerIndices = updatedRooms.indices
            .filter {
                val t = updatedRooms[it].type
                t != RoomType.POWER_TURBINE && t != RoomType.GEO_REACTOR && t != RoomType.ELEVATOR && t != RoomType.BLAST_GATE
            }
            .sortedBy { updatedRooms[it].type.shutdownPriority }

        val offlineRoomIndices = mutableSetOf<Int>()
        if (s.power <= 0.5f) {
            // Complete blackout: all non-generator operational rooms shut down!
            offlineRoomIndices.addAll(nonPowerIndices)
        } else if (s.power < powerCritThreshold && nonPowerIndices.isNotEmpty()) {
            // Brownout: shut down lowest-priority rooms proportionally to power deficit
            val ratio = (s.power / powerCritThreshold).coerceIn(0f, 1f)
            val keepCount = (nonPowerIndices.size * ratio).toInt().coerceIn(0, nonPowerIndices.size)
            val shutCount = (nonPowerIndices.size - keepCount).coerceAtLeast(1)
            for (k in 0 until shutCount) {
                offlineRoomIndices.add(nonPowerIndices[k])
            }
        }

        val moraleBonus = 1f + ((s.averageMorale - 50) / 280f).coerceIn(-0.18f, 0.20f)
        val hasDirector = s.director != null
        val hasDeputy = s.deputy != null
        val commandEfficiency = 1f + (if (hasDirector) 0.08f else 0f) + (if (hasDeputy) 0.08f else 0f)
        val autoActive = s.autoSustainEnabled && (hasDirector || hasDeputy)

        // 3. Room production, kitchen raw-food gating, integrity repair & incident ticks
        val roomsToSpreadTo = mutableListOf<Pair<Int, IncidentType>>()
        var scrapDelta = 0
        var alloyDelta = 0
        var techDelta = 0
        var medDelta = 0
        var radDelta = 0
        var powerGain = 0f
        var waterGain = 0f
        var foodGain = 0f
        var rawFoodUsed = 0f
        var oxygenGain = 0f
        var incidentsResolvedDelta = 0

        for (i in updatedRooms.indices) {
            var room = updatedRooms[i]
            val isPowerGen = room.type == RoomType.POWER_TURBINE || room.type == RoomType.GEO_REACTOR
            val isPowered = isPowerGen || (i !in offlineRoomIndices)
            val workers = s.survivors.filter {
                it.assignedRoomId == room.id && it.emergencyRoomId == null && it.state == SurvivorState.WORKING
            }
            val deptHasLeader = room.type.department?.let { dept ->
                s.chiefFor(dept) != null || (hasDirector && s.director?.ledDepartment == dept)
            } ?: hasDirector

            // Kitchen closes if there is not enough Raw Food to cook!
            val availableRawFood = (s.rawFood - rawFoodUsed).coerceAtLeast(0f)
            val isKitchenClosed = room.type == RoomType.HYDRO_FARM && availableRawFood < room.rawFoodPerCycle()

            // Decay rush risk slowly
            val decayedRisk = (room.rushRiskBonus - dt * 0.40f).coerceAtLeast(0f)

            // Handle active incident
            var incident = room.incident
            var integrity = room.integrity
            if (incident != null) {
                val defenders = s.survivors.filter {
                    val targetId = it.emergencyRoomId ?: it.assignedRoomId
                    targetId == room.id &&
                        (it.state == SurvivorState.FIGHTING || it.state == SurvivorState.WORKING)
                }
                val dps = defenders.sumOf {
                    val base = it.averageDamage() * (if (hasExo) 1.25f else 1f) * commandEfficiency
                    base.toDouble()
                }.toFloat() + (if (room.type == RoomType.BLAST_GATE) room.level * 3.5f else 0.8f)

                val newHp = incident.hp - dps * dt
                integrity = (integrity - dt * 1.1f).coerceAtLeast(20f)
                val spreadMult = if (hasBulkheads) 0.45f else 0.85f
                val newSpread = incident.spreadTimer - dt * spreadMult

                if (newHp <= 0f) {
                    incident = null
                    incidentsResolvedDelta++
                    val bounty = 40 + room.level * 22
                    scrapDelta += bounty
                    pushFloat("+$bounty SCRAP (SECURED)", room.startCol + room.width * 0.5f, room.floor.toFloat(), 0xFF22C55E)
                    sound.playCollect()
                } else {
                    if (newSpread <= 0f) {
                        roomsToSpreadTo += Pair(i, incident.type)
                        incident = incident.copy(hp = newHp, spreadTimer = 42f)
                    } else {
                        incident = incident.copy(hp = newHp, spreadTimer = newSpread)
                    }
                }
            } else if (integrity < 100f) {
                val repairRate = (if (workers.isNotEmpty()) 3.5f else 1.5f) * (if (autoActive || deptHasLeader) 1.4f else 1f)
                integrity = (integrity + repairRate * dt).coerceAtMost(100f)
            }

            // Compute live room efficiency based on crew count, primary stat, room mastery & global level
            val efficiency = computeRoomEfficiency(room, workers)
            val efficiencyPct = (efficiency * 100f).toInt()

            // Production progress (slower, strategic, gated by power, staffing, skill, and raw food for Kitchen)
            var prog = room.productionProgress
            var ready = if (isKitchenClosed) false else room.readyToCollect
            val integrityMult = (0.55f + 0.45f * (integrity / 100f))
            if (incident == null && isPowered && !isKitchenClosed && workers.isNotEmpty() && isProducer(room.type)) {
                val baseSpeed = when (room.type) {
                    RoomType.POWER_TURBINE -> 0.022f
                    RoomType.GEO_REACTOR -> 0.028f
                    RoomType.WATER_PURIFIER -> 0.020f
                    RoomType.HYDRO_FARM -> 0.021f
                    RoomType.ATMO_SCRUBBER -> 0.022f
                    RoomType.MED_BAY -> 0.014f
                    RoomType.BIO_LAB -> 0.013f
                    RoomType.FORGE_WORKSHOP -> 0.014f
                    else -> 0f
                }
                val levelSpeed = 1f + (room.level - 1) * 0.22f
                val leaderBoost = if (deptHasLeader) 1.12f else 1f
                val overclockMult = if (hasAutoDrones) 1.25f else 1f
                prog = (prog + baseSpeed * levelSpeed * efficiency * moraleBonus * commandEfficiency * leaderBoost * overclockMult * integrityMult * dt).coerceAtMost(1f)
                if (prog >= 1f) {
                    if (autoActive && deptHasLeader) {
                        val yieldAmt = computeRoomYield(room, hasRadCrops)
                        val cx = room.startCol + room.width * 0.5f
                        val fy = room.floor.toFloat()
                        when (room.type) {
                            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR -> {
                                powerGain += yieldAmt
                                pushFloat("+${yieldAmt.toInt()} kW", cx, fy, 0xFFFAAD3F)
                            }
                            RoomType.WATER_PURIFIER -> {
                                waterGain += yieldAmt
                                pushFloat("+${yieldAmt.toInt()} H2O", cx, fy, 0xFF38BDF8)
                            }
                            RoomType.HYDRO_FARM -> {
                                val rawNeed = room.rawFoodPerCycle()
                                if (s.rawFood - rawFoodUsed >= rawNeed) {
                                    rawFoodUsed += rawNeed
                                    foodGain += yieldAmt
                                    pushFloat("+${yieldAmt.toInt()} RATIONS", cx, fy, 0xFF22C55E)
                                }
                            }
                            RoomType.ATMO_SCRUBBER -> {
                                oxygenGain += yieldAmt
                                pushFloat("+${yieldAmt.toInt()} O2", cx, fy, 0xFF2DD4BF)
                            }
                            RoomType.MED_BAY -> medDelta += room.width * room.level
                            RoomType.BIO_LAB -> {
                                radDelta += room.width * room.level
                                techDelta += 1
                            }
                            RoomType.FORGE_WORKSHOP -> alloyDelta += 1 + room.width * room.level
                            else -> Unit
                        }
                        scrapDelta += (3 + room.width * 2 + room.level * 2)
                        prog = 0f
                        ready = false
                    } else {
                        ready = true
                    }
                }
            }

            updatedRooms[i] = room.copy(
                powered = isPowered,
                isClosed = isKitchenClosed,
                efficiencyPct = efficiencyPct,
                integrity = integrity,
                productionProgress = prog,
                readyToCollect = ready,
                rushRiskBonus = decayedRisk,
                incident = incident
            )
        }

        // Apply incident spread (capped to at most 2 simultaneous incidents so bunker stays fair)
        val activeIncidentCount = updatedRooms.count { it.incident != null }
        if (activeIncidentCount < 2) {
            for ((srcIdx, incType) in roomsToSpreadTo) {
                val src = updatedRooms[srcIdx]
                val adj = updatedRooms.indexOfFirst {
                    it.incident == null && it.type != RoomType.ELEVATOR &&
                        ((it.floor == src.floor && (it.endColExclusive == src.startCol || it.startCol == src.endColExclusive)) ||
                            (abs(it.floor - src.floor) == 1 && it.startCol == src.startCol))
                }
                if (adj >= 0) {
                    updatedRooms[adj] = updatedRooms[adj].copy(
                        incident = RoomIncident(type = incType, hp = 48f, maxHp = 48f, spreadTimer = 45f)
                    )
                    break
                }
            }
        }

        // 4. Random Incident Spawner — MINIMUM 5 MINUTES (300..450s) real-time cooldown!
        val anyIncidentNow = updatedRooms.any { it.incident != null }
        var incidentCd = if (anyIncidentNow) s.incidentCooldown else (s.incidentCooldown - dt)
        if (!anyIncidentNow && incidentCd <= 0f && s.totalPlaySeconds >= 300f) {
            val candidates = updatedRooms.indices.filter {
                val r = updatedRooms[it]
                r.type != RoomType.ELEVATOR
            }
            if (candidates.isNotEmpty()) {
                val pick = candidates.random(rng)
                val targetRoom = updatedRooms[pick]
                val incType = if (targetRoom.type == RoomType.BLAST_GATE) {
                    IncidentType.RAIDERS
                } else {
                    listOf(IncidentType.FIRE, IncidentType.CRAWLERS, IncidentType.SURGE).random(rng)
                }
                val hp = (58f + targetRoom.width * 18f + targetRoom.level * 14f)
                updatedRooms[pick] = targetRoom.copy(
                    incident = RoomIncident(type = incType, hp = hp, maxHp = hp, spreadTimer = 42f, enemyCount = targetRoom.width + 1)
                )
                sound.playAlarm()
                showBanner("ALERT: ${incType.title} in ${targetRoom.type.title}! All hands responding!")
                // Randomized 5 to 7.5 minutes real-time before next threat!
                incidentCd = rng.nextInt(300, 451).toFloat()
            } else {
                incidentCd = 300f
            }
        }

        // 5. Comms Array & Natural Wanderer Recruiting (+ Director Auto-Admit!)
        var recruitTimer = s.recruitTimer - dt
        val waitingCount = s.survivors.count { it.state == SurvivorState.WAITING_AT_GATE }
        val commsBoost = updatedRooms.filter { it.type == RoomType.COMMS_ARRAY && it.powered }
            .sumOf { it.width * it.level }
        val updatedSurvivors = s.survivors.toMutableList()
        if (recruitTimer <= 0f && waitingCount < 2 && s.activeSurvivors.size < s.maxPopulation) {
            val newcomer = GameCatalog.generateSurvivor(rng, waitingAtGate = true)
            updatedSurvivors += newcomer
            if (!autoActive) {
                showBanner("Wanderer ${newcomer.name} arrived at the Blast Gate!")
            }
            recruitTimer = (110f - commsBoost * 14f).coerceAtLeast(45f)
        }

        // Autonomous Director operations: Auto-admit waiting wanderers & auto-assign idle crew
        if (autoActive) {
            var activePop = updatedSurvivors.count { it.state != SurvivorState.WAITING_AT_GATE }
            for (i in updatedSurvivors.indices) {
                val sv = updatedSurvivors[i]
                if (sv.state == SurvivorState.WAITING_AT_GATE && activePop < s.maxPopulation) {
                    val bestRoom = updatedRooms
                        .filter { r ->
                            r.type != RoomType.ELEVATOR &&
                                updatedSurvivors.count { it.assignedRoomId == r.id } < r.maxWorkers
                        }
                        .maxByOrNull { r ->
                            r.type.primaryStat?.let { sv.effectiveStats().get(it) } ?: 1
                        }
                    if (bestRoom != null) {
                        updatedSurvivors[i] = sv.copy(
                            state = SurvivorState.WALKING,
                            assignedRoomId = bestRoom.id,
                            worldX = 0.25f,
                            speechBubble = "Assigned by Director!",
                            speechTimer = 2.5f
                        )
                        activePop++
                    }
                }
            }
        }

        // 6. ALL-HANDS EMERGENCY RESPONSE & SMART MULTI-ROOM SPLITTING!
        val endangeredRooms = updatedRooms.filter { it.incident != null }
        if (endangeredRooms.isNotEmpty()) {
            val responders = updatedSurvivors.indices.filter {
                val st = updatedSurvivors[it].state
                st != SurvivorState.EXPLORING && st != SurvivorState.WAITING_AT_GATE && st != SurvivorState.CRYOSLEEP
            }
            responders.forEachIndexed { idx, svIdx ->
                val targetIncidentRoom = endangeredRooms[idx % endangeredRooms.size]
                val sv = updatedSurvivors[svIdx]
                if (sv.emergencyRoomId != targetIncidentRoom.id) {
                    updatedSurvivors[svIdx] = sv.copy(
                        emergencyRoomId = targetIncidentRoom.id,
                        speechBubble = if (idx == 0) "All hands! Move in!" else sv.speechBubble,
                        speechTimer = if (idx == 0) 2.2f else sv.speechTimer
                    )
                }
            }
        } else {
            // All clear! Return everyone to their assigned stations
            for (i in updatedSurvivors.indices) {
                if (updatedSurvivors[i].emergencyRoomId != null) {
                    updatedSurvivors[i] = updatedSurvivors[i].copy(emergencyRoomId = null)
                }
            }
        }

        // 7. Survivor Movement, Elevator Transit, Health, Radiation, Morale & XP
        val foodStarving = s.food < s.maxFood * 0.12f
        val waterLow = s.water < s.maxWater * 0.12f
        val oxygenLow = s.oxygen < s.maxOxygen * 0.15f
        val elevatorCols = updatedRooms.filter { it.type == RoomType.ELEVATOR }.map { it.startCol }.distinct()
        val mainElevCol = elevatorCols.firstOrNull() ?: GameCatalog.ELEVATOR_DEFAULT_COL
        var medGelRemaining = s.medGel + medDelta
        var radFlushRemaining = s.radFlush + radDelta

        for (i in updatedSurvivors.indices) {
            var sv = updatedSurvivors[i]
            if (sv.state == SurvivorState.EXPLORING || sv.state == SurvivorState.WAITING_AT_GATE) {
                updatedSurvivors[i] = sv.copy(animPhase = sv.animPhase + dt * 2.5f)
                continue
            }
            if (sv.state == SurvivorState.CRYOSLEEP) {
                // Safe in emergency Cryosleep — never dies, zero drain, gentle stasis shimmer
                updatedSurvivors[i] = sv.copy(
                    emergencyRoomId = null,
                    animPhase = sv.animPhase + dt * 1.2f,
                    speechTimer = (sv.speechTimer - dt).coerceAtLeast(0f),
                    speechBubble = if (sv.speechTimer - dt <= 0f) null else sv.speechBubble
                )
                continue
            }

            val activeTargetRoomId = sv.emergencyRoomId ?: sv.assignedRoomId
            val room = updatedRooms.firstOrNull { it.id == activeTargetRoomId }
            val desiredFloor = room?.floor ?: 0

            // Determine workstation slot vs. overflow IDLE_WAITING spot for this room
            var hasWorkstation = false
            var stationFacingRight = sv.facingRight
            val desiredX = if (room != null) {
                val roomOccupants = updatedSurvivors
                    .filter {
                        it.state != SurvivorState.CRYOSLEEP &&
                            it.state != SurvivorState.EXPLORING &&
                            it.state != SurvivorState.WAITING_AT_GATE &&
                            (it.emergencyRoomId ?: it.assignedRoomId) == room.id
                    }
                    .sortedByDescending { it.roomFitScore(room.type) }
                val idx = roomOccupants.indexOfFirst { it.id == sv.id }.coerceAtLeast(0)
                val maxStations = if (room.incident != null) roomOccupants.size else room.activeWorkstations
                if (idx < maxStations && (room.incident != null || (room.powered && !room.isClosed))) {
                    hasWorkstation = true
                    val spot = workstationSpotFor(room, idx)
                    stationFacingRight = spot.second
                    spot.first
                } else {
                    hasWorkstation = false
                    val overflowIdx = (idx - maxStations).coerceAtLeast(0)
                    val waitX = room.startCol + room.width - 0.24f - (overflowIdx * 0.22f)
                    waitX.coerceIn(room.startCol + 0.18f, room.startCol + room.width - 0.18f)
                }
            } else {
                1.0f
            }

            // Pathfinding across floors via elevator (faster sprint during emergencies!)
            var wx = sv.worldX
            var wf = sv.worldFloor
            var facingRight = sv.facingRight
            var st = sv.state
            val isEmergency = sv.emergencyRoomId != null
            val walkSpeed = if (isEmergency) 2.35f else 1.65f
            val elevSpeed = if (isEmergency) 2.85f else 2.1f

            if (abs(wf - desiredFloor) > 0.04f) {
                val elevX = mainElevCol + 0.5f
                if (abs(wx - elevX) > 0.06f) {
                    val dir = if (elevX > wx) 1f else -1f
                    wx += dir * walkSpeed * dt
                    if ((dir > 0 && wx > elevX) || (dir < 0 && wx < elevX)) wx = elevX
                    facingRight = dir > 0
                    st = SurvivorState.WALKING
                } else {
                    val dir = if (desiredFloor > wf) 1f else -1f
                    wf += dir * elevSpeed * dt
                    if ((dir > 0 && wf > desiredFloor) || (dir < 0 && wf < desiredFloor)) wf = desiredFloor.toFloat()
                    st = SurvivorState.RIDING_ELEVATOR
                }
            } else {
                wf = desiredFloor.toFloat()
                if (abs(wx - desiredX) > 0.05f) {
                    val dir = if (desiredX > wx) 1f else -1f
                    wx += dir * walkSpeed * dt
                    if ((dir > 0 && wx > desiredX) || (dir < 0 && wx < desiredX)) wx = desiredX
                    facingRight = dir > 0
                    st = SurvivorState.WALKING
                } else {
                    st = when {
                        room?.incident != null -> SurvivorState.FIGHTING
                        room?.needsRepair == true && hasWorkstation -> SurvivorState.REPAIRING
                        hasWorkstation -> {
                            facingRight = stationFacingRight
                            SurvivorState.WORKING
                        }
                        else -> SurvivorState.IDLE_WAITING
                    }
                }
            }

            // Combat & scarcity damage + ZERO-DEATH Cryosleep failsafe!
            var hp = sv.hp
            var rad = sv.radiation
            if (room?.incident != null && st == SurvivorState.FIGHTING) {
                val dmg = when (room.incident.type) {
                    IncidentType.RAIDERS -> 3.0f
                    IncidentType.CRAWLERS -> 2.3f
                    IncidentType.FIRE -> 1.8f
                    IncidentType.SURGE -> 1.6f
                }
                hp = (hp - dmg * dt).coerceAtLeast(10f)
            } else {
                if (!foodStarving && !waterLow && !oxygenLow && hp < sv.effectiveMaxHp()) {
                    hp = (hp + 2.2f * dt).coerceAtMost(sv.effectiveMaxHp())
                }
            }

            if (foodStarving) hp = (hp - 1.1f * dt).coerceAtLeast(10f)
            if (waterLow) {
                hp = (hp - 1.2f * dt).coerceAtLeast(10f)
                rad = (rad + 0.65f * dt).coerceAtMost(sv.maxHp * 0.45f)
            }
            if (oxygenLow) hp = (hp - 1.4f * dt).coerceAtLeast(10f)
            hp = hp.coerceAtMost(sv.effectiveMaxHp())

            if (autoActive && hp < sv.effectiveMaxHp() * 0.55f && medGelRemaining > 0) {
                medGelRemaining--
                hp = sv.effectiveMaxHp()
            }
            if (autoActive && rad > 18f && radFlushRemaining > 0) {
                radFlushRemaining--
                rad = 0f
            }

            // Emergency Cryosleep Failsafe — nobody EVER dies!
            var speechTimer = (sv.speechTimer - dt).coerceAtLeast(0f)
            var speech = if (speechTimer <= 0f) null else sv.speechBubble
            if (hp <= 14f) {
                st = SurvivorState.CRYOSLEEP
                hp = 15f
                speech = "Entering Cryosleep..."
                speechTimer = 3.2f
                pushFloat("${sv.name.substringBefore(" ")} -> CRYOSLEEP", wx, wf, 0xFF38BDF8)
                showBanner("${sv.name} entered emergency Cryosleep! Revive them in Crew Manager.")
            } else if (st == SurvivorState.IDLE_WAITING && speech == null && rng.nextFloat() < dt * 0.06f) {
                speech = listOf("Assign me?", "Need a station!", "Standing by...", "Got a job for me?").random(rng)
                speechTimer = 2.6f
            }

            // Morale drift
            val statMatch = room?.type?.primaryStat?.let { sv.effectiveStats().get(it) >= 4 } ?: false
            var targetMorale = 78f
            if (statMatch) targetMorale += 12f
            if (hasDirector) targetMorale += 6f
            if (hasDeepVent) targetMorale += 6f
            if (commsBoost > 0) targetMorale += (commsBoost * 3f).coerceAtMost(10f)
            if (foodStarving) targetMorale -= 18f
            if (waterLow) targetMorale -= 18f
            if (oxygenLow) targetMorale -= 15f
            if (room?.powered == false) targetMorale -= 12f
            targetMorale = targetMorale.coerceIn(25f, 100f)
            val newMorale = sv.morale + (targetMorale - sv.morale) * dt * 0.14f

            // Dual Leveling: Global XP + Per-Room Mastery XP + Room Primary Stat Training!
            val xpMult = if (hasExo) 1.15f else 1f
            val activelyWorking = st == SurvivorState.WORKING && room != null && room.powered && !room.isClosed
            val xpGain = when {
                activelyWorking -> 0.85f * dt * xpMult
                st == SurvivorState.REPAIRING -> 1.1f * dt * xpMult
                st == SurvivorState.FIGHTING -> 4.5f * dt * xpMult
                else -> 0f
            }
            var newXp = sv.xp + xpGain
            var lvl = sv.level
            var maxHp = sv.maxHp
            var pendingLvl = sv.pendingLevelUp
            if (newXp >= sv.xpForNextLevel() && lvl < 50) {
                if (autoActive) {
                    scrapDelta += 15 + lvl * 8
                    lvl++
                    maxHp += 10f
                    hp = (maxHp - rad).coerceAtLeast(hp)
                    newXp = 0f
                    pendingLvl = false
                    pushFloat("${sv.name.substringBefore(" ")} LVL $lvl!", wx, wf, 0xFFFACC15)
                } else {
                    pendingLvl = true
                    newXp = sv.xpForNextLevel()
                }
            }

            // Room Mastery Leveling & Primary Stat Training (work in a room -> excel faster there & grow that stat!)
            var roomLevels = sv.roomLevels
            var roomXpMap = sv.roomXp
            var statXpMap = sv.statXp
            var baseStats = sv.stats
            if (activelyWorking && room != null && room.type != RoomType.ELEVATOR) {
                val rType = room.type
                val curRoomLvl = roomLevels[rType] ?: 0
                if (curRoomLvl < 10) {
                    val nextRXp = (roomXpMap[rType] ?: 0f) + 1.65f * dt * xpMult
                    val neededRXp = 45f + curRoomLvl * 35f
                    if (nextRXp >= neededRXp) {
                        val newRLvl = curRoomLvl + 1
                        roomLevels = roomLevels + (rType to newRLvl)
                        roomXpMap = roomXpMap + (rType to 0f)
                        pushFloat("${sv.name.substringBefore(" ")}: ${rType.title.substringBefore(" ")} ★$newRLvl!", wx, wf - 0.15f, 0xFF38BDF8)
                    } else {
                        roomXpMap = roomXpMap + (rType to nextRXp)
                    }
                }
                val pStat = rType.primaryStat
                if (pStat != null && baseStats.get(pStat) < 10) {
                    val nextSXp = (statXpMap[pStat] ?: 0f) + 1.25f * dt * xpMult
                    val neededSXp = 65f + baseStats.get(pStat) * 45f
                    if (nextSXp >= neededSXp) {
                        baseStats = baseStats.plus(mapOf(pStat to 1))
                        statXpMap = statXpMap + (pStat to 0f)
                        pushFloat("${sv.name.substringBefore(" ")}: +1 ${pStat.label.uppercase()}!", wx, wf - 0.30f, 0xFF22C55E)
                    } else {
                        statXpMap = statXpMap + (pStat to nextSXp)
                    }
                }
            }

            updatedSurvivors[i] = sv.copy(
                worldX = wx,
                worldFloor = wf,
                targetX = desiredX,
                targetFloor = desiredFloor,
                facingRight = facingRight,
                state = st,
                emergencyRoomId = if (st == SurvivorState.CRYOSLEEP) null else sv.emergencyRoomId,
                animPhase = sv.animPhase + dt * (if (st == SurvivorState.WALKING) 8.5f else 3.2f),
                level = lvl,
                maxHp = maxHp,
                hp = hp,
                radiation = rad,
                morale = newMorale,
                xp = newXp,
                pendingLevelUp = pendingLvl,
                stats = baseStats,
                roomLevels = roomLevels,
                roomXp = roomXpMap,
                statXp = statXpMap,
                speechBubble = speech,
                speechTimer = speechTimer
            )
        }
        medDelta = medGelRemaining - s.medGel
        radDelta = radFlushRemaining - s.radFlush

        // 7. Wasteland Expeditions tick (Hunt & Gather vs Scavenge + Auto-Looping Designated Runners!)
        var expRawFoodGain = 0f
        var expWaterGain = 0f
        val expGearGained = mutableListOf<GearItem>()
        val updatedExpeditions = mutableListOf<WastelandExpedition>()

        for (exp in s.expeditions) {
            val isDesignatedHunter = exp.survivorId == s.designatedHunterId && exp.mission == ExpeditionMission.HUNT_GATHER
            val isDesignatedScavenger = exp.survivorId == s.designatedScavengerId && exp.mission == ExpeditionMission.SCAVENGE
            val isAutoLoop = isDesignatedHunter || isDesignatedScavenger

            if (exp.returning) {
                val rem = (exp.returnSecondsRemaining - dt).coerceAtLeast(0f)
                if (isAutoLoop && rem <= 0.05f) {
                    // Auto-unload haul at Blast Gate & immediately redeploy for continuous supply!
                    expRawFoodGain += exp.foundRawFood
                    expWaterGain += exp.foundWater
                    scrapDelta += exp.foundScrap
                    alloyDelta += exp.foundAlloy
                    techDelta += exp.foundTech
                    expGearGained += exp.foundGear

                    val svIdx = updatedSurvivors.indexOfFirst { it.id == exp.survivorId }
                    val svName = if (svIdx >= 0) updatedSurvivors[svIdx].name.substringBefore(" ") else "Scout"
                    if (svIdx >= 0) {
                        val sv = updatedSurvivors[svIdx]
                        val trainStat = if (exp.mission == ExpeditionMission.HUNT_GATHER) StatType.AGILITY else StatType.SAVVY
                        val nextSXp = (sv.statXp[trainStat] ?: 0f) + 18f
                        val neededSXp = sv.statXpForNext(trainStat)
                        var newStats = sv.stats
                        var newStatXp = sv.statXp
                        if (sv.stats.get(trainStat) < 10 && nextSXp >= neededSXp) {
                            newStats = sv.stats.plus(mapOf(trainStat to 1))
                            newStatXp = sv.statXp + (trainStat to 0f)
                            pushFloat("$svName: +1 ${trainStat.label.uppercase()}!", 0.8f, 0f, 0xFF22C55E)
                        } else {
                            newStatXp = sv.statXp + (trainStat to nextSXp)
                        }
                        updatedSurvivors[svIdx] = sv.copy(
                            xp = (sv.xp + 24f).coerceAtMost(sv.xpForNextLevel()),
                            pendingLevelUp = sv.pendingLevelUp || (sv.xp + 24f >= sv.xpForNextLevel() && sv.level < 50),
                            stats = newStats,
                            statXp = newStatXp
                        )
                    }

                    if (exp.mission == ExpeditionMission.HUNT_GATHER) {
                        pushFloat("+${exp.foundRawFood} RAW FOOD", 0.7f, 0f, 0xFF22C55E)
                    } else {
                        val lootTxt = if (exp.foundGear.isNotEmpty()) "+${exp.foundScrap}s +${exp.foundGear.size} GEAR" else "+${exp.foundScrap} SCRAP"
                        pushFloat(lootTxt, 1.2f, 0f, 0xFFFAAD3F)
                    }

                    // Redeploy automatically
                    updatedExpeditions += WastelandExpedition(
                        id = "exp_${UUID.randomUUID().toString().take(6)}",
                        survivorId = exp.survivorId,
                        mission = exp.mission,
                        medGelCount = exp.medGelCount,
                        radFlushCount = exp.radFlushCount,
                        logs = listOf(
                            ExpeditionLogEntry(
                                0,
                                if (exp.mission == ExpeditionMission.HUNT_GATHER)
                                    "Delivered +${exp.foundRawFood} Raw Food & headed back out to hunt."
                                else
                                    "Delivered +${exp.foundScrap} Scrap & headed back out to scavenge."
                            )
                        )
                    )
                } else {
                    updatedExpeditions += exp.copy(returnSecondsRemaining = rem)
                }
            } else {
                val newElapsed = exp.elapsedSeconds + dt
                var nextTimer = exp.nextEventTimer - dt
                var rawFoodFound = exp.foundRawFood
                var waterFound = exp.foundWater
                var scrapFound = exp.foundScrap
                var alloyFound = exp.foundAlloy
                var techFound = exp.foundTech
                var gearFound = exp.foundGear
                var logs = exp.logs
                if (nextTimer <= 0f) {
                    val sv = updatedSurvivors.firstOrNull { it.id == exp.survivorId }
                    val eff = sv?.effectiveStats() ?: ValorsStats()
                    val mins = (newElapsed / 60f).toInt().coerceAtLeast(1)
                    val roll = rng.nextFloat()

                    if (exp.mission == ExpeditionMission.HUNT_GATHER) {
                        val huntSkill = (eff.agility + eff.optics + eff.vitality) / 3
                        if (roll < 0.62f) {
                            val rf = rng.nextInt(4, 9) + huntSkill
                            val wt = if (rng.nextFloat() < 0.45f) rng.nextInt(2, 6) else 0
                            rawFoodFound += rf
                            waterFound += wt
                            val wtText = if (wt > 0) ", +$wt Water" else ""
                            logs = (logs + ExpeditionLogEntry(mins, "Hunted & gathered +$rf Raw Food$wtText.", isLoot = true)).takeLast(18)
                        } else if (roll < 0.84f) {
                            val wt = rng.nextInt(4, 9) + eff.optics / 2
                            val sc = rng.nextInt(8, 20)
                            waterFound += wt
                            scrapFound += sc
                            logs = (logs + ExpeditionLogEntry(mins, "Collected +$wt Water from dew traps & +$sc Scrap.", isLoot = true)).takeLast(18)
                        } else {
                            val rf = rng.nextInt(2, 5)
                            rawFoodFound += rf
                            val flavor = GameCatalog.huntingEncounters.random(rng)
                            logs = (logs + ExpeditionLogEntry(mins, "$flavor (+$rf Raw Food)")).takeLast(18)
                        }
                        nextTimer = rng.nextInt(14, 22).toFloat()
                    } else {
                        val savvy = eff.savvy
                        if (roll < 0.20f + savvy * 0.018f) {
                            val rarity = when {
                                newElapsed > 360f && rng.nextFloat() < 0.22f -> ItemRarity.EPIC
                                rng.nextFloat() < 0.40f -> ItemRarity.RARE
                                else -> ItemRarity.COMMON
                            }
                            val item = GameCatalog.randomGear(rarity, rng)
                            gearFound = gearFound + item
                            logs = (logs + ExpeditionLogEntry(mins, "Recovered ${item.rarity.label} ${item.name}!", isLoot = true)).takeLast(18)
                        } else if (roll < 0.65f) {
                            val sc = rng.nextInt(18, 46) + savvy * 4
                            val al = rng.nextInt(1, 3)
                            val tc = if (rng.nextFloat() < 0.35f) 1 else 0
                            val rf = if (rng.nextFloat() < 0.30f) rng.nextInt(1, 4) else 0
                            scrapFound += sc
                            alloyFound += al
                            techFound += tc
                            rawFoodFound += rf
                            val extra = buildString {
                                if (tc > 0) append(", +1 Tech")
                                if (rf > 0) append(", +$rf Raw Food")
                            }
                            logs = (logs + ExpeditionLogEntry(mins, "Salvaged +$sc Scrap, +$al Alloy$extra.", isLoot = true)).takeLast(18)
                        } else {
                            val flavor = GameCatalog.wastelandEncounters.random(rng)
                            logs = (logs + ExpeditionLogEntry(mins, flavor)).takeLast(18)
                        }
                        nextTimer = rng.nextInt(16, 26).toFloat()
                    }
                }

                val patrolLimit = if (exp.mission == ExpeditionMission.HUNT_GATHER) 75f else 105f
                if (isAutoLoop && newElapsed >= patrolLimit) {
                    updatedExpeditions += exp.copy(
                        elapsedSeconds = newElapsed,
                        returning = true,
                        returnSecondsRemaining = 14f,
                        nextEventTimer = nextTimer,
                        foundRawFood = rawFoodFound,
                        foundWater = waterFound,
                        foundScrap = scrapFound,
                        foundAlloy = alloyFound,
                        foundTech = techFound,
                        foundGear = gearFound,
                        logs = (logs + ExpeditionLogEntry((newElapsed / 60f).toInt().coerceAtLeast(1), "Patrol complete — returning to deliver haul.")).takeLast(18)
                    )
                } else {
                    updatedExpeditions += exp.copy(
                        elapsedSeconds = newElapsed,
                        nextEventTimer = nextTimer,
                        foundRawFood = rawFoodFound,
                        foundWater = waterFound,
                        foundScrap = scrapFound,
                        foundAlloy = alloyFound,
                        foundTech = techFound,
                        foundGear = gearFound,
                        logs = logs
                    )
                }
            }
        }

        // Ensure designated Hunter & Scavenger are always out on duty if idle in the bunker
        val designatedPairs = listOfNotNull(
            s.designatedHunterId?.let { it to ExpeditionMission.HUNT_GATHER },
            s.designatedScavengerId?.let { it to ExpeditionMission.SCAVENGE }
        )
        for ((desId, desMission) in designatedPairs) {
            val alreadyOut = updatedExpeditions.any { it.survivorId == desId }
            if (!alreadyOut) {
                val svIdx = updatedSurvivors.indexOfFirst { it.id == desId }
                if (svIdx >= 0 && updatedSurvivors[svIdx].state != SurvivorState.WAITING_AT_GATE) {
                    val sv = updatedSurvivors[svIdx]
                    updatedSurvivors[svIdx] = sv.copy(assignedRoomId = null, emergencyRoomId = null, state = SurvivorState.EXPLORING)
                    updatedExpeditions += WastelandExpedition(
                        id = "exp_${UUID.randomUUID().toString().take(6)}",
                        survivorId = desId,
                        mission = desMission,
                        medGelCount = 0,
                        radFlushCount = 0,
                        logs = listOf(ExpeditionLogEntry(0, "${sv.name} auto-deployed for ${desMission.title}."))
                    )
                }
            }
        }

        // Apply objectives progress for incidents resolved
        val updatedObjectives = if (incidentsResolvedDelta > 0) {
            advanceObjectives(s.objectives, ObjectiveKind.RESOLVE_INCIDENT, incidentsResolvedDelta)
        } else s.objectives

        return s.copy(
            power = (s.power + powerGain).coerceAtMost(s.maxPower),
            water = (s.water + waterGain + expWaterGain).coerceAtMost(s.maxWater),
            food = (s.food + foodGain).coerceAtMost(s.maxFood),
            rawFood = (s.rawFood - rawFoodUsed + expRawFoodGain).coerceIn(0f, s.maxRawFood),
            oxygen = (s.oxygen + oxygenGain).coerceAtMost(s.maxOxygen),
            scrap = s.scrap + scrapDelta,
            alloy = s.alloy + alloyDelta,
            techParts = s.techParts + techDelta,
            medGel = (s.medGel + medDelta).coerceAtMost(s.maxMedGel),
            radFlush = (s.radFlush + radDelta).coerceAtMost(s.maxRadFlush),
            inventory = if (expGearGained.isEmpty()) s.inventory else s.inventory + expGearGained,
            rooms = updatedRooms,
            survivors = updatedSurvivors,
            expeditions = updatedExpeditions,
            objectives = updatedObjectives,
            incidentCooldown = incidentCd,
            recruitTimer = recruitTimer,
            incidentsResolved = s.incidentsResolved + incidentsResolvedDelta
        )
    }

    private fun workstationSpotFor(room: BunkerRoom, stationIndex: Int): Pair<Float, Boolean> {
        val tileIdx = stationIndex % room.width.coerceAtLeast(1)
        val slotInTile = stationIndex / room.width.coerceAtLeast(1)
        val (frac, faceRight) = when (room.type) {
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR ->
                if (slotInTile == 0) 0.28f to true else 0.72f to false
            RoomType.WATER_PURIFIER ->
                if (slotInTile == 0) 0.26f to true else 0.70f to false
            RoomType.HYDRO_FARM ->
                if (slotInTile == 0) 0.32f to true else 0.68f to false
            RoomType.ATMO_SCRUBBER ->
                if (slotInTile == 0) 0.34f to true else 0.70f to false
            RoomType.MED_BAY, RoomType.BIO_LAB ->
                if (slotInTile == 0) 0.28f to true else 0.72f to false
            RoomType.FORGE_WORKSHOP ->
                if (slotInTile == 0) 0.30f to true else 0.70f to false
            RoomType.COMMS_ARRAY ->
                if (slotInTile == 0) 0.34f to true else 0.68f to false
            RoomType.BLAST_GATE ->
                if (slotInTile == 0) 0.36f to false else 0.66f to false
            else ->
                if (slotInTile == 0) 0.32f to true else 0.68f to false
        }
        return (room.startCol + tileIdx + frac) to faceRight
    }

    private fun computeRoomEfficiency(room: BunkerRoom, workers: List<Survivor>): Float {
        if (workers.isEmpty()) return 0f
        val statType = room.type.primaryStat ?: StatType.RESOLVE
        val stations = room.activeWorkstations.coerceAtLeast(1)
        val staffRatio = (workers.size.toFloat() / stations).coerceIn(0.25f, 1f)
        val staffFactor = 0.50f + 0.50f * staffRatio

        val avgStat = workers.map { it.effectiveStats().get(statType) }.average().toFloat()
        val avgRoomLvl = workers.map { it.roomLevelFor(room.type) }.average().toFloat()
        val avgGlobalLvl = workers.map { it.level }.average().toFloat()

        val reqStat = room.recommendedStatPerWorker().toFloat()
        val statFactor = (avgStat / reqStat).coerceIn(0.42f, 1.80f)
        val masteryBonus = 1f + avgRoomLvl * 0.14f
        val globalBonus = 1f + ((avgGlobalLvl - 1f) * 0.03f).coerceAtMost(0.45f)

        return (staffFactor * statFactor * masteryBonus * globalBonus).coerceIn(0.30f, 2.50f)
    }

    private fun isProducer(type: RoomType): Boolean = type in setOf(
        RoomType.POWER_TURBINE, RoomType.GEO_REACTOR,
        RoomType.WATER_PURIFIER, RoomType.HYDRO_FARM,
        RoomType.ATMO_SCRUBBER, RoomType.MED_BAY,
        RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP
    )

    private fun computeRoomYield(room: BunkerRoom, hasRadCrops: Boolean): Float {
        val base = when (room.type) {
            RoomType.POWER_TURBINE -> 22f
            RoomType.GEO_REACTOR -> 48f
            RoomType.WATER_PURIFIER -> 19f
            RoomType.HYDRO_FARM -> 24f
            RoomType.ATMO_SCRUBBER -> 21f
            else -> 14f
        }
        val cropBoost = if (hasRadCrops && (room.type == RoomType.HYDRO_FARM || room.type == RoomType.WATER_PURIFIER)) 1.25f else 1f
        return base * room.width * (1f + (room.level - 1) * 0.45f) * cropBoost
    }

    // ==================== PLAYER ACTIONS ====================

    fun collectRoom(roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        if (!room.readyToCollect) return false
        val hasRadCrops = "rad_resistant_crops" in s.unlockedTechIds
        val cx = room.startCol + room.width * 0.5f
        val fy = room.floor.toFloat()

        var powerAdd = 0f
        var waterAdd = 0f
        var foodAdd = 0f
        var rawFoodCost = 0f
        var o2Add = 0f
        var medAdd = 0
        var radAdd = 0
        var alloyAdd = 0
        var techAdd = 0
        var scrapBonus = 3 + room.width * 2 + room.level * 2
        if ("auto_drones" in s.unlockedTechIds) scrapBonus = (scrapBonus * 1.2f).toInt()
        var objKind: ObjectiveKind? = null

        when (room.type) {
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR -> {
                powerAdd = computeRoomYield(room, hasRadCrops)
                pushFloat("+${powerAdd.toInt()} kW", cx, fy, 0xFFFAAD3F)
                objKind = ObjectiveKind.COLLECT_POWER
            }
            RoomType.WATER_PURIFIER -> {
                waterAdd = computeRoomYield(room, hasRadCrops)
                pushFloat("+${waterAdd.toInt()} WATER", cx, fy, 0xFF38BDF8)
                objKind = ObjectiveKind.COLLECT_WATER
            }
            RoomType.HYDRO_FARM -> {
                rawFoodCost = room.rawFoodPerCycle()
                if (s.rawFood < rawFoodCost) {
                    showBanner("Kitchen closed — send a hunter out for Raw Food first!")
                    return false
                }
                foodAdd = computeRoomYield(room, hasRadCrops)
                pushFloat("+${foodAdd.toInt()} RATIONS", cx, fy, 0xFF22C55E)
                objKind = ObjectiveKind.COLLECT_FOOD
            }
            RoomType.ATMO_SCRUBBER -> {
                o2Add = computeRoomYield(room, hasRadCrops)
                pushFloat("+${o2Add.toInt()} O2", cx, fy, 0xFF2DD4BF)
            }
            RoomType.MED_BAY -> {
                medAdd = room.width * room.level
                pushFloat("+$medAdd MED-GEL", cx, fy, 0xFF4ADE80)
            }
            RoomType.BIO_LAB -> {
                radAdd = room.width * room.level
                techAdd = 1
                pushFloat("+$radAdd RAD-FLUSH  +1 TECH", cx, fy, 0xFFA78BFA)
            }
            RoomType.FORGE_WORKSHOP -> {
                alloyAdd = 1 + room.width * room.level
                pushFloat("+$alloyAdd ALLOY", cx, fy, 0xFFF38020)
            }
            else -> return false
        }

        sound.playCollect()
        commitAction { cur ->
            val nextRawFood = (cur.rawFood - rawFoodCost).coerceIn(0f, cur.maxRawFood)
            val updatedRooms = cur.rooms.map {
                if (it.id == roomId) {
                    val closedNow = it.type == RoomType.HYDRO_FARM && nextRawFood < it.rawFoodPerCycle()
                    it.copy(productionProgress = 0f, readyToCollect = false, isClosed = closedNow)
                } else it
            }
            val updatedObjs = if (objKind != null) advanceObjectives(cur.objectives, objKind, 1) else cur.objectives
            cur.copy(
                power = (cur.power + powerAdd).coerceAtMost(cur.maxPower),
                water = (cur.water + waterAdd).coerceAtMost(cur.maxWater),
                food = (cur.food + foodAdd).coerceAtMost(cur.maxFood),
                rawFood = nextRawFood,
                oxygen = (cur.oxygen + o2Add).coerceAtMost(cur.maxOxygen),
                medGel = (cur.medGel + medAdd).coerceAtMost(cur.maxMedGel),
                radFlush = (cur.radFlush + radAdd).coerceAtMost(cur.maxRadFlush),
                alloy = cur.alloy + alloyAdd,
                techParts = cur.techParts + techAdd,
                scrap = cur.scrap + scrapBonus,
                rooms = updatedRooms,
                objectives = updatedObjs
            )
        }
        return true
    }

    fun rushRiskPercent(roomId: String): Int {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return 50
        val workers = s.survivors.filter { it.assignedRoomId == roomId && it.state == SurvivorState.WORKING }
        val statType = room.type.primaryStat ?: StatType.RESOLVE
        val statSum = workers.sumOf { it.effectiveStats().get(statType) + it.effectiveStats().savvy }
        val risk = (42f - statSum * 1.4f + room.rushRiskBonus).toInt()
        return risk.coerceIn(12, 88)
    }

    fun rushRoom(roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        if (room.incident != null || !isProducer(room.type)) return false
        if (!room.powered) {
            showBanner("Room is offline due to insufficient electricity!")
            return false
        }
        if (room.type == RoomType.HYDRO_FARM && s.rawFood < room.rawFoodPerCycle()) {
            showBanner("Kitchen is closed — send someone to Hunt & Gather raw food!")
            return false
        }
        val workers = s.survivors.filter { it.assignedRoomId == roomId && it.state == SurvivorState.WORKING }
        if (workers.isEmpty()) {
            showBanner("Assign at least 1 survivor before rushing!")
            return false
        }
        val risk = rushRiskPercent(roomId)
        val roll = rng.nextInt(1, 101)
        val cx = room.startCol + room.width * 0.5f
        val fy = room.floor.toFloat()

        if (roll > risk) {
            // Rush SUCCESS!
            val bonusScrap = 35 + risk + room.width * 15
            commitAction { cur ->
                val rooms = cur.rooms.map {
                    if (it.id == roomId) it.copy(
                        productionProgress = 1f,
                        readyToCollect = true,
                        rushRiskBonus = (it.rushRiskBonus + 12f).coerceAtMost(45f)
                    ) else it
                }
                cur.copy(
                    scrap = cur.scrap + bonusScrap,
                    rooms = rooms,
                    objectives = advanceObjectives(cur.objectives, ObjectiveKind.RUSH_SUCCESS, 1)
                )
            }
            collectRoom(roomId)
            pushFloat("RUSH OK! +$bonusScrap SCRAP", cx, fy - 0.25f, 0xFF22C55E)
            showBanner("Rush succeeded! +$bonusScrap Scrap bonus!")
            return true
        } else {
            // Rush FAILED -> Incident!
            val incType = listOf(IncidentType.FIRE, IncidentType.CRAWLERS, IncidentType.SURGE).random(rng)
            val hp = 50f + room.width * 18f
            commitAction { cur ->
                cur.copy(
                    rooms = cur.rooms.map {
                        if (it.id == roomId) it.copy(
                            incident = RoomIncident(type = incType, hp = hp, maxHp = hp),
                            rushRiskBonus = (it.rushRiskBonus + 10f).coerceAtMost(45f)
                        ) else it
                    }
                )
            }
            sound.playAlarm()
            pushFloat("RUSH FAILED! ${incType.iconLabel}", cx, fy, 0xFFEF4444)
            showBanner("Rush failed! ${incType.title} broke out in ${room.type.title}!")
            return false
        }
    }

    fun upgradeRoom(roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        val cost = room.upgradeCost()
        if (cost <= 0 || s.scrap < cost) return false
        sound.playBuild()
        commitAction { cur ->
            val updated = cur.copy(
                scrap = cur.scrap - cost,
                rooms = cur.rooms.map { if (it.id == roomId) it.copy(level = it.level + 1) else it },
                objectives = advanceObjectives(cur.objectives, ObjectiveKind.UPGRADE_ROOM, 1)
            )
            recalculateCaps(updated)
        }
        pushFloat("UPGRADED LVL ${room.level + 1}", room.startCol + room.width * 0.5f, room.floor.toFloat(), 0xFFF38020)
        return true
    }

    fun demolishRoom(roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        if (room.type == RoomType.BLAST_GATE) return false
        val refund = (room.type.baseCost * room.width * 0.45f).toInt()
        sound.playBuild()
        commitAction { cur ->
            val updated = cur.copy(
                scrap = cur.scrap + refund,
                rooms = cur.rooms.filterNot { it.id == roomId },
                survivors = cur.survivors.map { if (it.assignedRoomId == roomId) it.copy(assignedRoomId = null) else it }
            )
            recalculateCaps(updated)
        }
        pushFloat("+$refund SCRAP", room.startCol + room.width * 0.5f, room.floor.toFloat(), 0xFFA1A1AA)
        return true
    }

    fun canBuildAt(type: RoomType, floor: Int, col: Int): Boolean {
        val s = liveState
        if (floor !in 0 until GameCatalog.GRID_FLOORS || col !in 0 until GameCatalog.GRID_COLS) return false
        if (s.scrap < type.baseCost) return false
        // Occupied by room or rock?
        if (s.rooms.any { it.floor == floor && col in it.startCol until it.endColExclusive }) return false
        if (s.rocks.any { it.floor == floor && it.col == col }) return false

        // Elevators must connect vertically to another elevator or horizontally to an existing room
        if (type == RoomType.ELEVATOR) {
            val adjVert = s.rooms.any { it.type == RoomType.ELEVATOR && it.startCol == col && abs(it.floor - floor) == 1 }
            val adjHoriz = s.rooms.any { it.floor == floor && (it.endColExclusive == col || it.startCol == col + 1) }
            return adjVert || adjHoriz
        }

        // Standard rooms must be adjacent horizontally to an existing room/elevator on the same floor
        return s.rooms.any { it.floor == floor && (it.endColExclusive == col || it.startCol == col + 1) }
    }

    fun buildRoom(type: RoomType, floor: Int, col: Int): Boolean {
        if (!canBuildAt(type, floor, col)) return false
        sound.playBuild()
        commitAction { cur ->
            val newRoom = BunkerRoom(
                id = "r_${UUID.randomUUID().toString().take(6)}",
                type = type,
                floor = floor,
                startCol = col,
                width = 1,
                level = 1
            )
            val merged = mergeRooms(cur.rooms + newRoom, cur.survivors)
            val updated = cur.copy(
                scrap = cur.scrap - type.baseCost,
                rooms = merged.first,
                survivors = merged.second,
                objectives = advanceObjectives(cur.objectives, ObjectiveKind.BUILD_ROOM, 1)
            )
            recalculateCaps(updated)
        }
        pushFloat("BUILT ${type.title.uppercase()}", col + 0.5f, floor.toFloat(), 0xFFF38020)
        return true
    }

    fun clearRock(floor: Int, col: Int): Boolean {
        val s = liveState
        val rock = s.rocks.firstOrNull { it.floor == floor && it.col == col } ?: return false
        if (s.scrap < rock.clearCost) {
            showBanner("Need ${rock.clearCost} Scrap to excavate bedrock.")
            return false
        }
        sound.playBuild()
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap - rock.clearCost,
                rocks = cur.rocks.filterNot { it.floor == floor && it.col == col }
            )
        }
        pushFloat("EXCAVATED!", col + 0.5f, floor.toFloat(), 0xFFFAAD3F)
        return true
    }

    private fun mergeRooms(rooms: List<BunkerRoom>, survivors: List<Survivor>): Pair<List<BunkerRoom>, List<Survivor>> {
        val list = rooms.toMutableList()
        var svList = survivors
        var changed = true
        while (changed) {
            changed = false
            outer@ for (i in list.indices) {
                for (j in list.indices) {
                    if (i == j) continue
                    val a = list[i]
                    val b = list[j]
                    if (a.type.canMerge && a.type == b.type && a.floor == b.floor &&
                        a.level == b.level && a.endColExclusive == b.startCol &&
                        a.width + b.width <= 3
                    ) {
                        val merged = a.copy(
                            width = a.width + b.width,
                            productionProgress = maxOf(a.productionProgress, b.productionProgress),
                            readyToCollect = a.readyToCollect || b.readyToCollect
                        )
                        list[i] = merged
                        list.removeAt(j)
                        svList = svList.map { if (it.assignedRoomId == b.id) it.copy(assignedRoomId = a.id) else it }
                        changed = true
                        break@outer
                    }
                }
            }
        }
        return Pair(list, svList)
    }

    fun assignSurvivor(survivorId: String, roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        if (room.type == RoomType.ELEVATOR) return false
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        if (sv.state == SurvivorState.EXPLORING) return false
        if (sv.state == SurvivorState.WAITING_AT_GATE && s.activeSurvivors.size >= s.maxPopulation) {
            showBanner("Bunk Quarters full! Build or upgrade Bunk Quarters.")
            return false
        }

        val currentWorkers = s.survivors.filter { it.assignedRoomId == roomId && it.id != survivorId }
        val swapOutId = if (currentWorkers.size >= room.maxWorkers) currentWorkers.last().id else null
        val previousRoomId = sv.assignedRoomId

        sound.playClick()
        commitAction { cur ->
            cur.copy(
                designatedHunterId = if (cur.designatedHunterId == survivorId) null else cur.designatedHunterId,
                designatedScavengerId = if (cur.designatedScavengerId == survivorId) null else cur.designatedScavengerId,
                survivors = cur.survivors.map { item ->
                    when (item.id) {
                        survivorId -> item.copy(
                            assignedRoomId = roomId,
                            state = SurvivorState.WALKING,
                            worldX = if (item.state == SurvivorState.WAITING_AT_GATE) 0.25f else item.worldX,
                            speechBubble = if (item.state == SurvivorState.WAITING_AT_GATE) "Reporting in!" else "Moving out!",
                            speechTimer = 2.0f
                        )
                        swapOutId -> item.copy(
                            assignedRoomId = previousRoomId,
                            state = SurvivorState.WALKING
                        )
                        else -> item
                    }
                }
            )
        }
        return true
    }

    fun admitWaitingSurvivor(survivorId: String): Boolean {
        val s = liveState
        if (s.activeSurvivors.size >= s.maxPopulation) {
            showBanner("Bunk Quarters full! Build or upgrade Bunk Quarters.")
            return false
        }
        val targetRoom = s.rooms.firstOrNull { r ->
            r.type != RoomType.ELEVATOR &&
                s.survivors.count { it.assignedRoomId == r.id } < r.maxWorkers
        } ?: s.rooms.firstOrNull { it.type == RoomType.BLAST_GATE }

        sound.playCollect()
        commitAction { cur ->
            cur.copy(
                survivors = cur.survivors.map { sv ->
                    if (sv.id == survivorId) sv.copy(
                        state = SurvivorState.WALKING,
                        assignedRoomId = targetRoom?.id,
                        worldX = 0.2f,
                        speechBubble = "Glad to be inside!",
                        speechTimer = 2.8f
                    ) else sv
                }
            )
        }
        return true
    }

    fun claimSurvivorLevelUp(survivorId: String): Boolean {
        val s = liveState
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        if (sv.level >= 50) return false

        // Free if XP bar is full; otherwise train using Scrap!
        val isFree = sv.pendingLevelUp
        val cost = if (isFree) 0 else sv.trainCost()
        if (!isFree && s.scrap < cost) {
            showBanner("Need $cost Scrap to train ${sv.name} to Level ${sv.level + 1}.")
            return false
        }
        val reward = if (isFree) 20 + sv.level * 12 else 0
        val roomStat = s.rooms.firstOrNull { it.id == sv.assignedRoomId }?.type?.primaryStat
        sound.playLevelUp()
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap - cost + reward,
                survivors = cur.survivors.map { item ->
                    if (item.id == survivorId) {
                        val nextLvl = item.level + 1
                        val newMaxHp = item.maxHp + 10f
                        val boostedStats = if (roomStat != null && nextLvl % 2 == 0) {
                            item.stats.plus(mapOf(roomStat to 1))
                        } else item.stats
                        item.copy(
                            level = nextLvl,
                            xp = 0f,
                            pendingLevelUp = false,
                            maxHp = newMaxHp,
                            hp = (newMaxHp - item.radiation).coerceAtLeast(item.hp),
                            stats = boostedStats
                        )
                    } else item
                }
            )
        }
        pushFloat("LVL ${sv.level + 1}!", sv.worldX, sv.worldFloor, 0xFFFACC15)
        return true
    }

    fun levelUpAllSurvivors(): Int {
        val s = liveState
        val pending = s.activeSurvivors.filter { it.pendingLevelUp && it.level < 50 }
        if (pending.isNotEmpty()) {
            var count = 0
            pending.forEach { if (claimSurvivorLevelUp(it.id)) count++ }
            if (count > 0) showBanner("Leveled up $count survivor(s)!")
            return count
        }

        // Otherwise train as many active survivors as Scrap allows (lowest level first)
        val candidates = s.activeSurvivors.filter { it.level < 50 }.sortedBy { it.level }
        var trained = 0
        for (sv in candidates) {
            if (liveState.scrap >= sv.trainCost()) {
                if (claimSurvivorLevelUp(sv.id)) trained++
            } else break
        }
        if (trained > 0) {
            showBanner("Trained $trained survivor(s) +1 Level!")
        } else {
            showBanner("Not enough Scrap to train crew yet.")
        }
        return trained
    }

    fun healSurvivor(survivorId: String, useRadFlush: Boolean): Boolean {
        val s = liveState
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        if (useRadFlush) {
            if (sv.radiation <= 0.5f) {
                showBanner("${sv.name} has no radiation.")
                return false
            }
            val useScrap = s.radFlush <= 0
            if (useScrap && s.scrap < 25) {
                showBanner("Need 1 Rad-Flush or 25 Scrap to cure radiation.")
                return false
            }
            sound.playCollect()
            commitAction { cur ->
                cur.copy(
                    radFlush = if (useScrap) cur.radFlush else (cur.radFlush - 1).coerceAtLeast(0),
                    scrap = if (useScrap) cur.scrap - 25 else cur.scrap,
                    survivors = cur.survivors.map {
                        if (it.id == survivorId) it.copy(radiation = 0f, hp = it.maxHp) else it
                    }
                )
            }
            pushFloat("RAD CLEARED", sv.worldX, sv.worldFloor, 0xFF38BDF8)
            return true
        } else {
            val needsHeal = sv.hp < sv.maxHp - 0.5f || sv.radiation > 0.5f
            if (!needsHeal) {
                showBanner("${sv.name} is already at full health!")
                return false
            }
            val useScrap = s.medGel <= 0
            if (useScrap && s.scrap < 25) {
                showBanner("Need 1 Med-Gel or 25 Scrap to heal.")
                return false
            }
            sound.playCollect()
            commitAction { cur ->
                val consumeRad = sv.radiation > 0.5f && cur.radFlush > 0
                cur.copy(
                    medGel = if (useScrap) cur.medGel else (cur.medGel - 1).coerceAtLeast(0),
                    radFlush = if (consumeRad) (cur.radFlush - 1).coerceAtLeast(0) else cur.radFlush,
                    scrap = if (useScrap) cur.scrap - 25 else cur.scrap,
                    survivors = cur.survivors.map {
                        if (it.id == survivorId) it.copy(radiation = 0f, hp = it.maxHp) else it
                    }
                )
            }
            pushFloat("+FULL HP", sv.worldX, sv.worldFloor, 0xFF22C55E)
            return true
        }
    }

    fun healAllSurvivors(): Int {
        val injured = liveState.activeSurvivors.filter { it.state != SurvivorState.CRYOSLEEP && (it.hp < it.maxHp - 0.5f || it.radiation > 0.5f) }
        if (injured.isEmpty()) {
            showBanner("All awake crew members are already at 100% health!")
            return 0
        }
        var healed = 0
        for (sv in injured) {
            if (healSurvivor(sv.id, useRadFlush = false)) healed++
        }
        if (healed > 0) showBanner("Healed & cured $healed crew member(s) to 100% HP!")
        return healed
    }

    fun reviveSurvivor(survivorId: String): Boolean {
        val s = liveState
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        if (sv.state != SurvivorState.CRYOSLEEP) return false
        val useMed = s.medGel > 0
        sound.playLevelUp()
        commitAction { cur ->
            val hasMed = cur.medGel > 0
            cur.copy(
                medGel = if (hasMed) (cur.medGel - 1).coerceAtLeast(0) else cur.medGel,
                survivors = cur.survivors.map { item ->
                    if (item.id == survivorId) {
                        val nextRad = if (hasMed) 0f else (item.radiation * 0.5f)
                        val effMax = (item.maxHp - nextRad).coerceAtLeast(item.maxHp * 0.4f)
                        val restoredHp = if (hasMed) effMax else (effMax * 0.70f).coerceAtLeast(45f)
                        item.copy(
                            state = SurvivorState.WALKING,
                            hp = restoredHp,
                            radiation = nextRad,
                            morale = item.morale.coerceAtLeast(62f),
                            speechBubble = "Back from Cryosleep!",
                            speechTimer = 2.8f
                        )
                    } else item
                }
            )
        }
        pushFloat("REVIVED!", sv.worldX, sv.worldFloor, 0xFF38BDF8)
        showBanner("${sv.name} revived from Cryosleep${if (useMed) " (100% HP via Med-Gel)" else ""}!")
        return true
    }

    fun reviveAllSurvivors(): Int {
        val sleepers = liveState.cryosleepSurvivors
        if (sleepers.isEmpty()) {
            showBanner("No crew members are in Cryosleep.")
            return 0
        }
        var count = 0
        for (sv in sleepers) {
            if (reviveSurvivor(sv.id)) count++
        }
        if (count > 0) {
            showBanner("Revived all $count crew member(s) from Cryosleep!")
        }
        return count
    }

    fun equipGear(survivorId: String, gearId: String): Boolean {
        val s = liveState
        val gear = s.inventory.firstOrNull { it.id == gearId } ?: return false
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        sound.playClick()
        commitAction { cur ->
            val oldGear = if (gear.kind == GearKind.WEAPON) sv.weapon else sv.outfit
            val newInv = cur.inventory.filterNot { it.id == gearId } + listOfNotNull(oldGear)
            cur.copy(
                inventory = newInv,
                survivors = cur.survivors.map { item ->
                    if (item.id == survivorId) {
                        if (gear.kind == GearKind.WEAPON) item.copy(weapon = gear) else item.copy(outfit = gear)
                    } else item
                }
            )
        }
        return true
    }

    fun sendToWasteland(
        survivorId: String,
        mission: ExpeditionMission = ExpeditionMission.HUNT_GATHER,
        medGelToPack: Int = 1,
        radFlushToPack: Int = 1
    ): Boolean {
        val s = liveState
        val sv = s.survivors.firstOrNull { it.id == survivorId } ?: return false
        if (sv.state == SurvivorState.EXPLORING || sv.state == SurvivorState.WAITING_AT_GATE) return false
        val med = min(medGelToPack, s.medGel)
        val rad = min(radFlushToPack, s.radFlush)
        sound.playBuild()
        val startLog = if (mission == ExpeditionMission.HUNT_GATHER) {
            "${sv.name} headed into the canyon to hunt game and forage raw food."
        } else {
            "${sv.name} stepped past the Blast Gate to scavenge scrap & tech."
        }
        val exp = WastelandExpedition(
            id = "exp_${UUID.randomUUID().toString().take(6)}",
            survivorId = survivorId,
            mission = mission,
            medGelCount = med,
            radFlushCount = rad,
            logs = listOf(ExpeditionLogEntry(0, startLog))
        )
        commitAction { cur ->
            cur.copy(
                medGel = cur.medGel - med,
                radFlush = cur.radFlush - rad,
                expeditions = cur.expeditions + exp,
                survivors = cur.survivors.map {
                    if (it.id == survivorId) it.copy(assignedRoomId = null, state = SurvivorState.EXPLORING) else it
                },
                objectives = advanceObjectives(cur.objectives, ObjectiveKind.SEND_EXPEDITION, 1)
            )
        }
        showBanner("${sv.name} departed: ${mission.title}!")
        return true
    }

    fun setDesignatedRole(mission: ExpeditionMission, survivorId: String?) {
        sound.playBuild()
        commitAction { cur ->
            val nextHunter = when {
                mission == ExpeditionMission.HUNT_GATHER -> survivorId
                cur.designatedHunterId == survivorId -> null
                else -> cur.designatedHunterId
            }
            val nextScavenger = when {
                mission == ExpeditionMission.SCAVENGE -> survivorId
                cur.designatedScavengerId == survivorId -> null
                else -> cur.designatedScavengerId
            }
            var updatedExps = cur.expeditions
            var updatedSvs = cur.survivors
            if (survivorId != null) {
                val sv = cur.survivors.firstOrNull { it.id == survivorId }
                if (sv != null && sv.state != SurvivorState.WAITING_AT_GATE) {
                    val existingExp = cur.expeditions.firstOrNull { it.survivorId == survivorId }
                    if (existingExp == null) {
                        val med = min(1, cur.medGel)
                        updatedExps = updatedExps + WastelandExpedition(
                            id = "exp_${UUID.randomUUID().toString().take(6)}",
                            survivorId = survivorId,
                            mission = mission,
                            medGelCount = med,
                            radFlushCount = 0,
                            logs = listOf(ExpeditionLogEntry(0, "${sv.name} assigned to continuous ${mission.title}."))
                        )
                        updatedSvs = updatedSvs.map {
                            if (it.id == survivorId) it.copy(assignedRoomId = null, emergencyRoomId = null, state = SurvivorState.EXPLORING) else it
                        }
                    } else if (!existingExp.returning && existingExp.mission != mission) {
                        updatedExps = updatedExps.map {
                            if (it.id == existingExp.id) it.copy(mission = mission) else it
                        }
                    }
                }
            }
            cur.copy(
                designatedHunterId = nextHunter,
                designatedScavengerId = nextScavenger,
                expeditions = updatedExps,
                survivors = updatedSvs
            )
        }
        val label = if (mission == ExpeditionMission.HUNT_GATHER) "Dedicated Food Hunter" else "Dedicated Loot Scavenger"
        val name = liveState.survivors.firstOrNull { it.id == survivorId }?.name
        showBanner(if (name != null) "$name assigned as $label (auto-looping)!" else "$label role cleared.")
    }

    fun autoAssignStandingExpeditions() {
        val s = liveState
        val active = s.activeSurvivors
        if (active.isEmpty()) return
        var hunterId = s.designatedHunterId?.takeIf { id -> active.any { it.id == id } }
        var scavId = s.designatedScavengerId?.takeIf { id -> active.any { it.id == id } }
        if (hunterId == null) {
            hunterId = active.filter { it.id != scavId }
                .maxByOrNull { val e = it.effectiveStats(); e.agility + e.optics + e.vitality }?.id
            if (hunterId != null) setDesignatedRole(ExpeditionMission.HUNT_GATHER, hunterId)
        }
        if (scavId == null) {
            scavId = active.filter { it.id != hunterId }
                .maxByOrNull { val e = it.effectiveStats(); e.savvy * 2 + e.resolve }?.id
            if (scavId != null) setDesignatedRole(ExpeditionMission.SCAVENGE, scavId)
        }
    }

    fun recallExpedition(expeditionId: String) {
        sound.playClick()
        commitAction { cur ->
            val expTarget = cur.expeditions.firstOrNull { it.id == expeditionId }
            val clearHunter = expTarget != null && cur.designatedHunterId == expTarget.survivorId
            val clearScav = expTarget != null && cur.designatedScavengerId == expTarget.survivorId
            cur.copy(
                designatedHunterId = if (clearHunter) null else cur.designatedHunterId,
                designatedScavengerId = if (clearScav) null else cur.designatedScavengerId,
                expeditions = cur.expeditions.map { exp ->
                    if (exp.id == expeditionId && !exp.returning) {
                        val returnSec = (exp.elapsedSeconds * 0.35f).coerceIn(8f, 120f)
                        exp.copy(
                            returning = true,
                            returnSecondsRemaining = returnSec,
                            logs = (exp.logs + ExpeditionLogEntry((exp.elapsedSeconds / 60f).toInt(), "Heading back to the Blast Gate.")).takeLast(18)
                        )
                    } else exp
                }
            )
        }
    }

    fun collectExpedition(expeditionId: String): Boolean {
        val s = liveState
        val exp = s.expeditions.firstOrNull { it.id == expeditionId } ?: return false
        if (!exp.returning || exp.returnSecondsRemaining > 0.5f) return false
        sound.playLevelUp()
        val gateId = s.rooms.firstOrNull { it.type == RoomType.BLAST_GATE }?.id
        commitAction { cur ->
            val nextRawFood = (cur.rawFood + exp.foundRawFood).coerceAtMost(cur.maxRawFood)
            cur.copy(
                rawFood = nextRawFood,
                water = (cur.water + exp.foundWater).coerceAtMost(cur.maxWater),
                scrap = cur.scrap + exp.foundScrap,
                alloy = cur.alloy + exp.foundAlloy,
                techParts = cur.techParts + exp.foundTech,
                medGel = (cur.medGel + exp.medGelCount).coerceAtMost(cur.maxMedGel),
                radFlush = (cur.radFlush + exp.radFlushCount).coerceAtMost(cur.maxRadFlush),
                inventory = cur.inventory + exp.foundGear,
                expeditions = cur.expeditions.filterNot { it.id == expeditionId },
                survivors = cur.survivors.map {
                    if (it.id == exp.survivorId) it.copy(
                        state = SurvivorState.WALKING,
                        assignedRoomId = gateId,
                        worldX = 0.2f,
                        worldFloor = 0f,
                        xp = it.xp + 35f
                    ) else it
                }
            )
        }
        val lootSummary = buildList {
            if (exp.foundRawFood > 0) add("+${exp.foundRawFood} Raw Food")
            if (exp.foundWater > 0) add("+${exp.foundWater} Water")
            if (exp.foundScrap > 0) add("+${exp.foundScrap} Scrap")
            if (exp.foundAlloy > 0) add("+${exp.foundAlloy} Alloy")
            if (exp.foundGear.isNotEmpty()) add("${exp.foundGear.size} Gear")
        }.joinToString(", ").ifEmpty { "Returned safely" }
        showBanner("Expedition returned: $lootSummary!")
        return true
    }

    fun craftRecipe(recipe: CraftRecipe): Boolean {
        val s = liveState
        if (s.scrap < recipe.costScrap || s.alloy < recipe.costAlloy || s.techParts < recipe.costTech) return false
        sound.playBuild()
        val item = GearItem(
            id = UUID.randomUUID().toString().take(8),
            templateId = recipe.templateId,
            name = recipe.name,
            kind = recipe.kind,
            rarity = recipe.rarity,
            minDamage = recipe.minDamage,
            maxDamage = recipe.maxDamage,
            statBonuses = recipe.statBonuses,
            outfitColorHex = recipe.outfitColorHex,
            scrapValue = recipe.costScrap / 2
        )
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap - recipe.costScrap,
                alloy = cur.alloy - recipe.costAlloy,
                techParts = cur.techParts - recipe.costTech,
                inventory = cur.inventory + item,
                objectives = advanceObjectives(cur.objectives, ObjectiveKind.CRAFT_ITEM, 1)
            )
        }
        showBanner("Crafted ${item.name}!")
        return true
    }

    fun unlockTech(node: TechNode): Boolean {
        val s = liveState
        if (node.id in s.unlockedTechIds) return false
        if (s.scrap < node.costScrap || s.techParts < node.costTech || s.alloy < node.costAlloy) return false
        sound.playLevelUp()
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap - node.costScrap,
                techParts = cur.techParts - node.costTech,
                alloy = cur.alloy - node.costAlloy,
                unlockedTechIds = cur.unlockedTechIds + node.id
            )
        }
        showBanner("Directive Unlocked: ${node.title}!")
        return true
    }

    fun claimObjective(objectiveId: String): Boolean {
        val s = liveState
        val obj = s.objectives.firstOrNull { it.id == objectiveId } ?: return false
        if (!obj.completed || obj.claimed) return false
        sound.playLevelUp()
        val replacement = generateNextObjective(obj.kind)
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap + obj.rewardScrap,
                supplyCrates = cur.supplyCrates + if (obj.rewardCrate) 1 else 0,
                objectives = cur.objectives.map { if (it.id == objectiveId) replacement else it }
            )
        }
        showBanner("Objective Claimed! +${obj.rewardScrap} Scrap${if (obj.rewardCrate) " + 1 Supply Crate" else ""}")
        return true
    }

    fun openSupplyCrate(): List<CrateRewardCard>? {
        val s = liveState
        if (s.supplyCrates <= 0) return null
        sound.playCrate()
        val cards = mutableListOf<CrateRewardCard>()
        var scrapAdd = 0
        var alloyAdd = 0
        var techAdd = 0
        val newGear = mutableListOf<GearItem>()
        var newLegendary: Survivor? = null

        // Card 1: Scrap bundle
        val sc = rng.nextInt(160, 320)
        scrapAdd += sc
        cards += CrateRewardCard("+$sc Scrap", "Bunker Currency", ItemRarity.COMMON)

        // Card 2: Materials
        val al = rng.nextInt(8, 16)
        val tc = rng.nextInt(3, 7)
        alloyAdd += al
        techAdd += tc
        cards += CrateRewardCard("+$al Alloy & +$tc Tech", "Workshop Parts", ItemRarity.RARE)

        // Card 3: Rare or Epic Gear
        val g1Rarity = if (rng.nextFloat() < 0.35f) ItemRarity.EPIC else ItemRarity.RARE
        val g1 = GameCatalog.randomGear(g1Rarity, rng)
        newGear += g1
        cards += CrateRewardCard(g1.name, "${g1.rarity.label} ${g1.kind.name}", g1.rarity)

        // Card 4: Guaranteed High-Tier (Epic/Legendary Gear or Legendary Survivor!)
        if (s.activeSurvivors.size < s.maxPopulation && rng.nextFloat() < 0.45f) {
            val hero = GameCatalog.generateSurvivor(rng, legendary = true, waitingAtGate = true)
            newLegendary = hero
            cards += CrateRewardCard(hero.name, "Elite Recruit (Lvl ${hero.level})", ItemRarity.LEGENDARY)
        } else {
            val g2Rarity = if (rng.nextFloat() < 0.4f) ItemRarity.LEGENDARY else ItemRarity.EPIC
            val g2 = GameCatalog.randomGear(g2Rarity, rng)
            newGear += g2
            cards += CrateRewardCard(g2.name, "${g2.rarity.label} ${g2.kind.name}", g2.rarity)
        }

        commitAction { cur ->
            cur.copy(
                supplyCrates = cur.supplyCrates - 1,
                scrap = cur.scrap + scrapAdd,
                alloy = cur.alloy + alloyAdd,
                techParts = cur.techParts + techAdd,
                inventory = cur.inventory + newGear,
                survivors = if (newLegendary != null) cur.survivors + newLegendary else cur.survivors
            )
        }
        return cards
    }

    fun repairRoom(roomId: String): Boolean {
        val s = liveState
        val room = s.rooms.firstOrNull { it.id == roomId } ?: return false
        if (!room.needsRepair) return false
        val cost = room.repairCost()
        if (s.scrap < cost) {
            showBanner("Need $cost Scrap for instant repair (crew also repairs free over time!).")
            return false
        }
        sound.playBuild()
        commitAction { cur ->
            cur.copy(
                scrap = cur.scrap - cost,
                rooms = cur.rooms.map { if (it.id == roomId) it.copy(integrity = 100f) else it }
            )
        }
        pushFloat("REPAIRED 100%", room.startCol + room.width * 0.5f, room.floor.toFloat(), 0xFF22C55E)
        return true
    }

    fun appointDirector(survivorId: String) {
        sound.playLevelUp()
        commitAction { cur ->
            cur.copy(
                survivors = cur.survivors.map { sv ->
                    when {
                        sv.id == survivorId -> sv.copy(rank = CommandRank.DIRECTOR, speechBubble = "Taking command!", speechTimer = 2.6f)
                        sv.rank == CommandRank.DIRECTOR -> sv.copy(rank = CommandRank.OPERATIVE, ledDepartment = null)
                        else -> sv
                    }
                }
            )
        }
        val name = liveState.survivors.firstOrNull { it.id == survivorId }?.name ?: "Leader"
        showBanner("$name appointed Citadel Director!")
    }

    fun appointDeputy(survivorId: String) {
        sound.playLevelUp()
        commitAction { cur ->
            cur.copy(
                survivors = cur.survivors.map { sv ->
                    when {
                        sv.id == survivorId -> sv.copy(rank = CommandRank.DEPUTY, speechBubble = "Deputy ready!", speechTimer = 2.4f)
                        sv.rank == CommandRank.DEPUTY -> sv.copy(rank = CommandRank.OPERATIVE, ledDepartment = null)
                        else -> sv
                    }
                }
            )
        }
        val name = liveState.survivors.firstOrNull { it.id == survivorId }?.name ?: "Leader"
        showBanner("$name appointed Deputy Director!")
    }

    fun appointDeptChief(survivorId: String, dept: Department) {
        sound.playCollect()
        commitAction { cur ->
            cur.copy(
                survivors = cur.survivors.map { sv ->
                    when {
                        sv.id == survivorId -> sv.copy(
                            rank = if (sv.rank == CommandRank.DIRECTOR || sv.rank == CommandRank.DEPUTY) sv.rank else CommandRank.DEPT_CHIEF,
                            ledDepartment = dept,
                            speechBubble = "Leading ${dept.shortTitle}!",
                            speechTimer = 2.4f
                        )
                        sv.rank == CommandRank.DEPT_CHIEF && sv.ledDepartment == dept -> sv.copy(rank = CommandRank.OPERATIVE, ledDepartment = null)
                        else -> sv
                    }
                }
            )
        }
        val name = liveState.survivors.firstOrNull { it.id == survivorId }?.name ?: "Leader"
        showBanner("$name appointed Chief of ${dept.title}!")
    }

    fun toggleAutoSustain() {
        sound.playClick()
        commitAction { cur -> cur.copy(autoSustainEnabled = !cur.autoSustainEnabled) }
    }

    fun toggleSound() {
        commitAction { cur ->
            val next = !cur.soundEnabled
            sound.enabled = next
            cur.copy(soundEnabled = next)
        }
    }

    fun toggleAutoAcceptAway() {
        sound.playClick()
        commitAction { cur -> cur.copy(autoAcceptAway = !cur.autoAcceptAway) }
    }

    fun toggleAutoCollectAway() {
        sound.playClick()
        commitAction { cur -> cur.copy(autoCollectAway = !cur.autoCollectAway) }
    }

    fun applyCloudState(downloaded: BunkerState) {
        val recalc = recalculateCaps(downloaded)
        liveState = recalc
        _state.value = recalc
        saveManager.save(recalc)
        sound.playLevelUp()
        showBanner("Cloud save restored (${recalc.bunkerCode})!")
    }

    fun applyImportedState(imported: BunkerState) {
        val recalc = recalculateCaps(imported)
        liveState = recalc
        _state.value = recalc
        saveManager.save(recalc)
        showBanner("Cloud save loaded from xServer!")
    }

    fun resetBunker() {
        saveManager.clear()
        val fresh = recalculateCaps(GameCatalog.createNewBunker(rng))
        liveState = fresh
        _state.value = fresh
        saveManager.save(fresh)
        showBanner("New Bunker Initialized: ${fresh.bunkerCode}")
    }

    private fun advanceObjectives(
        list: List<BunkerObjective>,
        kind: ObjectiveKind,
        amount: Int
    ): List<BunkerObjective> = list.map { obj ->
        if (obj.kind == kind && !obj.completed) {
            obj.copy(progress = (obj.progress + amount).coerceAtMost(obj.target))
        } else obj
    }

    private fun generateNextObjective(previousKind: ObjectiveKind): BunkerObjective {
        val pool = ObjectiveKind.entries.filter { it != previousKind }
        val kind = pool.random(rng)
        val id = "obj_${UUID.randomUUID().toString().take(6)}"
        return when (kind) {
            ObjectiveKind.COLLECT_POWER -> BunkerObjective(id, kind, "Harvest Power 4 times", 4, rewardScrap = 180)
            ObjectiveKind.COLLECT_WATER -> BunkerObjective(id, kind, "Purify Water 4 times", 4, rewardScrap = 180)
            ObjectiveKind.COLLECT_FOOD -> BunkerObjective(id, kind, "Cook Rations 4 times", 4, rewardScrap = 180)
            ObjectiveKind.RUSH_SUCCESS -> BunkerObjective(id, kind, "Succeed at 2 Room Rushes", 2, rewardScrap = 240, rewardCrate = true)
            ObjectiveKind.BUILD_ROOM -> BunkerObjective(id, kind, "Construct 1 Bunker Room", 1, rewardScrap = 200)
            ObjectiveKind.UPGRADE_ROOM -> BunkerObjective(id, kind, "Upgrade any Room", 1, rewardScrap = 260, rewardCrate = true)
            ObjectiveKind.SEND_EXPEDITION -> BunkerObjective(id, kind, "Send 1 Wasteland Expedition", 1, rewardScrap = 210)
            ObjectiveKind.RESOLVE_INCIDENT -> BunkerObjective(id, kind, "Resolve 1 Bunker Incident", 1, rewardScrap = 250, rewardCrate = true)
            ObjectiveKind.CRAFT_ITEM -> BunkerObjective(id, kind, "Craft 1 Gear Item", 1, rewardScrap = 230)
        }
    }

    private fun recalculateCaps(s: BunkerState): BunkerState {
        val vaultBonus = s.rooms.filter { it.type == RoomType.STORAGE_VAULT }.sumOf { it.width * it.level * 35 }
        val powerCap = 90f + vaultBonus + s.rooms.filter { it.type == RoomType.POWER_TURBINE || it.type == RoomType.GEO_REACTOR }
            .sumOf { it.width * (38 + it.level * 18) }
        val waterCap = 85f + vaultBonus + s.rooms.filter { it.type == RoomType.WATER_PURIFIER }
            .sumOf { it.width * (34 + it.level * 16) }
        val foodCap = 85f + vaultBonus + s.rooms.filter { it.type == RoomType.HYDRO_FARM }
            .sumOf { it.width * (34 + it.level * 16) }
        val rawFoodCap = 60f + vaultBonus + s.rooms.filter { it.type == RoomType.HYDRO_FARM }
            .sumOf { it.width * (20 + it.level * 12) }
        val o2Cap = 95f + vaultBonus + s.rooms.filter { it.type == RoomType.ATMO_SCRUBBER }
            .sumOf { it.width * (38 + it.level * 16) }
        val medCap = 8 + s.rooms.filter { it.type == RoomType.MED_BAY }.sumOf { it.width * (3 + it.level * 2) }
        val radCap = 8 + s.rooms.filter { it.type == RoomType.BIO_LAB }.sumOf { it.width * (3 + it.level * 2) }
        return s.copy(
            maxPower = powerCap,
            maxWater = waterCap,
            maxFood = foodCap,
            maxRawFood = rawFoodCap,
            maxOxygen = o2Cap,
            maxMedGel = medCap,
            maxRadFlush = radCap
        )
    }
}
