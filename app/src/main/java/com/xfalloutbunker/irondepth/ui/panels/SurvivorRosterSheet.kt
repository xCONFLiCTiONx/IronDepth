package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.renderer.BunkerAssetCache
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun SurvivorRosterSheet(
    state: BunkerState,
    assets: BunkerAssetCache,
    initialExpandedId: String? = null,
    onHeal: (String, Boolean) -> Unit,
    onHealAll: () -> Unit,
    onEquip: (String, String) -> Unit,
    onSendWasteland: (String) -> Unit,
    onAdmit: (String) -> Unit,
    onLevelUp: (String) -> Unit,
    onLevelUpAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var expandedId by remember(initialExpandedId) { mutableStateOf(initialExpandedId) }
    val pendingCount = state.activeSurvivors.count { it.pendingLevelUp && it.level < 50 }
    val injuredCount = state.activeSurvivors.count { it.hp < it.maxHp - 0.5f || it.radiation > 0.5f }

    PanelScaffold(
        title = "CREW MANAGER (${state.activeSurvivors.size}/${state.maxPopulation})",
        subtitle = "Scrap: ${state.scrap}  •  Med-Gel: ${state.medGel}  •  Rad-Flush: ${state.radFlush}",
        onDismiss = onDismiss
    ) {
        // Prominent LEVEL UP ALL & HEAL ALL buttons at top of Crew Manager!
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(
                label = if (pendingCount > 0) "LVL UP ALL ($pendingCount)" else "LVL UP ALL",
                bg = if (pendingCount > 0) IronColors.Gold else IronColors.Accent,
                border = if (pendingCount > 0) IronColors.Gold else IronColors.Accent,
                textColor = IronColors.Bg,
                enabled = state.activeSurvivors.any { it.level < 50 },
                onClick = onLevelUpAll,
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                label = if (injuredCount > 0) "HEAL ALL ($injuredCount)" else "ALL HEALTHY",
                bg = if (injuredCount > 0) IronColors.Success else IronColors.Surface,
                border = if (injuredCount > 0) IronColors.Success else IronColors.Border,
                textColor = if (injuredCount > 0) IronColors.Bg else IronColors.TextMuted,
                enabled = injuredCount > 0,
                onClick = onHealAll,
                modifier = Modifier.weight(1f)
            )
        }

        val orderedSurvivors = remember(state.survivors, initialExpandedId) {
            if (initialExpandedId != null) {
                state.survivors.sortedByDescending { it.id == initialExpandedId }
            } else {
                state.survivors
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(orderedSurvivors, key = { it.id }) { sv ->
                val expanded = expandedId == sv.id
                val eff = sv.effectiveStats()
                val sprite = assets.get(sv.spriteKey())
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Painted Character Portrait Avatar
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(IronColors.Bg)
                                .border(1.dp, Color(sv.rank.colorHex).copy(alpha = 0.7f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (sprite != null) {
                                Image(
                                    bitmap = sprite,
                                    contentDescription = sv.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize().padding(2.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "${sv.name} • LVL ${sv.level}",
                                    color = IronColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                if (sv.rank != CommandRank.OPERATIVE) {
                                    Text(
                                        text = sv.rank.badge,
                                        color = Color(sv.rank.colorHex),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                            val radText = if (sv.radiation > 0.5f) " • RAD ${sv.radiation.toInt()}" else ""
                            Text(
                                text = "$roomTitle • HP ${sv.hp.toInt()}/${sv.maxHp.toInt()}$radText",
                                color = if (sv.hp < sv.maxHp - 1f || sv.radiation > 0.5f) IronColors.AccentBright else IronColors.TextMuted,
                                fontSize = 10.sp,
                                maxLines = 1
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
                        } else if (sv.level < 50) {
                            val isFree = sv.pendingLevelUp
                            val cost = sv.trainCost()
                            val canPay = isFree || state.scrap >= cost
                            ActionButton(
                                label = if (isFree) "LVL UP ▲" else "+LVL ($cost)",
                                bg = if (isFree) IronColors.Gold else if (canPay) IronColors.AccentContainer else IronColors.Raised,
                                border = if (isFree) IronColors.Gold else if (canPay) IronColors.Accent else IronColors.Border,
                                textColor = if (isFree) IronColors.Bg else if (canPay) IronColors.AccentBright else IronColors.TextSubtle,
                                enabled = canPay,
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
                            val needsHeal = sv.hp < sv.maxHp - 0.5f || sv.radiation > 0.5f
                            val medLabel = if (state.medGel > 0) "HEAL (${state.medGel})" else "HEAL (25s)"
                            val radLabel = if (state.radFlush > 0) "CURE RAD (${state.radFlush})" else "CURE (25s)"
                            ActionButton(
                                label = medLabel,
                                bg = if (needsHeal) IronColors.SuccessContainer else IronColors.Raised,
                                border = if (needsHeal) IronColors.Success else IronColors.Border,
                                textColor = if (needsHeal) IronColors.Success else IronColors.TextSubtle,
                                enabled = needsHeal && (state.medGel > 0 || state.scrap >= 25),
                                onClick = { onHeal(sv.id, false) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                label = radLabel,
                                bg = if (sv.radiation > 0.5f) IronColors.WaterContainer else IronColors.Raised,
                                border = if (sv.radiation > 0.5f) IronColors.Water else IronColors.Border,
                                textColor = if (sv.radiation > 0.5f) IronColors.Water else IronColors.TextSubtle,
                                enabled = sv.radiation > 0.5f && (state.radFlush > 0 || state.scrap >= 25),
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
