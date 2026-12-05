package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.emulator.InputTelemetrySnapshot
import com.example.emulator.ThirdPersonInputTranslator
import com.example.model.CameraSettings
import com.example.model.ControlElementId
import com.example.model.HudControlLayout
import com.example.ui.theme.AnimusCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonGlow
import com.example.ui.theme.FrostedHudGlass
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateMuted
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Modern third-person touch overlay with strict per-pointer isolation:
 * - Left 360° analog stick tracks only pointers starting on the stick.
 * - Right circular camera touchpad tracks only pointers starting inside the pad,
 *   preventing accidental camera jumps when tapping Attack/Jump/Grab/Sprint/Interact.
 * - Also powers the drag-and-drop HUD Layout Editor when [editMode] is true.
 */
@Composable
fun ThirdPersonHudOverlay(
    layouts: Map<ControlElementId, HudControlLayout>,
    cameraSettings: CameraSettings,
    discId: String,
    translator: ThirdPersonInputTranslator?,
    telemetry: InputTelemetrySnapshot,
    editMode: Boolean = false,
    selectedControlId: ControlElementId? = null,
    onSelectControl: (ControlElementId) -> Unit = {},
    onDragControl: (ControlElementId, Float, Float) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val containerH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

        // Render Camera Pad first (lowest z-order) so gameplay buttons positioned inside or near it
        // cleanly intercept their own pointer events without leaking touches to the camera pad.
        layouts[ControlElementId.CAMERA_PAD]?.takeIf { it.visible || editMode }?.let { layout ->
            val padSize = (188.dp * layout.scale)
            val padPx = with(density) { padSize.toPx() }
            val centerX = layout.xFraction * containerW
            val centerY = layout.yFraction * containerH

            CameraTouchPad(
                layout = layout,
                editMode = editMode,
                isSelected = selectedControlId == ControlElementId.CAMERA_PAD,
                velX = telemetry.cameraVelX,
                velY = telemetry.cameraVelY,
                modeLabel = telemetry.activeCameraModeLabel,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (centerX - padPx / 2f).roundToInt(),
                            (centerY - padPx / 2f).roundToInt()
                        )
                    }
                    .size(padSize)
                    .testTag("hud_camera_pad"),
                onSelect = { onSelectControl(ControlElementId.CAMERA_PAD) },
                onReposition = { dx, dy ->
                    onDragControl(
                        ControlElementId.CAMERA_PAD,
                        (layout.xFraction + dx / containerW).coerceIn(0.08f, 0.92f),
                        (layout.yFraction + dy / containerH).coerceIn(0.12f, 0.88f)
                    )
                },
                onCameraDelta = { dx, dy ->
                    translator?.updateCameraDrag(dx, dy, cameraSettings, discId)
                },
                onCameraEnd = {
                    translator?.endCameraDrag()
                }
            )
        }

        // Left 360° Virtual Movement Joystick
        layouts[ControlElementId.LEFT_STICK]?.takeIf { it.visible || editMode }?.let { layout ->
            val stickSize = (132.dp * layout.scale)
            val stickPx = with(density) { stickSize.toPx() }
            val centerX = layout.xFraction * containerW
            val centerY = layout.yFraction * containerH

            VirtualAnalogStick(
                layout = layout,
                editMode = editMode,
                isSelected = selectedControlId == ControlElementId.LEFT_STICK,
                stickX = telemetry.leftStickX,
                stickY = telemetry.leftStickY,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (centerX - stickPx / 2f).roundToInt(),
                            (centerY - stickPx / 2f).roundToInt()
                        )
                    }
                    .size(stickSize)
                    .testTag("hud_left_stick"),
                onSelect = { onSelectControl(ControlElementId.LEFT_STICK) },
                onReposition = { dx, dy ->
                    onDragControl(
                        ControlElementId.LEFT_STICK,
                        (layout.xFraction + dx / containerW).coerceIn(0.08f, 0.92f),
                        (layout.yFraction + dy / containerH).coerceIn(0.12f, 0.88f)
                    )
                },
                onStickMoved = { nx, ny ->
                    translator?.updateLeftStick(nx, ny, cameraSettings)
                }
            )
        }

        // Gameplay Action Buttons
        val actionIds = listOf(
            ControlElementId.BTN_ATTACK,
            ControlElementId.BTN_JUMP,
            ControlElementId.BTN_GRAB,
            ControlElementId.BTN_SPRINT,
            ControlElementId.BTN_INTERACT,
            ControlElementId.BTN_WEAPON,
            ControlElementId.BTN_CAMERA_RESET
        )

        actionIds.forEach { id ->
            val layout = layouts[id] ?: return@forEach
            if (!layout.visible && !editMode) return@forEach

            val baseDp = if (id == ControlElementId.BTN_ATTACK) 64.dp else 56.dp
            val btnSize = (baseDp * layout.scale).coerceAtLeast(48.dp)
            val btnPx = with(density) { btnSize.toPx() }
            val centerX = layout.xFraction * containerW
            val centerY = layout.yFraction * containerH

            TactileActionButton(
                layout = layout,
                icon = iconForControl(id),
                accent = accentForControl(id),
                editMode = editMode,
                isSelected = selectedControlId == id,
                weaponSlot = telemetry.activeWeaponSlot,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (centerX - btnPx / 2f).roundToInt(),
                            (centerY - btnPx / 2f).roundToInt()
                        )
                    }
                    .size(btnSize)
                    .testTag("hud_${id.name.lowercase()}"),
                onSelect = { onSelectControl(id) },
                onReposition = { dx, dy ->
                    onDragControl(
                        id,
                        (layout.xFraction + dx / containerW).coerceIn(0.05f, 0.95f),
                        (layout.yFraction + dy / containerH).coerceIn(0.08f, 0.92f)
                    )
                },
                onPressStateChanged = { pressed ->
                    translator?.onActionButtonChanged(id, pressed)
                }
            )
        }
    }
}

