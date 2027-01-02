package com.jaafar.drop.data

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jaafar.drop.model.AppLanguage
import com.jaafar.drop.model.GlassSettings
import com.jaafar.drop.model.GlassThemePreset
import com.jaafar.drop.model.TransferDirection
import com.jaafar.drop.model.TransferHistoryEntry
import com.jaafar.drop.model.TransferMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "jaafardrop_prefs")

class PreferencesStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val THEME_PRESET = stringPreferencesKey("theme_preset_v21")
        val GLASS_OPACITY = floatPreferencesKey("glass_opacity")
        val BLUR_INTENSITY = floatPreferencesKey("blur_intensity")
        val SPECULAR_STRENGTH = floatPreferencesKey("specular_strength")
        val CORNER_RADIUS = floatPreferencesKey("corner_radius")
        val CUSTOM_ACCENT = longPreferencesKey("custom_accent_v21")
        val ANIMATE_BACKDROP = booleanPreferencesKey("animate_backdrop")
        val PARALLEL_STREAMS = intPreferencesKey("parallel_streams")
        val PREFER_5GHZ = booleanPreferencesKey("prefer_5ghz")
        val AUTO_BOOST_BRIGHTNESS = booleanPreferencesKey("auto_boost_brightness_receive")
        val HISTORY_JSON = stringPreferencesKey("history_json")
    }

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        if (prefs[Keys.LANGUAGE] == AppLanguage.EN.code) AppLanguage.EN else AppLanguage.AR
    }

    val deviceNameFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.DEVICE_NAME]?.takeIf { it.isNotBlank() } ?: (Build.MODEL ?: "Galaxy S24 Ultra")
    }

    val glassSettingsFlow: Flow<GlassSettings> = context.dataStore.data.map { prefs ->
        val customAccent = prefs[Keys.CUSTOM_ACCENT]?.takeIf { it != 0L }
        GlassSettings(
            preset = GlassThemePreset.fromId(prefs[Keys.THEME_PRESET] ?: GlassThemePreset.DAMASCUS_GOLD.id),
            glassOpacity = prefs[Keys.GLASS_OPACITY] ?: 0.80f,
            blurIntensity = prefs[Keys.BLUR_INTENSITY] ?: 28f,
            specularStrength = prefs[Keys.SPECULAR_STRENGTH] ?: 0.72f,
            cornerRadiusDp = prefs[Keys.CORNER_RADIUS] ?: 26f,
            customAccentArgb = customAccent,
            animateBackdrop = prefs[Keys.ANIMATE_BACKDROP] ?: true,
            parallelStreams = (prefs[Keys.PARALLEL_STREAMS] ?: 4).coerceIn(1, 8),
            prefer5GhzBand = prefs[Keys.PREFER_5GHZ] ?: true,
            autoBoostBrightnessOnReceive = prefs[Keys.AUTO_BOOST_BRIGHTNESS] ?: true
        )
    }

    val historyFlow: Flow<List<TransferHistoryEntry>> = context.dataStore.data.map { prefs ->
        decodeHistory(prefs[Keys.HISTORY_JSON].orEmpty())
    }

    suspend fun setLanguage(lang: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = lang.code }
    }

    suspend fun setDeviceName(name: String) {
        context.dataStore.edit { it[Keys.DEVICE_NAME] = name.trim().ifBlank { Build.MODEL ?: "Galaxy S24 Ultra" } }
    }

    suspend fun updateGlassSettings(settings: GlassSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = settings.preset.id
            prefs[Keys.GLASS_OPACITY] = settings.glassOpacity
            prefs[Keys.BLUR_INTENSITY] = settings.blurIntensity
            prefs[Keys.SPECULAR_STRENGTH] = settings.specularStrength
            prefs[Keys.CORNER_RADIUS] = settings.cornerRadiusDp
            prefs[Keys.CUSTOM_ACCENT] = settings.customAccentArgb ?: 0L
            prefs[Keys.ANIMATE_BACKDROP] = settings.animateBackdrop
            prefs[Keys.PARALLEL_STREAMS] = settings.parallelStreams.coerceIn(1, 8)
            prefs[Keys.PREFER_5GHZ] = settings.prefer5GhzBand
            prefs[Keys.AUTO_BOOST_BRIGHTNESS] = settings.autoBoostBrightnessOnReceive
        }
    }

    suspend fun addHistoryEntry(entry: TransferHistoryEntry) {
        context.dataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.HISTORY_JSON].orEmpty()).toMutableList()
            current.add(0, entry)
            if (current.size > 100) {
                current.subList(100, current.size).clear()
            }
            prefs[Keys.HISTORY_JSON] = encodeHistory(current)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it[Keys.HISTORY_JSON] = "[]" }
    }

    private fun encodeHistory(list: List<TransferHistoryEntry>): String {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("ts", e.timestampMillis)
                put("file", e.fileName)
                put("count", e.fileCount)
                put("bytes", e.totalBytes)
                put("avg", e.averageSpeedMBps)
                put("peak", e.peakSpeedMBps)
                put("dir", e.direction.name)
                put("mode", e.mode.name)
                put("peer", e.peerName)
                put("band", e.bandUsed)
                put("path", e.savedPath ?: "")
                put("ok", e.success)
            })
        }
        return arr.toString()
    }

    private fun decodeHistory(raw: String): List<TransferHistoryEntry> {
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        TransferHistoryEntry(
                            id = o.optString("id"),
                            timestampMillis = o.optLong("ts"),
                            fileName = o.optString("file"),
                            fileCount = o.optInt("count", 1),
                            totalBytes = o.optLong("bytes", 0L),
                            averageSpeedMBps = o.optDouble("avg", 0.0),
                            peakSpeedMBps = o.optDouble("peak", 0.0),
                            direction = runCatching { TransferDirection.valueOf(o.optString("dir")) }
                                .getOrDefault(TransferDirection.SENDING),
                            mode = runCatching { TransferMode.valueOf(o.optString("mode")) }
                                .getOrDefault(TransferMode.JAAFARDROP),
                            peerName = o.optString("peer"),
                            bandUsed = o.optString("band"),
                            savedPath = o.optString("path").takeIf { it.isNotBlank() },
                            success = o.optBoolean("ok", true)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
