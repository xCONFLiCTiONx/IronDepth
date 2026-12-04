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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun SurvivorRosterSheet(
    state: BunkerState,
    onHeal: (String, Boolean) -> Unit,
    onEquip: (String, String) -> Unit,
    onSendWasteland: (String) -> Unit,
    onAdmit: (String) -> Unit,
    onLevelUp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var expandedId by remember { mutableStateOf<String?>(null) }

    PanelScaffold(
        title = "CREW ROSTER (${state.activeSurvivors.size}/${state.maxPopulation})",
        subtitle = "Med-Gel: ${state.medGel}  •  Rad-Flush: ${state.radFlush}  •  V.A.L.O.R.S Stats",
        onDismiss = onDismiss
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.survivors, key = { it.id }) { sv ->
                val expanded = expandedId == sv.id
                val eff = sv.effectiveStats()
                val roomTitle = when (sv.state) {
                    SurvivorState.WAITING_AT_GATE -> "Waiting at Blast Gate"
                    SurvivorState.EXPLORING -> "Wasteland Expedition"
                    else -> state.rooms.firstOrNull { it.id == sv.assignedRoomId }?.type?.title ?: "Idle"
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(IronColors.Surface)
                        .border(
                            1.dp,
                            if (expanded) IronColors.Accent else IronColors.Border,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { expandedId = if (expanded) null else sv.id }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${sv.name}  •  LVL ${sv.level}",
                                color = IronColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$roomTitle  •  Morale ${sv.morale.toInt()}%  •  DMG ${sv.averageDamage().toInt()}",
                                color = IronColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                        if (sv.state == SurvivorState.WAITING_AT_GATE) {
                            ActionButton(
                                label = "ADMIT",
                                bg = IronColors.Accent,
                                border = IronColors.Accent,
                                textColor = IronColors.Bg,
                                enabled = true,
                                onClick = { onAdmit(sv.id) }
                            )
                        } else if (sv.pendingLevelUp) {
                            ActionButton(
                                label = "LVL UP ▲",
                                bg = IronColors.Gold,
                                border = IronColors.Gold,
                                textColor = IronColors.Bg,
                                enabled = true,
                                onClick = { onLevelUp(sv.id) }
                            )
                        }
                    }

                    // HP + Radiation bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(IronColors.Bg)
                    ) {
                        val hpFrac = (sv.hp / sv.maxHp).coerceIn(0f, 1f)
                        val radFrac = (sv.radiation / sv.maxHp).coerceIn(0f, 1f)
                        Box(Modifier.fillMaxHeight().fillMaxWidth(hpFrac).background(IronColors.Success))
                        if (radFrac > 0.01f) {
                            Box(
                                Modifier
                                    .align(Alignment.CenterEnd)
                                    .fillMaxHeight()
                                    .fillMaxWidth(radFrac)
                                    .background(IronColors.Danger)
                            )
                        }
                    }

                    // V.A.L.O.R.S compact stat strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatType.entries.forEach { st ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IronColors.Raised)
                                    .padding(vertical = 3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${st.code}:${eff.get(st)}",
                                    color = if (eff.get(st) >= 5) IronColors.AccentBright else IronColors.TextMuted,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Expanded Actions: Heal, Rad-Flush, Send to Wasteland, Equip Gear
                    if (expanded && sv.state != SurvivorState.WAITING_AT_GATE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ActionButton(
                                label = "MED-GEL (${state.medGel})",
                                bg = IronColors.SuccessContainer,
                                border = IronColors.Success,
                                textColor = IronColors.Success,
                                enabled = state.medGel > 0 && sv.hp < sv.effectiveMaxHp() - 0.5f,
                                onClick = { onHeal(sv.id, false) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                label = "RAD-FLUSH (${state.radFlush})",
                                bg = IronColors.WaterContainer,
                                border = IronColors.Water,
                                textColor = IronColors.Water,
                                enabled = state.radFlush > 0 && sv.radiation > 0.5f,
                                onClick = { onHeal(sv.id, true) },
                                modifier = Modifier.weight(1f)
                            )
                            if (sv.state != SurvivorState.EXPLORING) {
                                ActionButton(
                                    label = "EXPLORE",
                                    bg = IronColors.AccentContainer,
                                    border = IronColors.Accent,
                                    textColor = IronColors.AccentBright,
                                    enabled = true,
                                    onClick = { onSendWasteland(sv.id) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text(
                            text = "Weapon: ${sv.weapon?.name ?: "Fists"}  •  Outfit: ${sv.outfit?.name ?: "Standard Suit"}",
                            color = IronColors.TextMuted,
                            fontSize = 11.sp
                        )

                        if (state.inventory.isNotEmpty()) {
                            Text("TAP TO EQUIP FROM STORAGE:", color = IronColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                state.inventory.take(6).forEach { gear ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(IronColors.Raised)
                                            .clickable { onEquip(sv.id, gear.id) }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = gear.name,
                                            color = Color(gear.rarity.colorHex),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (gear.kind == GearKind.WEAPON) "${gear.minDamage}-${gear.maxDamage} DMG"
                                            else gear.statBonuses.entries.joinToString(" ") { "+${it.value}${it.key.code}" },
                                            color = IronColors.TextPrimary,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
