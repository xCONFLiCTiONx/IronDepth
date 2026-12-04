package com.xfalloutbunker.irondepth.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.min
import kotlin.random.Random

data class OfflineReport(
    val awayMinutes: Int,
    val summaryLines: List<String>
)

data class LoadedBunker(
    val state: BunkerState,
    val offlineReport: OfflineReport? = null
)

class SaveManager(context: Context) {
    private val saveFile = File(context.filesDir, "irondepth_save_v1.json")
    private val tempFile = File(context.filesDir, "irondepth_save_v1.tmp")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun load(): LoadedBunker? {
        if (!saveFile.exists()) return null
        return runCatching {
            val raw = saveFile.readText()
            val loaded = json.decodeFromString<BunkerState>(raw)
            applyOfflineProgress(loaded)
        }.getOrNull()
    }

    fun save(state: BunkerState) {
        runCatching {
            val stamped = state.copy(lastSavedEpochMs = System.currentTimeMillis())
            tempFile.writeText(json.encodeToString(stamped))
            if (!tempFile.renameTo(saveFile)) {
                saveFile.writeText(tempFile.readText())
                tempFile.delete()
            }
        }
    }

    fun clear() {
        runCatching {
            saveFile.delete()
            tempFile.delete()
        }
    }

    /**
     * Pure timestamp-based offline progression (zero background execution).
     * Away-only auto settings apply strictly here when returning to the game.
     */
    private fun applyOfflineProgress(state: BunkerState): LoadedBunker {
        if (state.lastSavedEpochMs <= 0L) return LoadedBunker(state)
        val elapsedSec = ((System.currentTimeMillis() - state.lastSavedEpochMs) / 1000f)
            .coerceIn(0f, 3600f * 8f) // Cap offline progression at 8 hours
        if (elapsedSec < 15f) return LoadedBunker(state)

        val rng = Random(System.currentTimeMillis())
        val awayMins = (elapsedSec / 60f).toInt().coerceAtLeast(1)
        val lines = mutableListOf<String>()

        var power = state.power
        var water = state.water
        var food = state.food
        var oxygen = state.oxygen
        var scrap = state.scrap
        var alloy = state.alloy
        var techParts = state.techParts
        var medGel = state.medGel
        var radFlush = state.radFlush
        val inventory = state.inventory.toMutableList()
        val survivors = state.survivors.toMutableList()

        // 1. Offline room progression
        val cyclesCompleted = (elapsedSec / 40f).toInt().coerceIn(1, 24)
        var collectedPower = 0
        var collectedWater = 0
        var collectedFood = 0
        var collectedO2 = 0
        var collectedScrap = 0
        var collectedMeds = 0
        var readyCount = 0

        val updatedRooms = state.rooms.map { room ->
            val hasWorkers = survivors.any { it.assignedRoomId == room.id }
            val isProd = room.type in setOf(
                RoomType.POWER_TURBINE, RoomType.GEO_REACTOR,
                RoomType.WATER_PURIFIER, RoomType.HYDRO_FARM,
                RoomType.ATMO_SCRUBBER, RoomType.MED_BAY,
                RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP
            )
            if (hasWorkers && room.powered && isProd) {
                if (state.autoCollectAway) {
                    val mult = room.width * (1f + (room.level - 1) * 0.45f) * min(cyclesCompleted, 6)
                    when (room.type) {
                        RoomType.POWER_TURBINE -> {
                            val amt = (34f * mult).toInt()
                            power = (power + amt).coerceAtMost(state.maxPower)
                            collectedPower += amt
                        }
                        RoomType.GEO_REACTOR -> {
                            val amt = (68f * mult).toInt()
                            power = (power + amt).coerceAtMost(state.maxPower)
                            collectedPower += amt
                        }
                        RoomType.WATER_PURIFIER -> {
                            val amt = (30f * mult).toInt()
                            water = (water + amt).coerceAtMost(state.maxWater)
                            collectedWater += amt
                        }
                        RoomType.HYDRO_FARM -> {
                            val amt = (30f * mult).toInt()
                            food = (food + amt).coerceAtMost(state.maxFood)
                            collectedFood += amt
                        }
                        RoomType.ATMO_SCRUBBER -> {
                            val amt = (34f * mult).toInt()
                            oxygen = (oxygen + amt).coerceAtMost(state.maxOxygen)
                            collectedO2 += amt
                        }
                        RoomType.MED_BAY -> {
                            val amt = (room.width * room.level * min(cyclesCompleted, 3))
                            medGel = (medGel + amt).coerceAtMost(state.maxMedGel)
                            collectedMeds += amt
                        }
                        RoomType.BIO_LAB -> {
                            val amt = (room.width * room.level * min(cyclesCompleted, 3))
                            radFlush = (radFlush + amt).coerceAtMost(state.maxRadFlush)
                            techParts += min(cyclesCompleted, 3)
                            collectedMeds += amt
                        }
                        RoomType.FORGE_WORKSHOP -> {
                            alloy += (2 * room.width * min(cyclesCompleted, 4))
                        }
                        else -> Unit
                    }
                    val sc = (6 + room.width * 4) * min(cyclesCompleted, 6)
                    scrap += sc
                    collectedScrap += sc
                    room.copy(productionProgress = 0.25f, readyToCollect = false)
                } else {
                    readyCount++
                    room.copy(productionProgress = 1f, readyToCollect = true)
                }
            } else room
        }

        if (state.autoCollectAway) {
            val parts = buildList {
                if (collectedPower > 0) add("+$collectedPower kW")
                if (collectedWater > 0) add("+$collectedWater Water")
                if (collectedFood > 0) add("+$collectedFood Food")
                if (collectedO2 > 0) add("+$collectedO2 O2")
                if (collectedScrap > 0) add("+$collectedScrap Scrap")
                if (collectedMeds > 0) add("+$collectedMeds Meds")
            }
            if (parts.isNotEmpty()) lines += "Auto-Collected: ${parts.joinToString(", ")}"
        } else if (readyCount > 0) {
            lines += "$readyCount production rooms are ready to harvest."
        }

        // 2. Survivor XP & Away Auto-Level-Up
        var autoLeveled = 0
        for (i in survivors.indices) {
            val sv = survivors[i]
            if (sv.state == SurvivorState.WORKING) {
                val xpGain = (elapsedSec * 0.45f).coerceAtMost(240f)
                var newXp = sv.xp + xpGain
                var level = sv.level
                var maxHp = sv.maxHp
                var pending = sv.pendingLevelUp
                if (newXp >= sv.xpForNextLevel() && level < 50) {
                    if (state.autoCollectAway) {
                        val reward = 20 + level * 12
                        scrap += reward
                        level++
                        maxHp += 10f
                        newXp = 0f
                        pending = false
                        autoLeveled++
                    } else {
                        newXp = sv.xpForNextLevel()
                        pending = true
                    }
                }
                survivors[i] = sv.copy(
                    level = level,
                    xp = newXp,
                    maxHp = maxHp,
                    hp = if (state.autoCollectAway) (maxHp - sv.radiation) else sv.hp,
                    pendingLevelUp = pending
                )
            }
        }
        if (autoLeveled > 0) lines += "Auto-Claimed $autoLeveled survivor level-up(s)."

        // 3. Wasteland Wanderers & Away Auto-Accept
        var admittedCount = 0
        val activeCount = { survivors.count { it.state != SurvivorState.WAITING_AT_GATE } }
        val maxPop = state.maxPopulation
        // Potentially spawn 1 new wanderer if away >= 3 minutes
        if (elapsedSec >= 180f && survivors.count { it.state == SurvivorState.WAITING_AT_GATE } < 2 && activeCount() < maxPop) {
            survivors += GameCatalog.generateSurvivor(rng, waitingAtGate = true)
        }
        if (state.autoAcceptAway) {
            for (i in survivors.indices) {
                val sv = survivors[i]
                if (sv.state == SurvivorState.WAITING_AT_GATE && activeCount() < maxPop) {
                    // Pick open room matching survivor's highest stat
                    val openRoom = updatedRooms
                        .filter { r ->
                            r.type != RoomType.ELEVATOR &&
                                survivors.count { it.assignedRoomId == r.id } < r.maxWorkers
                        }
                        .maxByOrNull { r ->
                            r.type.primaryStat?.let { sv.effectiveStats().get(it) } ?: 1
                        }
                    if (openRoom != null) {
                        survivors[i] = sv.copy(
                            state = SurvivorState.WORKING,
                            assignedRoomId = openRoom.id,
                            worldX = openRoom.startCol + openRoom.width * 0.5f,
                            targetX = openRoom.startCol + openRoom.width * 0.5f,
                            worldFloor = openRoom.floor.toFloat(),
                            targetFloor = openRoom.floor
                        )
                        admittedCount++
                    }
                }
            }
            if (admittedCount > 0) lines += "Auto-Admitted $admittedCount wanderer(s) into open stations."
        }

        // 4. Offline Expeditions progression (and auto-collect returning expeditions if enabled)
        var autoCollectedExps = 0
        val remainingExpeditions = mutableListOf<WastelandExpedition>()
        for (exp in state.expeditions) {
            if (exp.returning) {
                val rem = (exp.returnSecondsRemaining - elapsedSec).coerceAtLeast(0f)
                if (rem <= 0.5f && state.autoCollectAway) {
                    scrap += exp.foundScrap
                    alloy += exp.foundAlloy
                    techParts += exp.foundTech
                    medGel = (medGel + exp.medGelCount).coerceAtMost(state.maxMedGel)
                    radFlush = (radFlush + exp.radFlushCount).coerceAtMost(state.maxRadFlush)
                    inventory += exp.foundGear
                    val gateId = updatedRooms.firstOrNull { it.type == RoomType.BLAST_GATE }?.id
                    val sIdx = survivors.indexOfFirst { it.id == exp.survivorId }
                    if (sIdx >= 0) {
                        survivors[sIdx] = survivors[sIdx].copy(
                            state = SurvivorState.WORKING,
                            assignedRoomId = gateId,
                            worldX = 0.8f,
                            worldFloor = 0f
                        )
                    }
                    autoCollectedExps++
                } else {
                    remainingExpeditions += exp.copy(returnSecondsRemaining = rem)
                }
            } else {
                val bonusEvents = (elapsedSec / 60f).toInt().coerceAtMost(14)
                remainingExpeditions += exp.copy(
                    elapsedSeconds = exp.elapsedSeconds + elapsedSec,
                    foundScrap = exp.foundScrap + bonusEvents * 24,
                    foundAlloy = exp.foundAlloy + bonusEvents / 2,
                    foundTech = exp.foundTech + bonusEvents / 3
                )
            }
        }
        if (autoCollectedExps > 0) lines += "Auto-Collected $autoCollectedExps returning expedition(s)."
        else if (remainingExpeditions.isNotEmpty()) lines += "${remainingExpeditions.size} expedition(s) progressed in the wasteland."

        val nextState = state.copy(
            power = power,
            water = water,
            food = food,
            oxygen = oxygen,
            scrap = scrap,
            alloy = alloy,
            techParts = techParts,
            medGel = medGel,
            radFlush = radFlush,
            rooms = updatedRooms,
            survivors = survivors,
            inventory = inventory,
            expeditions = remainingExpeditions,
            lastSavedEpochMs = System.currentTimeMillis()
        )
        val report = if (lines.isNotEmpty()) OfflineReport(awayMins, lines) else null
        return LoadedBunker(nextState, report)
    }
}
