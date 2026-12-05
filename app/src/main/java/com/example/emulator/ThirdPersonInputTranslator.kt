package com.example.emulator

import com.example.model.CameraControlMode
import com.example.model.CameraSettings
import com.example.model.ControlElementId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.ppsspp.ppsspp.NativeApp
import kotlin.math.abs
import kotlin.math.hypot

data class InputTelemetrySnapshot(
    val leftStickX: Float = 0f,
    val leftStickY: Float = 0f,
    val cameraVelX: Float = 0f,
    val cameraVelY: Float = 0f,
    val activeWeaponSlot: Int = 0,
    val activeCameraModeLabel: String = "Dual",
    val activePspKeys: Set<Int> = emptySet()
)

/**
 * Translates modern third-person touch inputs (left 360° analog stick, right isolated camera
 * touchpad, and dedicated action buttons) into PPSSPP JNI key/axis events.
 */
class ThirdPersonInputTranslator(
    private val scope: CoroutineScope,
    private val isNativeActive: () -> Boolean
) {
    private val _telemetry = MutableStateFlow(InputTelemetrySnapshot())
    val telemetry: StateFlow<InputTelemetrySnapshot> = _telemetry.asStateFlow()

    private val pressedButtons = mutableSetOf<Int>()
    private val cameraCompositeKeys = mutableSetOf<Int>()
    private var weaponSlotIndex = 0
    private var autoFollowJob: Job? = null
    private var lastAutoCenterMs = 0L

    fun updateLeftStick(
        rawX: Float,
        rawY: Float,
        settings: CameraSettings
    ) {
        val mag = hypot(rawX, rawY)
        val (nx, ny) = if (mag < settings.deadzone) {
            0f to 0f
        } else {
            val scale = ((mag - settings.deadzone) / (1f - settings.deadzone)).coerceIn(0f, 1f) / mag
            (rawX * scale).coerceIn(-1f, 1f) to (rawY * scale).coerceIn(-1f, 1f)
        }

        if (isNativeActive()) {
            sendJoystickAxes(
                PspKeyCodes.AXIS_LEFT_X, nx,
                PspKeyCodes.AXIS_LEFT_Y, ny
            )
        }

        _telemetry.value = _telemetry.value.copy(leftStickX = nx, leftStickY = ny)

        if (settings.autoCenterFollow && mag > 0.72f && abs(nx) > 0.55f) {
            val now = System.currentTimeMillis()
            if (now - lastAutoCenterMs > 1400L && cameraCompositeKeys.isEmpty()) {
                lastAutoCenterMs = now
                triggerCameraResetPulse()
            }
        }
    }

    fun updateCameraDrag(
        deltaX: Float,
        deltaY: Float,
        settings: CameraSettings,
        discId: String
    ) {
        val signX = if (settings.invertX) -1f else 1f
        val signY = if (settings.invertY) -1f else 1f

        // Normalize pixel drag deltas into [-1, 1] virtual velocity scaled by sensitivity
        val vx = ((deltaX / 26f) * settings.sensitivity * signX).coerceIn(-1f, 1f)
        val vy = ((deltaY / 26f) * settings.sensitivity * signY).coerceIn(-1f, 1f)

        val supportsCwCheat = discId == "ULUS10455" || discId == "ULES01367" || discId == "ULES01368"
        val useAnalogPatch = when (settings.mode) {
            CameraControlMode.CWCHEAT_RIGHT_ANALOG -> true
            CameraControlMode.COMPOSITE_L_FACE -> false
            CameraControlMode.DUAL_HYBRID -> supportsCwCheat
        }

        if (useAnalogPatch) {
            releaseCompositeCameraKeys()
            if (isNativeActive()) {
                sendJoystickAxes(
                    PspKeyCodes.AXIS_RIGHT_X, vx,
                    PspKeyCodes.AXIS_RIGHT_Y, vy
                )
            }
            _telemetry.value = _telemetry.value.copy(
                cameraVelX = vx,
                cameraVelY = vy,
                activeCameraModeLabel = "Right Analog Patch"
            )
        } else {
            val desiredKeys = mutableSetOf<Int>()
            val threshold = 0.14f
            if (abs(vx) > threshold || abs(vy) > threshold) {
                desiredKeys += PspKeyCodes.PSP_L
                if (vx < -threshold) desiredKeys += PspKeyCodes.PSP_SQUARE
                if (vx > threshold) desiredKeys += PspKeyCodes.PSP_CIRCLE
                if (vy < -threshold) desiredKeys += PspKeyCodes.PSP_TRIANGLE
                if (vy > threshold) desiredKeys += PspKeyCodes.PSP_CROSS
            }
            syncCompositeCameraKeys(desiredKeys)
            _telemetry.value = _telemetry.value.copy(
                cameraVelX = vx,
                cameraVelY = vy,
                activeCameraModeLabel = "L + Face Buttons"
            )
        }
    }

    fun endCameraDrag() {
        releaseCompositeCameraKeys()
        if (isNativeActive()) {
            sendJoystickAxes(
                PspKeyCodes.AXIS_RIGHT_X, 0f,
                PspKeyCodes.AXIS_RIGHT_Y, 0f
            )
        }
        _telemetry.value = _telemetry.value.copy(cameraVelX = 0f, cameraVelY = 0f)
    }

    fun onActionButtonChanged(elementId: ControlElementId, pressed: Boolean) {
        when (elementId) {
            ControlElementId.BTN_ATTACK -> dispatchKey(PspKeyCodes.PSP_SQUARE, pressed)
            ControlElementId.BTN_JUMP -> dispatchKey(PspKeyCodes.PSP_CROSS, pressed)
            ControlElementId.BTN_GRAB -> dispatchKey(PspKeyCodes.PSP_CIRCLE, pressed)
            ControlElementId.BTN_SPRINT -> dispatchKey(PspKeyCodes.PSP_R, pressed)
            ControlElementId.BTN_INTERACT -> dispatchKey(PspKeyCodes.PSP_TRIANGLE, pressed)
            ControlElementId.BTN_CAMERA_RESET -> {
                if (pressed) triggerCameraResetPulse()
            }
            ControlElementId.BTN_WEAPON -> {
                val weaponKeys = listOf(
                    PspKeyCodes.PSP_DPAD_UP,
                    PspKeyCodes.PSP_DPAD_RIGHT,
                    PspKeyCodes.PSP_DPAD_DOWN,
                    PspKeyCodes.PSP_DPAD_LEFT
                )
                val currentKey = weaponKeys[weaponSlotIndex % weaponKeys.size]
                dispatchKey(currentKey, pressed)
                if (!pressed) {
                    weaponSlotIndex = (weaponSlotIndex + 1) % weaponKeys.size
                    _telemetry.value = _telemetry.value.copy(activeWeaponSlot = weaponSlotIndex)
                }
            }
            else -> Unit
        }
    }

    fun triggerCameraResetPulse() {
        autoFollowJob?.cancel()
        autoFollowJob = scope.launch {
            dispatchKey(PspKeyCodes.PSP_L, true)
            delay(85L)
            dispatchKey(PspKeyCodes.PSP_L, false)
        }
    }

    fun sendStartPulse() {
        scope.launch {
            dispatchKey(PspKeyCodes.PSP_START, true)
            delay(75L)
            dispatchKey(PspKeyCodes.PSP_START, false)
        }
    }

    fun sendSelectPulse() {
        scope.launch {
            dispatchKey(PspKeyCodes.PSP_SELECT, true)
            delay(75L)
            dispatchKey(PspKeyCodes.PSP_SELECT, false)
        }
    }

    fun releaseAll() {
        autoFollowJob?.cancel()
        releaseCompositeCameraKeys()
        pressedButtons.toList().forEach { dispatchKey(it, false) }
        if (isNativeActive()) {
            NativeApp.joystickAxis(
                PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL,
                intArrayOf(
                    PspKeyCodes.AXIS_LEFT_X,
                    PspKeyCodes.AXIS_LEFT_Y,
                    PspKeyCodes.AXIS_RIGHT_X,
                    PspKeyCodes.AXIS_RIGHT_Y
                ),
                floatArrayOf(0f, 0f, 0f, 0f),
                4
            )
        }
        _telemetry.value = InputTelemetrySnapshot()
    }

    private fun sendJoystickAxes(axisX: Int, valueX: Float, axisY: Int, valueY: Float) {
        NativeApp.joystickAxis(
            PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL,
            intArrayOf(axisX, axisY),
            floatArrayOf(valueX, valueY),
            2
        )
    }

    private fun syncCompositeCameraKeys(desired: Set<Int>) {
        val toRelease = cameraCompositeKeys - desired
        val toPress = desired - cameraCompositeKeys
        toRelease.forEach { key ->
            cameraCompositeKeys.remove(key)
            if (key !in pressedButtons && isNativeActive()) {
                NativeApp.keyUp(PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL, key)
            }
        }
        toPress.forEach { key ->
            cameraCompositeKeys.add(key)
            if (isNativeActive()) {
                NativeApp.keyDown(PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL, key, false)
            }
        }
        publishActiveKeys()
    }

    private fun releaseCompositeCameraKeys() {
        if (cameraCompositeKeys.isEmpty()) return
        syncCompositeCameraKeys(emptySet())
    }

    private fun dispatchKey(keyCode: Int, pressed: Boolean) {
        if (pressed) {
            if (pressedButtons.add(keyCode) && isNativeActive()) {
                NativeApp.keyDown(PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL, keyCode, false)
            }
        } else {
            if (pressedButtons.remove(keyCode) && keyCode !in cameraCompositeKeys && isNativeActive()) {
                NativeApp.keyUp(PspKeyCodes.DEVICE_ID_TOUCH_VIRTUAL, keyCode)
            }
        }
        publishActiveKeys()
    }

    private fun publishActiveKeys() {
        _telemetry.value = _telemetry.value.copy(
            activePspKeys = (pressedButtons + cameraCompositeKeys).toSet()
        )
    }
}
