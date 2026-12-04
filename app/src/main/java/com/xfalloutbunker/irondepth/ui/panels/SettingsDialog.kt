package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.BunkerState
import com.xfalloutbunker.irondepth.data.OfflineReport
import com.xfalloutbunker.irondepth.ui.theme.IronColors

@Composable
fun SettingsDialog(
    state: BunkerState,
    onToggleSound: () -> Unit,
    onToggleAutoAcceptAway: () -> Unit,
    onToggleAutoCollectAway: () -> Unit,
    onSaveNow: () -> Unit,
    onResetBunker: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }

    PanelScaffold(
        title = "IRONDEPTH COMMAND MENU",
        subtitle = "${state.bunkerCode}  •  Playtime ${(state.totalPlaySeconds / 60f).toInt()}m  •  Incidents Cleared: ${state.incidentsResolved}",
        onDismiss = onDismiss
    ) {
        Text(
            text = "Controls: Hold any survivor briefly & drag them into another room (or left to the Wasteland to explore). Drag background to pan, pinch to zoom, tap glowing badges to harvest.",
            color = IronColors.TextMuted,
            fontSize = 11.sp
        )

        // Away-Only Offline Progress Settings (never runs in background, never auto while playing)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IronColors.Surface)
                .border(1.dp, IronColors.Border, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "WHILE AWAY (OFFLINE ONLY — ZERO BACKGROUND DRAIN)",
                color = IronColors.Accent,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Disabled while actively playing. Applied only from elapsed time when you return to the bunker.",
                color = IronColors.TextSubtle,
                fontSize = 10.sp
            )

            AwayToggleRow(
                title = "Auto-Accept Wanderers While Away",
                subtitle = "Admits gate arrivals into open rooms matching their best stat.",
                checked = state.autoAcceptAway,
                onToggle = onToggleAutoAcceptAway
            )

            AwayToggleRow(
                title = "Auto-Collect & Level-Up While Away",
                subtitle = "Harvests offline production, level-ups, and returning scouts on return.",
                checked = state.autoCollectAway,
                onToggle = onToggleAutoCollectAway
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ActionButton(
                label = if (state.soundEnabled) "SFX: ON" else "SFX: MUTED",
                bg = IronColors.Surface,
                border = IronColors.Border,
                textColor = IronColors.TextPrimary,
                enabled = true,
                onClick = onToggleSound,
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                label = "SAVE BUNKER",
                bg = IronColors.AccentContainer,
                border = IronColors.Accent,
                textColor = IronColors.AccentBright,
                enabled = true,
                onClick = {
                    onSaveNow()
                    onDismiss()
                },
                modifier = Modifier.weight(1f)
            )
        }

        if (!confirmReset) {
            ActionButton(
                label = "START NEW BUNKER",
                bg = IronColors.DangerContainer,
                border = IronColors.Danger,
                textColor = IronColors.Danger,
                enabled = true,
                onClick = { confirmReset = true },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    label = "CONFIRM RESET",
                    bg = IronColors.Danger,
                    border = IronColors.Danger,
                    textColor = IronColors.Bg,
                    enabled = true,
                    onClick = {
                        onResetBunker()
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                ActionButton(
                    label = "CANCEL",
                    bg = IronColors.Surface,
                    border = IronColors.Border,
                    textColor = IronColors.TextPrimary,
                    enabled = true,
                    onClick = { confirmReset = false },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun AwayToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(9.dp))
            .background(IronColors.Raised)
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = IronColors.TextMuted, fontSize = 10.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = IronColors.Bg,
                checkedTrackColor = IronColors.Accent,
                uncheckedThumbColor = IronColors.TextMuted,
                uncheckedTrackColor = IronColors.Bg
            )
        )
    }
}

@Composable
fun OfflineReportDialog(
    report: OfflineReport,
    onDismiss: () -> Unit
) {
    PanelScaffold(
        title = "WELCOME BACK OVERSEER",
        subtitle = "Away for ${report.awayMinutes} minute(s)  •  Calculated on return (no background drain)",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(IronColors.Surface)
                .border(1.dp, IronColors.Accent, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            report.summaryLines.forEach { line ->
                Text("• $line", color = IronColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
        ActionButton(
            label = "RESUME COMMAND",
            bg = IronColors.Accent,
            border = IronColors.Accent,
            textColor = IronColors.Bg,
            enabled = true,
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
