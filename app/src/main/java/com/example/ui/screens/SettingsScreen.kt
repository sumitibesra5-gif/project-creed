package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CameraControlMode
import com.example.model.CameraSettings
import com.example.model.GraphicsBackend
import com.example.model.GraphicsSettings
import com.example.ui.EmulatorUiState
import com.example.ui.theme.AnimusCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.ElevatedSteel
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: EmulatorUiState,
    memstickPath: String,
    onUpdateCamera: ((CameraSettings) -> CameraSettings) -> Unit,
    onUpdateGraphics: ((GraphicsSettings) -> GraphicsSettings) -> Unit,
    onOpenHudEditor: () -> Unit,
    onOpenSetupChecklist: () -> Unit,
    onSaveState: (Int) -> Unit,
    onLoadState: (Int) -> Unit,
    onRefreshStates: () -> Unit,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Camera", "Graphics", "States & Engine")

    LaunchedEffect(Unit) {
        onRefreshStates()
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.engine_settings),
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ParchmentWhite
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CharcoalSurface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = CharcoalSurface,
                contentColor = CrimsonBlade
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, style = MaterialTheme.typography.labelLarge) },
                        modifier = Modifier.testTag("settings_tab_$index")
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 820.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (selectedTab) {
                    0 -> CameraSettingsTab(
                        camera = uiState.cameraSettings,
                        onUpdateCamera = onUpdateCamera,
                        onOpenHudEditor = onOpenHudEditor
                    )
                    1 -> GraphicsSettingsTab(
                        graphics = uiState.graphicsSettings,
                        onUpdateGraphics = onUpdateGraphics
                    )
                    else -> SaveStatesAndEngineTab(
                        uiState = uiState,
                        memstickPath = memstickPath,
                        onSaveState = onSaveState,
                        onLoadState = onLoadState,
                        onOpenSetupChecklist = onOpenSetupChecklist
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraSettingsTab(
    camera: CameraSettings,
    onUpdateCamera: ((CameraSettings) -> CameraSettings) -> Unit,
    onOpenHudEditor: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Camera Translation Mode", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
            CameraControlMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateCamera { it.copy(mode = mode) } }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    RadioButton(
                        selected = camera.mode == mode,
                        onClick = { onUpdateCamera { it.copy(mode = mode) } }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                        Text(mode.description, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
                    }
                }
            }
            Text(
                text = "Note: Assassin's Creed: Bloodlines originally uses L+Face Buttons for camera. CWCheat mode applies a region-matched memory patch (ULUS10455/ULES01367); Auto-Follow triggers periodic L-recenter pulses during sharp turns.",
                style = MaterialTheme.typography.labelSmall,
                color = AnimusCyan
            )
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Camera Sensitivity: ${String.format(Locale.US, "%.2fx", camera.sensitivity)}",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite
            )
            Slider(
                value = camera.sensitivity,
                onValueChange = { v -> onUpdateCamera { it.copy(sensitivity = v) } },
                valueRange = 0.4f..3.0f,
                colors = SliderDefaults.colors(thumbColor = CrimsonBlade, activeTrackColor = CrimsonBlade)
            )

            Text(
                text = "Stick Deadzone: ${(camera.deadzone * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite
            )
            Slider(
                value = camera.deadzone,
                onValueChange = { v -> onUpdateCamera { it.copy(deadzone = v) } },
                valueRange = 0.02f..0.25f,
                colors = SliderDefaults.colors(thumbColor = AnimusCyan, activeTrackColor = AnimusCyan)
            )

            SettingSwitchRow("Invert Horizontal (X) Camera", camera.invertX) { checked ->
                onUpdateCamera { it.copy(invertX = checked) }
            }
            SettingSwitchRow("Invert Vertical (Y) Camera", camera.invertY) { checked ->
                onUpdateCamera { it.copy(invertY = checked) }
            }
            SettingSwitchRow("Auto-Center Follow Mode", camera.autoCenterFollow) { checked ->
                onUpdateCamera { it.copy(autoCenterFollow = checked) }
            }

            Button(
                onClick = onOpenHudEditor,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonBlade),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("settings_open_hud_editor_button")
            ) {
                Icon(Icons.Rounded.Gamepad, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("OPEN BUTTON & JOYSTICK LAYOUT EDITOR")
            }
        }
    }
}

