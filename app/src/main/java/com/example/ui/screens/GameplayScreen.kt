package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.opengl.GLSurfaceView
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.emulator.InputTelemetrySnapshot
import com.example.emulator.PpssppEngineController
import com.example.emulator.ThirdPersonInputTranslator
import com.example.model.CameraControlMode
import com.example.model.CameraSettings
import com.example.model.GraphicsBackend
import com.example.ui.EmulatorUiState
import com.example.ui.components.ThirdPersonHudOverlay
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AnimusCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.ElevatedSteel
import com.example.ui.theme.FrostedHudGlass
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateMuted
import org.ppsspp.ppsspp.PpssppActivity
import java.util.Locale

@Composable
fun GameplayScreen(
    uiState: EmulatorUiState,
    telemetry: InputTelemetrySnapshot,
    engineController: PpssppEngineController,
    inputTranslator: ThirdPersonInputTranslator,
    onPrepareBoot: (PpssppActivity?, Int, Int, Int, Float) -> Unit,
    onUpdateCamera: ((CameraSettings) -> CameraSettings) -> Unit,
    onSaveState: (Int) -> Unit,
    onLoadState: (Int) -> Unit,
    onOpenHudEditor: () -> Unit,
    onExitGameplay: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ppssppActivity = context as? PpssppActivity
    var pauseMenuOpen by remember { mutableStateOf(false) }
    var activeGlSurfaceView by remember { mutableStateOf<GLSurfaceView?>(null) }

    // Enforce fullscreen landscape orientation & immersive system bars during gameplay
    DisposableEffect(ppssppActivity) {
        val activity = context as? Activity
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        ppssppActivity?.onNativeFinishRequested = {
            onExitGameplay()
        }

        onDispose {
            ppssppActivity?.onNativeFinishRequested = null
            inputTranslator.releaseAll()
            engineController.pauseEmulation(activeGlSurfaceView, ppssppActivity)
            controller?.show(WindowInsetsCompat.Type.systemBars())
            activity?.requestedOrientation = prevOrientation
        }
    }

    // Pause/resume native threads + GLSurfaceView / Vulkan loop with Android Activity lifecycle
    DisposableEffect(lifecycleOwner, ppssppActivity, activeGlSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    inputTranslator.releaseAll()
                    engineController.pauseEmulation(activeGlSurfaceView, ppssppActivity)
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!pauseMenuOpen && uiState.isEngineBooted) {
                        engineController.resumeEmulation(activeGlSurfaceView, ppssppActivity)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.selectedIso?.uriString) {
        val dm = context.resources.displayMetrics
        val refresh = context.display?.refreshRate ?: 60f
        onPrepareBoot(
            ppssppActivity,
            maxOf(dm.widthPixels, dm.heightPixels),
            minOf(dm.widthPixels, dm.heightPixels),
            dm.densityDpi,
            refresh
        )
    }

    BackHandler {
        if (pauseMenuOpen) {
            pauseMenuOpen = false
            engineController.resumeEmulation(activeGlSurfaceView, ppssppActivity)
        } else {
            pauseMenuOpen = true
            engineController.pauseEmulation(activeGlSurfaceView, ppssppActivity)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (uiState.nativeStatus.nativeLibraryLoaded && uiState.isEngineBooted) {
            val metrics = context.resources.displayMetrics
            val useOpenGl = uiState.graphicsSettings.backend == GraphicsBackend.OPENGL_ES ||
                engineController.useJavaGlBackend

            if (useOpenGl) {
                AndroidView(
                    factory = { ctx ->
                        val refresh = ctx.display?.refreshRate ?: 60f
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setRenderer(engineController.createOpenGlRenderer(metrics.densityDpi, refresh))
                            activeGlSurfaceView = this
                        }
                    },
                    onRelease = {
                        if (activeGlSurfaceView === it) {
                            activeGlSurfaceView = null
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                AndroidView(
                    factory = { ctx ->
                        SurfaceView(ctx).apply {
                            holder.addCallback(object : SurfaceHolder.Callback {
                                override fun surfaceCreated(holder: SurfaceHolder) {
                                    val refresh = ctx.display?.refreshRate ?: 60f
                                    val frame = holder.surfaceFrame
                                    engineController.onVulkanSurfaceCreated(
                                        holder = holder,
                                        width = (if (frame.width() > 0) frame.width() else width).coerceAtLeast(1),
                                        height = (if (frame.height() > 0) frame.height() else height).coerceAtLeast(1),
                                        dpi = metrics.densityDpi,
                                        refreshRate = refresh
                                    )
                                }

                                override fun surfaceChanged(
                                    holder: SurfaceHolder,
                                    format: Int,
                                    width: Int,
                                    height: Int
                                ) {
                                    if (engineController.shouldIgnoreIntermediateSurfaceChange(holder)) {
                                        return
                                    }
                                    val refresh = ctx.display?.refreshRate ?: 60f
                                    engineController.onVulkanSurfaceChanged(
                                        activity = ppssppActivity,
                                        surface = holder.surface,
                                        width = width.coerceAtLeast(1),
                                        height = height.coerceAtLeast(1),
                                        format = format,
                                        dpi = metrics.densityDpi,
                                        refreshRate = refresh
                                    )
                                }

                                override fun surfaceDestroyed(holder: SurfaceHolder) {
                                    engineController.onVulkanSurfaceDestroyed(ppssppActivity)
                                    holder.setSizeFromLayout()
                                }
                            })
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            // Honest diagnostic view when libppsspp_jni.so is not yet compiled from local third_party/ppsspp
            NativeCoreDiagnosticSurface(
                isoTitle = uiState.selectedIso?.title ?: "No ISO Selected",
                discId = uiState.selectedIso?.discId ?: "—",
                loadError = uiState.nativeStatus.loadError,
                telemetry = telemetry,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        // Modern Third-Person Touch Overlay
        ThirdPersonHudOverlay(
            layouts = uiState.hudLayouts,
            cameraSettings = uiState.cameraSettings,
            discId = uiState.selectedIso?.discId.orEmpty(),
            translator = inputTranslator,
            telemetry = telemetry,
            editMode = false,
            modifier = Modifier.fillMaxSize()
        )

        // Top Floating Status & Pause Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (uiState.graphicsSettings.showFpsCounter) {
                Surface(
                    color = FrostedHudGlass,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(1.dp, BorderSteel, RoundedCornerShape(999.dp))
                ) {
                    Text(
                        text = if (uiState.nativeStatus.nativeLibraryLoaded) {
                            "${uiState.graphicsSettings.backend.name} ${uiState.graphicsSettings.internalResolutionScale}x"
                        } else {
                            "HUD INPUT TEST • ${telemetry.activeCameraModeLabel.uppercase()}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = AnimusCyan,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Surface(
                color = FrostedHudGlass,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, BorderSteel, RoundedCornerShape(999.dp))
                    .clickable { inputTranslator.sendSelectPulse() }
                    .testTag("psp_select_button")
            ) {
                Text(
                    text = "SELECT",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            Surface(
                color = FrostedHudGlass,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, BorderSteel, RoundedCornerShape(999.dp))
                    .clickable { inputTranslator.sendStartPulse() }
                    .testTag("psp_start_button")
            ) {
                Text(
                    text = "START",
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            IconButton(
                onClick = {
                    pauseMenuOpen = true
                    engineController.pauseEmulation(activeGlSurfaceView, ppssppActivity)
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(FrostedHudGlass)
                    .border(1.dp, CrimsonBlade, RoundedCornerShape(999.dp))
                    .testTag("gameplay_pause_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Pause,
                    contentDescription = stringResource(R.string.cd_pause_menu),
                    tint = ParchmentWhite
                )
            }
        }

        AnimatedVisibility(
            visible = pauseMenuOpen,
            modifier = Modifier.fillMaxSize()
        ) {
            GameplayPauseDrawer(
                uiState = uiState,
                onResume = {
                    pauseMenuOpen = false
                    engineController.resumeEmulation(activeGlSurfaceView, ppssppActivity)
                },
                onUpdateCamera = onUpdateCamera,
                onSaveState = onSaveState,
                onLoadState = onLoadState,
                onResetGame = {
                    engineController.resetEmulation()
                    pauseMenuOpen = false
                },
                onOpenHudEditor = {
                    pauseMenuOpen = false
                    onOpenHudEditor()
                },
                onExit = onExitGameplay
            )
        }
    }
}

@Composable
private fun NativeCoreDiagnosticSurface(
    isoTitle: String,
    discId: String,
    loadError: String?,
    telemetry: InputTelemetrySnapshot,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.padding(horizontal = 40.dp, vertical = 52.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CharcoalSurface.copy(alpha = 0.88f),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .width(440.dp)
                .border(1.dp, AmberWarn.copy(alpha = 0.6f), MaterialTheme.shapes.large)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberWarn)
                    Text(
                        text = "PPSSPP NATIVE BINARY NOT YET BUILT",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberWarn
                    )
                }
                Text(
                    text = "ISO Loaded: $isoTitle ($discId). No fake gameplay is rendered because libppsspp_jni.so requires a local hrydgard/ppsspp C++ checkout compiled with Android NDK/CMake.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ParchmentWhite
                )
                Text(
                    text = "Live Touch Telemetry — Stick (${String.format(Locale.US, "%.2f, %.2f", telemetry.leftStickX, telemetry.leftStickY)}) • Cam (${String.format(Locale.US, "%.2f, %.2f", telemetry.cameraVelX, telemetry.cameraVelY)}) • Keys: ${telemetry.activePspKeys.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AnimusCyan
                )
                if (!loadError.isNullOrBlank()) {
                    Text(
                        text = loadError,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun GameplayPauseDrawer(
    uiState: EmulatorUiState,
    onResume: () -> Unit,
    onUpdateCamera: ((CameraSettings) -> CameraSettings) -> Unit,
    onSaveState: (Int) -> Unit,
    onLoadState: (Int) -> Unit,
    onResetGame: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onExit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = CharcoalSurface,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .fillMaxHeight(0.88f)
                .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("SESSION PAUSED", style = MaterialTheme.typography.headlineMedium, color = ParchmentWhite)
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonBlade),
                        modifier = Modifier.testTag("pause_resume_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESUME")
                    }
                }

                // Live Camera Sensitivity & Inversion
                Text(
                    text = "Camera Sensitivity (${String.format(Locale.US, "%.2fx", uiState.cameraSettings.sensitivity)})",
                    style = MaterialTheme.typography.titleMedium,
                    color = ParchmentWhite
                )
                Slider(
                    value = uiState.cameraSettings.sensitivity,
                    onValueChange = { v -> onUpdateCamera { it.copy(sensitivity = v) } },
                    valueRange = 0.4f..3.0f,
                    colors = SliderDefaults.colors(thumbColor = CrimsonBlade, activeTrackColor = CrimsonBlade)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Invert X", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.cameraSettings.invertX,
                            onCheckedChange = { c -> onUpdateCamera { it.copy(invertX = c) } }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Invert Y", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.cameraSettings.invertY,
                            onCheckedChange = { c -> onUpdateCamera { it.copy(invertY = c) } }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-Follow", style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = uiState.cameraSettings.autoCenterFollow,
                            onCheckedChange = { c -> onUpdateCamera { it.copy(autoCenterFollow = c) } }
                        )
                    }
                }

                // Camera Mode Quick Switch
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CameraControlMode.entries.forEach { mode ->
                        val selected = uiState.cameraSettings.mode == mode
                        OutlinedButton(
                            onClick = { onUpdateCamera { it.copy(mode = mode) } },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) CrimsonBlade.copy(alpha = 0.25f) else ElevatedSteel
                            )
                        ) {
                            Text(mode.name.replace("_", " "), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Save & Load State Slots
                Text("Save / Load States", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (0..2).forEach { slot ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .background(ElevatedSteel, MaterialTheme.shapes.medium)
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Slot ${slot + 1}", style = MaterialTheme.typography.labelMedium, color = AnimusCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    onClick = { onSaveState(slot) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Save, contentDescription = "Save Slot ${slot + 1}", modifier = Modifier.size(16.dp))
                                }
                                OutlinedButton(
                                    onClick = { onLoadState(slot) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = "Load Slot ${slot + 1}", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(onClick = onOpenHudEditor, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Tune, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("EDIT HUD")
                    }
                    OutlinedButton(onClick = onResetGame, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("RESET PSP")
                    }
                    OutlinedButton(onClick = onExit, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("EXIT")
                    }
                }
            }
        }
    }
}
