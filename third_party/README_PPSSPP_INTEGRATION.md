# Direct PPSSPP Native Engine Integration Specification

This project prepares the Android UI, SAF ISO/CSO selector, `ppsspp.ini` / Bloodlines CWCheat config writer, and third-person touch HUD for direct integration with the official **PPSSPP** (`hrydgard/ppsspp`, GPLv2+) Android engine.

> **Status Note:** Native PSP emulation is **not yet active** in this workspace because `third_party/ppsspp` and `libppsspp_jni.so` are not present. Do not treat unverified JNI or surface hooks as verified until compiled and booted on a real Android device/emulator.

---

## 1. Complete Inventory of Required Upstream Files, Assets & Native Libraries

### A. Official C++ Source & Submodules (`third_party/ppsspp/`)
Clone with recursive submodules:
```bash
git clone --recurse-submodules https://github.com/hrydgard/ppsspp.git third_party/ppsspp
```
Required upstream source modules inside `third_party/ppsspp/`:
- `CMakeLists.txt` (defines `ppsspp_jni` shared library target when `ANDROID=ON`)
- `android/jni/app-android.cpp` (Android JNI entrypoints and `ANativeWindow`/EGL/SAF glue)
- `UI/NativeApp.cpp` (cross-platform lifecycle: `NativeInit`, `NativeUpdate`, `NativeShutdown`)
- `Core/` (`Loaders.cpp`, MIPS Allegrex CPU/JIT, VFPU, HLE PSP syscalls, `Config.cpp`, SaveState, CWCheat)
- `GPU/` (GE command processor, Vulkan & OpenGL ES 3.0 renderers)
- `Common/` (file systems, threading, math, audio)
- `ffmpeg/` (`hrydgard/ppsspp-ffmpeg` submodule, containing `android_arm64-v8a.sh` for H.264/AAC/ATRAC3+ codecs)
- `ext/` submodules (`glslang`, `SPIRV-Cross`, `armips`, `libzip`, `zstd`, `miniupnpc`, `xxhash`)

### B. Upstream Java & JNI Reference Status (v1.20.3 Verified)
Verified against user-provided PPSSPP v1.20.3 files (`NativeApp.java`, `PpssppActivity.java`, `NativeRenderer.java`, `NativeSurfaceView.java`, `NativeGLSurfaceView.java`, `TextRenderer.java`, `SizeManager.java`, `CameraHelper.java`, `android/jni/app-android.cpp`, `Common/File/AndroidStorage.cpp`):
- `NativeApp.kt` (`org.ppsspp.ppsspp.NativeApp`): 14-arg `init`, `isLandscape`, `audioConfig`, `sendMessageFromJava`, `joystickAxis`, `touch`, `queryConfig`.
- `NativeRenderer.kt` (`org.ppsspp.ppsspp.NativeRenderer`): `displayInit()` / `displayRender()` for OpenGL ES `GLSurfaceView`.
- `PpssppActivity.kt` (`org.ppsspp.ppsspp.PpssppActivity`, extended by `MainActivity`): `registerCallbacks`, `unregisterCallbacks`, `runVulkanRenderLoop`, `requestExitVulkanRenderLoop`, `@Keep postCommand`, `getDebugString`, `getNativeCrashHistory`.
- `TextRenderer.java` (`org.ppsspp.ppsspp.TextRenderer`): `@Keep` `allocFont`, `freeAllFonts`, `measureText`, `renderText`.
- `ContentUri.kt` (`org.ppsspp.ppsspp.ContentUri`): all 14 static SAF methods required by `Android_RegisterStorageCallbacks`.
- `CameraHelper.java` (`org.ppsspp.ppsspp.CameraHelper`): minimal `getDeviceList()` stub for `System_GetCameraDeviceList`.

### C. Required PPSSPP Runtime Assets (`app/src/main/assets/`)
Automatically included by `app/build.gradle.kts` when `third_party/ppsspp/assets/` exists (or uploaded manually into `app/src/main/assets/`):
- `ppge_atlas.zim` (PSP internal system UI & dialog font atlas)
- `ui_atlas.zim`
- `flash0/` (`flash0/font/*` PSP system fonts)
- `shaders/` (post-processing & scaling shaders)
- `compat.ini` (per-game PPSSPP compatibility flags)
- `gamecontrollerdb.txt`

### D. Compiled Native Libraries (`arm64-v8a`)
Built by CMake/NDK (`app/src/main/cpp/CMakeLists.txt`) or placed manually under `app/src/main/jniLibs/arm64-v8a/`:
- `libppsspp_jni.so`
- `libc++_shared.so`

---

## 2. Build Requirements & FFmpeg Instructions
- **Android Studio** with **Android NDK (r26d / r27+)** and **CMake 3.22.1+**
- **FFmpeg Android Static Build (if required by your local NDK):**
  ```bash
  cd third_party/ppsspp/ffmpeg
  NDK=$ANDROID_NDK_HOME ./android_arm64-v8a.sh
  ```
  *(Requires `bash`, `make`, `yasm`, and `diffutils`. On Windows, run inside MSYS2/Git Bash with NDK path set.)*
- **Build APK:**
  ```bash
  ./gradlew assembleDebug
  ```

---

## 3. ISO/CSO Loading & Rendering Lifecycle (Aligned; Pending Prebuilt `.so` Boot Test)
1. **ISO/CSO Loading Compatibility:**
   - `PpssppEngineController.resolveBootArg()` passes readable `content://` SAF URIs directly to PPSSPP, backed by `org.ppsspp.ppsspp.ContentUri` (`openContentUri`, `contentUriGetFileInfo`, `contentUriFileExists`, `listContentUriDir`, etc.) matching `Common/File/AndroidStorage.cpp`.
2. **SurfaceView vs. GLSurfaceView Lifecycle:**
   - `GameplayScreen` gates native surface creation on `uiState.isEngineBooted` so `NativeApp.init()` creates `graphicsContext` before rendering begins.
   - **OpenGL ES:** `GLSurfaceView` + `NativeRenderer` (`displayInit()` -> `displayRender()`).
   - **Vulkan:** `SurfaceView` configured with `computeDesiredBackbufferDimensions` + `setFixedSize` before invoking `PpssppActivity.runVulkanRenderLoop(surface)` and `requestExitVulkanRenderLoop()`.
