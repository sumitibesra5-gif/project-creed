package com.example.emulator

import android.view.KeyEvent
import android.view.MotionEvent

/**
 * Standard Android KeyEvent & MotionEvent axis constants mapped by PPSSPP's
 * Android input handler (InputDeviceState / NativeKey / NativeAxis).
 */
object PspKeyCodes {
    const val DEVICE_ID_TOUCH_VIRTUAL = 100

    // PSP Face Buttons -> Standard Gamepad KeyCodes
    const val PSP_CROSS = KeyEvent.KEYCODE_BUTTON_A      // Jump / Free-run
    const val PSP_CIRCLE = KeyEvent.KEYCODE_BUTTON_B     // Grab / Counter
    const val PSP_SQUARE = KeyEvent.KEYCODE_BUTTON_X     // Attack
    const val PSP_TRIANGLE = KeyEvent.KEYCODE_BUTTON_Y   // Interact / Eagle Vision

    // PSP Triggers
    const val PSP_L = KeyEvent.KEYCODE_BUTTON_L1         // Camera Modifier / Recenter
    const val PSP_R = KeyEvent.KEYCODE_BUTTON_R1         // High Profile / Sprint

    // PSP D-Pad (Weapon Selection in Bloodlines)
    const val PSP_DPAD_UP = KeyEvent.KEYCODE_DPAD_UP
    const val PSP_DPAD_DOWN = KeyEvent.KEYCODE_DPAD_DOWN
    const val PSP_DPAD_LEFT = KeyEvent.KEYCODE_DPAD_LEFT
    const val PSP_DPAD_RIGHT = KeyEvent.KEYCODE_DPAD_RIGHT

    // System
    const val PSP_START = KeyEvent.KEYCODE_BUTTON_START
    const val PSP_SELECT = KeyEvent.KEYCODE_BUTTON_SELECT

    // Analog Axes
    const val AXIS_LEFT_X = MotionEvent.AXIS_X
    const val AXIS_LEFT_Y = MotionEvent.AXIS_Y
    const val AXIS_RIGHT_X = MotionEvent.AXIS_Z
    const val AXIS_RIGHT_Y = MotionEvent.AXIS_RZ
}
