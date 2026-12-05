package com.example

import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.EmulatorViewModel
import com.example.ui.screens.GameplayScreen
import com.example.ui.screens.HudEditorScreen
import com.example.ui.screens.LauncherScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupChecklistScreen
import com.example.ui.theme.BloodlinesPspTheme
import org.ppsspp.ppsspp.PpssppActivity

object Routes {
    const val LAUNCHER = "launcher"
    const val GAMEPLAY = "gameplay"
    const val HUD_EDITOR = "hud_editor"
    const val SETTINGS = "settings"
    const val SETUP_CHECKLIST = "setup_checklist"
}

class MainActivity : PpssppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BloodlinesPspTheme {
                val viewModel: EmulatorViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
                val navController = rememberNavController()

                val isoPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        viewModel.onIsoPicked(uri)
                    }
                }

                // Automatically launch gameplay once a new ISO finishes parsing
                LaunchedEffect(uiState.pendingAutoLaunch) {
                    if (uiState.pendingAutoLaunch && uiState.selectedIso != null) {
                        viewModel.consumeAutoLaunch()
                        navController.navigate(Routes.GAMEPLAY) {
                            launchSingleTop = true
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.LAUNCHER
                ) {
                    composable(Routes.LAUNCHER) {
                        LauncherScreen(
                            uiState = uiState,
                            onSelectIsoClick = {
                                isoPickerLauncher.launch(arrayOf("*/*"))
                            },
                            onLaunchGameClick = {
                                navController.navigate(Routes.GAMEPLAY) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenHudEditor = {
                                navController.navigate(Routes.HUD_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSettings = {
                                navController.navigate(Routes.SETTINGS) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSetupChecklist = {
                                navController.navigate(Routes.SETUP_CHECKLIST) {
                                    launchSingleTop = true
                                }
                            },
                            onQuickLoadState = { slot ->
                                viewModel.loadState(slot)
                                navController.navigate(Routes.GAMEPLAY) {
                                    launchSingleTop = true
                                }
                            }
                        )
                    }

                    composable(Routes.GAMEPLAY) {
                        GameplayScreen(
                            uiState = uiState,
                            telemetry = telemetry,
                            engineController = viewModel.engineController,
                            inputTranslator = viewModel.inputTranslator,
                            onPrepareBoot = { activity, width, height, dpi, refresh ->
                                viewModel.prepareGameSession(activity, width, height, dpi, refresh)
                            },
                            onUpdateCamera = { viewModel.updateCameraSettings(it) },
                            onSaveState = { viewModel.saveState(it) },
                            onLoadState = { viewModel.loadState(it) },
                            onOpenHudEditor = {
                                navController.navigate(Routes.HUD_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onExitGameplay = {
                                navController.popBackStack()
                            }
                        )
                    }

                    composable(Routes.HUD_EDITOR) {
                        HudEditorScreen(
                            uiState = uiState,
                            onSaveLayouts = { viewModel.saveHudLayouts(it) },
                            onResetLayouts = { viewModel.resetHudLayouts() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            uiState = uiState,
                            memstickPath = viewModel.configSync.memstickRoot().absolutePath,
                            onUpdateCamera = { viewModel.updateCameraSettings(it) },
                            onUpdateGraphics = { viewModel.updateGraphicsSettings(it) },
                            onOpenHudEditor = {
                                navController.navigate(Routes.HUD_EDITOR) {
                                    launchSingleTop = true
                                }
                            },
                            onOpenSetupChecklist = {
                                navController.navigate(Routes.SETUP_CHECKLIST) {
                                    launchSingleTop = true
                                }
                            },
                            onSaveState = { viewModel.saveState(it) },
                            onLoadState = { viewModel.loadState(it) },
                            onRefreshStates = { viewModel.refreshSaveStates() },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.SETUP_CHECKLIST) {
                        SetupChecklistScreen(
                            checklist = uiState.engineChecklist,
                            onRefreshChecklist = { viewModel.refreshEngineChecklist() },
                            onSyncDefaultsNow = { viewModel.syncDefaultConfigFiles() },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
