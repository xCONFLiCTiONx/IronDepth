package com.xfalloutbunker.irondepth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.xfalloutbunker.irondepth.data.CloudSyncManager
import com.xfalloutbunker.irondepth.data.RoomType
import com.xfalloutbunker.irondepth.engine.BunkerEngine
import com.xfalloutbunker.irondepth.ui.hud.BottomActionDock
import com.xfalloutbunker.irondepth.ui.hud.TopResourceHud
import com.xfalloutbunker.irondepth.ui.panels.*
import com.xfalloutbunker.irondepth.ui.renderer.BunkerAssetCache
import com.xfalloutbunker.irondepth.ui.renderer.BunkerCanvas
import com.xfalloutbunker.irondepth.ui.theme.IronColors
import kotlinx.coroutines.delay

private enum class ActiveSheet {
    NONE, BUILD, COMMAND, ROOM_INSPECTOR, CREW, WASTELAND, WORKSHOP, MISSIONS, SETTINGS
}

@Composable
fun GameScreen(
    engine: BunkerEngine,
    assets: BunkerAssetCache,
    syncManager: CloudSyncManager
) {
    val state by engine.state.collectAsState()
    val bannerMessage by engine.bannerMessage.collectAsState()
    val offlineReport by engine.offlineReport.collectAsState()

    var activeSheet by remember { mutableStateOf(ActiveSheet.NONE) }
    var selectedRoomId by remember { mutableStateOf<String?>(null) }
    var selectedSurvivorId by remember { mutableStateOf<String?>(null) }
    var buildModeRoom by remember { mutableStateOf<RoomType?>(null) }
    var frameTick by remember { mutableLongStateOf(0L) }

    // 60fps frame-synced simulation loop (ONLY Canvas draw reads frameTick; HUD/sheets stay snappy!)
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val dt = (frameNanos - lastNanos) / 1_000_000_000f
                    engine.tick(dt)
                }
                lastNanos = frameNanos
                frameTick++
            }
        }
    }

    // Periodic background cloud auto-sync every 45 seconds while playing
    LaunchedEffect(engine, syncManager) {
        while (true) {
            delay(45_000L)
            syncManager.autoSyncNow(engine.liveState)
        }
    }

    val selectedRoom = state.rooms.firstOrNull { it.id == selectedRoomId }
    val missionsBadgeCount = state.supplyCrates + state.objectives.count { it.completed && !it.claimed }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IronColors.Bg)
    ) {
        // Full-bleed 60fps 2.5D subterranean cutaway canvas
        BunkerCanvas(
            stateProvider = { engine.liveState },
            floatingTextsProvider = { engine.floatingTexts.value },
            frameTickProvider = { frameTick },
            assets = assets,
            selectedRoomId = selectedRoomId,
            buildModeRoomType = buildModeRoom,
            canBuildAt = { type, floor, col -> engine.canBuildAt(type, floor, col) },
            onTapRoom = { room ->
                engine.sound.playClick()
                selectedRoomId = room.id
                activeSheet = ActiveSheet.ROOM_INSPECTOR
            },
            onCollectRoom = { room ->
                engine.collectRoom(room.id)
            },
            onTapBuildSlot = { floor, col ->
                val target = buildModeRoom
                if (target != null && engine.buildRoom(target, floor, col)) {
                    buildModeRoom = null
                }
            },
            onTapRock = { rock ->
                engine.clearRock(rock.floor, rock.col)
            },
            onTapWaitingSurvivor = { sv ->
                engine.admitWaitingSurvivor(sv.id)
            },
            onTapLevelUpSurvivor = { sv ->
                engine.claimSurvivorLevelUp(sv.id)
            },
            onTapSurvivor = { sv ->
                engine.sound.playClick()
                selectedSurvivorId = sv.id
                activeSheet = ActiveSheet.CREW
            },
            onDropSurvivorInRoom = { svId, roomId ->
                engine.assignSurvivor(svId, roomId)
            },
            onDropSurvivorInWasteland = { svId ->
                engine.sendToWasteland(svId)
            },
            onClearSelection = {
                selectedRoomId = null
                if (activeSheet == ActiveSheet.ROOM_INSPECTOR) {
                    activeSheet = ActiveSheet.NONE
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD (safe from display cutout / status bar)
        TopResourceHud(
            state = state,
            onTapCrew = { activeSheet = ActiveSheet.CREW },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
        )

        // Bottom Tactical Dock (safe from navigation gesture bar)
        BottomActionDock(
            buildModeRoom = buildModeRoom,
            bannerMessage = bannerMessage,
            missionsBadgeCount = missionsBadgeCount,
            expeditionCount = state.expeditions.size,
            onOpenBuild = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.BUILD
            },
            onCancelBuild = {
                engine.sound.playClick()
                buildModeRoom = null
            },
            onOpenCommand = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.COMMAND
            },
            onOpenCrew = {
                engine.sound.playClick()
                selectedSurvivorId = null
                activeSheet = ActiveSheet.CREW
            },
            onOpenWasteland = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.WASTELAND
            },
            onOpenWorkshop = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.WORKSHOP
            },
            onOpenMissions = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.MISSIONS
            },
            onOpenSettings = {
                engine.sound.playClick()
                activeSheet = ActiveSheet.SETTINGS
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )

        // Modal Sheets
        when (activeSheet) {
            ActiveSheet.NONE -> Unit
            ActiveSheet.BUILD -> BuildMenuSheet(
                state = state,
                onSelectRoom = { roomType ->
                    buildModeRoom = roomType
                    activeSheet = ActiveSheet.NONE
                },
                onUpgradeRoom = { roomId -> engine.upgradeRoom(roomId) },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.COMMAND -> CommandHierarchySheet(
                state = state,
                onToggleAutoSustain = { engine.toggleAutoSustain() },
                onAppointDirector = { engine.appointDirector(it) },
                onAppointDeputy = { engine.appointDeputy(it) },
                onAppointChief = { svId, dept -> engine.appointDeptChief(svId, dept) },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.ROOM_INSPECTOR -> {
                if (selectedRoom != null) {
                    RoomInspectorSheet(
                        room = selectedRoom,
                        state = state,
                        rushRisk = engine.rushRiskPercent(selectedRoom.id),
                        onRush = {
                            engine.rushRoom(selectedRoom.id)
                            activeSheet = ActiveSheet.NONE
                        },
                        onRepair = { engine.repairRoom(selectedRoom.id) },
                        onUpgrade = { engine.upgradeRoom(selectedRoom.id) },
                        onDemolish = {
                            engine.demolishRoom(selectedRoom.id)
                            selectedRoomId = null
                            activeSheet = ActiveSheet.NONE
                        },
                        onAssignSurvivor = { svId ->
                            engine.assignSurvivor(svId, selectedRoom.id)
                        },
                        onOpenWasteland = {
                            selectedRoomId = null
                            activeSheet = ActiveSheet.WASTELAND
                        },
                        onDismiss = {
                            selectedRoomId = null
                            activeSheet = ActiveSheet.NONE
                        }
                    )
                } else {
                    activeSheet = ActiveSheet.NONE
                }
            }
            ActiveSheet.CREW -> SurvivorRosterSheet(
                state = state,
                assets = assets,
                initialExpandedId = selectedSurvivorId,
                onHeal = { id, rad -> engine.healSurvivor(id, rad) },
                onHealAll = { engine.healAllSurvivors() },
                onRevive = { id -> engine.reviveSurvivor(id) },
                onReviveAll = { engine.reviveAllSurvivors() },
                onEquip = { svId, gearId -> engine.equipGear(svId, gearId) },
                onSendWasteland = { svId ->
                    engine.sendToWasteland(svId)
                    activeSheet = ActiveSheet.WASTELAND
                },
                onAdmit = { svId -> engine.admitWaitingSurvivor(svId) },
                onLevelUp = { svId -> engine.claimSurvivorLevelUp(svId) },
                onLevelUpAll = { engine.levelUpAllSurvivors() },
                onDismiss = {
                    selectedSurvivorId = null
                    activeSheet = ActiveSheet.NONE
                }
            )
            ActiveSheet.WASTELAND -> WastelandSheet(
                state = state,
                onRecall = { expId -> engine.recallExpedition(expId) },
                onCollect = { expId -> engine.collectExpedition(expId) },
                onDispatchSurvivor = { svId, mission -> engine.sendToWasteland(svId, mission) },
                onSetDesignatedRole = { mission, svId -> engine.setDesignatedRole(mission, svId) },
                onAutoAssignRoles = { engine.autoAssignStandingExpeditions() },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.WORKSHOP -> WorkshopTechSheet(
                state = state,
                onCraft = { recipe -> engine.craftRecipe(recipe) },
                onUnlockTech = { node -> engine.unlockTech(node) },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.MISSIONS -> ObjectivesCrateSheet(
                state = state,
                onClaimObjective = { id -> engine.claimObjective(id) },
                onOpenCrate = { engine.openSupplyCrate() },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
            ActiveSheet.SETTINGS -> SettingsDialog(
                state = state,
                cloudSync = syncManager,
                onToggleSound = { engine.toggleSound() },
                onToggleAutoSustain = { engine.toggleAutoSustain() },
                onToggleAutoAcceptAway = { engine.toggleAutoAcceptAway() },
                onToggleAutoCollectAway = { engine.toggleAutoCollectAway() },
                onApplyCloudState = { engine.applyImportedState(it) },
                onSaveNow = { engine.saveNow() },
                onResetBunker = { engine.resetBunker() },
                onDismiss = { activeSheet = ActiveSheet.NONE }
            )
        }

        // Welcome-Back Offline Progress Summary (shown when returning after being away)
        val report = offlineReport
        if (report != null && activeSheet == ActiveSheet.NONE) {
            OfflineReportDialog(
                report = report,
                onDismiss = { engine.dismissOfflineReport() }
            )
        }
    }
}
