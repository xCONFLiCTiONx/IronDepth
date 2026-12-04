package com.xfalloutbunker.irondepth.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xfalloutbunker.irondepth.data.*
import com.xfalloutbunker.irondepth.ui.theme.IronColors
import kotlinx.coroutines.launch

@Composable
fun SettingsDialog(
    state: BunkerState,
    cloudSync: CloudSyncManager,
    onToggleSound: () -> Unit,
    onToggleAutoSustain: () -> Unit,
    onToggleAutoAcceptAway: () -> Unit,
    onToggleAutoCollectAway: () -> Unit,
    onApplyCloudState: (BunkerState) -> Unit,
    onSaveNow: () -> Unit,
    onResetBunker: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmReset by remember { mutableStateOf(false) }
    val initialCfg = remember { cloudSync.loadConfig() }
    var serverUrl by remember { mutableStateOf(initialCfg.serverUrl) }
    var profileId by remember { mutableStateOf(initialCfg.profileId) }
    var autoSyncEnabled by remember { mutableStateOf(initialCfg.autoSyncOnPause) }
    fun persistSyncConfig(
        url: String = serverUrl,
        profile: String = profileId,
        autoSync: Boolean = autoSyncEnabled
    ) {
        cloudSync.saveConfig(initialCfg.copy(serverUrl = url, profileId = profile, autoSyncOnPause = autoSync))
    }
    var syncStatus by remember { mutableStateOf<String?>(null) }
    var syncError by remember { mutableStateOf(false) }
    var showForceUpload by remember { mutableStateOf(false) }
    var syncing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    PanelScaffold(
        title = "IRONDEPTH COMMAND MENU",
        subtitle = "${state.bunkerCode}  •  Playtime ${(state.totalPlaySeconds / 60f).toInt()}m  •  Incidents Cleared: ${state.incidentsResolved}",
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 440.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // xServer Save Sync Section (user-configurable endpoint — no hardcoded personal URLs)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(IronColors.Surface)
                    .border(1.dp, IronColors.Border, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "XSERVER CLOUD SAVE SYNC",
                    color = IronColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                val lastSyncAgo = if (initialCfg.lastSyncedAtMs > 0L) {
                    val secs = ((System.currentTimeMillis() - initialCfg.lastSyncedAtMs) / 1000L).coerceAtLeast(0L)
                    if (secs < 60) "${secs}s ago" else "${secs / 60}m ago"
                } else "not yet"
                AwayToggleRow(
                    title = "Auto-Sync Cloud Save",
                    subtitle = "Syncs on launch, every 45s & on exit • Rev #${initialCfg.lastRevision} ($lastSyncAgo)",
                    checked = autoSyncEnabled,
                    onToggle = {
                        autoSyncEnabled = !autoSyncEnabled
                        persistSyncConfig(autoSync = autoSyncEnabled)
                    }
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = {
                        serverUrl = it
                        persistSyncConfig(url = it)
                    },
                    label = { Text("Sync Server URL", fontSize = 11.sp) },
                    placeholder = { Text("https://irondepth.xserver.local", fontSize = 11.sp, color = IronColors.TextSubtle) },
                    singleLine = true,
                    textStyle = TextStyle(color = IronColors.TextPrimary, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IronColors.Accent,
                        unfocusedBorderColor = IronColors.Border,
                        focusedLabelColor = IronColors.Accent,
                        unfocusedLabelColor = IronColors.TextMuted,
                        focusedContainerColor = IronColors.Bg,
                        unfocusedContainerColor = IronColors.Bg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = profileId,
                    onValueChange = {
                        profileId = it
                        persistSyncConfig(profile = it)
                    },
                    label = { Text("Profile ID", fontSize = 11.sp) },
                    singleLine = true,
                    textStyle = TextStyle(color = IronColors.TextPrimary, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = IronColors.Accent,
                        unfocusedBorderColor = IronColors.Border,
                        focusedLabelColor = IronColors.Accent,
                        unfocusedLabelColor = IronColors.TextMuted,
                        focusedContainerColor = IronColors.Bg,
                        unfocusedContainerColor = IronColors.Bg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ActionButton(
                        label = "TEST",
                        bg = IronColors.Raised,
                        border = IronColors.Border,
                        textColor = IronColors.TextPrimary,
                        enabled = !syncing,
                        onClick = {
                            persistSyncConfig()
                            syncing = true
                            showForceUpload = false
                            scope.launch {
                                when (val res = cloudSync.testConnection()) {
                                    is SyncResult.Success -> { syncStatus = res.message; syncError = false }
                                    is SyncResult.Error -> { syncStatus = res.message; syncError = true }
                                }
                                syncing = false
                            }
                        },
                        modifier = Modifier.weight(0.75f)
                    )
                    ActionButton(
                        label = if (syncing) "..." else "UPLOAD",
                        bg = IronColors.Accent,
                        border = IronColors.Accent,
                        textColor = IronColors.Bg,
                        enabled = !syncing,
                        onClick = {
                            persistSyncConfig()
                            onSaveNow()
                            syncing = true
                            showForceUpload = false
                            scope.launch {
                                when (val res = cloudSync.uploadSave(state, force = false)) {
                                    is SyncResult.Success -> { syncStatus = res.message; syncError = false }
                                    is SyncResult.Error -> {
                                        syncStatus = res.message
                                        syncError = true
                                        showForceUpload = res.isConflict
                                    }
                                }
                                syncing = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        label = if (syncing) "..." else "DOWNLOAD",
                        bg = IronColors.WaterContainer,
                        border = IronColors.Water,
                        textColor = IronColors.Water,
                        enabled = !syncing,
                        onClick = {
                            persistSyncConfig()
                            syncing = true
                            showForceUpload = false
                            scope.launch {
                                when (val res = cloudSync.downloadSave()) {
                                    is SyncResult.Success -> {
                                        syncStatus = res.message
                                        syncError = false
                                        res.downloadedState?.let { onApplyCloudState(it) }
                                    }
                                    is SyncResult.Error -> { syncStatus = res.message; syncError = true }
                                }
                                syncing = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (showForceUpload) {
                    ActionButton(
                        label = "FORCE UPLOAD (OVERWRITE SERVER)",
                        bg = IronColors.DangerContainer,
                        border = IronColors.Danger,
                        textColor = IronColors.Danger,
                        enabled = !syncing,
                        onClick = {
                            syncing = true
                            showForceUpload = false
                            scope.launch {
                                when (val res = cloudSync.uploadSave(state, force = true)) {
                                    is SyncResult.Success -> { syncStatus = res.message; syncError = false }
                                    is SyncResult.Error -> { syncStatus = res.message; syncError = true }
                                }
                                syncing = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (syncStatus != null) {
                    Text(
                        text = syncStatus!!,
                        color = if (syncError) IronColors.Danger else IronColors.Success,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Away-Only Offline Progress Settings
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
                    text = "AUTOMATION & WHILE AWAY",
                    color = IronColors.Accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                AwayToggleRow(
                    title = "Auto-Collect Resources While Playing",
                    subtitle = "Automatically harvests Power, Water, Food, O2, Meds & Alloy as soon as rooms finish.",
                    checked = state.autoSustainEnabled,
                    onToggle = onToggleAutoSustain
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
                    label = "SAVE LOCAL",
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
