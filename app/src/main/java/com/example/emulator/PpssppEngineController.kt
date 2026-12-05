package com.example.emulator

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.Surface
import android.view.SurfaceHolder
import com.example.data.PpssppConfigSync
import com.example.model.CameraSettings
import com.example.model.GraphicsBackend
import com.example.model.GraphicsSettings
import com.example.model.NativeEngineStatus
import com.example.model.SelectedGameIso
import org.ppsspp.ppsspp.NativeApp
import org.ppsspp.ppsspp.NativeRenderer
import org.ppsspp.ppsspp.PpssppActivity
import org.ppsspp.ppsspp.TextRenderer
import java.io.File
import java.util.Locale

/**
 * Coordinates PPSSPP native lifecycle, SAF ISO/CSO resolution, audio/surface bindings,
 * and save/load state commands.
 *
 * ALIGNED WITH UPSTREAM PPSSPP v1.20.3:
 * - `NativeApp.java`: 14-arg `init(...)`, `isLandscape()`, `audioConfig()`, `setDisplayParameters()`,
 *   `computeDesiredBackbufferDimensions()`, `backbufferResize()`, `resume()`, `pause()`,
 *   `sendMessageFromJava()`.
 * - `NativeRenderer.java`: OpenGL ES `GLSurfaceView` + `NativeRenderer` (`displayInit`/`displayRender`).
 * - `TextRenderer.java`: `TextRenderer.init(context)` before `NativeApp.init(...)`.
 * - `app-android.cpp`: `PpssppActivity.registerCallbacks()` before `NativeApp.init(...)`, Vulkan
 *   `runVulkanRenderLoop(surface)` / `requestExitVulkanRenderLoop()`.
 * - `AndroidStorage.cpp`: `org.ppsspp.ppsspp.ContentUri` for direct SAF `content://` disc I/O.
 */
