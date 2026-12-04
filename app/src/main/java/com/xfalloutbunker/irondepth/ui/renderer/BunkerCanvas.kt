package com.xfalloutbunker.irondepth.ui.renderer

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.xfalloutbunker.irondepth.data.*
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.*

@Composable
fun BunkerCanvas(
    stateProvider: () -> BunkerState,
    floatingTextsProvider: () -> List<FloatingText>,
    frameTickProvider: () -> Long,
    assets: BunkerAssetCache,
    selectedRoomId: String?,
    buildModeRoomType: RoomType?,
    canBuildAt: (RoomType, Int, Int) -> Boolean,
    onTapRoom: (BunkerRoom) -> Unit,
    onCollectRoom: (BunkerRoom) -> Unit,
    onTapBuildSlot: (Int, Int) -> Unit,
    onTapRock: (RockCell) -> Unit,
    onTapWaitingSurvivor: (Survivor) -> Unit,
    onTapLevelUpSurvivor: (Survivor) -> Unit,
    onTapSurvivor: (Survivor) -> Unit,
    onDropSurvivorInRoom: (String, String) -> Unit,
    onDropSurvivorInWasteland: (String) -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val haptic = LocalHapticFeedback.current

    // Density-scaled logical world units (crisp on 384x832 portrait AND 832x384 landscape)
    val tileW = 128f * density
    val floorH = 88f * density
    val surfaceH = 160f * density
    val leftMargin = 115f * density

    var camX by remember { mutableFloatStateOf(0f) }
    var camY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(0.86f) }
    var initializedCamera by remember { mutableStateOf(false) }
    var canvasSize by remember { mutableStateOf(Size.Zero) }

    // Survivor drag-and-drop state
    var draggingSurvivorId by remember { mutableStateOf<String?>(null) }
    var dragScreenPos by remember { mutableStateOf(Offset.Zero) }

    // Always-fresh references for pointerInput(Unit) so gesture coroutine NEVER cancels mid-tap!
    val latestStateProvider by rememberUpdatedState(stateProvider)
    val latestBuildRoom by rememberUpdatedState(buildModeRoomType)
    val latestCanBuildAt by rememberUpdatedState(canBuildAt)
    val latestOnTapRoom by rememberUpdatedState(onTapRoom)
    val latestOnCollectRoom by rememberUpdatedState(onCollectRoom)
    val latestOnTapBuildSlot by rememberUpdatedState(onTapBuildSlot)
    val latestOnTapRock by rememberUpdatedState(onTapRock)
    val latestOnTapWaiting by rememberUpdatedState(onTapWaitingSurvivor)
    val latestOnTapLevelUp by rememberUpdatedState(onTapLevelUpSurvivor)
    val latestOnTapSurvivor by rememberUpdatedState(onTapSurvivor)
    val latestOnDropInRoom by rememberUpdatedState(onDropSurvivorInRoom)
    val latestOnDropWasteland by rememberUpdatedState(onDropSurvivorInWasteland)
    val latestOnClear by rememberUpdatedState(onClearSelection)

    val labelPaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 13f * density
            setShadowLayer(3f * density, 0f, 1.5f * density, android.graphics.Color.BLACK)
        }
    }

    val roomTagPaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#E4E4E7")
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 9.5f * density
            setShadowLayer(2.5f * density, 0f, 1f * density, android.graphics.Color.BLACK)
        }
    }

    val badgePaint = remember(density) {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.parseColor("#121214")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 12f * density
        }
    }

    fun clampCamera() {
        val worldW = (leftMargin + GameCatalog.GRID_COLS * tileW + 140f * density) * zoom
        val worldH = (surfaceH + GameCatalog.GRID_FLOORS * floorH + 180f * density) * zoom
        val minX = (canvasSize.width - worldW).coerceAtMost(40f * density)
        val minY = (canvasSize.height - worldH).coerceAtMost(100f * density)
        camX = camX.coerceIn(minX, 90f * density)
        camY = camY.coerceIn(minY, 130f * density)
    }

    fun handleTap(tapOffset: Offset) {
        val state = latestStateProvider()
        val wx = (tapOffset.x - camX) / zoom
        val wy = (tapOffset.y - camY) / zoom

        // 1. Check waiting wanderers outside Blast Gate
        val waiting = state.survivors.filter { it.state == SurvivorState.WAITING_AT_GATE }
        waiting.forEachIndexed { idx, sv ->
            val sx = leftMargin - (44f + idx * 36f) * density
            val sy = surfaceH + floorH * 0.65f
            if (abs(wx - sx) < 34f * density && abs(wy - sy) < 48f * density) {
                latestOnTapWaiting(sv)
                return
            }
        }

        // 2. Check direct tap on any survivor in the bunker (level up if ready, else open Person Inspector!)
        if (latestBuildRoom == null) {
            var tappedPerson: Survivor? = null
            var bestDist = 26f * density
            for (sv in state.survivors) {
                if (sv.state == SurvivorState.EXPLORING || sv.state == SurvivorState.WAITING_AT_GATE) continue
                val sx = leftMargin + sv.worldX * tileW
                val sy = surfaceH + sv.worldFloor * floorH + floorH - 30f * density
                val d = hypot(wx - sx, wy - sy)
                if (d < bestDist) {
                    bestDist = d
                    tappedPerson = sv
                }
            }
            if (tappedPerson != null) {
                if (tappedPerson.pendingLevelUp) {
                    latestOnTapLevelUp(tappedPerson)
                } else {
                    latestOnTapSurvivor(tappedPerson)
                }
                return
            }
        }

        val col = floor((wx - leftMargin) / tileW).toInt()
        val fl = floor((wy - surfaceH) / floorH).toInt()
        val buildType = latestBuildRoom

        // 3. Build mode slot tap
        if (buildType != null) {
            if (fl in 0 until GameCatalog.GRID_FLOORS && col in 0 until GameCatalog.GRID_COLS) {
                if (latestCanBuildAt(buildType, fl, col)) {
                    latestOnTapBuildSlot(fl, col)
                    return
                }
            }
            val rock = state.rocks.firstOrNull { it.floor == fl && it.col == col }
            if (rock != null) {
                latestOnTapRock(rock)
                return
            }
            latestOnClear()
            return
        }

        // 4. Room tap (collect immediately if ready, else open inspector)
        val room = state.rooms.firstOrNull {
            it.floor == fl && col in it.startCol until it.endColExclusive
        }
        if (room != null) {
            if (room.readyToCollect) {
                latestOnCollectRoom(room)
            } else {
                latestOnTapRoom(room)
            }
            return
        }

        // 5. Rock excavation tap
        val rock = state.rocks.firstOrNull { it.floor == fl && it.col == col }
        if (rock != null) {
            latestOnTapRock(rock)
            return
        }

        latestOnClear()
    }

    fun findSurvivorAt(screenPos: Offset): Survivor? {
        val state = latestStateProvider()
        val wx = (screenPos.x - camX) / zoom
        val wy = (screenPos.y - camY) / zoom
        val hitRadius = 30f * density

        // Check waiting wanderers first
        val waiting = state.survivors.filter { it.state == SurvivorState.WAITING_AT_GATE }
        waiting.forEachIndexed { idx, sv ->
            val sx = leftMargin - (44f + idx * 36f) * density
            val sy = surfaceH + floorH - 24f * density
            if (hypot(wx - sx, wy - sy) <= hitRadius) return sv
        }

        // Check bunker survivors (pick closest within hitRadius)
        var best: Survivor? = null
        var bestDist = hitRadius
        for (sv in state.survivors) {
            if (sv.state == SurvivorState.EXPLORING || sv.state == SurvivorState.WAITING_AT_GATE) continue
            val sx = leftMargin + sv.worldX * tileW
            val sy = surfaceH + sv.worldFloor * floorH + floorH - 24f * density
            val d = hypot(wx - sx, wy - sy)
            if (d < bestDist) {
                bestDist = d
                best = sv
            }
        }
        return best
    }

    fun roomAtScreenPos(screenPos: Offset): BunkerRoom? {
        val state = latestStateProvider()
        val wx = (screenPos.x - camX) / zoom
        val wy = (screenPos.y - camY) / zoom
        val col = floor((wx - leftMargin) / tileW).toInt()
        val fl = floor((wy - surfaceH) / floorH).toInt()
        return state.rooms.firstOrNull {
            it.type != RoomType.ELEVATOR && it.floor == fl && col in it.startCol until it.endColExclusive
        }
    }

    fun isWastelandDropZone(screenPos: Offset): Boolean {
        val wx = (screenPos.x - camX) / zoom
        val wy = (screenPos.y - camY) / zoom
        return wx < leftMargin && wy < surfaceH + floorH * 1.4f
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val firstDown = awaitFirstDown(requireUnconsumed = false)
                    val downPos = firstDown.position
                    var totalDrag = 0f
                    var wasMultiTouch = false
                    var dragged = false
                    var grabbingSurvivor: Survivor? = null

                    // Check if finger landed on a survivor (when not in Build Mode)
                    val candidate = if (latestBuildRoom == null) findSurvivorAt(downPos) else null
                    if (candidate != null) {
                        // Brief 180ms hold check: if user holds steady, grab survivor for drag-and-drop!
                        val earlyMove = withTimeoutOrNull(180L) {
                            while (true) {
                                val ev = awaitPointerEvent()
                                val active = ev.changes.filter { it.pressed }
                                if (active.isEmpty()) return@withTimeoutOrNull "UP"
                                if (active.size >= 2) return@withTimeoutOrNull "MULTI"
                                val delta = ev.calculatePan()
                                totalDrag += delta.getDistance()
                                if (totalDrag > touchSlop) {
                                    dragged = true
                                    camX += delta.x
                                    camY += delta.y
                                    clampCamera()
                                    ev.changes.forEach { if (it.positionChanged()) it.consume() }
                                    return@withTimeoutOrNull "PAN"
                                }
                            }
                        }
                        if (earlyMove == "UP") {
                            handleTap(downPos)
                            return@awaitEachGesture
                        } else if (earlyMove == null) {
                            // Held steady for 180ms -> GRAB SURVIVOR!
                            grabbingSurvivor = candidate
                            draggingSurvivorId = candidate.id
                            dragScreenPos = downPos
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) break

                        if (grabbingSurvivor != null) {
                            val pos = pressed.first().position
                            dragScreenPos = pos
                            // Edge auto-pan while dragging a survivor
                            val edge = 44f * density
                            val panStep = 7.5f * density
                            if (pos.x < edge) { camX += panStep; clampCamera() }
                            else if (pos.x > canvasSize.width - edge) { camX -= panStep; clampCamera() }
                            if (pos.y < edge + 50f * density) { camY += panStep; clampCamera() }
                            else if (pos.y > canvasSize.height - edge - 40f * density) { camY -= panStep; clampCamera() }
                            event.changes.forEach { it.consume() }
                            continue
                        }

                        if (pressed.size >= 2) {
                            wasMultiTouch = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = true)
                            if (zoomChange != 1f || panChange != Offset.Zero) {
                                val oldZoom = zoom
                                val newZoom = (zoom * zoomChange).coerceIn(0.45f, 2.2f)
                                val ratio = newZoom / oldZoom
                                camX = centroid.x - (centroid.x - camX) * ratio + panChange.x
                                camY = centroid.y - (centroid.y - camY) * ratio + panChange.y
                                zoom = newZoom
                                clampCamera()
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        } else {
                            val panChange = event.calculatePan()
                            totalDrag += panChange.getDistance()
                            if (totalDrag > touchSlop) {
                                dragged = true
                                camX += panChange.x
                                camY += panChange.y
                                clampCamera()
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    }

                    if (grabbingSurvivor != null) {
                        val dropPos = dragScreenPos
                        val droppedRoom = roomAtScreenPos(dropPos)
                        if (droppedRoom != null) {
                            latestOnDropInRoom(grabbingSurvivor.id, droppedRoom.id)
                        } else if (isWastelandDropZone(dropPos) && grabbingSurvivor.state != SurvivorState.WAITING_AT_GATE) {
                            latestOnDropWasteland(grabbingSurvivor.id)
                        }
                        draggingSurvivorId = null
                    } else if (!dragged && !wasMultiTouch) {
                        handleTap(downPos)
                    }
                }
            }
    ) {
        // Read frameTick inside DrawScope so ONLY Canvas redraws at 60fps (zero Compose recomposition!)
        val tickRead = frameTickProvider()
        if (tickRead < 0L) return@Canvas

        canvasSize = size
        if (!initializedCamera && size.width > 0f && size.height > 0f) {
            initializedCamera = true
            // Frame Blast Gate + Turbine Bay + Floor 1 right below Top HUD on 384x832!
            val isPortrait = size.height > size.width
            zoom = if (isPortrait) 0.78f else 0.92f
            camX = if (isPortrait) -16f * density else 10f * density
            camY = if (isPortrait) 105f * density else 48f * density
            clampCamera()
        }

        val state = stateProvider()
        val floatingTexts = floatingTextsProvider()
        val animTime = state.totalPlaySeconds

        // Deep underground ambient background fill
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF1A1412), Color(0xFF110F10), Color(0xFF0A090B))
            )
        )

        withTransform({
            translate(left = camX, top = camY)
            scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero)
        }) {
            val totalWorldW = leftMargin + GameCatalog.GRID_COLS * tileW + 180f * density
            val totalDepthH = GameCatalog.GRID_FLOORS * floorH + 200f * density

            drawWastelandSurface(
                assets = assets,
                state = state,
                animTime = animTime,
                density = density,
                totalWorldW = totalWorldW,
                surfaceH = surfaceH,
                leftMargin = leftMargin
            )

            drawBedrockStrata(
                totalWorldW = totalWorldW,
                surfaceH = surfaceH,
                floorH = floorH,
                totalDepthH = totalDepthH,
                leftMargin = leftMargin,
                tileW = tileW,
                density = density
            )

            for (rock in state.rocks) {
                drawRockCell(
                    rock = rock,
                    leftMargin = leftMargin,
                    surfaceH = surfaceH,
                    tileW = tileW,
                    floorH = floorH,
                    density = density,
                    showCost = buildModeRoomType != null,
                    labelPaint = labelPaint
                )
            }

            if (buildModeRoomType != null) {
                val pulse = 0.55f + 0.35f * sin(animTime * 5f)
                for (f in 0 until GameCatalog.GRID_FLOORS) {
                    for (c in 0 until GameCatalog.GRID_COLS) {
                        if (canBuildAt(buildModeRoomType, f, c)) {
                            val rx = leftMargin + c * tileW + 3f * density
                            val ry = surfaceH + f * floorH + 3f * density
                            val sw = tileW - 6f * density
                            val sh = floorH - 6f * density
                            drawRoundRect(
                                color = Color(0xFFF38020).copy(alpha = 0.28f * pulse),
                                topLeft = Offset(rx, ry),
                                size = Size(sw, sh),
                                cornerRadius = CornerRadius(6f * density)
                            )
                            drawRoundRect(
                                color = Color(0xFFFAAD3F).copy(alpha = 0.92f * pulse),
                                topLeft = Offset(rx, ry),
                                size = Size(sw, sh),
                                cornerRadius = CornerRadius(6f * density),
                                style = Stroke(width = 2.5f * density)
                            )
                            labelPaint.textSize = 12f * density
                            labelPaint.color = android.graphics.Color.parseColor("#FAAD3F")
                            drawContext.canvas.nativeCanvas.drawText(
                                "+ BUILD",
                                rx + sw / 2f,
                                ry + sh / 2f + 4f * density,
                                labelPaint
                            )
                        }
                    }
                }
            }

            for (room in state.rooms) {
                drawBunkerRoom(
                    room = room,
                    state = state,
                    assets = assets,
                    animTime = animTime,
                    leftMargin = leftMargin,
                    surfaceH = surfaceH,
                    tileW = tileW,
                    floorH = floorH,
                    density = density,
                    isSelected = room.id == selectedRoomId,
                    roomTagPaint = roomTagPaint,
                    badgePaint = badgePaint
                )
            }

            val waitingList = state.survivors.filter { it.state == SurvivorState.WAITING_AT_GATE }
            waitingList.forEachIndexed { idx, sv ->
                if (sv.id == draggingSurvivorId) return@forEachIndexed
                val sx = leftMargin - (44f + idx * 36f) * density
                val sy = surfaceH + floorH - 8f * density
                drawSurvivorCharacter(sv, null, assets, sx, sy, animTime, density, badgePaint, labelPaint, isWaiting = true)
            }

            for (sv in state.survivors) {
                if (sv.state == SurvivorState.EXPLORING || sv.state == SurvivorState.WAITING_AT_GATE) continue
                if (sv.id == draggingSurvivorId) continue
                val sx = leftMargin + sv.worldX * tileW
                val sy = surfaceH + sv.worldFloor * floorH + floorH - 8f * density
                val roomType = state.rooms.firstOrNull { it.id == (sv.emergencyRoomId ?: sv.assignedRoomId) }?.type
                drawSurvivorCharacter(sv, roomType, assets, sx, sy, animTime, density, badgePaint, labelPaint, isWaiting = false)
            }

            // Highlight target room or wasteland drop zone while dragging a survivor
            val dragId = draggingSurvivorId
            val draggedSv = if (dragId != null) state.survivors.firstOrNull { it.id == dragId } else null
            if (draggedSv != null) {
                val hoveredRoom = roomAtScreenPos(dragScreenPos)
                if (hoveredRoom != null) {
                    val rx = leftMargin + hoveredRoom.startCol * tileW
                    val ry = surfaceH + hoveredRoom.floor * floorH
                    val rw = hoveredRoom.width * tileW
                    val rh = floorH
                    val workersCount = state.survivors.count { it.assignedRoomId == hoveredRoom.id }
                    val hasSpace = workersCount < hoveredRoom.maxWorkers
                    val hlColor = if (hasSpace) Color(0xFF22C55E) else Color(0xFFFAAD3F)
                    drawRect(hlColor.copy(alpha = 0.24f), Offset(rx, ry), Size(rw, rh))
                    drawRect(hlColor, Offset(rx + 2f * density, ry + 2f * density), Size(rw - 4f * density, rh - 4f * density), style = Stroke(3.5f * density))

                    val statType = hoveredRoom.type.primaryStat
                    val statLabel = if (statType != null) "${statType.code} ${draggedSv.effectiveStats().get(statType)} • " else ""
                    val actionHint = if (hasSpace) "ASSIGN" else "SWAP"
                    val pillText = "$statLabel$actionHint (${workersCount}/${hoveredRoom.maxWorkers})"
                    val pillW = 128f * density
                    val pillH = 22f * density
                    val px = rx + rw * 0.5f - pillW * 0.5f
                    val py = ry - pillH - 4f * density
                    drawRoundRect(Color(0xFF121214).copy(alpha = 0.94f), Offset(px, py), Size(pillW, pillH), CornerRadius(8f * density))
                    drawRoundRect(hlColor, Offset(px, py), Size(pillW, pillH), CornerRadius(8f * density), style = Stroke(1.8f * density))
                    labelPaint.textSize = 10f * density
                    labelPaint.color = android.graphics.Color.WHITE
                    drawContext.canvas.nativeCanvas.drawText(pillText, rx + rw * 0.5f, py + 15f * density, labelPaint)
                } else if (isWastelandDropZone(dragScreenPos) && draggedSv.state != SurvivorState.WAITING_AT_GATE) {
                    val zx = -10f * density
                    val zy = surfaceH - 40f * density
                    val zw = leftMargin
                    val zh = floorH + 40f * density
                    drawRoundRect(Color(0xFFF38020).copy(alpha = 0.26f), Offset(zx, zy), Size(zw, zh), CornerRadius(10f * density))
                    drawRoundRect(Color(0xFFFAAD3F), Offset(zx, zy), Size(zw, zh), CornerRadius(10f * density), style = Stroke(3f * density))
                    labelPaint.textSize = 11f * density
                    labelPaint.color = android.graphics.Color.parseColor("#FAAD3F")
                    drawContext.canvas.nativeCanvas.drawText("EXPLORE WASTELAND", zx + zw * 0.5f, zy + zh * 0.5f, labelPaint)
                }
            }

            for (ft in floatingTexts) {
                val fx = leftMargin + ft.worldX * tileW
                val fy = surfaceH + ft.worldFloor * floorH + floorH * 0.35f
                val alpha = ((1f - ft.age / 1.55f) * 255).toInt().coerceIn(0, 255)
                labelPaint.textSize = 13.5f * density
                labelPaint.color = ft.colorHex.toInt()
                labelPaint.alpha = alpha
                drawContext.canvas.nativeCanvas.drawText(ft.text, fx, fy, labelPaint)
                labelPaint.alpha = 255
            }
        }

        // Draw lifted survivor right above finger in screen space
        val dragIdScreen = draggingSurvivorId
        val draggedSvScreen = if (dragIdScreen != null) state.survivors.firstOrNull { it.id == dragIdScreen } else null
        if (draggedSvScreen != null) {
            val sx = dragScreenPos.x
            val sy = dragScreenPos.y - 26f * density
            drawCircle(Color(0xFFF38020).copy(alpha = 0.28f), radius = 30f * density, center = Offset(sx, sy - 26f * density))
            drawCircle(Color(0xFFFAAD3F), radius = 30f * density, center = Offset(sx, sy - 26f * density), style = Stroke(2f * density))
            drawSurvivorCharacter(draggedSvScreen, null, assets, sx, sy, animTime, density, badgePaint, labelPaint, isWaiting = false)
            labelPaint.textSize = 11f * density
            labelPaint.color = android.graphics.Color.parseColor("#FAAD3F")
            drawContext.canvas.nativeCanvas.drawText(draggedSvScreen.name, sx, sy - 64f * density, labelPaint)
        }
    }
}

