package com.example.model

import kotlin.math.roundToInt

enum class GamingProfile(val label: String, val description: String) {
  BALANCED("Balanced", "Smooth frame pacing with controlled thermals"),
  PERFORMANCE("Performance", "Prioritizes responsive frame rate & RAM trim"),
  EXTREME_PERFORMANCE("Extreme Performance", "Max compatible FPS, aggressive trim & GPU boost"),
  BATTERY_SAVER("Battery Saver", "Caps frame target & extends unplugged playtime"),
  CUSTOM("Custom", "User-configured FPS, render scale & background limit"),
}

enum class GraphicsProfile(val label: String, val description: String) {
  PERFORMANCE("Performance", "Reduces shader overhead for steady FPS"),
  BALANCED("Balanced", "Standard visual fidelity & frame pacing"),
  QUALITY("Quality", "Full native detail & texture clarity"),
  ULTRA_PERFORMANCE("Ultra Performance", "Minimal pipeline overhead for competitive play"),
}

enum class GraphicsApiMode(
  val label: String,
  val shortLabel: String,
  val hwuiRendererValue: String,
  val description: String,
) {
  AUTO(
    label = "Auto (System)",
    shortLabel = "Auto",
    hwuiRendererValue = "",
    description = "Uses Android's default graphics backend and each game's native setting",
  ),
  OPENGL_ES(
    label = "OpenGL ES",
    shortLabel = "OpenGL ES",
    hwuiRendererValue = "skiagl",
    description = "Standard OpenGL ES pipeline for maximum stability and broad compatibility",
  ),
  VULKAN(
    label = "Vulkan",
    shortLabel = "Vulkan",
    hwuiRendererValue = "skiavk",
    description = "Low-overhead Vulkan pipeline for higher efficiency when supported by GPU",
  ),
}

enum class BackgroundLimitMode(val label: String, val maxProcesses: Int) {
  NO_LIMIT("No Limit", Int.MAX_VALUE),
  STANDARD("Standard Limit", 6),
  AGGRESSIVE("Aggressive Limit", 2),
  CUSTOM("Custom Limit", 4),
}

enum class SystemShortcut {
  BATTERY_SAVER,
  BATTERY_USAGE,
  STORAGE_MANAGER,
  DISPLAY_SETTINGS,
  WIFI_SETTINGS,
  BLUETOOTH_SETTINGS,
  LOCATION_SETTINGS,
  DEVELOPER_OPTIONS,
  OVERLAY_PERMISSION,
}

data class GpuInfo(
  val glEsVersion: String = "3.2",
  val gpuRenderer: String = "Detecting…",
  val gpuVendor: String = "Detecting…",
  val glVersionString: String = "",
  val vulkanSupported: Boolean = false,
  val vulkanVersion: String = "Not Supported",
  val vulkanHardwareLevel: Int = -1,
  val activeHwuiRenderer: String = "",
  val hardwareAccelerated: Boolean = true,
  val shaderCacheBytes: Long = 0L,
) {
  val activeRendererLabel: String
    get() = when (activeHwuiRenderer.lowercase()) {
      "skiavk", "vulkan" -> "Vulkan ($activeHwuiRenderer)"
      "skiagl", "opengl" -> "OpenGL ES ($activeHwuiRenderer)"
      "" -> "System Default"
      else -> activeHwuiRenderer
    }
}

data class CpuInfo(
  val socName: String = "Unknown SoC",
  val coreCount: Int = 1,
  val currentFreqMhz: Int? = null,
  val minFreqMhz: Int? = null,
  val maxFreqMhz: Int? = null,
  val currentGovernor: String? = null,
  val availableGovernors: List<String> = emptyList(),
  val cpuUsagePercent: Int? = null,
  val cpuTempCelsius: Float? = null,
  val thermalStatusLabel: String = "Normal",
)

data class NetworkInfo(
  val transportLabel: String = "Unknown",
  val downstreamKbps: Int = 0,
  val upstreamKbps: Int = 0,
  val isMetered: Boolean = false,
  val isConnected: Boolean = false,
)

data class AnimationScales(
  val windowScale: Float? = null,
  val transitionScale: Float? = null,
  val animatorScale: Float? = null,
)

data class RootHardwareInfo(
  val isRooted: Boolean = false,
  val rootStatusLabel: String = "Checking…",
  val suBinaryPath: String? = null,
  val cpuGovernor: String? = null,
  val availableGovernors: List<String> = emptyList(),
  val cpuFreqMhz: Int? = null,
  val gpuFreqMhz: Int? = null,
  val hwuiRenderer: String? = null,
  val ioScheduler: String? = null,
  val availableIoSchedulers: List<String> = emptyList(),
  val swappiness: Int? = null,
  val thermalSummary: String = "Unavailable",
)

data class RootBackupState(
  val hasBackup: Boolean = false,
  val originalGovernor: String = "",
  val originalIoScheduler: String = "",
  val originalSwappiness: Int = -1,
  val originalHwuiRenderer: String = "",
)

