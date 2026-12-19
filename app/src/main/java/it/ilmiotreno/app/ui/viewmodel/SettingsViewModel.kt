package it.ilmiotreno.app.ui.viewmodel

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.ilmiotreno.app.ui.theme.AppearanceSettings
import it.ilmiotreno.app.ui.theme.AppearanceStore
import it.ilmiotreno.app.ui.theme.ThemeMode
import it.ilmiotreno.app.ui.theme.ThemePreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val notificationsGranted: Boolean = false,
    val fullScreenIntentAllowed: Boolean = true,
    val batteryOptimizationExempt: Boolean = false,
    val appPackage: String = "",
    val appearance: AppearanceSettings = AppearanceSettings(),
    val effectsDefaultOn: Boolean = false,
    val dynamicColorAvailable: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
)

/**
 * Stato permessi, aspetto e guide batteria (Nothing OS / CMF Phone 2 Pro).
 * Koin: `viewModel { SettingsViewModel(androidContext(), get()) }`
 */
class SettingsViewModel(
    private val appContext: Context,
    private val appearanceStore: AppearanceStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            appPackage = appContext.packageName,
            effectsDefaultOn = appearanceStore.deviceSupportsEffects(),
        ),
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            appearanceStore.settings.collect { appearance ->
                _uiState.update { it.copy(appearance = appearance) }
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val nm = NotificationManagerCompat.from(appContext)
            val notifications = nm.areNotificationsEnabled()
            val fsi = isFullScreenIntentAllowed()
            val battery = isIgnoringBatteryOptimizations()
            _uiState.update {
                it.copy(
                    notificationsGranted = notifications,
                    fullScreenIntentAllowed = fsi,
                    batteryOptimizationExempt = battery,
                    appPackage = appContext.packageName,
                    effectsDefaultOn = appearanceStore.deviceSupportsEffects(),
                )
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { appearanceStore.setMode(mode) }
    }

    fun setThemePreset(preset: ThemePreset) {
        viewModelScope.launch { appearanceStore.setPreset(preset) }
    }

    fun setAmoled(enabled: Boolean) {
        viewModelScope.launch { appearanceStore.setAmoled(enabled) }
    }

    fun setEffectsEnabled(enabled: Boolean) {
        viewModelScope.launch { appearanceStore.setEffectsEnabled(enabled) }
    }

    fun openAppNotificationSettings(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun openFullScreenIntentSettings(): Intent {
        return if (Build.VERSION.SDK_INT >= 34) {
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.parse("package:${appContext.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } else {
            openAppNotificationSettings()
        }
    }

    fun openBatteryOptimizationSettings(): Intent {
        val pkg = appContext.packageName
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:$pkg")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openBatterySettingsFallback(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun isIgnoringBatteryOptimizations(): Boolean {
        val pm = appContext.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(appContext.packageName)
    }

    private fun isFullScreenIntentAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        return try {
            val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE)
                as android.app.NotificationManager
            nm.canUseFullScreenIntent()
        } catch (_: Exception) {
            try {
                val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = appOps.unsafeCheckOpNoThrow(
                    "android:use_full_screen_intent",
                    android.os.Process.myUid(),
                    appContext.packageName,
                )
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: Exception) {
                true
            }
        }
    }
}
