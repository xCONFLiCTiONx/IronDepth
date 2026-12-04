package com.xfalloutbunker.irondepth.ui.hud

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.RoomType
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun BottomActionDock(
    buildModeRoom: RoomType?,
    bannerMessage: String?,
    missionsBadgeCount: Int,
    expeditionCount: Int,
    onOpenBuild: () -> Unit,
    onCancelBuild: () -> Unit,
    onOpenCommand: () -> Unit,
    onOpenCrew: () -> Unit,
    onOpenWasteland: () -> Unit,
    onOpenWorkshop: () -> Unit,
    onOpenMissions: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (bannerMessage != null) {
            Box(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(IronColors.AccentContainer.copy(alpha = 0.96f))
                    .border(1.dp, IronColors.Accent, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = bannerMessage,
                    color = IronColors.AccentBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (buildModeRoom != null) {
            Row(
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IronColors.Surface.copy(alpha = 0.96f))
                    .border(1.5.dp, IronColors.Accent, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Rounded.Construction, contentDescription = null, tint = IronColors.Accent, modifier = Modifier.size(18.dp))
                Text(
                    text = "Tap a glowing slot to place ${buildModeRoom.title}",
                    color = IronColors.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(IronColors.DangerContainer)
                        .border(1.dp, IronColors.Danger, RoundedCornerShape(8.dp))
                        .clickable(onClick = onCancelBuild)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text("CANCEL", color = IronColors.Danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(IronColors.Drawer.copy(alpha = 0.94f))
                .border(1.dp, IronColors.Border)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockButton(
                icon = Icons.Rounded.Construction,
                label = "Build",
                highlighted = buildModeRoom != null,
                onClick = onOpenBuild,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.Shield,
                label = "Leaders",
                onClick = onOpenCommand,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.Groups,
                label = "Crew",
                onClick = onOpenCrew,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.Explore,
                label = "Waste",
                badge = expeditionCount,
                onClick = onOpenWasteland,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.Build,
                label = "Forge",
                onClick = onOpenWorkshop,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.MilitaryTech,
                label = "Crates",
                badge = missionsBadgeCount,
                onClick = onOpenMissions,
                modifier = Modifier.weight(1f)
            )
            DockButton(
                icon = Icons.Rounded.Settings,
                label = "Menu",
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun DockButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean = false,
    badge: Int = 0,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (highlighted) IronColors.AccentContainer else Color.Transparent
    val tint = if (highlighted) IronColors.AccentBright else IronColors.TextPrimary

    Box(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
            Text(
                text = label,
                color = if (highlighted) IronColors.AccentBright else IronColors.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
        if (badge > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 6.dp)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(IronColors.Accent),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = badge.coerceAtMost(9).toString(),
                    color = IronColors.Bg,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