@Composable
private fun VirtualAnalogStick(
    layout: HudControlLayout,
    editMode: Boolean,
    isSelected: Boolean,
    stickX: Float,
    stickY: Float,
    modifier: Modifier,
    onSelect: () -> Unit,
    onReposition: (Float, Float) -> Unit,
    onStickMoved: (Float, Float) -> Unit
) {
    var activePointer by remember { mutableStateOf<PointerId?>(null) }

    val inputModifier = if (editMode) {
        Modifier.pointerInput(layout.id) {
            detectDragGestures(
                onDragStart = { onSelect() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onReposition(dragAmount.x, dragAmount.y)
                }
            )
        }
    } else {
        Modifier.pointerInput(layout.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                activePointer = down.id
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = (size.width / 2f) * 0.78f

                fun dispatch(pos: Offset) {
                    val dx = pos.x - center.x
                    val dy = pos.y - center.y
                    val dist = hypot(dx, dy).coerceAtLeast(0.001f)
                    val clamped = dist.coerceAtMost(maxRadius)
                    val nx = (dx / dist) * (clamped / maxRadius)
                    val ny = (dy / dist) * (clamped / maxRadius)
                    onStickMoved(nx, ny)
                }

                dispatch(down.position)
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == activePointer } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                    dispatch(change.position)
                }
                activePointer = null
                onStickMoved(0f, 0f)
            }
        }
    }

    Box(
        modifier = modifier
            .alpha(if (layout.visible) layout.alpha else 0.28f)
            .then(inputModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = FrostedHudGlass,
                radius = radius
            )
            drawCircle(
                color = if (isSelected) AnimusCyan else BorderSteel,
                radius = radius - 1.5.dp.toPx(),
                style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 1.5.dp.toPx())
            )
            // Inner deadzone / sprint ring guide
            drawCircle(
                color = SlateMuted.copy(alpha = 0.25f),
                radius = radius * 0.58f,
                style = Stroke(width = 1.dp.toPx())
            )

            // Thumb puck
            val puckOffset = Offset(
                x = center.x + stickX * radius * 0.56f,
                y = center.y + stickY * radius * 0.56f
            )
            drawCircle(
                color = if (activePointer != null) CrimsonBlade else ParchmentWhite.copy(alpha = 0.22f),
                radius = radius * 0.34f,
                center = puckOffset
            )
            drawCircle(
                color = if (activePointer != null) CrimsonGlow else ParchmentWhite.copy(alpha = 0.65f),
                radius = radius * 0.34f,
                center = puckOffset,
                style = Stroke(width = 1.8.dp.toPx())
            )
        }
    }
}

