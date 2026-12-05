package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.EngineChecklistSnapshot
import com.example.model.IntegrationGuideMode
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupChecklistScreen(
    checklist: EngineChecklistSnapshot,
    onRefreshChecklist: () -> Unit,
    onSyncDefaultsNow: () -> Unit,
    onBack: () -> Unit
) {
    var mode by remember { mutableStateOf(IntegrationGuideMode.ANDROID_STUDIO_CLONE) }
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        onRefreshChecklist()
    }

    fun copyWithToast(label: String, text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbarHostState.showSnackbar("Copied $label")
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "PPSSPP Setup Checklist",
                        style = MaterialTheme.typography.titleLarge,
                        color = ParchmentWhite
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("setup_checklist_back_button")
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
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Verification Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Live Readiness Diagnostics",
                                style = MaterialTheme.typography.titleLarge,
                                color = ParchmentWhite
                            )
                            OutlinedButton(
                                onClick = {
                                    onSyncDefaultsNow()
                                    onRefreshChecklist()
                                },
                                modifier = Modifier.testTag("refresh_checklist_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("RE-VERIFY", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        ChecklistRow(
                            title = "PPSSPP C++ Source Tree",
                            detail = if (checklist.sourcePresentAtBuild) {
                                "Detected third_party/ppsspp/CMakeLists.txt at build time"
                            } else {
                                "Not present yet (expected at third_party/ppsspp)"
                            },
                            passed = checklist.sourcePresentAtBuild
                        )
                        ChecklistRow(
                            title = "Native Engine Binary (libppsspp_jni.so)",
                            detail = if (checklist.nativeLibraryLoaded) {
                                "Loaded arm64-v8a PPSSPP JNI runtime successfully"
                            } else {
                                checklist.nativeLoadError ?: "Not compiled or packaged in jniLibs/arm64-v8a yet"
                            },
                            passed = checklist.nativeLibraryLoaded
                        )
                        ChecklistRow(
                            title = "PPSSPP System Assets (ppge_atlas.zim & flash0)",
                            detail = if (checklist.hasPpgeAtlasAsset && checklist.hasFlash0Assets) {
                                "Both ppge_atlas.zim and flash0 fonts packaged in APK assets"
                            } else {
                                "Missing ppge_atlas.zim (${checklist.hasPpgeAtlasAsset}) or flash0 (${checklist.hasFlash0Assets})"
                            },
                            passed = checklist.hasPpgeAtlasAsset && checklist.hasFlash0Assets
                        )
                        ChecklistRow(
                            title = "Memstick Config, CWCheats & Selected ISO",
                            detail = "ppsspp.ini=${checklist.hasPpssppIni}, Bloodlines CWCheats (ULUS10455/ULES01367/ULES01368)=${checklist.hasBloodlinesCheats}, ISO=${checklist.hasSelectedIso}",
                            passed = checklist.hasPpssppIni && checklist.hasBloodlinesCheats && checklist.hasSelectedIso
                        )
                    }
                }

                // Integration Path Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IntegrationGuideMode.entries.forEach { option ->
                        val selected = mode == option
                        Button(
                            onClick = { mode = option },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (selected) CrimsonBlade else ElevatedSteel,
                                contentColor = ParchmentWhite
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("guide_mode_${option.name.lowercase()}")
                        ) {
                            Text(option.label, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                if (mode == IntegrationGuideMode.ANDROID_STUDIO_CLONE) {
                    AndroidStudioGuideSteps(onCopy = ::copyWithToast)
                } else {
                    PrebuiltUploadGuideSteps(onCopy = ::copyWithToast)
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    detail: String,
    passed: Boolean
) {
    val accent = if (passed) EmeraldReady else AmberWarn
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ElevatedSteel, MaterialTheme.shapes.medium)
            .border(1.dp, accent.copy(alpha = 0.4f), MaterialTheme.shapes.medium)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.HourglassTop,
            contentDescription = if (passed) "Ready" else "Pending",
            tint = accent,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = SlateMuted)
        }
    }
}

