package com.awkcall.hei.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "awkcall")

enum class ThemeMode { System, Light, Dark }

/** Timings are off/on pairs starting with a delay, as VibrationEffect.createWaveform expects. */
enum class VibrationPattern(val label: String, val timings: LongArray) {
    Standard("Standard", longArrayOf(0, 1000, 1000)),
    Pulses("Pulses", longArrayOf(0, 200, 150, 200, 150, 200, 900)),
    Extended("Long", longArrayOf(0, 1800, 700)),
    Heartbeat("Heartbeat", longArrayOf(0, 120, 120, 120, 1000)),
}

data class AppSettings(
    val defaultDelay: Int = 10,
    val callerName: String = "Mom",
    val callerNumber: String = "(555) 010-2398",
    val autoEndSeconds: Int = 0,
    val keepAwake: Boolean = true,
    val ringtoneEnabled: Boolean = true,
    val ringtoneUri: String = "",
    val ringtoneVolume: Int = 80,
    val vibrationEnabled: Boolean = true,
    val vibrationPattern: VibrationPattern = VibrationPattern.Standard,
    val vibrationStrength: Int = 100,
    val themeMode: ThemeMode = ThemeMode.System,
    val dynamicColor: Boolean = true,
    val quickEnabled: Boolean = true,
    val volumeShortcut: Boolean = false,
    val shortcutDelay: Int = 5,
)

object Keys {
    val DEFAULT_DELAY = intPreferencesKey("default_delay")
    val CALLER_NAME = stringPreferencesKey("caller_name")
    val CALLER_NUMBER = stringPreferencesKey("caller_number")
    val AUTO_END = intPreferencesKey("auto_end_seconds")
    val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
    val RINGTONE_ENABLED = booleanPreferencesKey("ringtone_enabled")
    val RINGTONE_URI = stringPreferencesKey("ringtone_uri")
    val RINGTONE_VOLUME = intPreferencesKey("ringtone_volume")
    val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
    val VIBRATION_PATTERN = stringPreferencesKey("vibration_pattern")
    val VIBRATION_STRENGTH = intPreferencesKey("vibration_strength")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val QUICK_ENABLED = booleanPreferencesKey("quick_enabled")
    val VOLUME_SHORTCUT = booleanPreferencesKey("volume_shortcut")
    val SHORTCUT_DELAY = intPreferencesKey("shortcut_delay")
    val PENDING_AT = longPreferencesKey("pending_at")
}

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    val flow: Flow<AppSettings> = store.data.map { it.toSettings() }.distinctUntilChanged()
    val pendingAt: Flow<Long> = store.data.map { it[Keys.PENDING_AT] ?: 0L }

    suspend fun snapshot(): AppSettings = flow.first()
    suspend fun pendingAtNow(): Long = pendingAt.first()

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            defaultDelay = this[Keys.DEFAULT_DELAY] ?: d.defaultDelay,
            callerName = this[Keys.CALLER_NAME] ?: d.callerName,
            callerNumber = this[Keys.CALLER_NUMBER] ?: d.callerNumber,
            autoEndSeconds = this[Keys.AUTO_END] ?: d.autoEndSeconds,
            keepAwake = this[Keys.KEEP_AWAKE] ?: d.keepAwake,
            ringtoneEnabled = this[Keys.RINGTONE_ENABLED] ?: d.ringtoneEnabled,
            ringtoneUri = this[Keys.RINGTONE_URI] ?: d.ringtoneUri,
            ringtoneVolume = this[Keys.RINGTONE_VOLUME] ?: d.ringtoneVolume,
            vibrationEnabled = this[Keys.VIBRATION_ENABLED] ?: d.vibrationEnabled,
            vibrationPattern = this[Keys.VIBRATION_PATTERN]
                ?.let { name -> VibrationPattern.entries.firstOrNull { it.name == name } }
                ?: d.vibrationPattern,
            vibrationStrength = this[Keys.VIBRATION_STRENGTH] ?: d.vibrationStrength,
            themeMode = this[Keys.THEME_MODE]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: d.themeMode,
            dynamicColor = this[Keys.DYNAMIC_COLOR] ?: d.dynamicColor,
            quickEnabled = this[Keys.QUICK_ENABLED] ?: d.quickEnabled,
            volumeShortcut = this[Keys.VOLUME_SHORTCUT] ?: d.volumeShortcut,
            shortcutDelay = this[Keys.SHORTCUT_DELAY] ?: d.shortcutDelay,
        )
    }
}
