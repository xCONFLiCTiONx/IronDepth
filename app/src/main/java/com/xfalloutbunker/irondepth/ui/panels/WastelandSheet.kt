package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.data.SurvivorState
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun WastelandSheet(
    state: BunkerState,
    onRecall: (String) -> Unit,
    onCollect: (String) -> Unit,
    onDispatchSurvivor: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val idleOrReady = state.survivors.filter {
        it.state != SurvivorState.EXPLORING && it.state != SurvivorState.WAITING_AT_GATE
    }

    PanelScaffold(
        title = "WASTELAND EXPEDITIONS (${state.expeditions.size} ACTIVE)",
        subtitle = "Weather: ${state.weather.label}  •  Scavenge Scrap, Alloy, Tech & Gear",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.expeditions.isEmpty()) {
                item {
                    Text(
                        text = "No scouts currently in the canyon. Dispatch a survivor below to gather rare weapons, outfits, Alloy, and Tech-Parts!",
                        color = IronColors.TextMuted,
                        fontSize = 12.sp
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
                        Column {
                            Text(sv?.name ?: "Scout", color = IronColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            val status = when {
                                readyToCollect -> "Arrived at Blast Gate!"
                                exp.returning -> "Returning (${exp.returnSecondsRemaining.toInt()}s)"
                                else -> "Exploring (${(exp.elapsedSeconds / 60f).toInt()}m ${(exp.elapsedSeconds % 60f).toInt()}s)"
                            }
                            Text(status, color = if (readyToCollect) IronColors.Success else IronColors.AccentBright, fontSize = 11.sp)
                        }
                        if (readyToCollect) {
                            ActionButton("COLLECT LOOT", IronColors.Success, IronColors.Success, IronColors.Bg, true, { onCollect(exp.id) })
                        } else if (!exp.returning) {
                            ActionButton("RECALL", IronColors.AccentContainer, IronColors.Accent, IronColors.AccentBright, true, { onRecall(exp.id) })
                        }
                    }

                    Text(
                        text = "Loot: +${exp.foundScrap} Scrap  •  +${exp.foundAlloy} Alloy  •  +${exp.foundTech} Tech  •  ${exp.foundGear.size} Gear",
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
                    Text(
                        text = "DISPATCH A SCOUT",
                        color = IronColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                items(idleOrReady.take(5), key = { "disp_${it.id}" }) { sv ->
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
                        Column {
                            Text("${sv.name} (Lvl ${sv.level})", color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("VIT ${sv.effectiveStats().vitality} • SAV ${sv.effectiveStats().savvy} • DMG ${sv.averageDamage().toInt()}", color = IronColors.TextMuted, fontSize = 10.sp)
                        }
                        ActionButton(
                            label = "SEND OUT",
                            bg = IronColors.Accent,
                            border = IronColors.Accent,
                            textColor = IronColors.Bg,
                            enabled = true,
                            onClick = { onDispatchSurvivor(sv.id) }
                        )
                    }
                }
            }
        }
    }
}
