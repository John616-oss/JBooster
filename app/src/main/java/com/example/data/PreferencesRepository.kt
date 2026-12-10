package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BackgroundLimitMode
import com.example.model.BoosterPreferences
import com.example.model.GamingProfile
import com.example.model.GraphicsApiMode
import com.example.model.GraphicsProfile
import com.example.model.RootBackupState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.boosterDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "ultra_game_booster_prefs"
)

class PreferencesRepository(private val context: Context) {

  private object Keys {
    val SELECTED_FPS = intPreferencesKey("selected_fps")
    val CUSTOM_FPS = intPreferencesKey("custom_fps")
    val FPS_OVERLAY_ENABLED = booleanPreferencesKey("fps_overlay_enabled")
    val GRAPHICS_PROFILE = stringPreferencesKey("graphics_profile")
    val GRAPHICS_API_MODE = stringPreferencesKey("graphics_api_mode")
    val RENDER_SCALE_PERCENT = intPreferencesKey("render_scale_percent")
    val CUSTOM_RENDER_SCALE = intPreferencesKey("custom_render_scale")
    val BACKGROUND_LIMIT_MODE = stringPreferencesKey("background_limit_mode")
    val CUSTOM_BACKGROUND_LIMIT = intPreferencesKey("custom_background_limit")
    val GAMING_PROFILE = stringPreferencesKey("gaming_profile")
    val AUTO_CLEANUP_MINUTES = intPreferencesKey("auto_cleanup_minutes")
    val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val EXCLUDED_PACKAGES = stringSetPreferencesKey("excluded_packages")
    val LAST_BOOST_MILLIS = longPreferencesKey("last_boost_millis")
    val TOTAL_RAM_FREED_BYTES = longPreferencesKey("total_ram_freed_bytes")
    val TOTAL_CACHE_SWEPT_BYTES = longPreferencesKey("total_cache_swept_bytes")
    val LOW_BATTERY_ENABLED = booleanPreferencesKey("low_battery_enabled")
    val LOW_BATTERY_THRESHOLD = intPreferencesKey("low_battery_threshold")
    val HIGH_STORAGE_ENABLED = booleanPreferencesKey("high_storage_enabled")
    val HIGH_STORAGE_THRESHOLD = intPreferencesKey("high_storage_threshold")
    val LAST_LOW_BATTERY_ALERT_MILLIS = longPreferencesKey("last_low_battery_alert_millis")
    val LAST_HIGH_STORAGE_ALERT_MILLIS = longPreferencesKey("last_high_storage_alert_millis")
    val ROOT_HAS_BACKUP = booleanPreferencesKey("root_has_backup")
    val ROOT_ORIG_GOVERNOR = stringPreferencesKey("root_orig_governor")
    val ROOT_ORIG_SCHEDULER = stringPreferencesKey("root_orig_scheduler")
    val ROOT_ORIG_SWAPPINESS = intPreferencesKey("root_orig_swappiness")
    val ROOT_ORIG_HWUI_RENDERER = stringPreferencesKey("root_orig_hwui_renderer")
  }

