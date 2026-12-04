package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.theme.IronColors

private enum class AssignSortMode(val label: String) {
    BEST_FIT("Best Fit"),
    PRIMARY_STAT("Highest Stat"),
    ROOM_MASTERY("Room ★"),
    GLOBAL_LEVEL("Global Lvl")
}

@Composable
fun RoomInspectorSheet(
    room: BunkerRoom,
    state: BunkerState,
    rushRisk: Int,
    onRush: () -> Unit,
    onRepair: () -> Unit,
    onUpgrade: () -> Unit,
    onDemolish: () -> Unit,
    onAssignSurvivor: (String) -> Unit,
    onOpenWasteland: () -> Unit,
    onDismiss: () -> Unit
) {
    var sortMode by remember(room.id) { mutableStateOf(AssignSortMode.BEST_FIT) }
    val workers = state.survivors.filter { it.assignedRoomId == room.id }
    val primaryStat = room.type.primaryStat

    val availableCandidates = remember(state.survivors, room.id, sortMode) {
        val base = state.survivors.filter {
            it.state != SurvivorState.EXPLORING &&
                it.state != SurvivorState.WAITING_AT_GATE &&
                it.assignedRoomId != room.id
        }
        when (sortMode) {
            AssignSortMode.BEST_FIT -> base.sortedByDescending { it.roomFitScore(room.type) }
            AssignSortMode.PRIMARY_STAT -> base.sortedByDescending { sv ->
                primaryStat?.let { sv.effectiveStats().get(it) } ?: sv.level
            }
            AssignSortMode.ROOM_MASTERY -> base.sortedByDescending { it.roomLevelFor(room.type) * 100 + it.level }
            AssignSortMode.GLOBAL_LEVEL -> base.sortedByDescending { it.level * 100 + (primaryStat?.let { s -> it.effectiveStats().get(s) } ?: 0) }
        }
    }

    val isProducer = room.type in setOf(
        RoomType.POWER_TURBINE, RoomType.GEO_REACTOR,
        RoomType.WATER_PURIFIER, RoomType.HYDRO_FARM,
        RoomType.ATMO_SCRUBBER, RoomType.MED_BAY, RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP
    )
    val upgradeCost = room.upgradeCost()
    val canUpgrade = upgradeCost > 0 && state.scrap >= upgradeCost
    val canRush = room.incident == null && room.powered && !room.isClosed && workers.isNotEmpty() && isProducer

    PanelScaffold(
        title = "${room.type.title.uppercase()}  •  LVL ${room.level}  (x${room.width})",
        subtitle = "${room.type.subtitle}  •  Stations: ${room.activeWorkstations}  •  Crew ${workers.size}/${room.maxWorkers}",
        onDismiss = onDismiss
    ) {
        // Operational Status / Scarcity Diagnostics Banner
        if (!room.powered) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(IronColors.DangerContainer)
                    .border(1.dp, IronColors.Danger, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text("OFFLINE — NOT ENOUGH ELECTRICITY", color = IronColors.Danger, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Bunker power demand (${"%.1f".format(state.powerDemandPerSec)} kW/s) exceeds output. Assign stronger/higher-level crew to Turbine Bay, or build/upgrade Power.",
                    color = IronColors.TextPrimary,
                    fontSize = 10.sp
                )
            }
        } else if (room.isClosed) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(IronColors.AccentContainer)
                    .border(1.dp, IronColors.Accent, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("KITCHEN CLOSED — NO RAW FOOD TO COOK", color = IronColors.AccentBright, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Needs ${room.rawFoodPerCycle().toInt()} Raw Food per batch (Stock: ${state.rawFood.toInt()}). Send a survivor outside to Hunt & Gather!",
                    color = IronColors.TextPrimary,
                    fontSize = 10.sp
                )
                ActionButton(
                    label = "DISPATCH HUNTER TO WASTELAND",
                    bg = IronColors.Accent,
                    border = IronColors.Accent,
                    textColor = IronColors.Bg,
                    enabled = true,
                    onClick = onOpenWasteland,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (isProducer) {
            val effColor = when {
                workers.isEmpty() || room.efficiencyPct < 70 -> IronColors.Danger
                room.efficiencyPct < 100 -> IronColors.AccentBright
                else -> IronColors.Success
            }
            val reason = when {
                workers.isEmpty() -> "Unstaffed — Assign crew to start production."
                workers.size < room.maxWorkers && room.efficiencyPct < 95 -> "Understaffed (${workers.size}/${room.maxWorkers}) — Add more crew or higher-skilled workers."
                room.efficiencyPct < 90 -> "Crew under-leveled for Lvl ${room.level} (Rec: ${primaryStat?.label ?: "Stat"} ${room.recommendedStatPerWorker()}+). Train here or swap in specialists."
                else -> "Operating smoothly • Working here trains ${primaryStat?.label ?: "Skill"} & ${room.type.title} Mastery."
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(IronColors.Surface)
                    .border(1.dp, IronColors.Border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (workers.isEmpty()) "IDLE (0% EFFICIENCY)" else "EFFICIENCY: ${room.efficiencyPct}%",
                        color = effColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(reason, color = IronColors.TextMuted, fontSize = 10.sp)
                }
                if (room.type == RoomType.HYDRO_FARM) {
                    Text(
                        text = "Raw: ${state.rawFood.toInt()}/${state.maxRawFood.toInt()}",
                        color = if (state.rawFood < room.rawFoodPerCycle() * 2) IronColors.AccentBright else IronColors.Success,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (room.needsRepair) {
            val repCost = room.repairCost()
            ActionButton(
                label = "INSTANT REPAIR ($repCost SCRAP) — OR CREW REPAIRS FREE",
                bg = IronColors.SuccessContainer,
                border = IronColors.Success,
                textColor = IronColors.Success,
                enabled = state.scrap >= repCost,
                onClick = onRepair,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Primary Room Action Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canRush) {
                ActionButton(
                    label = "RUSH ($rushRisk% RISK)",
                    bg = IronColors.AccentContainer,
                    border = IronColors.Accent,
                    textColor = IronColors.AccentBright,
                    enabled = true,
                    onClick = onRush,
                    modifier = Modifier.weight(1f)
                )
            }
            if (upgradeCost > 0) {
                ActionButton(
                    label = "UPGRADE ($upgradeCost)",
                    bg = if (canUpgrade) IronColors.Accent else IronColors.Raised,
                    border = if (canUpgrade) IronColors.Accent else IronColors.Border,
                    textColor = if (canUpgrade) IronColors.Bg else IronColors.TextSubtle,
                    enabled = canUpgrade,
                    onClick = onUpgrade,
                    modifier = Modifier.weight(1f)
                )
            }
            if (room.type != RoomType.BLAST_GATE) {
                ActionButton(
                    label = "DEMOLISH",
                    bg = IronColors.DangerContainer,
                    border = IronColors.Danger,
                    textColor = IronColors.Danger,
                    enabled = true,
                    onClick = onDemolish,
                    modifier = Modifier.weight(0.75f)
                )
            }
        }

        // Assigned Crew Section
        val waitingCount = workers.count { it.state == SurvivorState.IDLE_WAITING }
        Text(
            text = "ASSIGNED CREW (${workers.size}/${room.maxWorkers} • ${room.activeWorkstations} STATIONS${if (waitingCount > 0) " • $waitingCount WAITING" else ""})",
            color = if (waitingCount > 0) IronColors.AccentBright else IronColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
        )
        if (workers.isEmpty()) {
            Text(
                text = "No survivors assigned. Tap a survivor below to station them here.",
                color = IronColors.TextSubtle,
                fontSize = 11.sp
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                workers.take(4).forEach { sv ->
                    val statVal = primaryStat?.let { sv.effectiveStats().get(it) } ?: sv.level
                    val rLvl = sv.roomLevelFor(room.type)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Text(sv.name.substringBefore(" "), color = IronColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("Lvl ${sv.level} • ★$rLvl • ${primaryStat?.code ?: ""}$statVal", color = IronColors.AccentBright, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }

        // Quick Assign List with Sort Chips (Find Smartest / Most Experienced / Best Fit)
        if (room.type != RoomType.ELEVATOR && availableCandidates.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ASSIGN CREW (SORTED)",
                    color = IronColors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AssignSortMode.entries.forEach { mode ->
                        val active = sortMode == mode
                        val chipLabel = if (mode == AssignSortMode.PRIMARY_STAT && primaryStat != null) {
                            "Top ${primaryStat.label}"
                        } else mode.label
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) IronColors.AccentContainer else IronColors.Surface)
                                .border(1.dp, if (active) IronColors.Accent else IronColors.Border, RoundedCornerShape(6.dp))
                                .clickable { sortMode = mode }
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = chipLabel,
                                color = if (active) IronColors.AccentBright else IronColors.TextMuted,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 170.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(availableCandidates, key = { _, it -> it.id }) { index, sv ->
                    val statVal = primaryStat?.let { sv.effectiveStats().get(it) } ?: 0
                    val rLvl = sv.roomLevelFor(room.type)
                    val currentRoom = state.rooms.firstOrNull { it.id == sv.assignedRoomId }?.type?.title ?: "Idle"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IronColors.Surface)
                            .border(
                                1.dp,
                                if (index == 0) IronColors.Accent else IronColors.Border,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onAssignSurvivor(sv.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(sv.name, color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                if (index == 0) {
                                    Text("BEST", color = IronColors.Gold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Text(
                                "Global Lvl ${sv.level} • Room ★$rLvl • Now: $currentRoom",
                                color = IronColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        if (primaryStat != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(IronColors.AccentContainer)
                                    .border(1.dp, IronColors.Accent, RoundedCornerShape(7.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${primaryStat.code} $statVal",
                                    color = IronColors.AccentBright,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActionButton(
    label: String,
    bg: Color,
    border: Color,
    textColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(9.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}
