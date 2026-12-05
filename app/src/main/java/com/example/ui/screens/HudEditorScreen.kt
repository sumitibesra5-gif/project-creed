package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.emulator.InputTelemetrySnapshot
import com.example.model.ControlElementId
import com.example.model.DefaultHudLayouts
import com.example.model.HudControlLayout
import com.example.ui.EmulatorUiState
import com.example.ui.components.ThirdPersonHudOverlay
import com.example.ui.theme.AnimusCyan
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.CrimsonBlade
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ParchmentWhite
import com.example.ui.theme.SlateMuted
import java.util.Locale

@Composable
fun HudEditorScreen(
    uiState: EmulatorUiState,
    onSaveLayouts: (Map<ControlElementId, HudControlLayout>) -> Unit,
    onResetLayouts: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var draftLayouts by remember(uiState.hudLayouts) { mutableStateOf(uiState.hudLayouts) }
    var selectedId by remember { mutableStateOf(ControlElementId.CAMERA_PAD) }

    DisposableEffect(Unit) {
        val activity = context as? Activity
        val prevOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = prevOrientation
        }
    }

    BackHandler { onBack() }

    val selectedLayout = draftLayouts[selectedId] ?: DefaultHudLayouts.defaults().getValue(selectedId)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .drawBehind {
                val step = 48.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(BorderSteel.copy(alpha = 0.2f), Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(BorderSteel.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            }
    ) {
        // Live drag-and-drop canvas
        ThirdPersonHudOverlay(
            layouts = draftLayouts,
            cameraSettings = uiState.cameraSettings,
            discId = uiState.selectedIso?.discId.orEmpty(),
            translator = null,
            telemetry = InputTelemetrySnapshot(),
            editMode = true,
            selectedControlId = selectedId,
            onSelectControl = { selectedId = it },
            onDragControl = { id, nx, ny ->
                val curr = draftLayouts[id] ?: return@ThirdPersonHudOverlay
                draftLayouts = draftLayouts + (id to curr.copy(xFraction = nx, yFraction = ny))
                selectedId = id
            },
            modifier = Modifier.fillMaxSize()
        )

        // Top Compact Inspector & Save Bar
        Surface(
            color = CharcoalSurface.copy(alpha = 0.94f),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("hud_editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = ParchmentWhite
                    )
                }

                Column(modifier = Modifier.width(175.dp)) {
                    Text(
                        text = selectedId.defaultLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = AnimusCyan
                    )
                    Text(
                        text = selectedId.pspMappingSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateMuted
                    )
                }

                Column(modifier = Modifier.width(140.dp)) {
                    Text(
                        text = "Size ${String.format(Locale.US, "%.2fx", selectedLayout.scale)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentWhite
                    )
                    Slider(
                        value = selectedLayout.scale,
                        onValueChange = { s ->
                            draftLayouts = draftLayouts + (selectedId to selectedLayout.copy(scale = s))
                        },
                        valueRange = 0.60f..1.60f,
                        colors = SliderDefaults.colors(thumbColor = CrimsonBlade, activeTrackColor = CrimsonBlade)
                    )
                }

                Column(modifier = Modifier.width(140.dp)) {
                    Text(
                        text = "Opacity ${(selectedLayout.alpha * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = ParchmentWhite
                    )
                    Slider(
                        value = selectedLayout.alpha,
                        onValueChange = { a ->
                            draftLayouts = draftLayouts + (selectedId to selectedLayout.copy(alpha = a))
                        },
                        valueRange = 0.15f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = AnimusCyan, activeTrackColor = AnimusCyan)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Visible", style = MaterialTheme.typography.labelSmall, color = SlateMuted)
                    Spacer(modifier = Modifier.width(4.dp))
                    Switch(
                        checked = selectedLayout.visible,
                        onCheckedChange = { v ->
                            draftLayouts = draftLayouts + (selectedId to selectedLayout.copy(visible = v))
                        }
                    )
                }

                OutlinedButton(
                    onClick = {
                        draftLayouts = DefaultHudLayouts.defaults()
                        onResetLayouts()
                    },
                    modifier = Modifier.testTag("hud_editor_reset_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset HUD")
                }

                Button(
                    onClick = {
                        onSaveLayouts(draftLayouts)
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonBlade),
                    modifier = Modifier.testTag("hud_editor_save_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("SAVE")
                }
            }
        }
    }
}