@Composable
private fun GraphicsSettingsTab(
    graphics: GraphicsSettings,
    onUpdateGraphics: ((GraphicsSettings) -> GraphicsSettings) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("PPSSPP Rendering Backend", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
            GraphicsBackend.entries.forEach { backend ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdateGraphics { it.copy(backend = backend) } }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = graphics.backend == backend,
                        onClick = { onUpdateGraphics { it.copy(backend = backend) } }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(backend.label, style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite)
                }
            }

            Text(
                text = "Rendering Resolution: ${graphics.internalResolutionScale}x PSP (${graphics.internalResolutionScale * 480}×${graphics.internalResolutionScale * 272})",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..4).forEach { scale ->
                    val selected = graphics.internalResolutionScale == scale
                    OutlinedButton(
                        onClick = { onUpdateGraphics { it.copy(internalResolutionScale = scale) } },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) CrimsonBlade.copy(alpha = 0.25f) else ElevatedSteel
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("${scale}x", color = ParchmentWhite)
                    }
                }
            }

            Text(
                text = "Frameskip: ${if (graphics.frameskip == 0) "Off (60/30 FPS Native)" else "${graphics.frameskip} Frame(s)"}",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (0..2).forEach { skip ->
                    val selected = graphics.frameskip == skip
                    OutlinedButton(
                        onClick = { onUpdateGraphics { it.copy(frameskip = skip) } },
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (selected) AnimusCyan.copy(alpha = 0.22f) else ElevatedSteel
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (skip == 0) "Off" else "$skip", color = ParchmentWhite)
                    }
                }
            }

            SettingSwitchRow("Show FPS Telemetry Overlay", graphics.showFpsCounter) { checked ->
                onUpdateGraphics { it.copy(showFpsCounter = checked) }
            }
            SettingSwitchRow("Hardware Transform & Lighting", graphics.hardwareTransform) { checked ->
                onUpdateGraphics { it.copy(hardwareTransform = checked) }
            }
            SettingSwitchRow("Lazy Texture Caching (Speedhack)", graphics.lazyTextureCaching) { checked ->
                onUpdateGraphics { it.copy(lazyTextureCaching = checked) }
            }
        }
    }
}

@Composable
private fun SaveStatesAndEngineTab(
    uiState: EmulatorUiState,
    memstickPath: String,
    onSaveState: (Int) -> Unit,
    onLoadState: (Int) -> Unit,
    onOpenSetupChecklist: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM dd, HH:mm", Locale.US) }

    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = "Save States (${uiState.selectedIso?.discId ?: "No Game Selected"})",
                style = MaterialTheme.typography.titleMedium,
                color = ParchmentWhite
            )
            val slots = uiState.saveStates.ifEmpty {
                (0..4).map { com.example.model.SaveStateSlot(it, false) }
            }
            slots.forEach { slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderSteel, MaterialTheme.shapes.medium)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("State Slot ${slot.slotIndex + 1}", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
                        Text(
                            text = if (slot.exists) {
                                "Saved ${formatter.format(Date(slot.modifiedEpochMs))}"
                            } else {
                                "Empty slot"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveState(slot.slotIndex) },
                            enabled = uiState.nativeStatus.nativeLibraryLoaded
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = "Save to slot ${slot.slotIndex + 1}")
                        }
                        OutlinedButton(
                            onClick = { onLoadState(slot.slotIndex) },
                            enabled = uiState.nativeStatus.nativeLibraryLoaded && slot.exists
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = "Load slot ${slot.slotIndex + 1}")
                        }
                    }
                }
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = AnimusCyan)
                Text("PPSSPP NDK / CMake Integration Diagnostics", style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
            }
            Text(
                text = "Local PPSSPP source at build: ${uiState.nativeStatus.sourcePresentAtBuild}",
                style = MaterialTheme.typography.labelMedium,
                color = SlateMuted
            )
            Text(
                text = "Native libppsspp_jni.so loaded: ${uiState.nativeStatus.nativeLibraryLoaded}",
                style = MaterialTheme.typography.labelMedium,
                color = if (uiState.nativeStatus.nativeLibraryLoaded) AnimusCyan else SlateMuted
            )
            Text(
                text = "Memstick & ppsspp.ini path:\n$memstickPath",
                style = MaterialTheme.typography.labelSmall,
                color = SlateMuted
            )
            OutlinedButton(
                onClick = onOpenSetupChecklist,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_open_checklist_button")
            ) {
                Text("OPEN ENGINE SETUP CHECKLIST")
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = ParchmentWhite, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
