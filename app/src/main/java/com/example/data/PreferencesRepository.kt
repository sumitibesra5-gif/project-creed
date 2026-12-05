package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.CameraControlMode
import com.example.model.CameraSettings
import com.example.model.ControlElementId
import com.example.model.DefaultHudLayouts
import com.example.model.GraphicsBackend
import com.example.model.GraphicsSettings
import com.example.model.HudControlLayout
import com.example.model.IsoFormat
import com.example.model.SelectedGameIso
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.emulatorDataStore: DataStore<Preferences> by preferencesDataStore(name = "bloodlines_psp_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ISO_URI = stringPreferencesKey("iso_uri")
        val ISO_NAME = stringPreferencesKey("iso_name")
        val ISO_DISC_ID = stringPreferencesKey("iso_disc_id")
        val ISO_TITLE = stringPreferencesKey("iso_title")
        val ISO_REGION = stringPreferencesKey("iso_region")
        val ISO_SIZE = longPreferencesKey("iso_size")
        val ISO_FORMAT = stringPreferencesKey("iso_format")
        val ISO_IS_BLOODLINES = booleanPreferencesKey("iso_is_bloodlines")
        val ISO_LAST_PLAYED = longPreferencesKey("iso_last_played")

        val CAM_MODE = stringPreferencesKey("cam_mode")
        val CAM_SENSITIVITY = floatPreferencesKey("cam_sensitivity")
        val CAM_INVERT_X = booleanPreferencesKey("cam_invert_x")
        val CAM_INVERT_Y = booleanPreferencesKey("cam_invert_y")
        val CAM_DEADZONE = floatPreferencesKey("cam_deadzone")
        val CAM_AUTO_FOLLOW = booleanPreferencesKey("cam_auto_follow")

        val GFX_BACKEND = stringPreferencesKey("gfx_backend")
        val GFX_RES_SCALE = intPreferencesKey("gfx_res_scale")
        val GFX_FRAMESKIP = intPreferencesKey("gfx_frameskip")
        val GFX_TEX_SCALING = intPreferencesKey("gfx_tex_scaling")
        val GFX_SHOW_FPS = booleanPreferencesKey("gfx_show_fps")
        val GFX_HW_TRANSFORM = booleanPreferencesKey("gfx_hw_transform")
        val GFX_LAZY_TEX = booleanPreferencesKey("gfx_lazy_tex")

        val HUD_LAYOUT_JSON = stringPreferencesKey("hud_layout_json")
    }

    val selectedIsoFlow: Flow<SelectedGameIso?> = context.emulatorDataStore.data.map { prefs ->
        val uri = prefs[Keys.ISO_URI] ?: return@map null
        SelectedGameIso(
            uriString = uri,
            displayName = prefs[Keys.ISO_NAME] ?: "Game.iso",
            discId = prefs[Keys.ISO_DISC_ID] ?: "UNKNOWN",
            title = prefs[Keys.ISO_TITLE] ?: "PSP Game",
            region = prefs[Keys.ISO_REGION] ?: "PSP UMD",
            sizeBytes = prefs[Keys.ISO_SIZE] ?: 0L,
            format = runCatching {
                IsoFormat.valueOf(prefs[Keys.ISO_FORMAT] ?: IsoFormat.ISO.name)
            }.getOrDefault(IsoFormat.ISO),
            isBloodlinesDetected = prefs[Keys.ISO_IS_BLOODLINES] ?: false,
            lastPlayedEpochMs = prefs[Keys.ISO_LAST_PLAYED] ?: 0L
        )
    }

    val cameraSettingsFlow: Flow<CameraSettings> = context.emulatorDataStore.data.map { prefs ->
        CameraSettings(
            mode = runCatching {
                CameraControlMode.valueOf(prefs[Keys.CAM_MODE] ?: CameraControlMode.DUAL_HYBRID.name)
            }.getOrDefault(CameraControlMode.DUAL_HYBRID),
            sensitivity = prefs[Keys.CAM_SENSITIVITY] ?: 1.25f,
            invertX = prefs[Keys.CAM_INVERT_X] ?: false,
            invertY = prefs[Keys.CAM_INVERT_Y] ?: false,
            deadzone = prefs[Keys.CAM_DEADZONE] ?: 0.08f,
            autoCenterFollow = prefs[Keys.CAM_AUTO_FOLLOW] ?: false
        )
    }

    val graphicsSettingsFlow: Flow<GraphicsSettings> = context.emulatorDataStore.data.map { prefs ->
        GraphicsSettings(
            backend = runCatching {
                GraphicsBackend.valueOf(prefs[Keys.GFX_BACKEND] ?: GraphicsBackend.VULKAN.name)
            }.getOrDefault(GraphicsBackend.VULKAN),
            internalResolutionScale = prefs[Keys.GFX_RES_SCALE] ?: 2,
            frameskip = prefs[Keys.GFX_FRAMESKIP] ?: 0,
            textureScalingLevel = prefs[Keys.GFX_TEX_SCALING] ?: 1,
            showFpsCounter = prefs[Keys.GFX_SHOW_FPS] ?: true,
            hardwareTransform = prefs[Keys.GFX_HW_TRANSFORM] ?: true,
            lazyTextureCaching = prefs[Keys.GFX_LAZY_TEX] ?: true
        )
    }

    val hudLayoutsFlow: Flow<Map<ControlElementId, HudControlLayout>> = context.emulatorDataStore.data.map { prefs ->
        val raw = prefs[Keys.HUD_LAYOUT_JSON]
        if (raw.isNullOrBlank()) {
            DefaultHudLayouts.defaults()
        } else {
            decodeLayouts(raw)
        }
    }

    suspend fun saveSelectedIso(iso: SelectedGameIso) {
        context.emulatorDataStore.edit { prefs ->
            prefs[Keys.ISO_URI] = iso.uriString
            prefs[Keys.ISO_NAME] = iso.displayName
            prefs[Keys.ISO_DISC_ID] = iso.discId
            prefs[Keys.ISO_TITLE] = iso.title
            prefs[Keys.ISO_REGION] = iso.region
            prefs[Keys.ISO_SIZE] = iso.sizeBytes
            prefs[Keys.ISO_FORMAT] = iso.format.name
            prefs[Keys.ISO_IS_BLOODLINES] = iso.isBloodlinesDetected
            prefs[Keys.ISO_LAST_PLAYED] = iso.lastPlayedEpochMs
        }
    }

    suspend fun updateCameraSettings(settings: CameraSettings) {
        context.emulatorDataStore.edit { prefs ->
            prefs[Keys.CAM_MODE] = settings.mode.name
            prefs[Keys.CAM_SENSITIVITY] = settings.sensitivity
            prefs[Keys.CAM_INVERT_X] = settings.invertX
            prefs[Keys.CAM_INVERT_Y] = settings.invertY
            prefs[Keys.CAM_DEADZONE] = settings.deadzone
            prefs[Keys.CAM_AUTO_FOLLOW] = settings.autoCenterFollow
        }
    }

    suspend fun updateGraphicsSettings(settings: GraphicsSettings) {
        context.emulatorDataStore.edit { prefs ->
            prefs[Keys.GFX_BACKEND] = settings.backend.name
            prefs[Keys.GFX_RES_SCALE] = settings.internalResolutionScale
            prefs[Keys.GFX_FRAMESKIP] = settings.frameskip
            prefs[Keys.GFX_TEX_SCALING] = settings.textureScalingLevel
            prefs[Keys.GFX_SHOW_FPS] = settings.showFpsCounter
            prefs[Keys.GFX_HW_TRANSFORM] = settings.hardwareTransform
            prefs[Keys.GFX_LAZY_TEX] = settings.lazyTextureCaching
        }
    }

    suspend fun saveHudLayouts(layouts: Map<ControlElementId, HudControlLayout>) {
        context.emulatorDataStore.edit { prefs ->
            prefs[Keys.HUD_LAYOUT_JSON] = encodeLayouts(layouts)
        }
    }

    suspend fun resetHudLayouts() {
        saveHudLayouts(DefaultHudLayouts.defaults())
    }

    private fun encodeLayouts(layouts: Map<ControlElementId, HudControlLayout>): String {
        val arr = JSONArray()
        layouts.values.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id.name)
                put("x", item.xFraction.toDouble())
                put("y", item.yFraction.toDouble())
                put("scale", item.scale.toDouble())
                put("alpha", item.alpha.toDouble())
                put("visible", item.visible)
            })
        }
        return arr.toString()
    }

    private fun decodeLayouts(json: String): Map<ControlElementId, HudControlLayout> {
        val base = DefaultHudLayouts.defaults().toMutableMap()
        runCatching {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val id = ControlElementId.valueOf(obj.getString("id"))
                base[id] = HudControlLayout(
                    id = id,
                    xFraction = obj.getDouble("x").toFloat().coerceIn(0.04f, 0.96f),
                    yFraction = obj.getDouble("y").toFloat().coerceIn(0.08f, 0.92f),
                    scale = obj.getDouble("scale").toFloat().coerceIn(0.60f, 1.60f),
                    alpha = obj.getDouble("alpha").toFloat().coerceIn(0.15f, 1.0f),
                    visible = obj.optBoolean("visible", true)
                )
            }
        }
        return base
    }
}
