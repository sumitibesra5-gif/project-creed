package org.ppsspp.ppsspp

import com.example.BuildConfig
import com.example.model.NativeEngineStatus

/**
 * PPSSPP Android JNI Bridge (org.ppsspp.ppsspp.NativeApp).
 *
 * Signature alignment verified against user-provided PPSSPP v1.20.3 `NativeApp.java`.
 * Still pending verification against `android/jni/app-android.cpp`:
 * - Activity-bound natives (`PpssppActivity.registerCallbacks`, `runVulkanRenderLoop`, etc.)
 * - C++ -> Java callbacks (`PpssppActivity.postCommand`, `TextRenderer`, SAF `AndroidStorage`)
 */
object NativeApp {

    const val DEVICE_ID_DEFAULT = 0
    const val DEVICE_ID_KEYBOARD = 1
    const val DEVICE_ID_MOUSE = 2
    const val DEVICE_ID_PAD_0 = 10

    const val DEVICE_TYPE_MOBILE = 0
    const val DEVICE_TYPE_TV = 1
    const val DEVICE_TYPE_DESKTOP = 2
    const val DEVICE_TYPE_VR = 3

    @Volatile
    private var loaded: Boolean = false

    @Volatile
    private var loadError: String? = null

    private const val LIB_NAME = "ppsspp_jni"

    fun ensureLoaded(): NativeEngineStatus {
        if (!loaded && loadError == null) {
            synchronized(this) {
                if (!loaded && loadError == null) {
                    try {
                        System.loadLibrary(LIB_NAME)
                        loaded = true
                    } catch (err: UnsatisfiedLinkError) {
                        loadError = err.message ?: "Native library lib$LIB_NAME.so not packaged."
                    } catch (err: SecurityException) {
                        loadError = err.message ?: "Security exception loading lib$LIB_NAME.so."
                    }
                }
            }
        }
        return NativeEngineStatus(
            sourcePresentAtBuild = BuildConfig.PPSSPP_SOURCE_PRESENT,
            nativeLibraryLoaded = loaded,
            loadedLibraryName = if (loaded) "lib$LIB_NAME.so" else null,
            loadError = loadError
        )
    }

    fun isAvailable(): Boolean = ensureLoaded().nativeLibraryLoaded

    // --- Exact JNI declarations matching upstream PPSSPP v1.20.3 NativeApp.java ---
    @JvmStatic external fun init(
        model: String,
        deviceType: Int,
        languageRegion: String,
        apkPath: String,
        dataDir: String?,
        externalStorageDir: String,
        extFilesDir: String,
        nativeLibDir: String,
        additionalStorageDirs: String,
        cacheDir: String,
        shortcutParam: String,
        installerName: String,
        androidVersion: Int,
        board: String
    )

    @JvmStatic external fun audioInit()
    @JvmStatic external fun audioShutdown()
    @JvmStatic external fun audioConfig(optimalFramesPerBuffer: Int, optimalSampleRate: Int)

    @JvmStatic external fun audioRecording_SetSampleRate(sampleRate: Int)
    @JvmStatic external fun audioRecording_Start()
    @JvmStatic external fun audioRecording_Stop()

    @JvmStatic external fun computeDesiredBackbufferDimensions()
    @JvmStatic external fun getDesiredBackbufferWidth(): Int
    @JvmStatic external fun getDesiredBackbufferHeight(): Int

    @JvmStatic external fun setDisplayParameters(display_xres: Int, display_yres: Int, dpi: Int, refreshRate: Float)
    @JvmStatic external fun backbufferResize(bufferWidth: Int, bufferHeight: Int, format: Int)

    @JvmStatic external fun isLandscape(): Boolean
    @JvmStatic external fun isAtTopLevel(): Boolean

    @JvmStatic external fun pause()
    @JvmStatic external fun resume()
    @JvmStatic external fun shutdown()

    @JvmStatic external fun keyDown(deviceId: Int, key: Int, isRepeat: Boolean): Boolean
    @JvmStatic external fun keyUp(deviceId: Int, key: Int): Boolean
    @JvmStatic external fun keyChar(deviceId: Int, unicodeChar: Int): Boolean

    @JvmStatic external fun joystickAxis(deviceId: Int, axis: IntArray, value: FloatArray, count: Int)
    @JvmStatic external fun mouseWheelEvent(x: Float, y: Float): Boolean

    @JvmStatic external fun touch(x: Float, y: Float, data: Int, pointerId: Int)
    @JvmStatic external fun accelerometer(x: Float, y: Float, z: Float)

    @JvmStatic external fun mouse(x: Float, y: Float, button: Int, action: Int)
    @JvmStatic external fun mouseDelta(x: Float, y: Float)

    @JvmStatic external fun sendMessageFromJava(msg: String, arg: String)
    @JvmStatic external fun sendRequestResult(seqID: Int, result: Boolean, value: String?, iValue: Int)
    @JvmStatic external fun queryConfig(queryName: String): String

    @JvmStatic external fun getSelectedCamera(): Int
    @JvmStatic external fun getDisplayFramerateMode(): Int
    @JvmStatic external fun setGpsDataAndroid(
        time: Long,
        hdop: Float,
        latitude: Float,
        longitude: Float,
        altitude: Float,
        speed: Float,
        bearing: Float
    )
    @JvmStatic external fun setSatInfoAndroid(
        index: Short,
        id: Short,
        elevation: Short,
        azimuth: Short,
        snr: Short,
        good: Short
    )
    @JvmStatic external fun pushCameraImageAndroid(image: ByteArray)
}