private fun DrawScope.drawWastelandSurface(
    assets: BunkerAssetCache,
    state: BunkerState,
    animTime: Float,
    density: Float,
    totalWorldW: Float,
    surfaceH: Float,
    leftMargin: Float
) {
    val bg = assets.get("bg_wasteland")
    val skyTop = -170f * density
    val skyHeight = surfaceH - skyTop

    if (bg != null) {
        drawImage(
            image = bg,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(bg.width, bg.height),
            dstOffset = IntOffset((-120f * density).toInt(), skyTop.toInt()),
            dstSize = IntSize((totalWorldW + 200f * density).toInt(), (skyHeight + 12f * density).toInt())
        )
    } else {
        drawRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF1F1412), Color(0xFF7C3818), Color(0xFFD97732))),
            topLeft = Offset(-120f * density, skyTop),
            size = Size(totalWorldW + 200f * density, skyHeight + 12f * density)
        )
    }

    val weatherOverlay = when (state.weather) {
        WeatherKind.AMBER_DUSK -> Color(0xFFF38020).copy(alpha = 0.08f)
        WeatherKind.ASH_STORM -> Color(0xFF3F3F46).copy(alpha = 0.28f)
        WeatherKind.RAD_SQUALL -> Color(0xFF10B981).copy(alpha = 0.20f)
        WeatherKind.NIGHT_CLEAR -> Color(0xFF090B16).copy(alpha = 0.44f)
    }
    drawRect(
        color = weatherOverlay,
        topLeft = Offset(-120f * density, skyTop),
        size = Size(totalWorldW + 200f * density, skyHeight + 12f * density)
    )

    val particleColor = when (state.weather) {
        WeatherKind.RAD_SQUALL -> Color(0xFF34D399)
        WeatherKind.NIGHT_CLEAR -> Color(0xFFFEF08A)
        else -> Color(0xFFFAAD3F)
    }
    for (p in 0 until 24) {
        val seed = p * 73.13f * density
        val px = ((seed * 4f + animTime * (16f + (p % 5) * 5f) * density) % (totalWorldW + 120f * density)) - 90f * density
        val py = skyTop + 26f * density + ((seed * 2.5f + sin(animTime + p) * 12f * density) % (skyHeight - 36f * density))
        drawCircle(
            color = particleColor.copy(alpha = 0.35f + 0.3f * sin(animTime * 2f + p)),
            radius = (1.2f + (p % 3) * 0.7f) * density,
            center = Offset(px, py)
        )
    }

    drawRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF4A2E20), Color(0xFF281B15))),
        topLeft = Offset(-120f * density, surfaceH - 10f * density),
        size = Size(totalWorldW + 200f * density, 16f * density)
    )

    val capPath = Path().apply {
        moveTo(leftMargin - 18f * density, surfaceH + 3f * density)
        lineTo(leftMargin + 10f * density, surfaceH - 30f * density)
        lineTo(leftMargin + 250f * density, surfaceH - 30f * density)
        lineTo(leftMargin + 282f * density, surfaceH + 3f * density)
        close()
    }
    drawPath(capPath, color = Color(0xFF23252A))
    drawPath(capPath, color = Color(0xFF3F434D), style = Stroke(width = 2f * density))

    val beaconAlpha = 0.45f + 0.5f * sin(animTime * 4.5f)
    drawCircle(
        color = Color(0xFFF38020).copy(alpha = beaconAlpha * 0.45f),
        radius = 12f * density,
        center = Offset(leftMargin + 14f * density, surfaceH - 34f * density)
    )
    drawCircle(
        color = Color(0xFFFAAD3F),
        radius = 3.5f * density,
        center = Offset(leftMargin + 14f * density, surfaceH - 34f * density)
    )
}