data class DeviceSnapshot(
  val ramTotalBytes: Long = 0L,
  val ramAvailableBytes: Long = 0L,
  val ramCachedBytes: Long? = null,
  val isLowMemory: Boolean = false,
  val storageTotalBytes: Long = 0L,
  val storageAvailableBytes: Long = 0L,
  val appCacheBytes: Long = 0L,
  val batteryPercent: Int = 100,
  val isCharging: Boolean = false,
  val chargingSource: String = "Unplugged",
  val batteryTempCelsius: Float = 0f,
  val batteryVoltageMv: Int = 0,
  val batteryHealthLabel: String = "Good",
  val isSystemPowerSaverOn: Boolean = false,
  val currentRefreshRateHz: Float = 60f,
  val maxSupportedRefreshRateHz: Float = 60f,
  val supportedRefreshRates: List<Int> = listOf(60),
  val liveFps: Int = 0,
  val systemGameModeLabel: String = "Standard",
  val gpuInfo: GpuInfo = GpuInfo(),
  val cpuInfo: CpuInfo = CpuInfo(),
  val networkInfo: NetworkInfo = NetworkInfo(),
  val animationScales: AnimationScales = AnimationScales(),
  val capturedAtMillis: Long = System.currentTimeMillis(),
) {
  val ramUsedBytes: Long
    get() = (ramTotalBytes - ramAvailableBytes).coerceAtLeast(0L)

  val ramUsedFraction: Float
    get() = if (ramTotalBytes > 0L) (ramUsedBytes.toFloat() / ramTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f

  val ramUsedPercent: Int
    get() = (ramUsedFraction * 100f).roundToInt()

  val storageUsedBytes: Long
    get() = (storageTotalBytes - storageAvailableBytes).coerceAtLeast(0L)

  val storageUsedFraction: Float
    get() = if (storageTotalBytes > 0L) (storageUsedBytes.toFloat() / storageTotalBytes.toFloat()).coerceIn(0f, 1f) else 0f

  val storageUsedPercent: Int
    get() = (storageUsedFraction * 100f).roundToInt()

  val batteryFraction: Float
    get() = (batteryPercent / 100f).coerceIn(0f, 1f)

  val performanceIndex: Int
    get() {
      val ramHeadroom = ((1f - ramUsedFraction) * 100f).coerceIn(0f, 100f)
      val storageHeadroom = ((1f - storageUsedFraction) * 100f).coerceIn(0f, 100f)
      val thermalPenalty = when {
        batteryTempCelsius >= 43f -> 20f
        batteryTempCelsius >= 39f -> 8f
        else -> 0f
      }
      val batteryFactor = if (isCharging) 95f else batteryPercent.toFloat().coerceIn(0f, 100f)
      val raw = (ramHeadroom * 0.45f) + (storageHeadroom * 0.30f) + (batteryFactor * 0.25f) - thermalPenalty
      return raw.roundToInt().coerceIn(10, 100)
    }

  fun isFpsSupported(fps: Int): Boolean {
    return fps <= maxSupportedRefreshRateHz.roundToInt() + 1
  }

  fun isGraphicsApiSupported(api: GraphicsApiMode): Boolean {
    return when (api) {
      GraphicsApiMode.VULKAN -> gpuInfo.vulkanSupported
      GraphicsApiMode.AUTO, GraphicsApiMode.OPENGL_ES -> true
    }
  }
}

data class BoostReport(
  val timestampMillis: Long,
  val durationMillis: Long,
  val deviceCapabilitySummary: String,
  val ramBeforeAvailableBytes: Long,
  val ramAfterAvailableBytes: Long,
  val ramFreedBytes: Long,
  val cacheSweptBytes: Long,
  val trimmedProcessesCount: Int,
  val isRooted: Boolean,
  val rootTweaksApplied: Boolean,
  val activeProfile: GamingProfile,
  val targetFps: Int,
  val graphicsApiMode: GraphicsApiMode = GraphicsApiMode.AUTO,
  val stepLogs: List<String>,
)

sealed interface BoostPhase {
  data object Idle : BoostPhase
  data class Running(val stepIndex: Int, val stepTitle: String) : BoostPhase
  data class Completed(val report: BoostReport) : BoostPhase
}

data class InstalledAppEntry(
  val packageName: String,
  val appName: String,
  val isSystemApp: Boolean,
  val isGameCategory: Boolean,
  val isRunningBackground: Boolean,
)

data class BoosterPreferences(
  val selectedFps: Int = 60,
  val customFps: Int = 60,
  val fpsOverlayEnabled: Boolean = false,
  val graphicsProfile: GraphicsProfile = GraphicsProfile.PERFORMANCE,
  val graphicsApiMode: GraphicsApiMode = GraphicsApiMode.AUTO,
  val renderScalePercent: Int = 100,
  val customRenderScale: Int = 85,
  val backgroundLimitMode: BackgroundLimitMode = BackgroundLimitMode.STANDARD,
  val customBackgroundLimit: Int = 4,
  val gamingProfile: GamingProfile = GamingProfile.PERFORMANCE,
  val autoCleanupMinutes: Int = 15,
  val amoledDark: Boolean = true,
  val dynamicColor: Boolean = false,
  val excludedPackages: Set<String> = emptySet(),
  val lastBoostMillis: Long = 0L,
  val totalRamFreedBytes: Long = 0L,
  val totalCacheSweptBytes: Long = 0L,
  val lowBatteryAlertEnabled: Boolean = true,
  val lowBatteryThreshold: Int = 20,
  val highStorageAlertEnabled: Boolean = true,
  val highStorageThreshold: Int = 85,
  val lastLowBatteryAlertMillis: Long = 0L,
  val lastHighStorageAlertMillis: Long = 0L,
  val rootBackup: RootBackupState = RootBackupState(),
)
