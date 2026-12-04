package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.data.ExpeditionMission
import com.xfalloutbunker.irondepth.data.SurvivorState
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun WastelandSheet(
    state: BunkerState,
    onRecall: (String) -> Unit,
    onCollect: (String) -> Unit,
    onDispatchSurvivor: (String, ExpeditionMission) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMission by remember { mutableStateOf(ExpeditionMission.HUNT_GATHER) }

    val idleOrReady = remember(state.survivors, selectedMission) {
        val base = state.survivors.filter {
            it.state != SurvivorState.EXPLORING && it.state != SurvivorState.WAITING_AT_GATE
        }
        if (selectedMission == ExpeditionMission.HUNT_GATHER) {
            base.sortedByDescending {
                val e = it.effectiveStats()
                e.agility + e.optics + e.vitality
            }
        } else {
            base.sortedByDescending {
                val e = it.effectiveStats()
                e.savvy * 2 + e.resolve
            }
        }
    }

    PanelScaffold(
        title = "WASTELAND EXPEDITIONS (${state.expeditions.size} ACTIVE)",
        subtitle = "Raw Food: ${state.rawFood.toInt()}/${state.maxRawFood.toInt()}  •  Weather: ${state.weather.label}",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.expeditions.isEmpty()) {
                item {
                    Text(
                        text = "No scouts outside. Send someone to Hunt & Gather raw food for the Kitchen, or Scavenge for Scrap, Alloy, Tech & Gear!",
                        color = IronColors.TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            items(state.expeditions, key = { it.id }) { exp ->
                val sv = state.survivors.firstOrNull { it.id == exp.survivorId }
                val readyToCollect = exp.returning && exp.returnSecondsRemaining <= 0.5f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(IronColors.Surface)
                        .border(1.dp, if (readyToCollect) IronColors.Success else IronColors.Border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(sv?.name ?: "Scout", color = IronColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = exp.mission.title.uppercase(),
                                    color = if (exp.mission == ExpeditionMission.HUNT_GATHER) IronColors.Success else IronColors.AccentBright,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            val status = when {
                                readyToCollect -> "Arrived at Blast Gate!"
                                exp.returning -> "Returning (${exp.returnSecondsRemaining.toInt()}s)"
                                else -> "Out (${(exp.elapsedSeconds / 60f).toInt()}m ${(exp.elapsedSeconds % 60f).toInt()}s)"
                            }
                            Text(status, color = if (readyToCollect) IronColors.Success else IronColors.AccentBright, fontSize = 11.sp)
                        }
                        if (readyToCollect) {
                            ActionButton("COLLECT", IronColors.Success, IronColors.Success, IronColors.Bg, true, { onCollect(exp.id) })
                        } else if (!exp.returning) {
                            ActionButton("RECALL", IronColors.AccentContainer, IronColors.Accent, IronColors.AccentBright, true, { onRecall(exp.id) })
                        }
                    }

                    val lootLine = buildList {
                        if (exp.foundRawFood > 0) add("+${exp.foundRawFood} Raw Food")
                        if (exp.foundWater > 0) add("+${exp.foundWater} Water")
                        if (exp.foundScrap > 0) add("+${exp.foundScrap} Scrap")
                        if (exp.foundAlloy > 0) add("+${exp.foundAlloy} Alloy")
                        if (exp.foundTech > 0) add("+${exp.foundTech} Tech")
                        if (exp.foundGear.isNotEmpty()) add("${exp.foundGear.size} Gear")
                    }.joinToString("  •  ").ifEmpty { "Searching..." }

                    Text(
                        text = "Haul: $lootLine",
                        color = IronColors.Gold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(IronColors.Bg)
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        exp.logs.takeLast(4).forEach { log ->
                            Text(
                                text = "[${log.elapsedMinutes}m] ${log.text}",
                                color = if (log.isLoot) IronColors.AccentBright else IronColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            if (idleOrReady.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "SELECT MISSION & DISPATCH SURVIVOR",
                            color = IronColors.TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExpeditionMission.entries.forEach { mission ->
                                val active = selectedMission == mission
                                val accentColor = if (mission == ExpeditionMission.HUNT_GATHER) IronColors.Success else IronColors.Accent
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) accentColor.copy(alpha = 0.18f) else IronColors.Surface)
                                        .border(1.dp, if (active) accentColor else IronColors.Border, RoundedCornerShape(10.dp))
                                        .clickable { selectedMission = mission }
                                        .padding(8.dp)
                                ) {
                                    Text(
                                        text = mission.title.uppercase(),
                                        color = if (active) accentColor else IronColors.TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = mission.subtitle,
                                        color = IronColors.TextMuted,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
                items(idleOrReady, key = { "disp_${it.id}" }) { sv ->
                    val eff = sv.effectiveStats()
                    val statLine = if (selectedMission == ExpeditionMission.HUNT_GATHER) {
                        "AGI ${eff.agility} • OPT ${eff.optics} • VIT ${eff.vitality}"
                    } else {
                        "SAV ${eff.savvy} • RES ${eff.resolve} • DMG ${sv.averageDamage().toInt()}"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sv.name} (Lvl ${sv.level})", color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(statLine, color = IronColors.TextMuted, fontSize = 10.sp)
                        }
                        ActionButton(
                            label = if (selectedMission == ExpeditionMission.HUNT_GATHER) "SEND HUNT" else "SCAVENGE",
                            bg = if (selectedMission == ExpeditionMission.HUNT_GATHER) IronColors.Success else IronColors.Accent,
                            border = if (selectedMission == ExpeditionMission.HUNT_GATHER) IronColors.Success else IronColors.Accent,
                            textColor = IronColors.Bg,
                            enabled = true,
                            onClick = { onDispatchSurvivor(sv.id, selectedMission) }
                        )
                    }
                }
            }
        }
    }
}