private fun DrawScope.drawBedrockStrata(
    totalWorldW: Float,
    surfaceH: Float,
    floorH: Float,
    totalDepthH: Float,
    leftMargin: Float,
    tileW: Float,
    density: Float
) {
    drawRect(
        brush = Brush.verticalGradient(
            0f to Color(0xFF281D18),
            0.25f to Color(0xFF1F1A1A),
            0.55f to Color(0xFF17161B),
            0.85f to Color(0xFF121015),
            1f to Color(0xFF1B1012)
        ),
        topLeft = Offset(-120f * density, surfaceH),
        size = Size(totalWorldW + 200f * density, totalDepthH)
    )

    for (f in 0..GameCatalog.GRID_FLOORS) {
        val y = surfaceH + f * floorH
        drawLine(
            color = Color(0xFF2C2526).copy(alpha = 0.55f),
            start = Offset(-100f * density, y),
            end = Offset(totalWorldW + 50f * density, y),
            strokeWidth = 1.5f * density
        )
        if (f < GameCatalog.GRID_FLOORS) {
            for (c in 0 until GameCatalog.GRID_COLS) {
                val x = leftMargin + c * tileW
                drawRect(
                    color = Color(0xFF262328).copy(alpha = 0.28f),
                    topLeft = Offset(x + 1.5f * density, y + 1.5f * density),
                    size = Size(tileW - 3f * density, floorH - 3f * density),
                    style = Stroke(width = 1f * density)
                )
            }
        }
    }
}

