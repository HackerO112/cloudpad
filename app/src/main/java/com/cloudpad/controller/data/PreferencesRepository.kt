package com.cloudpad.controller.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cloudpad.controller.model.ControllerSettings
import com.cloudpad.controller.model.ControllerSkin
import com.cloudpad.controller.model.LayoutEngine
import com.cloudpad.controller.model.LayoutPreset
import com.cloudpad.controller.model.MappingPreset
import com.cloudpad.controller.model.TargetPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException

private val Context.cloudPadDataStore: DataStore<Preferences> by preferencesDataStore(name = "cloudpad_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SKIN = stringPreferencesKey("controller_skin")
        val TARGET_PLATFORM = stringPreferencesKey("target_platform")
        val MAPPING_PRESET = stringPreferencesKey("mapping_preset")
        val DEADZONE = intPreferencesKey("deadzone_percent")
        val SENSITIVITY = intPreferencesKey("sensitivity_percent")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val ANALOG_TRIGGERS = booleanPreferencesKey("analog_triggers_enabled")
        val DIGITAL_TRIGGER_FALLBACK = booleanPreferencesKey("digital_trigger_fallback")
        val NINTENDO_MATCH_LABELS = booleanPreferencesKey("nintendo_match_labels")
        val GYRO_AIM = booleanPreferencesKey("gyro_aim_enabled")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val PRACTICE_MODE = booleanPreferencesKey("practice_mode_enabled")
        val SHOW_INSPECTOR = booleanPreferencesKey("show_packet_inspector")
        val LAYOUT_PRESET = stringPreferencesKey("layout_preset")
        val CUSTOM_LAYOUT_SPEC = stringPreferencesKey("custom_layout_spec")
        val SCHEMA_VERSION = intPreferencesKey("mapping_schema_version")
    }

    suspend fun migrateLegacyDefaultsIfNeeded() {
        withContext(Dispatchers.IO) {
            context.cloudPadDataStore.edit { prefs ->
                val version = prefs[Keys.SCHEMA_VERSION] ?: 1
                if (version >= CURRENT_SCHEMA_VERSION) return@edit
                val rawPlatform = prefs[Keys.TARGET_PLATFORM]
                val rawPreset = prefs[Keys.MAPPING_PRESET]
                if (rawPreset == "DIRECT_INPUT_PC") {
                    prefs[Keys.MAPPING_PRESET] = MappingPreset.STANDARD_CLOUD_PC.name
                }
                if (rawPlatform == TargetPlatform.LINUX_STEAM.name && (rawPreset == null || rawPreset == MappingPreset.UNIVERSAL.name)) {
                    prefs[Keys.TARGET_PLATFORM] = TargetPlatform.LINUX_CLOUD.name
                    prefs[Keys.MAPPING_PRESET] = MappingPreset.STANDARD_CLOUD_PC.name
                } else if (rawPlatform == TargetPlatform.WINDOWS_PC.name || rawPlatform == TargetPlatform.APPLE_MAC.name) {
                    prefs[Keys.MAPPING_PRESET] = MappingPreset.STANDARD_CLOUD_PC.name
                }
                prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            }
        }
    }

    val settings: Flow<ControllerSettings> = context.cloudPadDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs -> prefs.toControllerSettings() }
        .flowOn(Dispatchers.IO)

    suspend fun updateSettings(transform: (ControllerSettings) -> ControllerSettings) {
        withContext(Dispatchers.IO) {
            context.cloudPadDataStore.edit { prefs ->
                val updated = transform(prefs.toControllerSettings())
                prefs[Keys.SKIN] = updated.skin.name
                prefs[Keys.TARGET_PLATFORM] = updated.targetPlatform.name
                prefs[Keys.MAPPING_PRESET] = updated.mappingPreset.name
                prefs[Keys.DEADZONE] = updated.deadzonePercent.coerceIn(0, 35)
                prefs[Keys.SENSITIVITY] = updated.sensitivityPercent.coerceIn(50, 150)
                prefs[Keys.HAPTICS] = updated.hapticsEnabled
                prefs[Keys.ANALOG_TRIGGERS] = updated.analogTriggersEnabled
                prefs[Keys.DIGITAL_TRIGGER_FALLBACK] = updated.digitalTriggerFallback
                prefs[Keys.NINTENDO_MATCH_LABELS] = updated.nintendoMatchLabels
                prefs[Keys.GYRO_AIM] = updated.gyroAimEnabled
                prefs[Keys.KEEP_SCREEN_AWAKE] = updated.keepScreenAwake
                prefs[Keys.PRACTICE_MODE] = updated.practiceModeEnabled
                prefs[Keys.SHOW_INSPECTOR] = updated.showPacketInspector
                prefs[Keys.LAYOUT_PRESET] = updated.layoutPreset.name
                prefs[Keys.CUSTOM_LAYOUT_SPEC] = LayoutEngine.encodePlacements(updated.customLayout)
                prefs[Keys.SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION
            }
        }
    }

    suspend fun saveSettings(settings: ControllerSettings) {
        updateSettings { settings }
    }

    private fun Preferences.toControllerSettings(): ControllerSettings {
        val target = this[Keys.TARGET_PLATFORM]?.let {
            runCatching { TargetPlatform.valueOf(it) }.getOrNull()
        } ?: TargetPlatform.ANDROID_TV

        val preset = when (val raw = this[Keys.MAPPING_PRESET]) {
            "DIRECT_INPUT_PC" -> MappingPreset.STANDARD_CLOUD_PC
            null -> target.recommendedPreset
            else -> runCatching { MappingPreset.valueOf(raw) }.getOrNull() ?: target.recommendedPreset
        }

        return ControllerSettings(
            skin = this[Keys.SKIN]?.let { runCatching { ControllerSkin.valueOf(it) }.getOrNull() }
                ?: ControllerSkin.XBOX,
            targetPlatform = target,
            mappingPreset = preset,
            deadzonePercent = (this[Keys.DEADZONE] ?: 8).coerceIn(0, 35),
            sensitivityPercent = (this[Keys.SENSITIVITY] ?: 100).coerceIn(50, 150),
            hapticsEnabled = this[Keys.HAPTICS] ?: true,
            analogTriggersEnabled = this[Keys.ANALOG_TRIGGERS] ?: true,
            digitalTriggerFallback = this[Keys.DIGITAL_TRIGGER_FALLBACK] ?: false,
            nintendoMatchLabels = this[Keys.NINTENDO_MATCH_LABELS] ?: false,
            gyroAimEnabled = this[Keys.GYRO_AIM] ?: false,
            keepScreenAwake = this[Keys.KEEP_SCREEN_AWAKE] ?: true,
            practiceModeEnabled = this[Keys.PRACTICE_MODE] ?: false,
            showPacketInspector = this[Keys.SHOW_INSPECTOR] ?: false,
            layoutPreset = this[Keys.LAYOUT_PRESET]?.let {
                runCatching { LayoutPreset.valueOf(it) }.getOrNull()
            } ?: LayoutPreset.AUTO_HARDWARE,
            customLayout = LayoutEngine.decodePlacements(this[Keys.CUSTOM_LAYOUT_SPEC])
        )
    }

    private companion object {
        const val CURRENT_SCHEMA_VERSION = 2
    }
}