  val preferencesFlow: Flow<BoosterPreferences> = context.boosterDataStore.data.map { prefs ->
    BoosterPreferences(
      selectedFps = prefs[Keys.SELECTED_FPS] ?: 60,
      customFps = prefs[Keys.CUSTOM_FPS] ?: 60,
      fpsOverlayEnabled = prefs[Keys.FPS_OVERLAY_ENABLED] ?: false,
      graphicsProfile = enumOrDefault(prefs[Keys.GRAPHICS_PROFILE], GraphicsProfile.PERFORMANCE),
      graphicsApiMode = enumOrDefault(prefs[Keys.GRAPHICS_API_MODE], GraphicsApiMode.AUTO),
      renderScalePercent = prefs[Keys.RENDER_SCALE_PERCENT] ?: 100,
      customRenderScale = prefs[Keys.CUSTOM_RENDER_SCALE] ?: 85,
      backgroundLimitMode = enumOrDefault(prefs[Keys.BACKGROUND_LIMIT_MODE], BackgroundLimitMode.STANDARD),
      customBackgroundLimit = prefs[Keys.CUSTOM_BACKGROUND_LIMIT] ?: 4,
      gamingProfile = enumOrDefault(prefs[Keys.GAMING_PROFILE], GamingProfile.PERFORMANCE),
      autoCleanupMinutes = prefs[Keys.AUTO_CLEANUP_MINUTES] ?: 15,
      amoledDark = prefs[Keys.AMOLED_DARK] ?: true,
      dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
      excludedPackages = prefs[Keys.EXCLUDED_PACKAGES] ?: emptySet(),
      lastBoostMillis = prefs[Keys.LAST_BOOST_MILLIS] ?: 0L,
      totalRamFreedBytes = prefs[Keys.TOTAL_RAM_FREED_BYTES] ?: 0L,
      totalCacheSweptBytes = prefs[Keys.TOTAL_CACHE_SWEPT_BYTES] ?: 0L,
      lowBatteryAlertEnabled = prefs[Keys.LOW_BATTERY_ENABLED] ?: true,
      lowBatteryThreshold = prefs[Keys.LOW_BATTERY_THRESHOLD] ?: 20,
      highStorageAlertEnabled = prefs[Keys.HIGH_STORAGE_ENABLED] ?: true,
      highStorageThreshold = prefs[Keys.HIGH_STORAGE_THRESHOLD] ?: 85,
      lastLowBatteryAlertMillis = prefs[Keys.LAST_LOW_BATTERY_ALERT_MILLIS] ?: 0L,
      lastHighStorageAlertMillis = prefs[Keys.LAST_HIGH_STORAGE_ALERT_MILLIS] ?: 0L,
      rootBackup = RootBackupState(
        hasBackup = prefs[Keys.ROOT_HAS_BACKUP] ?: false,
        originalGovernor = prefs[Keys.ROOT_ORIG_GOVERNOR].orEmpty(),
        originalIoScheduler = prefs[Keys.ROOT_ORIG_SCHEDULER].orEmpty(),
        originalSwappiness = prefs[Keys.ROOT_ORIG_SWAPPINESS] ?: -1,
        originalHwuiRenderer = prefs[Keys.ROOT_ORIG_HWUI_RENDERER].orEmpty(),
      ),
    )
  }

  suspend fun getCurrentPreferences(): BoosterPreferences = preferencesFlow.first()