private fun DrawScope.drawRockCell(
    rock: RockCell,
    leftMargin: Float,
    surfaceH: Float,
    tileW: Float,
    floorH: Float,
    density: Float,
    showCost: Boolean,
    labelPaint: Paint
) {
    val x = leftMargin + rock.col * tileW
    val y = surfaceH + rock.floor * floorH
    val cx = x + tileW * 0.5f
    val cy = y + floorH * 0.54f

    val rockPath = Path().apply {
        moveTo(cx - 38f * density, cy + 25f * density)
        lineTo(cx - 44f * density, cy - 3f * density)
        lineTo(cx - 18f * density, cy - 25f * density)
        lineTo(cx + 18f * density, cy - 23f * density)
        lineTo(cx + 43f * density, cy - 4f * density)
        lineTo(cx + 38f * density, cy + 25f * density)
        close()
    }
    drawPath(rockPath, brush = Brush.linearGradient(listOf(Color(0xFF443C3A), Color(0xFF262122))))
    drawPath(rockPath, color = Color(0xFF5D534F), style = Stroke(width = 1.8f * density))

    drawLine(Color(0xFFF38020).copy(alpha = 0.55f), Offset(cx - 12f * density, cy - 10f * density), Offset(cx + 8f * density, cy + 8f * density), 1.8f * density)

    if (showCost) {
        labelPaint.textSize = 10.5f * density
        labelPaint.color = android.graphics.Color.parseColor("#FAAD3F")
        drawContext.canvas.nativeCanvas.drawText("CLEAR ${rock.clearCost}", cx, cy + 4f * density, labelPaint)
    }
}

