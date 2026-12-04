package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.engine.CrateRewardCard
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun ObjectivesCrateSheet(
    state: BunkerState,
    onClaimObjective: (String) -> Unit,
    onOpenCrate: () -> List<CrateRewardCard>?,
    onDismiss: () -> Unit
) {
    var revealedCards by remember { mutableStateOf<List<CrateRewardCard>?>(null) }

    PanelScaffold(
        title = "MISSIONS & SUPPLY CRATES",
        subtitle = "Complete directives to earn Scrap & free Supply Crates!",
        onDismiss = onDismiss
    ) {
        // Supply Crate Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IronColors.AccentContainer)
                .border(1.5.dp, IronColors.Accent, RoundedCornerShape(12.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SUPPLY CRATES: ${state.supplyCrates}",
                    color = IronColors.AccentBright,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "4 guaranteed rewards: Scrap, Parts, Rare/Epic Gear or Elite Recruits.",
                    color = IronColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            ActionButton(
                label = "OPEN CRATE",
                bg = if (state.supplyCrates > 0) IronColors.Accent else IronColors.Raised,
                border = if (state.supplyCrates > 0) IronColors.Accent else IronColors.Border,
                textColor = if (state.supplyCrates > 0) IronColors.Bg else IronColors.TextSubtle,
                enabled = state.supplyCrates > 0,
                onClick = {
                    val cards = onOpenCrate()
                    if (cards != null) revealedCards = cards
                }
            )
        }

        // Revealed 4-Card Loot Display
        if (revealedCards != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(IronColors.Bg)
                    .border(1.dp, IronColors.Gold, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("CRATE UNLOCKED!", color = IronColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                revealedCards!!.chunked(2).forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { card ->
                            val col = Color(card.rarity.colorHex)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(IronColors.Surface)
                                    .border(1.dp, col, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(card.rarity.label.uppercase(), color = col, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                Text(card.title, color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(card.subtitle, color = IronColors.TextMuted, fontSize = 10.sp)
                            }
                        }
                    }
                }
            }
        }

        // Active Objectives List
        Text("ACTIVE OBJECTIVES", color = IronColors.TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.objectives, key = { it.id }) { obj ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(IronColors.Surface)
                        .border(1.dp, if (obj.completed) IronColors.Success else IronColors.Border, RoundedCornerShape(11.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(obj.title, color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Progress: ${obj.progress}/${obj.target}  •  Reward: +${obj.rewardScrap} Scrap${if (obj.rewardCrate) " + Crate" else ""}",
                            color = IronColors.TextMuted,
                            fontSize = 10.sp
                        )
                    }
                    ActionButton(
                        label = if (obj.completed) "CLAIM" else "${obj.progress}/${obj.target}",
                        bg = if (obj.completed) IronColors.Success else IronColors.Raised,
                        border = if (obj.completed) IronColors.Success else IronColors.Border,
                        textColor = if (obj.completed) IronColors.Bg else IronColors.TextMuted,
                        enabled = obj.completed,
                        onClick = { onClaimObjective(obj.id) }
                    )
                }
            }
        }
    }
}
