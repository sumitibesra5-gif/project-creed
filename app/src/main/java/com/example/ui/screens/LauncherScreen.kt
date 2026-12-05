package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SelectedGameIso
import com.example.ui.EmulatorUiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AnimusCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.ElevatedSteel
import com.example.ui.theme.EmeraldReady
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateMuted
import java.util.Locale

@Composable
fun LauncherScreen(
    uiState: EmulatorUiState,
    onSelectIsoClick: () -> Unit,
    onLaunchGameClick: () -> Unit,
    onOpenHudEditor: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSetupChecklist: () -> Unit,
    onQuickLoadState: (Int) -> Unit
) {
    var showNativeBuildGuide by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .drawBehind {
                    // Subtle Animus geometric grid lines
                    val step = 64.dp.toPx()
                    var x = 0f
                    while (x < size.width) {
                        drawLine(
                            color = BorderSteel.copy(alpha = 0.14f),
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = 1f
                        )
                        x += step
                    }
                }
        ) {
            val isWide = maxWidth >= 720.dp
            val scrollState = rememberScrollState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 980.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    HeroBannerCard(
                        nativeReady = uiState.nativeStatus.nativeLibraryLoaded,
                        onToggleDiagnostics = onOpenSetupChecklist
                    )

                    AnimatedVisibility(visible = !uiState.nativeStatus.nativeLibraryLoaded) {
                        NativeCoreReadinessCard(
                            sourcePresentAtBuild = uiState.nativeStatus.sourcePresentAtBuild,
                            nativeLoaded = uiState.nativeStatus.nativeLibraryLoaded,
                            loadError = uiState.nativeStatus.loadError,
                            onOpenSetupChecklist = onOpenSetupChecklist
                        )
                    }

                    uiState.statusBanner?.let { msg ->
                        Surface(
                            color = ElevatedSteel,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, AnimusCyan.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ParchmentWhite,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(modifier = Modifier.weight(1.25f)) {
                                GameLibrarySection(
                                    iso = uiState.selectedIso,
                                    isParsing = uiState.isParsingIso,
                                    hasSaveState = uiState.saveStates.any { it.exists },
                                    firstSaveSlot = uiState.saveStates.firstOrNull { it.exists }?.slotIndex ?: 0,
                                    onSelectIsoClick = onSelectIsoClick,
                                    onLaunchGameClick = onLaunchGameClick,
                                    onQuickLoadState = onQuickLoadState
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                ControlAndEngineQuickCards(
                                    uiState = uiState,
                                    onOpenHudEditor = onOpenHudEditor,
                                    onOpenSettings = onOpenSettings
                                )
                            }
                        }
                    } else {
                        GameLibrarySection(
                            iso = uiState.selectedIso,
                            isParsing = uiState.isParsingIso,
                            hasSaveState = uiState.saveStates.any { it.exists },
                            firstSaveSlot = uiState.saveStates.firstOrNull { it.exists }?.slotIndex ?: 0,
                            onSelectIsoClick = onSelectIsoClick,
                            onLaunchGameClick = onLaunchGameClick,
                            onQuickLoadState = onQuickLoadState
                        )
                        ControlAndEngineQuickCards(
                            uiState = uiState,
                            onOpenHudEditor = onOpenHudEditor,
                            onOpenSettings = onOpenSettings
                        )
                    }

                    Text(
                        text = "Provide your own legally obtained PSP ISO/CSO disc image. No game ROMs or copyrighted BIOS files are bundled. Built for PPSSPP (GPLv2+).",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBannerCard(
    nativeReady: Boolean,
    onToggleDiagnostics: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(MaterialTheme.shapes.large)
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_animus_banner_1796483432352),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.25f),
                            ObsidianBg.copy(alpha = 0.92f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.launcher_subtitle),
                    style = MaterialTheme.typography.labelSmall,
                    color = AnimusCyan
                )
                Surface(
                    color = if (nativeReady) EmeraldReady.copy(alpha = 0.18f) else AmberWarn.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onToggleDiagnostics() }
                        .testTag("engine_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (nativeReady) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                            contentDescription = "Engine Status",
                            tint = if (nativeReady) EmeraldReady else AmberWarn,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (nativeReady) "PPSSPP NATIVE READY" else "NDK CORE PENDING",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (nativeReady) EmeraldReady else AmberWarn
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.launcher_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = ParchmentWhite
                )
                Text(
                    text = "Direct PPSSPP Android Engine • Modern 3rd-Person Touch Camera",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            }
        }
    }
}

