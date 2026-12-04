package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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

private sealed class AppointSlot {
    data object Director : AppointSlot()
    data object Deputy : AppointSlot()
    data class DeptChief(val dept: Department) : AppointSlot()
}

@Composable
fun CommandHierarchySheet(
    state: BunkerState,
    onToggleAutoSustain: () -> Unit,
    onAppointDirector: (String) -> Unit,
    onAppointDeputy: (String) -> Unit,
    onAppointChief: (String, Department) -> Unit,
    onDismiss: () -> Unit
) {
    var pickingSlot by remember { mutableStateOf<AppointSlot?>(null) }

    val director = state.director
    val deputy = state.deputy

    PanelScaffold(
        title = "CITADEL COMMAND HIERARCHY",
        subtitle = "Appoint your Director, Deputy & Dept. Chiefs — they run daily operations autonomously.",
        onDismiss = onDismiss
    ) {
        if (pickingSlot != null) {
            val slotTitle = when (val sl = pickingSlot!!) {
                AppointSlot.Director -> "SELECT CITADEL DIRECTOR (BOSS)"
                AppointSlot.Deputy -> "SELECT DEPUTY DIRECTOR (ASSISTANT)"
                is AppointSlot.DeptChief -> "SELECT CHIEF OF ${sl.dept.title.uppercase()}"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(slotTitle, color = IronColors.AccentBright, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                ActionButton("BACK", IronColors.Surface, IronColors.Border, IronColors.TextMuted, true, { pickingSlot = null })
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.activeSurvivors, key = { it.id }) { sv ->
                    val roleTag = when (sv.rank) {
                        CommandRank.DIRECTOR -> "Current Director"
                        CommandRank.DEPUTY -> "Current Deputy"
                        CommandRank.DEPT_CHIEF -> "Chief: ${sv.ledDepartment?.shortTitle ?: ""}"
                        CommandRank.OPERATIVE -> "Operative"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(10.dp))
                            .clickable {
                                when (val sl = pickingSlot!!) {
                                    AppointSlot.Director -> onAppointDirector(sv.id)
                                    AppointSlot.Deputy -> onAppointDeputy(sv.id)
                                    is AppointSlot.DeptChief -> onAppointChief(sv.id, sl.dept)
                                }
                                pickingSlot = null
                            }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${sv.name}  •  LVL ${sv.level}", color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text("$roleTag  •  SAV ${sv.effectiveStats().savvy}  •  RES ${sv.effectiveStats().resolve}  •  LOG ${sv.effectiveStats().logic}", color = IronColors.TextMuted, fontSize = 10.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(IronColors.AccentContainer)
                                .border(1.dp, IronColors.Accent, RoundedCornerShape(7.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("APPOINT", color = IronColors.AccentBright, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Autonomous Standing Orders Switch
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (state.autoSustainEnabled) IronColors.SuccessContainer else IronColors.Surface)
                            .border(1.dp, if (state.autoSustainEnabled) IronColors.Success else IronColors.Border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleAutoSustain)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "AUTONOMOUS OPERATIONS",
                                color = if (state.autoSustainEnabled) IronColors.Success else IronColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Director & Chiefs auto-harvest, auto-admit wanderers, auto-heal, auto-level, and auto-repair.",
                                color = IronColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        Switch(
                            checked = state.autoSustainEnabled,
                            onCheckedChange = { onToggleAutoSustain() },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = IronColors.Bg,
                                checkedTrackColor = IronColors.Success
                            )
                        )
                    }
                }

                // Executive Tier: Director (Boss) + Deputy (Assistant)
                item {
                    Text("EXECUTIVE COMMAND", color = IronColors.Accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LeaderCard(
                            roleTitle = "DIRECTOR (BOSS)",
                            leaderName = director?.name ?: "Unassigned",
                            detail = if (director != null) "Lvl ${director.level} • +12% All Output" else "Tap to appoint",
                            accent = IronColors.Gold,
                            onClick = { pickingSlot = AppointSlot.Director },
                            modifier = Modifier.weight(1f)
                        )
                        LeaderCard(
                            roleTitle = "DEPUTY (ASSISTANT)",
                            leaderName = deputy?.name ?: "Unassigned",
                            detail = if (deputy != null) "Lvl ${deputy.level} • +15% Efficiency" else "Tap to appoint",
                            accent = IronColors.AccentBright,
                            onClick = { pickingSlot = AppointSlot.Deputy },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Department Chiefs
                item {
                    Text("DEPARTMENT CHIEFS (+22% DEPT OUTPUT & AUTO-RUN)", color = IronColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                items(Department.entries) { dept ->
                    val chief = state.chiefFor(dept) ?: (if (director?.ledDepartment == dept) director else null)
                    val roomCount = state.rooms.count { it.type.department == dept }
                    val accent = Color(dept.accentHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, if (chief != null) accent.copy(alpha = 0.65f) else IronColors.Border, RoundedCornerShape(11.dp))
                            .clickable { pickingSlot = AppointSlot.DeptChief(dept) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(dept.title.uppercase(), color = accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = chief?.name ?: "No Chief Appointed",
                                color = if (chief != null) IronColors.TextPrimary else IronColors.Danger,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text("$roomCount module(s) in department", color = IronColors.TextMuted, fontSize = 10.sp)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(IronColors.Raised)
                                .border(1.dp, IronColors.Border, RoundedCornerShape(8.dp))
                                .padding(horizontal = 9.dp, vertical = 5.dp)
                        ) {
                            Text(if (chief != null) "CHANGE" else "APPOINT", color = IronColors.TextPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeaderCard(
    roleTitle: String,
    leaderName: String,
    detail: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(IronColors.Surface)
            .border(1.2.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(roleTitle, color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        Text(leaderName, color = IronColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(detail, color = IronColors.TextMuted, fontSize = 10.sp, maxLines = 1)
    }
}
