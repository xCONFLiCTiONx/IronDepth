package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.theme.IronColors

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
    onDismiss: () -> Unit
) {
    val workers = state.survivors.filter { it.assignedRoomId == room.id }
    val availableCandidates = state.survivors.filter {
        it.state != SurvivorState.EXPLORING &&
            it.state != SurvivorState.WAITING_AT_GATE &&
            it.assignedRoomId != room.id
    }.sortedByDescending { sv ->
        room.type.primaryStat?.let { sv.effectiveStats().get(it) } ?: sv.level
    }

    val upgradeCost = room.upgradeCost()
    val canUpgrade = upgradeCost > 0 && state.scrap >= upgradeCost
    val canRush = room.incident == null && workers.isNotEmpty() && room.type in setOf(
        RoomType.POWER_TURBINE, RoomType.GEO_REACTOR,
        RoomType.WATER_PURIFIER, RoomType.HYDRO_FARM,
        RoomType.ATMO_SCRUBBER, RoomType.MED_BAY, RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP
    )

    PanelScaffold(
        title = "${room.type.title.uppercase()}  •  LVL ${room.level}  (x${room.width})",
        subtitle = "${room.type.subtitle}  •  Integrity ${room.integrity.toInt()}%  •  Crew ${workers.size}/${room.maxWorkers}",
        onDismiss = onDismiss
    ) {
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
        Text(
            text = "ASSIGNED CREW (${workers.size}/${room.maxWorkers})",
            color = IronColors.TextMuted,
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
                    val statVal = room.type.primaryStat?.let { sv.effectiveStats().get(it) } ?: sv.level
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Text(sv.name.substringBefore(" "), color = IronColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text("Lvl ${sv.level} • ${room.type.primaryStat?.code ?: "★"}$statVal", color = IronColors.AccentBright, fontSize = 10.sp)
                    }
                }
            }
        }

        // Quick Assign List
        if (room.type != RoomType.ELEVATOR && availableCandidates.isNotEmpty()) {
            Text(
                text = "TAP TO ASSIGN SURVIVOR",
                color = IronColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(availableCandidates, key = { it.id }) { sv ->
                    val statType = room.type.primaryStat
                    val statVal = statType?.let { sv.effectiveStats().get(it) } ?: 0
                    val currentRoom = state.rooms.firstOrNull { it.id == sv.assignedRoomId }?.type?.title ?: "Idle"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(10.dp))
                            .clickable { onAssignSurvivor(sv.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(sv.name, color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("Lvl ${sv.level} • Currently: $currentRoom", color = IronColors.TextMuted, fontSize = 10.sp)
                        }
                        if (statType != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(IronColors.AccentContainer)
                                    .border(1.dp, IronColors.Accent, RoundedCornerShape(7.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = "${statType.code} $statVal",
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