@Composable
private fun AndroidStudioGuideSteps(onCopy: (String, String) -> Unit) {
    GuideStepCard(
        stepNumber = "STEP 1",
        title = "Export to GitHub or ZIP & Open in Android Studio",
        description = "Export this project from AI Studio settings, open the root folder in Android Studio, and verify Android NDK (r26d/r27+) and CMake 3.22.1+ are installed in SDK Manager.",
        codeBlock = null,
        onCopy = null
    )
    GuideStepCard(
        stepNumber = "STEP 2",
        title = "Clone Official PPSSPP With Recursive Submodules",
        description = "Run this inside the exported project root so ppsspp-ffmpeg, glslang, SPIRV-Cross, and PPSSPP assets are included:",
        codeBlock = "git clone --recurse-submodules https://github.com/hrydgard/ppsspp.git third_party/ppsspp",
        onCopy = { onCopy("clone command", it) }
    )
    GuideStepCard(
        stepNumber = "STEP 3",
        title = "Build FFmpeg Static Libraries (arm64-v8a)",
        description = "If CMake requests prebuilt FFmpeg archives for your NDK, export NDK and run upstream ppsspp-ffmpeg's arm64-v8a script (requires bash, make, yasm, diffutils):",
        codeBlock = "cd third_party/ppsspp/ffmpeg && NDK=\$ANDROID_NDK_HOME ./android_arm64-v8a.sh",
        onCopy = { onCopy("ffmpeg build command", it) }
    )
    GuideStepCard(
        stepNumber = "STEP 4",
        title = "Align JNI Signatures & Build APK",
        description = "Verify org.ppsspp.ppsspp.NativeApp against third_party/ppsspp/android/src/org/ppsspp/ppsspp/ and build the APK:",
        codeBlock = "./gradlew assembleDebug",
        onCopy = { onCopy("gradle build command", it) }
    )
}

@Composable
private fun PrebuiltUploadGuideSteps(onCopy: (String, String) -> Unit) {
    GuideStepCard(
        stepNumber = "STEP 1",
        title = "Place Prebuilt Native Libraries (arm64-v8a)",
        description = "If you already compiled PPSSPP with android/ab.sh, place libppsspp_jni.so and libc++_shared.so into this exact jniLibs path:",
        codeBlock = "app/src/main/jniLibs/arm64-v8a/libppsspp_jni.so\napp/src/main/jniLibs/arm64-v8a/libc++_shared.so",
        onCopy = { onCopy("jniLibs paths", it) }
    )
    GuideStepCard(
        stepNumber = "STEP 2",
        title = "Copy Required PPSSPP System Assets",
        description = "Copy PPSSPP's assets folder contents (especially ppge_atlas.zim, ui_atlas.zim, flash0/, shaders/, and compat.ini) into app/src/main/assets/:",
        codeBlock = "app/src/main/assets/ppge_atlas.zim\napp/src/main/assets/flash0/\napp/src/main/assets/shaders/",
        onCopy = { onCopy("assets paths", it) }
    )
    GuideStepCard(
        stepNumber = "STEP 3",
        title = "Rebuild & Tap Re-Verify Above",
        description = "Once those files are uploaded via the code editor or placed locally and the APK is rebuilt, all 4 readiness checks above will turn green.",
        codeBlock = null,
        onCopy = null
    )
}

@Composable
private fun GuideStepCard(
    stepNumber: String,
    title: String,
    description: String,
    codeBlock: String?,
    onCopy: ((String) -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = CharcoalSurface),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = CrimsonBlade.copy(alpha = 0.22f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = ParchmentWhite,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = ParchmentWhite)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)

            if (codeBlock != null && onCopy != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianBg, MaterialTheme.shapes.medium)
                        .border(1.dp, BorderSteel, MaterialTheme.shapes.medium)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = codeBlock,
                        style = MaterialTheme.typography.labelSmall,
                        color = AnimusCyan,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onCopy(codeBlock) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy command",
                            tint = ParchmentWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
