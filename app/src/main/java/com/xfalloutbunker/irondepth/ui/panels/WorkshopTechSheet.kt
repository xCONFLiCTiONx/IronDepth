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
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun WorkshopTechSheet(
    state: BunkerState,
    onCraft: (CraftRecipe) -> Unit,
    onUnlockTech: (TechNode) -> Unit,
    onDismiss: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) } // 0 = Forge Craft, 1 = Tech Directives

    PanelScaffold(
        title = "FORGE & BUNKER DIRECTIVES",
        subtitle = "Scrap: ${state.scrap}  •  Alloy: ${state.alloy}  •  Tech-Parts: ${state.techParts}",
        onDismiss = onDismiss
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                label = "FORGE CRAFTING",
                bg = if (tab == 0) IronColors.Accent else IronColors.Surface,
                border = if (tab == 0) IronColors.Accent else IronColors.Border,
                textColor = if (tab == 0) IronColors.Bg else IronColors.TextMuted,
                enabled = true,
                onClick = { tab = 0 },
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                label = "TECH TREE (${state.unlockedTechIds.size}/${GameCatalog.techNodes.size})",
                bg = if (tab == 1) IronColors.Accent else IronColors.Surface,
                border = if (tab == 1) IronColors.Accent else IronColors.Border,
                textColor = if (tab == 1) IronColors.Bg else IronColors.TextMuted,
                enabled = true,
                onClick = { tab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().heightIn(max = 390.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (tab == 0) {
                items(GameCatalog.craftRecipes, key = { it.id }) { recipe ->
                    val canAfford = state.scrap >= recipe.costScrap &&
                        state.alloy >= recipe.costAlloy &&
                        state.techParts >= recipe.costTech
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(IronColors.Surface)
                            .border(1.dp, IronColors.Border, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(recipe.name, color = Color(recipe.rarity.colorHex), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            val statsText = if (recipe.kind == GearKind.WEAPON) {
                                "Weapon • ${recipe.minDamage}-${recipe.maxDamage} DMG"
                            } else {
                                "Outfit • " + recipe.statBonuses.entries.joinToString(" ") { "+${it.value}${it.key.code}" }
                            }
                            Text(statsText, color = IronColors.TextPrimary, fontSize = 11.sp)
                            Text(
                                "${recipe.costScrap} Scrap • ${recipe.costAlloy} Alloy • ${recipe.costTech} Tech",
                                color = IronColors.TextMuted,
                                fontSize = 10.sp
                            )
                        }
                        ActionButton(
                            label = "CRAFT",
                            bg = if (canAfford) IronColors.Accent else IronColors.Raised,
                            border = if (canAfford) IronColors.Accent else IronColors.Border,
                            textColor = if (canAfford) IronColors.Bg else IronColors.TextSubtle,
                            enabled = canAfford,
                            onClick = { onCraft(recipe) }
                        )
                    }
                }
            } else {
                items(GameCatalog.techNodes, key = { it.id }) { node ->
                    val unlocked = node.id in state.unlockedTechIds
                    val canAfford = !unlocked &&
                        state.scrap >= node.costScrap &&
                        state.techParts >= node.costTech &&
                        state.alloy >= node.costAlloy

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (unlocked) IronColors.SuccessContainer else IronColors.Surface)
                            .border(1.dp, if (unlocked) IronColors.Success else IronColors.Border, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(node.title, color = if (unlocked) IronColors.Success else IronColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text(node.description, color = IronColors.TextMuted, fontSize = 11.sp)
                            if (!unlocked) {
                                Text(
                                    "${node.costScrap} Scrap • ${node.costAlloy} Alloy • ${node.costTech} Tech",
                                    color = IronColors.AccentBright,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        ActionButton(
                            label = if (unlocked) "ACTIVE" else "UNLOCK",
                            bg = when {
                                unlocked -> IronColors.SuccessContainer
                                canAfford -> IronColors.Accent
                                else -> IronColors.Raised
                            },
                            border = if (unlocked) IronColors.Success else if (canAfford) IronColors.Accent else IronColors.Border,
                            textColor = if (unlocked) IronColors.Success else if (canAfford) IronColors.Bg else IronColors.TextSubtle,
                            enabled = canAfford,
                            onClick = { onUnlockTech(node) }
                        )
                    }
                }
            }
        }
    }
}