private fun DrawScope.drawBunkerRoom(
    room: BunkerRoom,
    state: BunkerState,
    assets: BunkerAssetCache,
    animTime: Float,
    leftMargin: Float,
    surfaceH: Float,
    tileW: Float,
    floorH: Float,
    density: Float,
    isSelected: Boolean,
    roomTagPaint: Paint,
    badgePaint: Paint
) {
    val rx = leftMargin + room.startCol * tileW
    val ry = surfaceH + room.floor * floorH
    val rw = room.width * tileW
    val rh = floorH

    if (room.type == RoomType.ELEVATOR) {
        drawRect(Color(0xFF141519), Offset(rx + 4f * density, ry), Size(rw - 8f * density, rh))
        drawLine(Color(0xFF3F434D), Offset(rx + 16f * density, ry), Offset(rx + 16f * density, ry + rh), 2.5f * density)
        drawLine(Color(0xFF3F434D), Offset(rx + rw - 16f * density, ry), Offset(rx + rw - 16f * density, ry + rh), 2.5f * density)
        drawLine(Color(0xFF71717A), Offset(rx + rw * 0.5f, ry), Offset(rx + rw * 0.5f, ry + rh), 1.8f * density)
        drawRect(Color(0xFF2C2C33), Offset(rx + 4f * density, ry), Size(rw - 8f * density, rh), style = Stroke(2f * density))

        val riding = state.survivors.firstOrNull {
            it.state == SurvivorState.RIDING_ELEVATOR && abs(it.worldFloor - room.floor) < 0.65f
        }
        if (riding != null || room.floor == 0) {
            val cabOffsetY = if (riding != null) (riding.worldFloor - room.floor) * floorH else 0f
            val cy = ry + cabOffsetY + 9f * density
            drawRoundRect(
                color = Color(0xFF24262E),
                topLeft = Offset(rx + 20f * density, cy),
                size = Size(rw - 40f * density, rh - 16f * density),
                cornerRadius = CornerRadius(4f * density)
            )
            drawRoundRect(
                color = Color(0xFFF38020).copy(alpha = 0.75f),
                topLeft = Offset(rx + 20f * density, cy),
                size = Size(rw - 40f * density, rh - 16f * density),
                cornerRadius = CornerRadius(4f * density),
                style = Stroke(1.8f * density)
            )
        }
        return
    }

    val bmp = assets.get(room.type.drawableKey)
    val pad = 3.5f * density
    if (bmp != null) {
        if (room.width == 1) {
            drawImage(
                image = bmp,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(bmp.width, bmp.height),
                dstOffset = IntOffset((rx + pad).toInt(), (ry + pad).toInt()),
                dstSize = IntSize((rw - pad * 2).toInt(), (rh - pad * 2).toInt())
            )
        } else {
            val segW = (rw - pad * 2) / room.width
            for (seg in 0 until room.width) {
                drawImage(
                    image = bmp,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(bmp.width, bmp.height),
                    dstOffset = IntOffset((rx + pad + seg * segW).toInt(), (ry + pad).toInt()),
                    dstSize = IntSize(segW.toInt() + 2, (rh - pad * 2).toInt())
                )
            }
        }
    } else {
        drawRect(Color(0xFF1F2229), Offset(rx + pad, ry + pad), Size(rw - pad * 2, rh - pad * 2))
    }

    if (room.powered && !room.isClosed) {
        drawRoomLiveEffects(room, rx, ry, rw, rh, animTime, density)
    } else if (!room.powered) {
        drawRect(Color.Black.copy(alpha = 0.68f), Offset(rx + pad, ry + pad), Size(rw - pad * 2, rh - pad * 2))
        val alertAlpha = 0.16f + 0.16f * sin(animTime * 6f)
        drawRect(Color(0xFFEF4444).copy(alpha = alertAlpha), Offset(rx + pad, ry + pad), Size(rw - pad * 2, rh - pad * 2))
    } else if (room.isClosed) {
        drawRect(Color.Black.copy(alpha = 0.50f), Offset(rx + pad, ry + pad), Size(rw - pad * 2, rh - pad * 2))
    }

    // Structural framing, recessed 2.5D bevels & rivets
    drawRect(
        brush = Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent)),
        topLeft = Offset(rx + pad, ry + pad),
        size = Size(rw - pad * 2, 20f * density)
    )
    // Left & right 2.5D bulkhead depth shadows
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.42f), Color.Transparent)),
        topLeft = Offset(rx + pad, ry + pad),
        size = Size(12f * density, rh - pad * 2)
    )
    drawRect(
        brush = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f))),
        topLeft = Offset(rx + rw - pad - 12f * density, ry + pad),
        size = Size(12f * density, rh - pad * 2)
    )
    // Heavy steel floor girder with rivets
    drawRect(Color(0xFF17191F), Offset(rx, ry + rh - 8f * density), Size(rw, 8f * density))
    drawLine(Color(0xFF454A58), Offset(rx, ry + rh - 8f * density), Offset(rx + rw, ry + rh - 8f * density), 1.4f * density)
    val rivetSpacing = 22f * density
    var rvx = rx + 10f * density
    while (rvx < rx + rw - 8f * density) {
        drawCircle(Color(0xFF525866), 1.2f * density, Offset(rvx, ry + rh - 4f * density))
        rvx += rivetSpacing
    }
    // Ceiling beam
    drawRect(Color(0xFF1A1C24), Offset(rx, ry), Size(rw, 5.5f * density))

    val deptColor = Color(room.type.department?.accentHex ?: 0xFFF38020)
    val borderColor = when {
        room.incident != null -> Color(0xFFEF4444)
        isSelected -> Color(0xFFFAAD3F)
        room.needsRepair -> Color(0xFFF59E0B)
        else -> Color(0xFF343844)
    }
    drawRect(
        color = borderColor,
        topLeft = Offset(rx + 1.5f * density, ry + 1.5f * density),
        size = Size(rw - 3f * density, rh - 3f * density),
        style = Stroke(width = (if (isSelected || room.incident != null) 2.6f else 1.6f) * density)
    )

    // Sleek translucent pill header badge (clean AAA typography!)
    val stars = "★".repeat(room.level)
    val headerText = "${room.type.title.uppercase()} $stars"
    val pillW = (headerText.length * 5.6f + 16f) * density
    val pillH = 14.5f * density
    drawRoundRect(
        color = Color(0xFF0E0F13).copy(alpha = 0.82f),
        topLeft = Offset(rx + 6f * density, ry + 6f * density),
        size = Size(pillW.coerceAtMost(rw - 12f * density), pillH),
        cornerRadius = CornerRadius(4f * density)
    )
    drawCircle(deptColor, 2.2f * density, Offset(rx + 11.5f * density, ry + 13.2f * density))
    drawContext.canvas.nativeCanvas.drawText(
        headerText,
        rx + 16.5f * density,
        ry + 16.2f * density,
        roomTagPaint
    )

    // Structural integrity bar if damaged (<100%)
    if (room.needsRepair && room.incident == null) {
        val intFrac = (room.integrity / 100f).coerceIn(0f, 1f)
        val bw = 46f * density
        val bx = rx + rw - bw - 8f * density
        val by = ry + 9f * density
        drawRoundRect(Color(0xFF0E0F13).copy(alpha = 0.85f), Offset(bx - 2f * density, by - 2f * density), Size(bw + 4f * density, 9f * density), CornerRadius(3f * density))
        drawRect(Color(0xFFF59E0B), Offset(bx, by), Size(bw * intFrac, 5f * density))
        // Subtle repair sparks
        val spPhase = (animTime * 3.5f) % 1f
        drawCircle(Color(0xFFFAAD3F).copy(alpha = 1f - spPhase), 2f * density, Offset(rx + rw * 0.65f, ry + rh * 0.55f - spPhase * 14f * density))
    }

    if (room.productionProgress > 0.01f && !room.readyToCollect && room.incident == null) {
        val barW = (rw - 12f * density) * room.productionProgress.coerceIn(0f, 1f)
        val barColor = when (room.type) {
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR -> Color(0xFFFAAD3F)
            RoomType.WATER_PURIFIER -> Color(0xFF38BDF8)
            RoomType.HYDRO_FARM -> Color(0xFF22C55E)
            RoomType.ATMO_SCRUBBER -> Color(0xFF2DD4BF)
            else -> Color(0xFFF38020)
        }
        drawRect(Color(0xFF121214), Offset(rx + 6f * density, ry + rh - 5f * density), Size(rw - 12f * density, 3f * density))
        drawRect(barColor, Offset(rx + 6f * density, ry + rh - 5f * density), Size(barW, 3f * density))
    }

    val incident = room.incident
    if (incident != null) {
        drawIncidentEffects(incident, rx, ry, rw, rh, animTime, density)
    }

    // Status overlay badges for OFFLINE (No Power), CLOSED (Kitchen empty), or UNSTAFFED
    if (incident == null) {
        val workersCount = state.survivors.count { it.assignedRoomId == room.id && it.emergencyRoomId == null }
        val isProducerRoom = room.type in setOf(
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR, RoomType.WATER_PURIFIER,
            RoomType.HYDRO_FARM, RoomType.ATMO_SCRUBBER, RoomType.MED_BAY,
            RoomType.BIO_LAB, RoomType.FORGE_WORKSHOP
        )
        val statusBadge: Pair<String, Color>? = when {
            !room.powered -> "NO POWER" to Color(0xFFEF4444)
            room.isClosed -> "CLOSED • NO FOOD" to Color(0xFFFAAD3F)
            isProducerRoom && workersCount == 0 -> "UNSTAFFED" to Color(0xFFA1A1AA)
            else -> null
        }
        if (statusBadge != null) {
            val (txt, col) = statusBadge
            val bw = (txt.length * 5.8f + 16f) * density
            val bh = 16f * density
            val bx = rx + rw * 0.5f - bw * 0.5f
            val by = ry + rh * 0.5f - bh * 0.5f
            drawRoundRect(Color(0xFF0E0F13).copy(alpha = 0.90f), Offset(bx, by), Size(bw, bh), CornerRadius(5f * density))
            drawRoundRect(col, Offset(bx, by), Size(bw, bh), CornerRadius(5f * density), style = Stroke(1.4f * density))
            badgePaint.textSize = 8.5f * density
            badgePaint.color = col.toArgb()
            drawContext.canvas.nativeCanvas.drawText(txt, rx + rw * 0.5f, by + 11.2f * density, badgePaint)
            badgePaint.color = android.graphics.Color.parseColor("#121214")
        }
    }

    if (room.readyToCollect && incident == null) {
        val bob = sin(animTime * 5.2f) * 4f * density
        val cx = rx + rw * 0.5f
        val cy = ry + rh * 0.48f + bob
        val (badgeColor, symbol) = when (room.type) {
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR -> Color(0xFFFAAD3F) to "⚡"
            RoomType.WATER_PURIFIER -> Color(0xFF38BDF8) to "💧"
            RoomType.HYDRO_FARM -> Color(0xFF22C55E) to "🌿"
            RoomType.ATMO_SCRUBBER -> Color(0xFF2DD4BF) to "O₂"
            RoomType.MED_BAY -> Color(0xFF4ADE80) to "✚"
            RoomType.BIO_LAB -> Color(0xFFA78BFA) to "☢"
            RoomType.FORGE_WORKSHOP -> Color(0xFFF38020) to "⚙"
            else -> Color(0xFFF38020) to "+"
        }
        drawCircle(badgeColor.copy(alpha = 0.3f), radius = 24f * density, center = Offset(cx, cy))
        drawCircle(badgeColor, radius = 17f * density, center = Offset(cx, cy))
        drawCircle(Color.White.copy(alpha = 0.8f), radius = 17f * density, center = Offset(cx, cy), style = Stroke(2f * density))
        badgePaint.textSize = 14f * density
        drawContext.canvas.nativeCanvas.drawText(symbol, cx, cy + 5f * density, badgePaint)
    }
}