@Composable
private fun NativeCoreReadinessCard(
    sourcePresentAtBuild: Boolean,
    nativeLoaded: Boolean,
    loadError: String?,
    onOpenSetupChecklist: () -> Unit
) {
    if (nativeLoaded) return
    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, AmberWarn.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.native_engine_missing),
                style = MaterialTheme.typography.titleMedium,
                color = AmberWarn
            )
            Text(
                text = "CMake & JNI bridge are configured (sourcePresentAtBuild=$sourcePresentAtBuild). Export to Android Studio/GitHub and clone hrydgard/ppsspp into third_party/ppsspp to compile libppsspp_jni.so.",
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentWhite
            )
            if (!loadError.isNullOrBlank()) {
                Text(
                    text = "Runtime detail: $loadError",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateMuted
                )
            }
            OutlinedButton(
                onClick = onOpenSetupChecklist,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_setup_checklist_button")
            ) {
                Text("OPEN SETUP CHECKLIST & BUILD GUIDE", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun GameLibrarySection(
    iso: SelectedGameIso?,
    isParsing: Boolean,
    hasSaveState: Boolean,
    firstSaveSlot: Int,
    onSelectIsoClick: () -> Unit,
    onLaunchGameClick: () -> Unit,
    onQuickLoadState: (Int) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (iso == null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.no_iso_selected),
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentWhite
                    )
                    Text(
                        text = stringResource(R.string.no_iso_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = iso.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = ParchmentWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = if (iso.isBloodlinesDetected) CrimsonBlade.copy(alpha = 0.25f) else ElevatedSteel,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = iso.discId,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (iso.isBloodlinesDetected) ParchmentWhite else AnimusCyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = "${iso.displayName} • ${iso.format.name} • ${formatSize(iso.sizeBytes)} • ${iso.region}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (iso.isBloodlinesDetected) {
                        Text(
                            text = "Verified Assassin's Creed: Bloodlines profile active (3rd-Person HUD + Right-Analog patch ready).",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldReady
                        )
                    }
                }
            }

            Button(
                onClick = onSelectIsoClick,
                enabled = !isParsing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonBlade,
                    contentColor = ParchmentWhite
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("select_iso_button")
            ) {
                if (isParsing) {
                    CircularProgressIndicator(
                        color = ParchmentWhite,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("READING PSP HEADER...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (iso == null) stringResource(R.string.select_game_iso) else "CHANGE GAME ISO",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            if (iso != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = onLaunchGameClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElevatedSteel,
                            contentColor = ParchmentWhite
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .border(1.dp, CrimsonBlade, MaterialTheme.shapes.medium)
                            .testTag("launch_game_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.launch_game), style = MaterialTheme.typography.labelLarge)
                    }

                    if (hasSaveState) {
                        OutlinedButton(
                            onClick = { onQuickLoadState(firstSaveSlot) },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("quick_load_state_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SLOT ${firstSaveSlot + 1}", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlAndEngineQuickCards(
    uiState: EmulatorUiState,
    onOpenHudEditor: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
                .clickable { onOpenHudEditor() }
                .testTag("open_hud_editor_card")
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = CrimsonBlade.copy(alpha = 0.2f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Gamepad,
                        contentDescription = stringResource(R.string.cd_hud_editor),
                        tint = CrimsonBlade,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.hud_editor),
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite
                    )
                    Text(
                        text = "Drag-and-drop joystick, camera pad, size & transparency",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = SlateMuted)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
                .clickable { onOpenSettings() }
                .testTag("open_settings_card")
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = AnimusCyan.copy(alpha = 0.16f),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = AnimusCyan,
                        modifier = Modifier
                            .padding(12.dp)
                            .size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.engine_settings),
                        style = MaterialTheme.typography.titleMedium,
                        color = ParchmentWhite
                    )
                    Text(
                        text = "${uiState.graphicsSettings.backend.name} • ${uiState.graphicsSettings.internalResolutionScale}x PSP • Camera ${String.format(Locale.US, "%.1fx", uiState.cameraSettings.sensitivity)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = SlateMuted)
            }
        }
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "Unknown size"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) {
        String.format(Locale.US, "%.2f GB", mb / 1024.0)
    } else {
        String.format(Locale.US, "%.0f MB", mb)
    }
}
