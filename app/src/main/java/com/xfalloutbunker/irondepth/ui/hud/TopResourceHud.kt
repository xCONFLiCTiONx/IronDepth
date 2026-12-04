package com.xfalloutbunker.irondepth.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun TopResourceHud(
    state: BunkerState,
    onTapCrew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val isCompactPortrait = screenWidthDp < 520
    val activeIncidents = state.rooms.filter { it.incident != null }
    val respondersCount = state.survivors.count { it.emergencyRoomId != null }
    val offlineRoomsCount = state.rooms.count { !it.powered }
    val closedKitchensCount = state.rooms.count { it.type == com.xfalloutbunker.irondepth.data.RoomType.HYDRO_FARM && it.isClosed }
    val cryoCount = state.cryosleepSurvivors.size

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(IronColors.Drawer.copy(alpha = 0.94f))
            .border(1.dp, if (activeIncidents.isNotEmpty()) IronColors.Danger else IronColors.Border)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (activeIncidents.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(IronColors.DangerContainer)
                    .border(1.dp, IronColors.Danger, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ALERT: ${activeIncidents.first().incident!!.type.title} (${activeIncidents.size} room${if (activeIncidents.size > 1) "s" else ""})",
                    color = IronColors.Danger,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "$respondersCount Crew Responding",
                    color = IronColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (cryoCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(IronColors.WaterContainer)
                    .border(1.dp, IronColors.Water, RoundedCornerShape(8.dp))
                    .clickable(onClick = onTapCrew)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CRYOSLEEP: $cryoCount crew in emergency stasis — Tap to Revive",
                    color = IronColors.Water,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        } else if (offlineRoomsCount > 0 || closedKitchensCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (offlineRoomsCount > 0) IronColors.DangerContainer else IronColors.AccentContainer)
                    .border(1.dp, if (offlineRoomsCount > 0) IronColors.Danger else IronColors.Accent, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val msg = when {
                    offlineRoomsCount > 0 && closedKitchensCount > 0 -> "LOW POWER ($offlineRoomsCount offline) • KITCHEN CLOSED (No Raw Food)"
                    offlineRoomsCount > 0 -> "POWER SHORTAGE: $offlineRoomsCount room${if (offlineRoomsCount > 1) "s" else ""} shut down"
                    else -> "KITCHEN CLOSED: Out of Raw Food — Send a Hunter!"
                }
                Text(
                    text = msg,
                    color = if (offlineRoomsCount > 0) IronColors.Danger else IronColors.AccentBright,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
        if (isCompactPortrait) {
            // Row 1 (384dp portrait optimized): Population, Morale, Scrap, Alloy/Tech, Meds
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactPill(
                        icon = Icons.Rounded.Groups,
                        text = "${state.activeSurvivors.size}/${state.maxPopulation}",
                        tint = IronColors.AccentBright,
                        onClick = onTapCrew
                    )
                    CompactPill(
                        icon = Icons.Rounded.SentimentSatisfied,
                        text = "${state.averageMorale}%",
                        tint = if (state.averageMorale >= 70) IronColors.Success else IronColors.AccentBright
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CompactPill(
                        icon = Icons.Rounded.Restaurant,
                        text = "Raw ${state.rawFood.toInt()}",
                        tint = if (state.rawFood < 10f) IronColors.Danger else IronColors.Success
                    )
                    CompactPill(
                        icon = Icons.Rounded.Hexagon,
                        text = "${state.scrap}",
                        tint = IronColors.Gold
                    )
                    CompactPill(
                        icon = Icons.Rounded.Memory,
                        text = "${state.alloy}/${state.techParts}",
                        tint = IronColors.TextMuted
                    )
                }
            }
            // Row 2: 4 Core Survival Resource Bars (Power, Water, Food, Air)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResourceMeterBar(
                    icon = Icons.Rounded.Bolt,
                    value = state.power,
                    max = state.maxPower,
                    thresholdFrac = 0.16f,
                    color = IronColors.AccentBright,
                    modifier = Modifier.weight(1f)
                )
                ResourceMeterBar(
                    icon = Icons.Rounded.WaterDrop,
                    value = state.water,
                    max = state.maxWater,
                    thresholdFrac = 0.16f,
                    color = IronColors.Water,
                    modifier = Modifier.weight(1f)
                )
                ResourceMeterBar(
                    icon = Icons.Rounded.Eco,
                    value = state.food,
                    max = state.maxFood,
                    thresholdFrac = 0.16f,
                    color = IronColors.Success,
                    modifier = Modifier.weight(1f)
                )
                ResourceMeterBar(
                    icon = Icons.Rounded.Air,
                    value = state.oxygen,
                    max = state.maxOxygen,
                    thresholdFrac = 0.18f,
                    color = IronColors.Oxygen,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            // Landscape 832x384 ultra-slim single row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactPill(
                    icon = Icons.Rounded.Groups,
                    text = "${state.activeSurvivors.size}/${state.maxPopulation}",
                    tint = IronColors.AccentBright,
                    onClick = onTapCrew
                )
                CompactPill(
                    icon = Icons.Rounded.SentimentSatisfied,
                    text = "${state.averageMorale}%",
                    tint = if (state.averageMorale >= 70) IronColors.Success else IronColors.AccentBright
                )
                ResourceMeterBar(Icons.Rounded.Bolt, state.power, state.maxPower, 0.16f, IronColors.AccentBright, Modifier.weight(1f))
                ResourceMeterBar(Icons.Rounded.WaterDrop, state.water, state.maxWater, 0.16f, IronColors.Water, Modifier.weight(1f))
                ResourceMeterBar(Icons.Rounded.Eco, state.food, state.maxFood, 0.16f, IronColors.Success, Modifier.weight(1f))
                ResourceMeterBar(Icons.Rounded.Air, state.oxygen, state.maxOxygen, 0.18f, IronColors.Oxygen, Modifier.weight(1f))
                CompactPill(
                    icon = Icons.Rounded.Restaurant,
                    text = "Raw ${state.rawFood.toInt()}",
                    tint = if (state.rawFood < 10f) IronColors.Danger else IronColors.Success
                )
                CompactPill(Icons.Rounded.Hexagon, "${state.scrap}", IronColors.Gold)
                CompactPill(Icons.Rounded.Memory, "${state.alloy}/${state.techParts}", IronColors.TextMuted)
            }
        }
    }
}

@Composable
private fun CompactPill(
    icon: ImageVector,
    text: String,
    tint: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(IronColors.Surface)
            .border(1.dp, IronColors.Border, RoundedCornerShape(8.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
        Text(
            text = text,
            color = IronColors.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ResourceMeterBar(
    icon: ImageVector,
    value: Float,
    max: Float,
    thresholdFrac: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val frac = (value / max.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val low = frac < thresholdFrac
    val barColor = if (low) IronColors.Danger else color

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(IronColors.Surface)
            .border(1.dp, if (low) IronColors.Danger else IronColors.Border, RoundedCornerShape(7.dp))
            .padding(horizontal = 5.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = barColor, modifier = Modifier.size(13.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(IronColors.Bg)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(frac)
                    .background(barColor)
            )
            // Demand threshold tick mark
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(thresholdFrac)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .width(1.5.dp)
                        .fillMaxHeight()
                        .background(Color.White.copy(alpha = 0.7f))
                )
            }
        }
    }
}