@Composable
private fun CameraTouchPad(
    layout: HudControlLayout,
    editMode: Boolean,
    isSelected: Boolean,
    velX: Float,
    velY: Float,
    modeLabel: String,
    modifier: Modifier,
    onSelect: () -> Unit,
    onReposition: (Float, Float) -> Unit,
    onCameraDelta: (Float, Float) -> Unit,
    onCameraEnd: () -> Unit
) {
    var dragging by remember { mutableStateOf(false) }

    val inputModifier = if (editMode) {
        Modifier.pointerInput(layout.id) {
            detectDragGestures(
                onDragStart = { onSelect() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onReposition(dragAmount.x, dragAmount.y)
                }
            )
        }
    } else {
        Modifier.pointerInput(layout.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true)
                down.consume()
                val trackedId = down.id
                dragging = true
                var lastPos = down.position

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == trackedId } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    val delta = change.position - lastPos
                    lastPos = change.position
                    change.consume()
                    onCameraDelta(delta.x, delta.y)
                }
                dragging = false
                onCameraEnd()
            }
        }
    }

    Box(
        modifier = modifier
            .alpha(if (layout.visible) layout.alpha else 0.25f)
            .then(inputModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = if (dragging) CrimsonDeep.copy(alpha = 0.25f) else FrostedHudGlass.copy(alpha = 0.45f),
                radius = radius
            )
            drawCircle(
                color = when {
                    isSelected -> AnimusCyan
                    dragging -> CrimsonGlow
                    else -> BorderSteel.copy(alpha = 0.75f)
                },
                radius = radius - 1.5.dp.toPx(),
                style = Stroke(width = if (isSelected || dragging) 2.dp.toPx() else 1.2.dp.toPx())
            )
            // Subtle Animus crosshair ticks
            val tick = 10.dp.toPx()
            drawLine(SlateMuted.copy(alpha = 0.35f), Offset(center.x - tick, center.y), Offset(center.x + tick, center.y), 1.dp.toPx())
            drawLine(SlateMuted.copy(alpha = 0.35f), Offset(center.x, center.y - tick), Offset(center.x, center.y + tick), 1.dp.toPx())

            if (dragging) {
                val vectorTip = Offset(
                    x = (center.x + velX * radius * 0.65f).coerceIn(12f, size.width - 12f),
                    y = (center.y + velY * radius * 0.65f).coerceIn(12f, size.height - 12f)
                )
                drawLine(AnimusCyan, center, vectorTip, strokeWidth = 2.dp.toPx())
                drawCircle(AnimusCyan, radius = 5.dp.toPx(), center = vectorTip)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Camera Touchpad",
                tint = SlateMuted.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (editMode) "CAMERA ZONE" else modeLabel.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted.copy(alpha = 0.7f),
                fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun TactileActionButton(
    layout: HudControlLayout,
    icon: ImageVector,
    accent: Color,
    editMode: Boolean,
    isSelected: Boolean,
    weaponSlot: Int,
    modifier: Modifier,
    onSelect: () -> Unit,
    onReposition: (Float, Float) -> Unit,
    onPressStateChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    val inputModifier = if (editMode) {
        Modifier.pointerInput(layout.id) {
            detectDragGestures(
                onDragStart = { onSelect() },
                onDrag = { change, dragAmount ->
                    change.consume()
                    onReposition(dragAmount.x, dragAmount.y)
                }
            )
        }
    } else {
        Modifier.pointerInput(layout.id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                pressed = true
                onPressStateChanged(true)
                val trackedId = down.id
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == trackedId } ?: break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    change.consume()
                }
                pressed = false
                onPressStateChanged(false)
            }
        }
    }

    val badge = if (layout.id == ControlElementId.BTN_WEAPON) {
        "WPN ${weaponSlot + 1}"
    } else {
        layout.id.shortBadge
    }

    Box(
        modifier = modifier
            .alpha(if (layout.visible) layout.alpha else 0.25f)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.82f) else FrostedHudGlass)
            .border(
                width = if (isSelected) 2.5.dp else 1.5.dp,
                color = when {
                    isSelected -> AnimusCyan
                    pressed -> ParchmentWhite
                    else -> accent.copy(alpha = 0.8f)
                },
                shape = CircleShape
            )
            .then(inputModifier),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = layout.id.defaultLabel,
                tint = ParchmentWhite,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = ParchmentWhite,
                fontSize = 9.sp
            )
        }
    }
}

private fun iconForControl(id: ControlElementId): ImageVector = when (id) {
    ControlElementId.BTN_ATTACK -> Icons.Rounded.SportsMartialArts
    ControlElementId.BTN_JUMP -> Icons.Rounded.Bolt
    ControlElementId.BTN_GRAB -> Icons.Rounded.PanTool
    ControlElementId.BTN_SPRINT -> Icons.Rounded.DirectionsRun
    ControlElementId.BTN_INTERACT -> Icons.Rounded.Visibility
    ControlElementId.BTN_WEAPON -> Icons.Rounded.Hardware
    ControlElementId.BTN_CAMERA_RESET -> Icons.Rounded.CenterFocusStrong
    else -> Icons.Rounded.CameraAlt
}

private fun accentForControl(id: ControlElementId): Color = when (id) {
    ControlElementId.BTN_ATTACK -> CrimsonBlade
    ControlElementId.BTN_JUMP -> AnimusCyan
    ControlElementId.BTN_SPRINT -> CrimsonGlow
    ControlElementId.BTN_CAMERA_RESET -> AnimusCyan
    else -> BorderSteel
}