  suspend fun setFpsConfig(selectedFps: Int, customFps: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.SELECTED_FPS] = selectedFps
      prefs[Keys.CUSTOM_FPS] = customFps.coerceIn(24, 144)
    }
  }

  suspend fun setFpsOverlayEnabled(enabled: Boolean) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.FPS_OVERLAY_ENABLED] = enabled
    }
  }

  suspend fun setGraphicsProfile(profile: GraphicsProfile) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.GRAPHICS_PROFILE] = profile.name
    }
  }

  suspend fun setGraphicsApiMode(mode: GraphicsApiMode) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.GRAPHICS_API_MODE] = mode.name
    }
  }

  suspend fun setRenderScale(scalePercent: Int, customScale: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.RENDER_SCALE_PERCENT] = scalePercent.coerceIn(50, 100)
      prefs[Keys.CUSTOM_RENDER_SCALE] = customScale.coerceIn(50, 100)
    }
  }

  suspend fun setBackgroundLimit(mode: BackgroundLimitMode, customLimit: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.BACKGROUND_LIMIT_MODE] = mode.name
      prefs[Keys.CUSTOM_BACKGROUND_LIMIT] = customLimit.coerceIn(1, 12)
    }
  }

  suspend fun setGamingProfile(profile: GamingProfile) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.GAMING_PROFILE] = profile.name
    }
  }

  suspend fun setAutoCleanupMinutes(minutes: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.AUTO_CLEANUP_MINUTES] = minutes
    }
  }

  suspend fun setThemeConfig(amoledDark: Boolean, dynamicColor: Boolean) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.AMOLED_DARK] = amoledDark
      prefs[Keys.DYNAMIC_COLOR] = dynamicColor
    }
  }

  suspend fun toggleExcludedPackage(packageName: String) {
    context.boosterDataStore.edit { prefs ->
      val current = prefs[Keys.EXCLUDED_PACKAGES] ?: emptySet()
      prefs[Keys.EXCLUDED_PACKAGES] =
        if (packageName in current) current - packageName else current + packageName
    }
  }

  suspend fun recordBoostMetrics(timestampMillis: Long, ramFreedBytes: Long, cacheSweptBytes: Long) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.LAST_BOOST_MILLIS] = timestampMillis
      prefs[Keys.TOTAL_RAM_FREED_BYTES] = (prefs[Keys.TOTAL_RAM_FREED_BYTES] ?: 0L) + ramFreedBytes.coerceAtLeast(0L)
      prefs[Keys.TOTAL_CACHE_SWEPT_BYTES] = (prefs[Keys.TOTAL_CACHE_SWEPT_BYTES] ?: 0L) + cacheSweptBytes.coerceAtLeast(0L)
    }
  }

  suspend fun setLowBatteryAlert(enabled: Boolean, threshold: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.LOW_BATTERY_ENABLED] = enabled
      prefs[Keys.LOW_BATTERY_THRESHOLD] = threshold.coerceIn(10, 40)
    }
  }

  suspend fun setHighStorageAlert(enabled: Boolean, threshold: Int) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.HIGH_STORAGE_ENABLED] = enabled
      prefs[Keys.HIGH_STORAGE_THRESHOLD] = threshold.coerceIn(70, 95)
    }
  }

  suspend fun recordLowBatteryAlertSent(timestampMillis: Long) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.LAST_LOW_BATTERY_ALERT_MILLIS] = timestampMillis
    }
  }

  suspend fun recordHighStorageAlertSent(timestampMillis: Long) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.LAST_HIGH_STORAGE_ALERT_MILLIS] = timestampMillis
    }
  }

  suspend fun saveRootBackup(backup: RootBackupState) {
    context.boosterDataStore.edit { prefs ->
      prefs[Keys.ROOT_HAS_BACKUP] = backup.hasBackup
      prefs[Keys.ROOT_ORIG_GOVERNOR] = backup.originalGovernor
      prefs[Keys.ROOT_ORIG_SCHEDULER] = backup.originalIoScheduler
      prefs[Keys.ROOT_ORIG_SWAPPINESS] = backup.originalSwappiness
      prefs[Keys.ROOT_ORIG_HWUI_RENDERER] = backup.originalHwuiRenderer
    }
  }

  suspend fun restoreAllDefaults() {
    context.boosterDataStore.edit { prefs ->
      val keepBackup = prefs[Keys.ROOT_HAS_BACKUP] ?: false
      val origGov = prefs[Keys.ROOT_ORIG_GOVERNOR]
      val origSched = prefs[Keys.ROOT_ORIG_SCHEDULER]
      val origSwap = prefs[Keys.ROOT_ORIG_SWAPPINESS]
      val origHwui = prefs[Keys.ROOT_ORIG_HWUI_RENDERER]
      prefs.clear()
      if (keepBackup) {
        prefs[Keys.ROOT_HAS_BACKUP] = true
        if (origGov != null) prefs[Keys.ROOT_ORIG_GOVERNOR] = origGov
        if (origSched != null) prefs[Keys.ROOT_ORIG_SCHEDULER] = origSched
        if (origSwap != null) prefs[Keys.ROOT_ORIG_SWAPPINESS] = origSwap
        if (origHwui != null) prefs[Keys.ROOT_ORIG_HWUI_RENDERER] = origHwui
      }
    }
  }

  private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return runCatching { enumValueOf<T>(raw) }.getOrDefault(default)
  }
}