private fun DrawScope.drawRoomLiveEffects(
    room: BunkerRoom,
    rx: Float,
    ry: Float,
    rw: Float,
    rh: Float,
    t: Float,
    density: Float
) {
    when (room.type) {
        RoomType.POWER_TURBINE, RoomType.GEO_REACTOR -> {
            val glow = 0.14f + 0.08f * sin(t * 7f)
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFFF38020).copy(alpha = glow * 2f), Color.Transparent)),
                radius = rh * 0.7f,
                center = Offset(rx + rw * 0.5f, ry + rh * 0.5f)
            )
            val angle = (t * 140f) % 360f
            drawArc(
                color = Color(0xFFFAAD3F).copy(alpha = 0.65f),
                startAngle = angle,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(rx + rw * 0.5f - 12f * density, ry + rh * 0.38f),
                size = Size(24f * density, 24f * density),
                style = Stroke(2.2f * density)
            )
        }
        RoomType.WATER_PURIFIER -> {
            for (b in 0 until 6) {
                val bx = rx + 16f * density + ((b * 32f * density) % (rw - 32f * density).coerceAtLeast(10f))
                val progress = ((t * 0.45f + b * 0.23f) % 1f)
                val by = ry + rh - 12f * density - progress * (rh - 24f * density)
                drawCircle(
                    color = Color(0xFF7DD3FC).copy(alpha = (1f - progress) * 0.7f),
                    radius = (1.6f + (b % 3) * 0.6f) * density,
                    center = Offset(bx, by)
                )
            }
        }
        RoomType.HYDRO_FARM -> {
            val pulse = 0.11f + 0.05f * sin(t * 3.2f)
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFE879F9).copy(alpha = pulse), Color.Transparent)),
                topLeft = Offset(rx + 6f * density, ry + 6f * density),
                size = Size(rw - 12f * density, rh * 0.6f)
            )
        }
        RoomType.FORGE_WORKSHOP -> {
            for (sp in 0 until 5) {
                val phase = (t * 2.2f + sp * 0.41f) % 1f
                val sx = rx + rw * 0.45f + cos(sp * 1.4f) * phase * 28f * density
                val sy = ry + rh * 0.58f - sin(phase * PI.toFloat()) * 18f * density
                drawCircle(Color(0xFFFAAD3F).copy(alpha = 1f - phase), 1.6f * density, Offset(sx, sy))
            }
        }
        RoomType.COMMS_ARRAY, RoomType.ATMO_SCRUBBER -> {
            val rad = ((t * 0.65f) % 1f) * 22f * density
            drawCircle(
                color = Color(0xFF2DD4BF).copy(alpha = (1f - rad / (22f * density)) * 0.65f),
                radius = rad,
                center = Offset(rx + rw * 0.72f, ry + rh * 0.48f),
                style = Stroke(1.6f * density)
            )
        }
        else -> {
            drawRect(
                brush = Brush.verticalGradient(listOf(Color(0xFFFAAD3F).copy(alpha = 0.08f), Color.Transparent)),
                topLeft = Offset(rx + 8f * density, ry + 6f * density),
                size = Size(rw - 16f * density, rh * 0.5f)
            )
        }
    }
}

