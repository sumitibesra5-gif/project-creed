package com.example.data

import android.content.Context
import com.example.model.CameraControlMode
import com.example.model.CameraSettings
import com.example.model.GraphicsSettings
import com.example.model.SaveStateSlot
import java.io.File

/**
 * Synchronizes app settings directly into PPSSPP's memstick directory layout:
 * - memstick/PSP/SYSTEM/ppsspp.ini
 * - memstick/PSP/Cheats/<DISC_ID>.ini (for Assassin's Creed: Bloodlines right-analog camera patch)
 * - memstick/PSP/PPSSPP_STATE/ (for save state slot discovery)
 */
class PpssppConfigSync(private val context: Context) {

    fun memstickRoot(): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        return File(base, "memstick").apply { mkdirs() }
    }

    fun systemDir(): File = File(memstickRoot(), "PSP/SYSTEM").apply { mkdirs() }
    fun cheatsDir(): File = File(memstickRoot(), "PSP/Cheats").apply { mkdirs() }
    fun saveStateDir(): File = File(memstickRoot(), "PSP/PPSSPP_STATE").apply { mkdirs() }

    fun syncConfiguration(
        graphics: GraphicsSettings,
        camera: CameraSettings,
        discId: String
    ) {
        val enableCheats = camera.mode != CameraControlMode.COMPOSITE_L_FACE

        val iniContent = buildString {
            appendLine("[General]")
            appendLine("FirstRun = False")
            appendLine("EnableCheats = ${if (enableCheats) "True" else "False"}")
            appendLine("AutoLoadSaveState = 0")
            appendLine()
            appendLine("[Graphics]")
            appendLine("GraphicsBackend = ${graphics.backend.ppssppIniValue}")
            appendLine("InternalResolution = ${graphics.internalResolutionScale.coerceIn(1, 4)}")
            appendLine("FrameSkip = ${graphics.frameskip.coerceIn(0, 2)}")
            appendLine("FrameSkipType = 0")
            appendLine("AutoFrameSkip = False")
            appendLine("TexScalingLevel = ${graphics.textureScalingLevel.coerceIn(1, 3)}")
            appendLine("HardwareTransform = ${if (graphics.hardwareTransform) "True" else "False"}")
            appendLine("TextureBackoffCache = ${if (graphics.lazyTextureCaching) "True" else "False"}")
            appendLine("ShowFPSCounter = ${if (graphics.showFpsCounter) 3 else 0}")
            appendLine()
            appendLine("[Control]")
            // Disable PPSSPP's built-in legacy PSP touch overlay so our modern Compose HUD owns input.
            appendLine("ShowTouchControls = False")
            appendLine("AnalogDeadzone = ${"%.2f".format(camera.deadzone)}")
            appendLine("RightAnalogMode = ${if (enableCheats) 1 else 0}")
            appendLine()
            appendLine("[Sound]")
            appendLine("Enable = True")
        }

        File(systemDir(), "ppsspp.ini").writeText(iniContent)

        if (enableCheats) {
            writeBloodlinesRightAnalogCheats(discId)
        }
    }

    private fun writeBloodlinesRightAnalogCheats(activeDiscId: String) {
        // Known Assassin's Creed: Bloodlines Right-Analog camera memory patches
        val ulesCheat = """
            _S ULES-01367
            _G Assassin's Creed - Bloodlines
            _C1 Right analog camera v1.1 (HUD Touchpad)
            _L 0xE06E0002 0x100037FC
            _L 0xE06D8825 0x00056020
            _L 0x200037FC 0x00000002
            _L 0x20003810 0x340C000D
            _L 0x20003814 0x3C0B3F80
            _L 0x20003818 0x448BE800
            _L 0x2000381C 0x340B0080
            _L 0x20003820 0x016CC821
            _L 0x20003824 0x016CC023
            _L 0x20003828 0x3C0E42FF
            _L 0x2000382C 0x448EE000
            _L 0x20003830 0x3C0D3F80
            _L 0x20003834 0x448DD800
            _L 0x20003838 0x3C0D0880
            _L 0x2000383C 0xADA03800
            _L 0x20003840 0xADA03808
            _L 0x20003844 0x340A0002
            _L 0x20003848 0x920F000E
            _L 0x2000384C 0x032F082A
            _L 0x20003850 0x14200006
            _L 0x20003854 0x448CA000
            _L 0x20003858 0x01F8082A
            _L 0x2000385C 0x50200012
            _L 0x20003860 0x00000000
            _L 0x20003864 0x10000002
            _L 0x20003868 0xA5A13800
            _L 0x2000386C 0xA5A13802
            _L 0x20003870 0x448FF000
            _L 0x20003874 0x4680F7A0
            _L 0x20003878 0x461CF783
            _L 0x2000387C 0x461BF781
            _L 0x20003880 0x4600F785
            _L 0x20003884 0x4680A520
            _L 0x20003888 0x4614E540
            _L 0x2000388C 0x461CAD83
            _L 0x20003890 0x461BB5C1
            _L 0x20003894 0x4617F601
            _L 0x20003898 0x4617DE41
            _L 0x2000389C 0x4619C783
            _L 0x200038A0 0x461DF782
            _L 0x200038A4 0xE5BE3804
            _L 0x200038A8 0x25AD0008
            _L 0x200038AC 0x254AFFFF
            _L 0x200038B0 0x5540FFE6
            _L 0x200038B4 0x920F000F
            _L 0x200038B8 0x03E00008
            _L 0x200038BC 0xA2050084
            _L 0x200037A8 0xC76D3804
            _L 0x200037AC 0x460D7382
            _L 0x200037B0 0x03E00008
            _L 0x200037B4 0xC72D0090
            _L 0x200037BC 0xC76C3804
            _L 0x200037C0 0x460C6B42
            _L 0x200037C4 0x03E00008
            _L 0x200038C8 0xC72C0000
            _L 0x20056028 0x3C1B0880
            _L 0x20056030 0x0200C821
            _L 0x2005603C 0x87623800
            _L 0x2005604C 0x0E200DEA
        """.trimIndent()

        val ulusCheat = """
            _S ULUS-10455
            _G Assassin's Creed - Bloodlines
            _C1 Right analog camera (HUD Touchpad)
            _L 0xE06E0002 0x100037FC
            _L 0xE06D8825 0x00056020
            _L 0x200037FC 0x00000002
            _L 0x20003810 0x340C000D
            _L 0x20003814 0x3C0B3F80
            _L 0x20003818 0x448BE800
            _L 0x2000381C 0x340B0080
            _L 0x20003820 0x016CC821
            _L 0x20003824 0x016CC023
            _L 0x20003828 0x3C0E42FF
            _L 0x2000382C 0x448EE000
            _L 0x20003830 0x3C0D3F80
            _L 0x20003834 0x448DD800
            _L 0x20003838 0x3C0D0880
            _L 0x2000383C 0xADA03800
            _L 0x20003840 0xADA03808
            _L 0x20003844 0x340A0002
            _L 0x20003848 0x920F000E
            _L 0x2000384C 0x032F082A
            _L 0x20003850 0x14200006
            _L 0x20003854 0x448CA000
            _L 0x20003858 0x01F8082A
            _L 0x2000385C 0x50200012
            _L 0x20003860 0x00000000
            _L 0x20003864 0x10000002
            _L 0x20003868 0xA5A13800
            _L 0x2000386C 0xA5A13802
            _L 0x20003870 0x448FF000
            _L 0x20003874 0x4680F7A0
            _L 0x20003878 0x461CF783
            _L 0x2000387C 0x461BF781
            _L 0x20003880 0x4600F785
            _L 0x20003884 0x4680A520
            _L 0x20003888 0x4614E540
            _L 0x2000388C 0x461CAD83
            _L 0x20003890 0x461BB5C1
            _L 0x20003894 0x4617F601
            _L 0x20003898 0x4617DE41
            _L 0x2000389C 0x4619C783
            _L 0x200038A0 0x461DF782
            _L 0x200038A4 0xE5BE3804
            _L 0x200038A8 0x25AD0008
            _L 0x200038AC 0x254AFFFF
            _L 0x200038B0 0x5540FFE6
            _L 0x200038B4 0x920F000F
            _L 0x200038B8 0x03E00008
            _L 0x200038BC 0xA2050084
            _L 0x200037A8 0xC76D3804
            _L 0x200037AC 0x460D7382
            _L 0x200037B0 0x03E00008
            _L 0x200037B4 0xC72D0090
            _L 0x200037BC 0xC76C3804
            _L 0x200037C0 0x460C6B42
            _L 0x200037C4 0x03E00008
            _L 0x200038C8 0xC72C0000
            _L 0x20056028 0x3C1B0880
            _L 0x20056030 0x0200C821
            _L 0x2005603C 0x87623800
            _L 0x2005604C 0x0E200DEA
        """.trimIndent()

        File(cheatsDir(), "ULES01367.ini").writeText(ulesCheat)
        File(cheatsDir(), "ULES01368.ini").writeText(ulesCheat.replace("ULES-01367", "ULES-01368"))
        File(cheatsDir(), "ULUS10455.ini").writeText(ulusCheat)
    }

    fun listSaveStateSlots(discId: String): List<SaveStateSlot> {
        val dir = saveStateDir()
        val files = dir.listFiles()?.toList().orEmpty()
        return (0..4).map { slot ->
            val match = files.firstOrNull { file ->
                file.name.startsWith(discId, ignoreCase = true) &&
                    file.name.endsWith("_$slot.ppst")
            }
            SaveStateSlot(
                slotIndex = slot,
                exists = match != null && match.exists(),
                modifiedEpochMs = match?.lastModified() ?: 0L,
                fileName = match?.name.orEmpty()
            )
        }
    }

    fun hasPpssppIni(): Boolean = File(systemDir(), "ppsspp.ini").exists()

    fun hasBloodlinesCheats(): Boolean =
        File(cheatsDir(), "ULUS10455.ini").exists() &&
            File(cheatsDir(), "ULES01367.ini").exists() &&
            File(cheatsDir(), "ULES01368.ini").exists()

    fun probeAssetReadiness(): Pair<Boolean, Boolean> {
        val rootAssets = runCatching { context.assets.list("")?.toSet() ?: emptySet() }
            .getOrDefault(emptySet())
        val hasAtlas = "ppge_atlas.zim" in rootAssets
        val flash0Entries = runCatching { context.assets.list("flash0")?.toList() ?: emptyList() }
            .getOrDefault(emptyList())
        val hasFlash0 = flash0Entries.isNotEmpty()
        return hasAtlas to hasFlash0
    }
}
