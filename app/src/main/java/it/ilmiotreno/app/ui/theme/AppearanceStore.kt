package it.ilmiotreno.app.ui.theme

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.appearanceDataStore by preferencesDataStore(name = "il_mio_treno_appearance")

class AppearanceStore(
    private val context: Context,
) {
    val settings: Flow<AppearanceSettings> = context.appearanceDataStore.data.map { prefs ->
        AppearanceSettings(
            mode = prefs[KEY_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.Auto,
            preset = prefs[KEY_PRESET]?.let { runCatching { ThemePreset.valueOf(it) }.getOrNull() }
                ?: ThemePreset.Classic,
            amoled = prefs[KEY_AMOLED] ?: false,
            effectsEnabled = prefs[KEY_EFFECTS],
        )
    }

    suspend fun setMode(mode: ThemeMode) {
        context.appearanceDataStore.edit { it[KEY_MODE] = mode.name }
    }

    suspend fun setPreset(preset: ThemePreset) {
        context.appearanceDataStore.edit { it[KEY_PRESET] = preset.name }
        persistNotificationAccent(preset)
    }

    suspend fun setAmoled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[KEY_AMOLED] = enabled }
    }

    suspend fun setEffectsEnabled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[KEY_EFFECTS] = enabled }
    }

    suspend fun current(): AppearanceSettings = settings.first()

    fun effectsActive(
        settings: AppearanceSettings,
        reduceMotion: Boolean,
        powerSave: Boolean = isPowerSave(),
    ): Boolean {
        if (reduceMotion) return false
        if (powerSave) return false
        val requested = settings.effectsEnabled ?: deviceSupportsEffects()
        return requested && Build.VERSION.SDK_INT >= 33
    }

    fun deviceSupportsEffects(): Boolean {
        if (Build.VERSION.SDK_INT < 33) return false
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        return !am.isLowRamDevice
    }

    fun isPowerSave(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isPowerSaveMode
    }

    private fun persistNotificationAccent(preset: ThemePreset) {
        val palette = preset.fixedPalette() ?: ThemePreset.Classic.fixedPalette()!!
        context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(NOTIF_ACCENT, palette.lightAccent.toArgb())
            .apply()
    }

    companion object {
        const val NOTIF_PREFS = "il_mio_treno_notification_accent"
        const val NOTIF_ACCENT = "accent"

        fun notificationAccent(context: Context): Int {
            val fallback = LightColors.Text.toArgb()
            return context.getSharedPreferences(NOTIF_PREFS, Context.MODE_PRIVATE)
                .getInt(NOTIF_ACCENT, fallback)
        }

        private val KEY_MODE = stringPreferencesKey("mode")
        private val KEY_PRESET = stringPreferencesKey("preset")
        private val KEY_AMOLED = booleanPreferencesKey("amoled")
        private val KEY_EFFECTS = booleanPreferencesKey("effects")
    }
}