private fun DrawScope.drawIncidentEffects(
    incident: RoomIncident,
    rx: Float,
    ry: Float,
    rw: Float,
    rh: Float,
    t: Float,
    density: Float
) {
    val strobe = 0.14f + 0.14f * sin(t * 10f)
    drawRect(Color(0xFFEF4444).copy(alpha = strobe), Offset(rx + 3f * density, ry + 3f * density), Size(rw - 6f * density, rh - 6f * density))

    when (incident.type) {
        IncidentType.FIRE -> {
            for (i in 0 until 6) {
                val fx = rx + 16f * density + (i.toFloat() / 5f) * (rw - 32f * density)
                val fh = (18f + 11f * sin(t * 11f + i * 1.7f)) * density
                drawOval(Color(0xFFF38020).copy(alpha = 0.85f), Offset(fx - 8f * density, ry + rh - 8f * density - fh), Size(16f * density, fh))
                drawOval(Color(0xFFFACC15).copy(alpha = 0.9f), Offset(fx - 4f * density, ry + rh - 8f * density - fh * 0.65f), Size(8f * density, fh * 0.65f))
            }
        }
        IncidentType.CRAWLERS -> {
            val count = incident.enemyCount.coerceIn(1, 4)
            for (i in 0 until count) {
                val ex = rx + 24f * density + ((i + 0.5f) / count) * (rw - 48f * density) + sin(t * 5f + i * 2f) * 10f * density
                val ey = ry + rh - 14f * density
                // Segmented armored biomechanical crawler with scuttling legs
                for (leg in -1..1) {
                    val lSwing = sin(t * 14f + leg + i) * 2.5f * density
                    drawLine(Color(0xFF7F1D1D), Offset(ex + leg * 5f * density, ey - 2f * density), Offset(ex + leg * 7f * density + lSwing, ey + 4f * density), 1.6f * density)
                }
                drawOval(Color(0xFF991B1B), Offset(ex - 11f * density, ey - 8f * density), Size(22f * density, 11f * density))
                drawOval(Color(0xFFDC2626), Offset(ex - 7f * density, ey - 7f * density), Size(14f * density, 6f * density))
                drawCircle(Color(0xFFFACC15), 1.8f * density, Offset(ex - 5f * density, ey - 4f * density))
                drawCircle(Color(0xFFFACC15), 1.8f * density, Offset(ex + 5f * density, ey - 4f * density))
            }
        }
        IncidentType.RAIDERS -> {
            val count = incident.enemyCount.coerceIn(1, 3)
            for (i in 0 until count) {
                val ex = rx + 28f * density + ((i + 0.5f) / count) * (rw - 56f * density) + sin(t * 3.5f + i) * 7f * density
                val ey = ry + rh - 10f * density
                // Armored wasteland marauder silhouette with red visor & rifle
                drawLine(Color(0xFF18181B), Offset(ex - 3f * density, ey - 10f * density), Offset(ex - 4f * density, ey), 3f * density)
                drawLine(Color(0xFF18181B), Offset(ex + 3f * density, ey - 10f * density), Offset(ex + 4f * density, ey), 3f * density)
                drawRoundRect(Color(0xFF450A0A), Offset(ex - 6.5f * density, ey - 24f * density), Size(13f * density, 15f * density), CornerRadius(3f * density))
                drawCircle(Color(0xFF27272A), 5.8f * density, Offset(ex, ey - 30f * density))
                drawRect(Color(0xFFEF4444), Offset(ex - 4f * density, ey - 31.5f * density), Size(8f * density, 2.5f * density))
                drawLine(Color(0xFF71717A), Offset(ex - 12f * density, ey - 18f * density), Offset(ex + 5f * density, ey - 18f * density), 2.5f * density)
            }
        }
        IncidentType.SURGE -> {
            val midY = ry + rh * 0.5f
            val path = Path().apply {
                moveTo(rx + 10f * density, midY)
                for (s in 1..6) {
                    val sx = rx + 10f * density + (s / 6f) * (rw - 20f * density)
                    val sy = midY + sin(t * 28f + s * 3f) * 14f * density
                    lineTo(sx, sy)
                }
            }
            drawPath(path, Color(0xFF38BDF8), style = Stroke(2.4f * density))
        }
    }

    val pct = (incident.hp / incident.maxHp).coerceIn(0f, 1f)
    drawRect(Color(0xFF121214), Offset(rx + 10f * density, ry + 18f * density), Size(rw - 20f * density, 5.5f * density))
    drawRect(Color(0xFFEF4444), Offset(rx + 10f * density, ry + 18f * density), Size((rw - 20f * density) * pct, 5.5f * density))
}

