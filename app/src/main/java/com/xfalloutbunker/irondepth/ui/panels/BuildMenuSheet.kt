package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.xfalloutbunker.irondepth.data.BuildSuggestion
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.data.GameCatalog
import com.xfalloutbunker.irondepth.data.RoomType
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun BuildMenuSheet(
    state: BunkerState,
    onSelectRoom: (RoomType) -> Unit,
    onUpgradeRoom: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scrap = state.scrap
    val ownedTypes = remember(state.rooms) { state.rooms.map { it.type }.toSet() }
    val suggestion = remember(state.rooms, state.survivors, state.scrap) { state.nextBuildSuggestion() }
    val suggestedRoomType = (suggestion as? BuildSuggestion.BuildNew)?.roomType

    PanelScaffold(
        title = "CONSTRUCT BUNKER MODULE",
        subtitle = "Scrap: $scrap  •  Crew: ${state.activeSurvivors.size} (Max Lvl ${state.highestCrewLevel})  •  Adjacent rooms merge!",
        onDismiss = onDismiss
    ) {
        // Smart "Suggested Next Step" Card
        if (suggestion != null) {
            when (suggestion) {
                is BuildSuggestion.BuildNew -> {
                    val affordable = scrap >= suggestion.roomType.baseCost
                    val canBuildNow = suggestion.unlocked && affordable
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (suggestion.unlocked) IronColors.AccentContainer else IronColors.Surface)
                            .border(
                                1.dp,
                                if (suggestion.unlocked) IronColors.Accent else IronColors.Border,
                                RoundedCornerShape(12.dp)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (suggestion.unlocked) "SUGGESTED NEXT BUILD" else "NEXT UNLOCK MILESTONE",
                                    color = if (suggestion.unlocked) IronColors.AccentBright else IronColors.Gold,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "${suggestion.roomType.title} (${suggestion.roomType.baseCost} Scrap)",
                                    color = IronColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (suggestion.unlocked) {
                                ActionButton(
                                    label = if (canBuildNow) "BUILD" else "NEED SCRAP",
                                    bg = if (canBuildNow) IronColors.Accent else IronColors.Raised,
                                    border = if (canBuildNow) IronColors.Accent else IronColors.Border,
                                    textColor = if (canBuildNow) IronColors.Bg else IronColors.TextSubtle,
                                    enabled = canBuildNow,
                                    onClick = { onSelectRoom(suggestion.roomType) }
                                )
                            } else {
                                Text(
                                    text = "LOCKED",
                                    color = IronColors.Danger,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Text(
                            text = suggestion.reason,
                            color = IronColors.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }
                is BuildSuggestion.UpgradeExisting -> {
                    val cost = suggestion.room.upgradeCost()
                    val canUpgrade = scrap >= cost
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(IronColors.SuccessContainer)
                            .border(1.dp, IronColors.Success, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "SUGGESTED UPGRADE (ALL ROOMS BUILT)",
                                    color = IronColors.Success,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                                Text(
                                    text = "${suggestion.room.type.title} -> LVL ${suggestion.room.level + 1}",
                                    color = IronColors.TextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            ActionButton(
                                label = "UPGRADE ($cost)",
                                bg = if (canUpgrade) IronColors.Success else IronColors.Raised,
                                border = if (canUpgrade) IronColors.Success else IronColors.Border,
                                textColor = if (canUpgrade) IronColors.Bg else IronColors.TextSubtle,
                                enabled = canUpgrade,
                                onClick = {
                                    onUpgradeRoom(suggestion.room.id)
                                    onDismiss()
                                }
                            )
                        }
                        Text(
                            text = suggestion.reason,
                            color = IronColors.TextMuted,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().heightIn(max = 350.dp)
        ) {
            items(GameCatalog.buildableRooms) { roomType ->
                val unlocked = state.isRoomUnlocked(roomType)
                val lockReason = state.roomLockReason(roomType)
                val affordable = scrap >= roomType.baseCost
                val clickable = unlocked && affordable
                val isSuggested = roomType == suggestedRoomType && unlocked
                val isOwned = roomType in ownedTypes

                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (!unlocked) IronColors.Bg else if (affordable) IronColors.Surface else IronColors.Bg)
                        .border(
                            1.dp,
                            when {
                                isSuggested -> IronColors.Accent
                                !unlocked -> IronColors.Border.copy(alpha = 0.35f)
                                affordable -> IronColors.Border
                                else -> IronColors.Border.copy(alpha = 0.45f)
                            },
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = clickable) { onSelectRoom(roomType) }
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = roomType.title,
                            color = if (clickable) IronColors.TextPrimary else IronColors.TextSubtle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        if (!unlocked) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IronColors.DangerContainer)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "LOCKED",
                                    color = IronColors.Danger,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        } else if (roomType.primaryStat != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(IronColors.AccentContainer)
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = roomType.primaryStat.code,
                                    color = IronColors.AccentBright,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                    Text(
                        text = if (!unlocked && lockReason != null) lockReason else roomType.subtitle,
                        color = if (!unlocked) IronColors.Danger.copy(alpha = 0.9f) else IronColors.TextMuted,
                        fontSize = 10.5.sp,
                        maxLines = 2
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${roomType.baseCost} SCRAP",
                            color = if (!unlocked) IronColors.TextSubtle else if (affordable) IronColors.Gold else IronColors.Danger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = when {
                                isSuggested -> "NEXT"
                                isOwned -> "OWNED"
                                roomType.canMerge -> "Merge x3"
                                else -> "Single"
                            },
                            color = if (isSuggested) IronColors.AccentBright else IronColors.TextSubtle,
                            fontSize = 10.sp,
                            fontWeight = if (isSuggested) FontWeight.ExtraBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PanelScaffold(
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(100f)
                .background(IronColors.Bg.copy(alpha = 0.74f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .background(IronColors.Drawer)
                    .border(1.dp, IronColors.Border, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = IronColors.Accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                        if (subtitle != null) {
                            Text(
                                text = subtitle,
                                color = IronColors.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = IronColors.TextMuted)
                    }
                }
                content()
            }
        }
    }
}
