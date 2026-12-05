package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.IsoMetadataParser
import com.example.data.PpssppConfigSync
import com.example.data.PreferencesRepository
import com.example.emulator.InputTelemetrySnapshot
import com.example.emulator.PpssppEngineController
import com.example.emulator.ThirdPersonInputTranslator
import com.example.model.CameraSettings
import com.example.model.ControlElementId
import com.example.model.DefaultHudLayouts
import com.example.model.EngineChecklistSnapshot
import com.example.model.GraphicsSettings
import com.example.model.HudControlLayout
import com.example.model.NativeEngineStatus
import com.example.model.SaveStateSlot
import com.example.model.SelectedGameIso
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.ppsspp.ppsspp.PpssppActivity

data class EmulatorUiState(
    val selectedIso: SelectedGameIso? = null,
    val cameraSettings: CameraSettings = CameraSettings(),
    val graphicsSettings: GraphicsSettings = GraphicsSettings(),
    val hudLayouts: Map<ControlElementId, HudControlLayout> = DefaultHudLayouts.defaults(),
    val nativeStatus: NativeEngineStatus = NativeEngineStatus(false, false, null, null),
    val isEngineBooted: Boolean = false,
    val engineChecklist: EngineChecklistSnapshot = EngineChecklistSnapshot(),
    val saveStates: List<SaveStateSlot> = emptyList(),
    val isParsingIso: Boolean = false,
    val statusBanner: String? = null,
    val pendingAutoLaunch: Boolean = false
)

class EmulatorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository(application)
    val configSync = PpssppConfigSync(application)
    val engineController = PpssppEngineController(application, configSync)
    val inputTranslator = ThirdPersonInputTranslator(
        scope = viewModelScope,
        isNativeActive = { engineController.checkNativeStatus().nativeLibraryLoaded }
    )

    private val _nativeStatus = MutableStateFlow(engineController.checkNativeStatus())
    private val _isEngineBooted = MutableStateFlow(false)
    private val _engineChecklist = MutableStateFlow(EngineChecklistSnapshot())
    private val _saveStates = MutableStateFlow<List<SaveStateSlot>>(emptyList())
    private val _isParsingIso = MutableStateFlow(false)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _pendingAutoLaunch = MutableStateFlow(false)

    val telemetry: StateFlow<InputTelemetrySnapshot> = inputTranslator.telemetry

    private val combinedSettings = combine(
        prefs.selectedIsoFlow,
        prefs.cameraSettingsFlow,
        prefs.graphicsSettingsFlow,
        prefs.hudLayoutsFlow
    ) { iso, cam, gfx, hud ->
        Quad(iso, cam, gfx, hud)
    }

    private val combinedDiagnostics = combine(
        _nativeStatus,
        _isEngineBooted,
        _engineChecklist,
        _saveStates
    ) { native, booted, checklist, states ->
        DiagQuad(native, booted, checklist, states)
    }

    val uiState: StateFlow<EmulatorUiState> = combine(
        combinedSettings,
        combinedDiagnostics,
        _isParsingIso,
        _statusBanner,
        _pendingAutoLaunch
    ) { quad, diag, parsing, banner, autoLaunch ->
        EmulatorUiState(
            selectedIso = quad.iso,
            cameraSettings = quad.camera,
            graphicsSettings = quad.graphics,
            hudLayouts = quad.hud,
            nativeStatus = diag.native,
            isEngineBooted = diag.booted,
            engineChecklist = diag.checklist,
            saveStates = diag.states,
            isParsingIso = parsing,
            statusBanner = banner,
            pendingAutoLaunch = autoLaunch
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = EmulatorUiState(nativeStatus = _nativeStatus.value)
    )

    init {
        viewModelScope.launch {
            prefs.selectedIsoFlow.collect { iso ->
                if (iso != null) {
                    _saveStates.value = configSync.listSaveStateSlots(iso.discId)
                }
                refreshEngineChecklist(hasIsoOverride = iso != null)
            }
        }
    }

    fun refreshEngineChecklist(hasIsoOverride: Boolean? = null) {
        viewModelScope.launch {
            val status = engineController.checkNativeStatus()
            _nativeStatus.value = status
            val snapshot = withContext(Dispatchers.IO) {
                val (hasAtlas, hasFlash0) = configSync.probeAssetReadiness()
                EngineChecklistSnapshot(
                    sourcePresentAtBuild = status.sourcePresentAtBuild,
                    nativeLibraryLoaded = status.nativeLibraryLoaded,
                    nativeLoadError = status.loadError,
                    hasPpgeAtlasAsset = hasAtlas,
                    hasFlash0Assets = hasFlash0,
                    hasPpssppIni = configSync.hasPpssppIni(),
                    hasBloodlinesCheats = configSync.hasBloodlinesCheats(),
                    hasSelectedIso = hasIsoOverride ?: (uiState.value.selectedIso != null),
                    memstickPath = configSync.memstickRoot().absolutePath
                )
            }
            _engineChecklist.value = snapshot
        }
    }

    fun onIsoPicked(uri: Uri) {
        val context = getApplication<Application>()
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        viewModelScope.launch {
            _isParsingIso.value = true
            _statusBanner.value = null
            val result = IsoMetadataParser.parse(context, uri)
            _isParsingIso.value = false

            result.onSuccess { parsedIso ->
                prefs.saveSelectedIso(parsedIso)
                val current = uiState.value
                configSync.syncConfiguration(
                    current.graphicsSettings,
                    current.cameraSettings,
                    parsedIso.discId
                )
                _saveStates.value = configSync.listSaveStateSlots(parsedIso.discId)
                refreshEngineChecklist(hasIsoOverride = true)
                _pendingAutoLaunch.value = true
            }.onFailure { err ->
                _statusBanner.value = "Could not read ISO: ${err.message ?: "Invalid PSP image"}"
            }
        }
    }

    fun syncDefaultConfigFiles() {
        val current = uiState.value
        val discId = current.selectedIso?.discId ?: "ULUS10455"
        configSync.syncConfiguration(current.graphicsSettings, current.cameraSettings, discId)
        refreshEngineChecklist()
    }

    fun consumeAutoLaunch() {
        _pendingAutoLaunch.value = false
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun prepareGameSession(
        activity: PpssppActivity?,
        displayWidth: Int,
        displayHeight: Int,
        displayDpi: Int,
        refreshRate: Float
    ): NativeEngineStatus {
        val state = uiState.value
        val iso = state.selectedIso ?: return _nativeStatus.value
        val status = engineController.prepareAndBoot(
            activity = activity,
            iso = iso,
            graphics = state.graphicsSettings,
            camera = state.cameraSettings,
            displayWidth = displayWidth,
            displayHeight = displayHeight,
            displayDpi = displayDpi,
            refreshRate = refreshRate
        )
        _nativeStatus.value = status
        _isEngineBooted.value = engineController.isInitialized
        _saveStates.value = configSync.listSaveStateSlots(iso.discId)
        return status
    }

    fun updateCameraSettings(transform: (CameraSettings) -> CameraSettings) {
        viewModelScope.launch {
            val updated = transform(uiState.value.cameraSettings)
            prefs.updateCameraSettings(updated)
            val isoId = uiState.value.selectedIso?.discId ?: "ULUS10455"
            configSync.syncConfiguration(uiState.value.graphicsSettings, updated, isoId)
        }
    }

    fun updateGraphicsSettings(transform: (GraphicsSettings) -> GraphicsSettings) {
        viewModelScope.launch {
            val updated = transform(uiState.value.graphicsSettings)
            prefs.updateGraphicsSettings(updated)
            val isoId = uiState.value.selectedIso?.discId ?: "ULUS10455"
            configSync.syncConfiguration(updated, uiState.value.cameraSettings, isoId)
        }
    }

    fun saveHudLayouts(layouts: Map<ControlElementId, HudControlLayout>) {
        viewModelScope.launch {
            prefs.saveHudLayouts(layouts)
            _statusBanner.value = "HUD layout saved"
        }
    }

    fun resetHudLayouts() {
        viewModelScope.launch {
            prefs.resetHudLayouts()
            _statusBanner.value = "HUD layout reset to defaults"
        }
    }

    fun saveState(slot: Int) {
        val ok = engineController.saveState(slot)
        val isoId = uiState.value.selectedIso?.discId.orEmpty()
        if (isoId.isNotEmpty()) {
            _saveStates.value = configSync.listSaveStateSlots(isoId)
        }
        _statusBanner.value = if (ok) {
            "Saved state to Slot ${slot + 1}"
        } else {
            "Save state unavailable until libppsspp_jni.so is compiled"
        }
    }

    fun loadState(slot: Int) {
        val ok = engineController.loadState(slot)
        _statusBanner.value = if (ok) {
            "Loaded state from Slot ${slot + 1}"
        } else {
            "Load state unavailable until libppsspp_jni.so is compiled"
        }
    }

    fun refreshSaveStates() {
        val isoId = uiState.value.selectedIso?.discId ?: return
        _saveStates.value = configSync.listSaveStateSlots(isoId)
    }

    override fun onCleared() {
        super.onCleared()
        inputTranslator.releaseAll()
        engineController.shutdown()
    }

    private data class Quad(
        val iso: SelectedGameIso?,
        val camera: CameraSettings,
        val graphics: GraphicsSettings,
        val hud: Map<ControlElementId, HudControlLayout>
    )

    private data class DiagQuad(
        val native: NativeEngineStatus,
        val booted: Boolean,
        val checklist: EngineChecklistSnapshot,
        val states: List<SaveStateSlot>
    )
}