private fun DrawScope.drawSurvivorCharacter(
    sv: Survivor,
    roomType: RoomType?,
    assets: BunkerAssetCache,
    cx: Float,
    footY: Float,
    animTime: Float,
    density: Float,
    badgePaint: Paint,
    labelPaint: Paint,
    isWaiting: Boolean
) {
    val isCryo = sv.state == SurvivorState.CRYOSLEEP
    val isWalking = sv.state == SurvivorState.WALKING
    val isWorking = sv.state == SurvivorState.WORKING || sv.state == SurvivorState.REPAIRING
    val isIdleWaiting = sv.state == SurvivorState.IDLE_WAITING

    val bob = when {
        isWalking -> abs(sin(sv.animPhase)) * 2.4f * density
        else -> 0f
    }
    val tiltDeg = when {
        isWalking -> sin(sv.animPhase) * 3.0f
        else -> 0f
    }
    val y = footY - bob

    // Ground contact shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.48f),
        topLeft = Offset(cx - 12f * density, footY - 3f * density),
        size = Size(24f * density, 6f * density)
    )

    // Render crisp painted full-body character sprite!
    val sprite = assets.get(sv.spriteKey())
    val charH = 56f * density
    if (sprite != null) {
        val aspect = sprite.width.toFloat() / sprite.height.toFloat().coerceAtLeast(1f)
        val charW = charH * aspect
        withTransform({
            translate(left = cx, top = y)
            if (!isIdleWaiting && !isCryo && !sv.facingRight) scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
            if (tiltDeg != 0f) rotate(degrees = tiltDeg, pivot = Offset.Zero)
        }) {
            drawImage(
                image = sprite,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(sprite.width, sprite.height),
                dstOffset = IntOffset((-charW * 0.5f).toInt(), (-charH).toInt()),
                dstSize = IntSize(charW.toInt().coerceAtLeast(1), charH.toInt().coerceAtLeast(1)),
                alpha = if (isCryo) 0.72f else 1f
            )
        }
    }

    // Room-specific active workstation effects so working crew look visibly busy!
    if (isWorking && !isWaiting) {
        val dir = if (sv.facingRight) 1f else -1f
        val wx = cx + dir * 13f * density
        val wy = y - 28f * density
        when (roomType) {
            RoomType.POWER_TURBINE, RoomType.GEO_REACTOR, RoomType.FORGE_WORKSHOP -> {
                // Rhythmic welding / console sparks
                val sp = (animTime * 3.2f + sv.worldX) % 1f
                if (sp < 0.65f) {
                    drawCircle(Color(0xFFFAAD3F).copy(alpha = (1f - sp) * 0.85f), 2.2f * density, Offset(wx + dir * sp * 8f * density, wy - sp * 9f * density))
                    drawCircle(Color(0xFFFEF08A).copy(alpha = (1f - sp) * 0.9f), 1.4f * density, Offset(wx + dir * sp * 5f * density, wy + sp * 4f * density))
                }
            }
            RoomType.HYDRO_FARM -> {
                // Warm rising cooking steam puffs at the stove
                for (p in 0..1) {
                    val ph = (animTime * 1.1f + p * 0.5f + sv.worldX) % 1f
                    drawCircle(
                        color = Color(0xFFF4F4F5).copy(alpha = (1f - ph) * 0.45f),
                        radius = (2.0f + ph * 3.2f) * density,
                        center = Offset(wx + sin(animTime * 4f + p) * 2f * density, wy - ph * 16f * density)
                    )
                }
            }
            RoomType.WATER_PURIFIER, RoomType.ATMO_SCRUBBER -> {
                // Valve mist / cyan pressure pulse
                val ph = (animTime * 1.6f + sv.worldX) % 1f
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = (1f - ph) * 0.65f),
                    radius = (2f + ph * 5f) * density,
                    center = Offset(wx, wy),
                    style = Stroke(1.3f * density)
                )
            }
            RoomType.MED_BAY, RoomType.BIO_LAB, RoomType.COMMS_ARRAY -> {
                // Pulsing holo-terminal glow in front of worker
                val glow = 0.25f + 0.22f * sin(animTime * 6f + sv.worldX)
                val col = if (roomType == RoomType.BIO_LAB) Color(0xFFA78BFA) else Color(0xFF2DD4BF)
                drawRoundRect(
                    color = col.copy(alpha = glow),
                    topLeft = Offset(wx - 4f * density, wy - 5f * density),
                    size = Size(8f * density, 9f * density),
                    cornerRadius = CornerRadius(2f * density)
                )
            }
            else -> Unit
        }
    }

    // Emergency Cryosleep stasis capsule overlay
    if (isCryo) {
        val podW = 28f * density
        val podH = 60f * density
        val px = cx - podW * 0.5f
        val py = footY - podH + 1f * density
        val frostPulse = 0.20f + 0.12f * sin(animTime * 3.0f + sv.worldX)
        drawRoundRect(
            color = Color(0xFF38BDF8).copy(alpha = frostPulse),
            topLeft = Offset(px, py),
            size = Size(podW, podH),
            cornerRadius = CornerRadius(12f * density)
        )
        drawRoundRect(
            color = Color(0xFF7DD3FC).copy(alpha = 0.85f),
            topLeft = Offset(px, py),
            size = Size(podW, podH),
            cornerRadius = CornerRadius(12f * density),
            style = Stroke(1.8f * density)
        )
        // Metallic pod base & cap
        drawRoundRect(Color(0xFF1E293B), Offset(px - 1f * density, footY - 5f * density), Size(podW + 2f * density, 6f * density), CornerRadius(3f * density))
        drawRoundRect(Color(0xFF1E293B), Offset(px + 2f * density, py - 2f * density), Size(podW - 4f * density, 5f * density), CornerRadius(3f * density))

        // CRYO badge above capsule
        val by = py - 14f * density
        drawRoundRect(Color(0xFF0E1726).copy(alpha = 0.92f), Offset(cx - 18f * density, by), Size(36f * density, 12f * density), CornerRadius(6f * density))
        drawRoundRect(Color(0xFF38BDF8), Offset(cx - 18f * density, by), Size(36f * density, 12f * density), CornerRadius(6f * density), style = Stroke(1.2f * density))
        badgePaint.textSize = 7.5f * density
        badgePaint.color = android.graphics.Color.parseColor("#38BDF8")
        drawContext.canvas.nativeCanvas.drawText("CRYO", cx, by + 8.8f * density, badgePaint)
        badgePaint.color = android.graphics.Color.parseColor("#121214")
    }

    // Compact status popup bubble above each survivor's head (Green = working action, Yellow = waiting)
    if (!isWaiting && !isCryo && !isWalking && sv.state != SurvivorState.RIDING_ELEVATOR && sv.speechBubble == null) {
        val statusPair: Pair<String, Int>? = when (sv.state) {
            SurvivorState.REPAIRING -> "Repairing" to android.graphics.Color.parseColor("#4ADE80")
            SurvivorState.FIGHTING -> "Fighting" to android.graphics.Color.parseColor("#EF4444")
            SurvivorState.IDLE_WAITING -> "Waiting" to android.graphics.Color.parseColor("#FACC15")
            SurvivorState.WORKING -> {
                val actionText = when (roomType) {
                    RoomType.POWER_TURBINE -> "Powering"
                    RoomType.GEO_REACTOR -> "Reactor"
                    RoomType.WATER_PURIFIER -> "Filtering"
                    RoomType.HYDRO_FARM -> "Cooking"
                    RoomType.ATMO_SCRUBBER -> "Scrubbing"
                    RoomType.MED_BAY -> "Med-Gel"
                    RoomType.BIO_LAB -> "Research"
                    RoomType.FORGE_WORKSHOP -> "Forging"
                    RoomType.COMMS_ARRAY -> "Scanning"
                    RoomType.BLAST_GATE -> "Guarding"
                    RoomType.STORAGE_VAULT -> "Sorting"
                    else -> "On Duty"
                }
                actionText to android.graphics.Color.parseColor("#4ADE80")
            }
            else -> null
        }
        if (statusPair != null) {
            val (txt, textColorInt) = statusPair
            val bubbleW = (txt.length * 4.3f + 10f) * density
            val bubbleH = 11.5f * density
            val bx = cx - bubbleW * 0.5f
            val by = y - charH - (if (sv.rank != CommandRank.OPERATIVE) 24f else 15f) * density
            drawRoundRect(
                color = Color(0xFF0E0F13).copy(alpha = 0.88f),
                topLeft = Offset(bx, by),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(4.5f * density)
            )
            drawRoundRect(
                color = Color(textColorInt).copy(alpha = 0.72f),
                topLeft = Offset(bx, by),
                size = Size(bubbleW, bubbleH),
                cornerRadius = CornerRadius(4.5f * density),
                style = Stroke(0.9f * density)
            )
            badgePaint.textSize = 7.2f * density
            badgePaint.color = textColorInt
            drawContext.canvas.nativeCanvas.drawText(txt, cx, by + 8.3f * density, badgePaint)
            badgePaint.color = android.graphics.Color.parseColor("#121214")
        }
    }

    // Combat muzzle flash when fighting
    if (sv.state == SurvivorState.FIGHTING) {
        val dir = if (sv.facingRight) 1f else -1f
        if (sin(animTime * 24f + sv.worldX) > 0.25f) {
            drawCircle(Color(0xFFFAAD3F).copy(alpha = 0.5f), 8f * density, Offset(cx + dir * 18f * density, y - 32f * density))
            drawCircle(Color(0xFFFEF08A), 4f * density, Offset(cx + dir * 18f * density, y - 32f * density))
        }
    }

    // Leadership insignia floating cleanly above Director, Deputy, and Dept Chiefs
    if (sv.rank != CommandRank.OPERATIVE && !isWaiting) {
        val rankColor = Color(sv.rank.colorHex)
        val iy = y - charH - 6f * density
        drawCircle(Color(0xFF121214).copy(alpha = 0.88f), 6f * density, Offset(cx, iy))
        drawCircle(rankColor, 6f * density, Offset(cx, iy), style = Stroke(1.4f * density))
        val sym = when (sv.rank) {
            CommandRank.DIRECTOR -> "★"
            CommandRank.DEPUTY -> "◆"
            CommandRank.DEPT_CHIEF -> "▲"
            CommandRank.OPERATIVE -> ""
        }
        badgePaint.textSize = 8f * density
        badgePaint.color = sv.rank.colorHex.toInt()
        drawContext.canvas.nativeCanvas.drawText(sym, cx, iy + 2.8f * density, badgePaint)
        badgePaint.color = android.graphics.Color.parseColor("#121214")
    }

    // Mini HP + Radiation bar if injured
    if (sv.hp < sv.maxHp - 1f || sv.radiation > 1f) {
        val bw = 22f * density
        val bx = cx - bw / 2f
        val by = y - charH - 14f * density
        drawRect(Color(0xFF121214), Offset(bx, by), Size(bw, 3.2f * density))
        val hpFrac = (sv.hp / sv.maxHp).coerceIn(0f, 1f)
        val radFrac = (sv.radiation / sv.maxHp).coerceIn(0f, 1f)
        drawRect(Color(0xFF22C55E), Offset(bx, by), Size(bw * hpFrac, 3.2f * density))
        if (radFrac > 0.01f) {
            drawRect(Color(0xFFEF4444), Offset(bx + bw * (1f - radFrac), by), Size(bw * radFrac, 3.2f * density))
        }
    }

    // Pending Level-Up golden badge
    if (sv.pendingLevelUp) {
        val bounce = sin(animTime * 6f) * 2.5f * density
        val by = y - charH - 16f * density + bounce
        drawCircle(Color(0xFFFACC15), 8.5f * density, Offset(cx, by))
        badgePaint.textSize = 9.5f * density
        drawContext.canvas.nativeCanvas.drawText("▲", cx, by + 3.2f * density, badgePaint)
    }

    // Waiting at Blast Gate badge
    if (isWaiting) {
        val bounce = sin(animTime * 4.5f) * 2.5f * density
        val by = y - charH - 12f * density + bounce
        drawRoundRect(
            color = Color(0xFFF38020),
            topLeft = Offset(cx - 21f * density, by - 9f * density),
            size = Size(42f * density, 15f * density),
            cornerRadius = CornerRadius(7f * density)
        )
        badgePaint.textSize = 8f * density
        drawContext.canvas.nativeCanvas.drawText("ADMIT", cx, by + 1.5f * density, badgePaint)
    }

    if (sv.speechBubble != null) {
        labelPaint.textSize = 9.5f * density
        labelPaint.color = android.graphics.Color.parseColor("#F4F4F5")
        drawContext.canvas.nativeCanvas.drawText(sv.speechBubble, cx, y - charH - 16f * density, labelPaint)
    }
}
