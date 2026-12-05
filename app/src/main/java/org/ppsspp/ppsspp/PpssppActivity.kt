package org.ppsspp.ppsspp

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.Surface
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.annotation.Keep

/**
 * Activity base class required by PPSSPP's `JNI_OnLoad` and `app-android.cpp`.
 *
 * `MainActivity` extends this class while retaining its full Jetpack Compose UI (`setContent`).
 * All native callbacks (`registerCallbacks`, `unregisterCallbacks`, `runVulkanRenderLoop`,
 * `requestExitVulkanRenderLoop`) and `@Keep` C++ -> Java methods match `app-android.cpp`.
 */
open class PpssppActivity : ComponentActivity() {

    private var callbacksRegistered = false
    private var vulkanLoopStarted = false

    @Volatile
    var onNativeFinishRequested: (() -> Unit)? = null

    @Volatile
    var onNativeGraphicsRestartRequested: ((String) -> Unit)? = null

    external fun registerCallbacks()
    external fun unregisterCallbacks()
    external fun runVulkanRenderLoop(surface: Surface): Boolean
    external fun requestExitVulkanRenderLoop()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (NativeApp.isAvailable()) {
            ensureNativeCallbacksRegistered()
        }
    }

    override fun onDestroy() {
        stopVulkanLoopIfRunning()
        if (callbacksRegistered && NativeApp.isAvailable()) {
            runCatching { unregisterCallbacks() }
            callbacksRegistered = false
        }
        super.onDestroy()
    }

    @Synchronized
    fun ensureNativeCallbacksRegistered(): Boolean {
        if (!NativeApp.isAvailable()) return false
        if (!callbacksRegistered) {
            registerCallbacks()
            callbacksRegistered = true
        }
        return true
    }

    @Synchronized
    fun startVulkanLoopIfReady(surface: Surface): Boolean {
        if (!NativeApp.isAvailable() || !surface.isValid) return false
        if (!ensureNativeCallbacksRegistered()) return false
        if (vulkanLoopStarted) return true
        vulkanLoopStarted = runVulkanRenderLoop(surface)
        return vulkanLoopStarted
    }

    @Synchronized
    fun stopVulkanLoopIfRunning() {
        if (!NativeApp.isAvailable() || !vulkanLoopStarted) return
        runCatching { requestExitVulkanRenderLoop() }
        vulkanLoopStarted = false
    }

    @Keep
    @SuppressWarnings("unused")
    fun postCommand(command: String, parameter: String) {
        runOnUiThread {
            handleNativeCommand(command, parameter)
        }
    }

    @Keep
    @SuppressWarnings("unused")
    fun getDebugString(str: String): String {
        return when (str) {
            "InputDevice" -> "BloodlinesHUDVirtualTouch"
            else -> "bad debug string: $str"
        }
    }

    @Keep
    @SuppressWarnings("unused")
    fun getNativeCrashHistory(max: Int): ArrayList<String> {
        val history = ArrayList<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                val reasons = am?.getHistoricalProcessExitReasons(null, 0, max.coerceAtLeast(1)).orEmpty()
                for (info in reasons) {
                    if (info.reason == ApplicationExitInfo.REASON_CRASH_NATIVE) {
                        history.add("Native Crash at ${info.timestamp}: ${info.description.orEmpty()}")
                    }
                }
            }
        }
        return history
    }

    private fun handleNativeCommand(command: String, params: String) {
        when (command) {
            "toast" -> {
                if (params.isNotBlank()) {
                    Toast.makeText(this, params, Toast.LENGTH_SHORT).show()
                }
            }
            "set_keep_screen_bright" -> {
                if (params == "on") {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            "copy_to_clipboard" -> {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("PPSSPP", params))
            }
            "launchBrowser" -> {
                runCatching {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(params)))
                }
            }
            "vibrate" -> {
                val code = params.toIntOrNull() ?: -1
                val decor = window.decorView
                val haptic = when (code) {
                    -1 -> HapticFeedbackConstants.KEYBOARD_TAP
                    -2 -> HapticFeedbackConstants.VIRTUAL_KEY
                    -3 -> HapticFeedbackConstants.LONG_PRESS
                    else -> null
                }
                if (haptic != null) {
                    decor.performHapticFeedback(haptic, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
                }
            }
            "ask_permission" -> {
                if (params == "storage" && NativeApp.isAvailable()) {
                    NativeApp.sendMessageFromJava("permission_granted", "storage")
                }
            }
            "finish" -> {
                onNativeFinishRequested?.invoke()
            }
            "graphics_restart" -> {
                onNativeGraphicsRestartRequested?.invoke(params)
            }
            else -> {
                Log.d(TAG, "Ignored native command '$command' ('$params')")
            }
        }
    }

    companion object {
        private const val TAG = "PpssppActivity"
    }
}
