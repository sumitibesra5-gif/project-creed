package com.example.model

enum class GraphicsBackend(val label: String, val ppssppIniValue: Int) {
    VULKAN("Vulkan (Recommended)", 3),
    OPENGL_ES("OpenGL ES 3.0", 0)
}

enum class CameraControlMode(val label: String, val description: String) {
    DUAL_HYBRID(
        label = "Dual Mode (L+Face & CWCheat)",
        description = "Uses CWCheat right-analog memory patch on supported Bloodlines IDs with L-trigger+face-button fallback."
    ),
    COMPOSITE_L_FACE(
        label = "L-Trigger + Face Buttons",
        description = "Universal PSP mapping that translates right-pad drags into L + Triangle/Cross/Square/Circle inputs."
    ),
    CWCHEAT_RIGHT_ANALOG(
        label = "CWCheat Right-Analog Patch",
        description = "Routes right-pad drags directly to virtual PSP Right Analog axes via region-matched PPSSPP cheat."
    )
}

enum class ControlElementId(
    val defaultLabel: String,
    val shortBadge: String,
    val pspMappingSummary: String
) {
    LEFT_STICK("Movement Stick", "MOVE", "PSP Left Analog (360°)"),
    CAMERA_PAD("Camera Touchpad", "CAM", "L+Face / Right Analog"),
    BTN_ATTACK("Attack", "ATK", "Square (□)"),
    BTN_JUMP("Jump / Free-Run", "JMP", "Cross (✕)"),
    BTN_GRAB("Grab / Counter", "GRB", "Circle (○)"),
    BTN_SPRINT("Sprint / High Profile", "SPR", "R Trigger"),
    BTN_INTERACT("Interact / Eagle Vision", "INT", "Triangle (△)"),
    BTN_WEAPON("Weapon Select", "WPN", "D-Pad Cycle / Up"),
    BTN_CAMERA_RESET("Reset Camera", "RST", "L Trigger Tap")
}

data class HudControlLayout(
    val id: ControlElementId,
    val xFraction: Float,
    val yFraction: Float,
    val scale: Float = 1.0f,
    val alpha: Float = 0.72f,
    val visible: Boolean = true
)

object DefaultHudLayouts {
    fun defaults(): Map<ControlElementId, HudControlLayout> = listOf(
        HudControlLayout(ControlElementId.LEFT_STICK, xFraction = 0.14f, yFraction = 0.72f, scale = 1.05f, alpha = 0.78f),
        HudControlLayout(ControlElementId.CAMERA_PAD, xFraction = 0.77f, yFraction = 0.50f, scale = 1.15f, alpha = 0.42f),
        HudControlLayout(ControlElementId.BTN_ATTACK, xFraction = 0.79f, yFraction = 0.78f, scale = 1.05f, alpha = 0.82f),
        HudControlLayout(ControlElementId.BTN_JUMP, xFraction = 0.89f, yFraction = 0.68f, scale = 1.00f, alpha = 0.82f),
        HudControlLayout(ControlElementId.BTN_GRAB, xFraction = 0.90f, yFraction = 0.84f, scale = 0.94f, alpha = 0.80f),
        HudControlLayout(ControlElementId.BTN_SPRINT, xFraction = 0.89f, yFraction = 0.48f, scale = 0.96f, alpha = 0.80f),
        HudControlLayout(ControlElementId.BTN_INTERACT, xFraction = 0.79f, yFraction = 0.61f, scale = 0.92f, alpha = 0.78f),
        HudControlLayout(ControlElementId.BTN_WEAPON, xFraction = 0.13f, yFraction = 0.34f, scale = 0.90f, alpha = 0.76f),
        HudControlLayout(ControlElementId.BTN_CAMERA_RESET, xFraction = 0.67f, yFraction = 0.24f, scale = 0.88f, alpha = 0.74f)
    ).associateBy { it.id }
}

data class CameraSettings(
    val mode: CameraControlMode = CameraControlMode.DUAL_HYBRID,
    val sensitivity: Float = 1.25f,
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val deadzone: Float = 0.08f,
    val autoCenterFollow: Boolean = false
)

data class GraphicsSettings(
    val backend: GraphicsBackend = GraphicsBackend.VULKAN,
    val internalResolutionScale: Int = 2,
    val frameskip: Int = 0,
    val textureScalingLevel: Int = 1,
    val showFpsCounter: Boolean = true,
    val hardwareTransform: Boolean = true,
    val lazyTextureCaching: Boolean = true
)

enum class IsoFormat { ISO, CSO, UNKNOWN }

data class SelectedGameIso(
    val uriString: String,
    val displayName: String,
    val discId: String,
    val title: String,
    val region: String,
    val sizeBytes: Long,
    val format: IsoFormat,
    val isBloodlinesDetected: Boolean,
    val lastPlayedEpochMs: Long = 0L
)

data class SaveStateSlot(
    val slotIndex: Int,
    val exists: Boolean,
    val modifiedEpochMs: Long = 0L,
    val fileName: String = ""
)

data class NativeEngineStatus(
    val sourcePresentAtBuild: Boolean,
    val nativeLibraryLoaded: Boolean,
    val loadedLibraryName: String?,
    val loadError: String?
)

enum class IntegrationGuideMode(val label: String) {
    ANDROID_STUDIO_CLONE("Android Studio / GitHub"),
    PREBUILT_UPLOAD("Prebuilt .so & Assets")
}

data class EngineChecklistSnapshot(
    val sourcePresentAtBuild: Boolean = false,
    val nativeLibraryLoaded: Boolean = false,
    val nativeLoadError: String? = null,
    val hasPpgeAtlasAsset: Boolean = false,
    val hasFlash0Assets: Boolean = false,
    val hasPpssppIni: Boolean = false,
    val hasBloodlinesCheats: Boolean = false,
    val hasSelectedIso: Boolean = false,
    val memstickPath: String = ""
)