class PpssppEngineController(
    private val context: Context,
    private val configSync: PpssppConfigSync
) {
    @Volatile
    var isInitialized: Boolean = false
        private set

    @Volatile
    var useJavaGlBackend: Boolean = false
        private set

    private var boundActivity: PpssppActivity? = null
    private var activeVulkanSurface: Surface? = null
    private var desiredBackbufferW: Int = 0
    private var desiredBackbufferH: Int = 0

    fun checkNativeStatus(): NativeEngineStatus = NativeApp.ensureLoaded()

    fun prepareAndBoot(
        activity: PpssppActivity?,
        iso: SelectedGameIso,
        graphics: GraphicsSettings,
        camera: CameraSettings,
        displayWidth: Int,
        displayHeight: Int,
        displayDpi: Int,
        refreshRate: Float
    ): NativeEngineStatus {
        configSync.syncConfiguration(graphics, camera, iso.discId)
        useJavaGlBackend = graphics.backend == GraphicsBackend.OPENGL_ES
        boundActivity = activity

        val status = NativeApp.ensureLoaded()
        if (!status.nativeLibraryLoaded) {
            return status
        }

        activity?.ensureNativeCallbacksRegistered()

        val bootArg = resolveBootArg(iso)
        val quotedBootArg = bootArg?.let { path ->
            "\"" + path.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        }.orEmpty()

        if (!isInitialized) {
            val appInfo = context.applicationInfo
            val memstick = configSync.memstickRoot().absolutePath
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val sampleRate = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 44100
            val framesPerBuf = audioManager?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)?.toIntOrNull() ?: 256

            TextRenderer.init(context.applicationContext)
            NativeApp.setDisplayParameters(
                displayWidth.coerceAtLeast(1),
                displayHeight.coerceAtLeast(1),
                displayDpi.coerceAtLeast(120),
                refreshRate.coerceAtLeast(30f)
            )
            NativeApp.isLandscape()
            NativeApp.audioConfig(framesPerBuf, sampleRate)
            NativeApp.init(
                model = "${Build.MANUFACTURER}:${Build.MODEL}",
                deviceType = NativeApp.DEVICE_TYPE_MOBILE,
                languageRegion = "${Locale.getDefault().language}_${Locale.getDefault().country}",
                apkPath = appInfo.sourceDir,
                dataDir = context.filesDir?.absolutePath,
                externalStorageDir = memstick,
                extFilesDir = memstick,
                nativeLibDir = appInfo.nativeLibraryDir,
                additionalStorageDirs = "",
                cacheDir = context.cacheDir.absolutePath,
                shortcutParam = quotedBootArg,
                installerName = "unknown",
                androidVersion = Build.VERSION.SDK_INT,
                board = Build.BOARD
            )
            useJavaGlBackend = "true".equals(NativeApp.queryConfig("androidJavaGL"), ignoreCase = true)
            NativeApp.audioInit()
            NativeApp.resume()
            isInitialized = true

            if (!useJavaGlBackend) {
                activeVulkanSurface?.let { surface ->
                    if (surface.isValid) {
                        activity?.startVulkanLoopIfReady(surface)
                    }
                }
            }
        } else if (quotedBootArg.isNotEmpty()) {
            NativeApp.sendMessageFromJava("shortcutParam", quotedBootArg)
        }
        return status
    }

    /**
     * Resolves a readable boot path for PPSSPP.
     * For SAF `content://` URIs, upstream `AndroidStorage.cpp` + `org.ppsspp.ppsspp.ContentUri`
     * handles the URI directly (preserving filename/extension from OpenableColumns.DISPLAY_NAME).
     */
    private fun resolveBootArg(iso: SelectedGameIso): String? {
        val uri = Uri.parse(iso.uriString)
        return when (uri.scheme?.lowercase(Locale.US)) {
            "content" -> {
                val readable = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
                }.getOrDefault(false)
                if (readable) iso.uriString else null
            }
            "file" -> uri.path?.takeIf { File(it).exists() }
            null -> iso.uriString.takeIf { File(it).exists() }
            else -> iso.uriString
        }
    }

    fun createOpenGlRenderer(dpi: Int, refreshRate: Float): NativeRenderer {
        return NativeRenderer { width, height ->
            if (NativeApp.isAvailable()) {
                NativeApp.setDisplayParameters(width, height, dpi, refreshRate)
                NativeApp.backbufferResize(width, height, 0)
            }
        }
    }

    fun onVulkanSurfaceCreated(
        holder: SurfaceHolder,
        width: Int,
        height: Int,
        dpi: Int,
        refreshRate: Float
    ) {
        if (!NativeApp.isAvailable() || !isInitialized) return
        NativeApp.setDisplayParameters(width, height, dpi, refreshRate)
        NativeApp.computeDesiredBackbufferDimensions()
        desiredBackbufferW = NativeApp.getDesiredBackbufferWidth()
        desiredBackbufferH = NativeApp.getDesiredBackbufferHeight()
        if (desiredBackbufferW > 0 && desiredBackbufferH > 0) {
            holder.setFixedSize(desiredBackbufferW, desiredBackbufferH)
        }
    }

    fun shouldIgnoreIntermediateSurfaceChange(holder: SurfaceHolder): Boolean {
        return holder.isCreating && desiredBackbufferW > 0 && desiredBackbufferH > 0
    }

    fun onVulkanSurfaceChanged(
        activity: PpssppActivity?,
        surface: Surface,
        width: Int,
        height: Int,
        format: Int,
        dpi: Int,
        refreshRate: Float
    ) {
        if (!NativeApp.isAvailable()) return
        boundActivity = activity ?: boundActivity
        activeVulkanSurface = surface
        NativeApp.backbufferResize(width, height, format)
        NativeApp.setDisplayParameters(width, height, dpi, refreshRate)
        if (isInitialized && !useJavaGlBackend && surface.isValid) {
            boundActivity?.startVulkanLoopIfReady(surface)
        }
    }

    fun onVulkanSurfaceDestroyed(activity: PpssppActivity?) {
        (activity ?: boundActivity)?.stopVulkanLoopIfRunning()
        activeVulkanSurface = null
        desiredBackbufferW = 0
        desiredBackbufferH = 0
    }

    fun pauseEmulation(glSurfaceView: GLSurfaceView? = null, activity: PpssppActivity? = null) {
        if (!NativeApp.isAvailable() || !isInitialized) return
        if (!useJavaGlBackend) {
            (activity ?: boundActivity)?.stopVulkanLoopIfRunning()
        } else {
            glSurfaceView?.onPause()
        }
        NativeApp.pause()
    }

    fun resumeEmulation(glSurfaceView: GLSurfaceView? = null, activity: PpssppActivity? = null) {
        if (!NativeApp.isAvailable() || !isInitialized) return
        NativeApp.resume()
        if (!useJavaGlBackend) {
            val surf = activeVulkanSurface
            if (surf != null && surf.isValid) {
                (activity ?: boundActivity)?.startVulkanLoopIfReady(surf)
            }
        } else {
            glSurfaceView?.onResume()
        }
    }

    fun saveState(slot: Int): Boolean {
        if (!NativeApp.isAvailable() || !isInitialized) return false
        NativeApp.sendMessageFromJava("savestate", slot.coerceIn(0, 4).toString())
        return true
    }

    fun loadState(slot: Int): Boolean {
        if (!NativeApp.isAvailable() || !isInitialized) return false
        NativeApp.sendMessageFromJava("loadstate", slot.coerceIn(0, 4).toString())
        return true
    }

    fun resetEmulation() {
        if (NativeApp.isAvailable() && isInitialized) {
            NativeApp.sendMessageFromJava("reset", "")
        }
    }

    fun shutdown() {
        if (NativeApp.isAvailable() && isInitialized) {
            boundActivity?.stopVulkanLoopIfRunning()
            NativeApp.audioShutdown()
            NativeApp.shutdown()
            isInitialized = false
        }
        activeVulkanSurface = null
        boundActivity = null
    }
}
