package com.example.data

import android.app.ActivityManager
import android.app.GameManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.Display
import com.example.model.AnimationScales
import com.example.model.BackgroundLimitMode
import com.example.model.CpuInfo
import com.example.model.DeviceSnapshot
import com.example.model.GpuInfo
import com.example.model.InstalledAppEntry
import com.example.model.NetworkInfo
import com.example.model.SystemShortcut
import com.example.shizuku.ShizukuBoostManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

data class MemoryTrimSummary(
  val ramFreedBytes: Long,
  val afterAvailableBytes: Long,
  val trimmedCount: Int,
  val shizukuForceStoppedCount: Int = 0,
)

class DeviceTelemetryRepository(private val context: Context) {

  private var cachedGlStrings: Triple<String, String, String>? = null
  private var lastCpuTotal: Long = -1L
  private var lastCpuIdle: Long = -1L

  suspend fun readSnapshot(liveFps: Int = 0): DeviceSnapshot = withContext(Dispatchers.IO) {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    activityManager?.getMemoryInfo(memInfo)

    val cachedMemBytes = readCachedMemFromProc()

    val statFs = StatFs(Environment.getDataDirectory().path)
    val storageTotal = statFs.totalBytes
    val storageAvail = statFs.availableBytes

    val cacheBytes = calculateLocalCacheBytes()

    val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 100

    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val isCharging =
      status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val chargingSource = when (plugged) {
      BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
      BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
      BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
      else -> if (isCharging) "Charging" else "Unplugged"
    }
    val tempCelsius = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val healthInt = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
      ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
    val healthLabel = when (healthInt) {
      BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
      BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Warm"
      BatteryManager.BATTERY_HEALTH_DEAD -> "Degraded"
      BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
      BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
      else -> "Normal"
    }

    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
    val isPowerSaveOn = powerManager?.isPowerSaveMode ?: false

    val (currentHz, maxHz, supportedHzList) = readDisplayRates()
    val gpuInfo = readGpuInfo(activityManager, cacheBytes)
    val cpuInfo = readCpuInfo(powerManager)
    val networkInfo = readNetworkInfo()
    val animScales = readAnimationScales()
    val gameModeLabel = readSystemGameMode()

    DeviceSnapshot(
      ramTotalBytes = memInfo.totalMem,
      ramAvailableBytes = memInfo.availMem,
      ramCachedBytes = cachedMemBytes,
      isLowMemory = memInfo.lowMemory,
      storageTotalBytes = storageTotal,
      storageAvailableBytes = storageAvail,
      appCacheBytes = cacheBytes,
      batteryPercent = batteryPercent,
      isCharging = isCharging,
      chargingSource = chargingSource,
      batteryTempCelsius = tempCelsius,
      batteryVoltageMv = voltageMv,
      batteryHealthLabel = healthLabel,
      isSystemPowerSaverOn = isPowerSaveOn,
      currentRefreshRateHz = currentHz,
      maxSupportedRefreshRateHz = maxHz,
      supportedRefreshRates = supportedHzList,
      liveFps = liveFps,
      systemGameModeLabel = gameModeLabel,
      gpuInfo = gpuInfo,
      cpuInfo = cpuInfo,
      networkInfo = networkInfo,
      animationScales = animScales,
      capturedAtMillis = System.currentTimeMillis(),
    )
  }

  private fun readDisplayRates(): Triple<Float, Float, List<Int>> {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
    val current = display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
    val supported = display?.supportedModes
      ?.map { it.refreshRate.roundToInt() }
      ?.distinct()
      ?.sorted()
      ?.takeIf { it.isNotEmpty() }
      ?: listOf(current.roundToInt())
    val maxHz = supported.maxOrNull()?.toFloat() ?: current
    return Triple(current, maxHz, supported)
  }

  private fun readGpuInfo(activityManager: ActivityManager?, codeCacheBytes: Long): GpuInfo {
    val glEsVersion = activityManager?.deviceConfigurationInfo?.glEsVersion ?: "3.0"
    val (renderer, vendor, versionStr) = queryGlStringsOnce()

    val pm = context.packageManager
    val vulkanSupported = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
      pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL)
    } else {
      false
    }
    val vulkanVer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && vulkanSupported) {
      val featureInfo = pm.systemAvailableFeatures.firstOrNull {
        it.name == PackageManager.FEATURE_VULKAN_HARDWARE_VERSION
      }
      val v = featureInfo?.version ?: 0
      if (v > 0) {
        val major = (v ushr 22) and 0x3FF
        val minor = (v ushr 12) and 0x3FF
        "Vulkan $major.$minor"
      } else {
        "Vulkan Supported"
      }
    } else {
      "Not Supported"
    }
    val vulkanLevel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && vulkanSupported) {
      pm.systemAvailableFeatures.firstOrNull {
        it.name == PackageManager.FEATURE_VULKAN_HARDWARE_LEVEL
      }?.version ?: 0
    } else {
      -1
    }
    val activeHwui = readSystemProperty("debug.hwui.renderer")

    return GpuInfo(
      glEsVersion = "OpenGL ES $glEsVersion",
      gpuRenderer = renderer,
      gpuVendor = vendor,
      glVersionString = versionStr,
      vulkanSupported = vulkanSupported,
      vulkanVersion = vulkanVer,
      vulkanHardwareLevel = vulkanLevel,
      activeHwuiRenderer = activeHwui,
      hardwareAccelerated = true,
      shaderCacheBytes = codeCacheBytes,
    )
  }

  private fun queryGlStringsOnce(): Triple<String, String, String> {
    cachedGlStrings?.let { return it }
    return try {
      val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
      val version = IntArray(2)
      if (display == EGL14.EGL_NO_DISPLAY || !EGL14.eglInitialize(display, version, 0, version, 1)) {
        return Triple("System GPU", Build.HARDWARE, "OpenGL ES")
      }
      val attribList = intArrayOf(
        EGL14.EGL_RED_SIZE, 8,
        EGL14.EGL_GREEN_SIZE, 8,
        EGL14.EGL_BLUE_SIZE, 8,
        EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
        EGL14.EGL_NONE,
      )
      val configs = arrayOfNulls<EGLConfig>(1)
      val numConfigs = IntArray(1)
      EGL14.eglChooseConfig(display, attribList, 0, configs, 0, 1, numConfigs, 0)
      val config = configs[0] ?: return Triple("System GPU", Build.HARDWARE, "OpenGL ES")

      val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
      val eglContext = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
      val surfAttribs = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
      val eglSurface = EGL14.eglCreatePbufferSurface(display, config, surfAttribs, 0)
      EGL14.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)

      val renderer = GLES20.glGetString(GLES20.GL_RENDERER)?.takeIf { it.isNotBlank() } ?: "System GPU"
      val vendor = GLES20.glGetString(GLES20.GL_VENDOR)?.takeIf { it.isNotBlank() } ?: Build.MANUFACTURER
      val glVer = GLES20.glGetString(GLES20.GL_VERSION)?.takeIf { it.isNotBlank() } ?: "OpenGL ES"

      EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
      EGL14.eglDestroySurface(display, eglSurface)
      EGL14.eglDestroyContext(display, eglContext)
      EGL14.eglTerminate(display)

      Triple(renderer, vendor, glVer).also { cachedGlStrings = it }
    } catch (_: Throwable) {
      Triple("Hardware GPU (${Build.HARDWARE})", Build.MANUFACTURER, "OpenGL ES")
    }
  }

  private fun readCpuInfo(powerManager: PowerManager?): CpuInfo {
    val soc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN } ?: Build.HARDWARE
    } else {
      Build.HARDWARE
    }
    val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)

    val curFreq = readSmallIntFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")?.let { it / 1000 }
    val minFreq = readSmallIntFile("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_min_freq")?.let { it / 1000 }
    val maxFreq = readSmallIntFile("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq")?.let { it / 1000 }
    val gov = readSmallTextFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")?.trim()
    val availGovs = readSmallTextFile("/sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors")
      ?.trim()
      ?.split(Regex("\\s+"))
      ?.filter { it.isNotBlank() }
      ?: emptyList()

    val cpuUsage = readCpuUsageFromProcStat()
    val cpuTemp = readCpuThermalCelsius()
    val thermalStatusLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && powerManager != null) {
      when (powerManager.currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "Cool (Nominal)"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Load"
        PowerManager.THERMAL_STATUS_SEVERE -> "High Thermal"
        PowerManager.THERMAL_STATUS_CRITICAL,
        PowerManager.THERMAL_STATUS_EMERGENCY,
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Thermal Throttling"
        else -> "Normal"
      }
    } else {
      "Normal"
    }

    return CpuInfo(
      socName = soc,
      coreCount = cores,
      currentFreqMhz = curFreq,
      minFreqMhz = minFreq,
      maxFreqMhz = maxFreq,
      currentGovernor = gov,
      availableGovernors = availGovs,
      cpuUsagePercent = cpuUsage,
      cpuTempCelsius = cpuTemp,
      thermalStatusLabel = thermalStatusLabel,
    )
  }

  private fun readCpuUsageFromProcStat(): Int? {
    return try {
      val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return null
      if (!line.startsWith("cpu ")) return null
      val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
      if (parts.size < 4) return null
      val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
      val total = parts.sum()
      val usage = if (lastCpuTotal > 0L && total > lastCpuTotal) {
        val totalDiff = total - lastCpuTotal
        val idleDiff = (idle - lastCpuIdle).coerceAtLeast(0L)
        (((totalDiff - idleDiff).toFloat() / totalDiff.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
      } else {
        null
      }
      lastCpuTotal = total
      lastCpuIdle = idle
      usage
    } catch (_: Throwable) {
      null
    }
  }

  private fun readCpuThermalCelsius(): Float? {
    val candidates = listOf(
      "/sys/class/thermal/thermal_zone0/temp",
      "/sys/class/thermal/thermal_zone1/temp",
    )
    for (path in candidates) {
      val raw = readSmallTextFile(path)?.trim()?.toFloatOrNull() ?: continue
      val celsius = if (raw > 1000f) raw / 1000f else raw
      if (celsius in 10f..110f) return celsius
    }
    return null
  }

  private fun readCachedMemFromProc(): Long? {
    return try {
      var cachedKb = 0L
      var found = false
      File("/proc/meminfo").forEachLine { line ->
        if (line.startsWith("Cached:") || line.startsWith("Buffers:")) {
          val kb = line.replace(Regex("[^0-9]"), "").toLongOrNull() ?: 0L
          cachedKb += kb
          found = true
        }
      }
      if (found) cachedKb * 1024L else null
    } catch (_: Throwable) {
      null
    }
  }

  private fun readNetworkInfo(): NetworkInfo {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return NetworkInfo()
    val activeNetwork = cm.activeNetwork ?: return NetworkInfo(transportLabel = "Offline", isConnected = false)
    val caps = cm.getNetworkCapabilities(activeNetwork)
      ?: return NetworkInfo(transportLabel = "Offline", isConnected = false)

    val transport = when {
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
      else -> "Connected"
    }
    return NetworkInfo(
      transportLabel = transport,
      downstreamKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0),
      upstreamKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0),
      isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
      isConnected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
    )
  }

  private fun readAnimationScales(): AnimationScales {
    val cr = context.contentResolver
    val win = runCatching { Settings.Global.getFloat(cr, Settings.Global.WINDOW_ANIMATION_SCALE) }.getOrNull()
    val trans = runCatching { Settings.Global.getFloat(cr, Settings.Global.TRANSITION_ANIMATION_SCALE) }.getOrNull()
    val anim = runCatching { Settings.Global.getFloat(cr, Settings.Global.ANIMATOR_DURATION_SCALE) }.getOrNull()
    return AnimationScales(win, trans, anim)
  }

  private fun readSystemGameMode(): String {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      val gm = context.getSystemService(Context.GAME_SERVICE) as? GameManager
      return when (gm?.gameMode) {
        GameManager.GAME_MODE_PERFORMANCE -> "Performance"
        GameManager.GAME_MODE_BATTERY -> "Battery"
        GameManager.GAME_MODE_STANDARD -> "Standard"
        else -> "Unsupported"
      }
    }
    return "Standard (Pre-API 31)"
  }

  /**
   * Sweeps safely removable files in this app's internal, external, and shader/code caches.
   */
  suspend fun sweepAppCaches(): Long = withContext(Dispatchers.IO) {
    val before = calculateLocalCacheBytes()
    clearDirectoryContents(context.cacheDir)
    context.externalCacheDir?.let { clearDirectoryContents(it) }
    clearDirectoryContents(context.codeCacheDir)
    val after = calculateLocalCacheBytes()
    (before - after).coerceAtLeast(0L)
  }

  /**
   * Trims non-essential user-selected background processes safely and measures real RAM delta.
   * Never touches essential system processes, launchers, or excluded packages.
   */
  suspend fun trimMemoryAndBackgroundApps(
    excludedPackages: Set<String>,
    limitMode: BackgroundLimitMode,
    customLimit: Int,
  ): Triple<Long, Long, Int> {
    val summary = trimMemoryWithShizuku(
      excludedPackages = excludedPackages,
      limitMode = limitMode,
      customLimit = customLimit,
      shizukuManager = null,
    )
    return Triple(summary.ramFreedBytes, summary.afterAvailableBytes, summary.trimmedCount)
  }

  /**
   * Trims non-essential user-selected background processes safely using Shizuku force-stop
   * when available (falling back to ActivityManager.killBackgroundProcesses) and measures real RAM delta.
   * Never touches essential system processes, launchers, or whitelisted packages.
   */
  suspend fun trimMemoryWithShizuku(
    excludedPackages: Set<String>,
    limitMode: BackgroundLimitMode,
    customLimit: Int,
    shizukuManager: ShizukuBoostManager?,
  ): MemoryTrimSummary = withContext(Dispatchers.IO) {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
      ?: return@withContext MemoryTrimSummary(0L, 0L, 0, 0)

    val beforeInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(beforeInfo)

    val apps = loadInstalledApps()
    val candidates = apps.filter { app ->
      !app.isSystemApp &&
        app.packageName != context.packageName &&
        app.packageName !in excludedPackages
    }

    val maxKeep = when (limitMode) {
      BackgroundLimitMode.NO_LIMIT -> candidates.size
      BackgroundLimitMode.STANDARD -> BackgroundLimitMode.STANDARD.maxProcesses
      BackgroundLimitMode.AGGRESSIVE -> BackgroundLimitMode.AGGRESSIVE.maxProcesses
      BackgroundLimitMode.CUSTOM -> customLimit.coerceIn(1, 12)
    }

    var trimmedCount = 0
    var shizukuStoppedCount = 0
    if (limitMode != BackgroundLimitMode.NO_LIMIT && candidates.size > maxKeep) {
      val toTrim = candidates.drop(maxKeep).map { it.packageName }
      if (shizukuManager != null) {
        val batch = shizukuManager.forceStopPackages(toTrim, excludedPackages)
        trimmedCount = batch.stoppedOrTrimmedTotal
        shizukuStoppedCount = batch.forceStoppedViaShizuku
      } else {
        for (pkg in toTrim) {
          try {
            am.killBackgroundProcesses(pkg)
            trimmedCount++
          } catch (_: SecurityException) {
          }
        }
      }
    }

    System.gc()
    Runtime.getRuntime().gc()

    val afterInfo = ActivityManager.MemoryInfo()
    am.getMemoryInfo(afterInfo)
    val ramFreed = (afterInfo.availMem - beforeInfo.availMem).coerceAtLeast(0L)
    MemoryTrimSummary(
      ramFreedBytes = ramFreed,
      afterAvailableBytes = afterInfo.availMem,
      trimmedCount = trimmedCount,
      shizukuForceStoppedCount = shizukuStoppedCount,
    )
  }

  suspend fun trimSingleBackgroundPackage(packageName: String): Boolean = withContext(Dispatchers.IO) {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return@withContext false
    try {
      am.killBackgroundProcesses(packageName)
      true
    } catch (_: SecurityException) {
      false
    }
  }

  suspend fun loadInstalledApps(): List<InstalledAppEntry> = withContext(Dispatchers.IO) {
    val pm = context.packageManager
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val runningPackages = am?.runningAppProcesses
      ?.flatMap { it.pkgList?.toList().orEmpty() }
      ?.toSet()
      ?: emptySet()

    val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }

    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(launcherIntent, 0)
    }

    val seen = HashSet<String>()
    resolveInfos.mapNotNull { info ->
      val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
      if (pkg == context.packageName || !seen.add(pkg)) return@mapNotNull null

      val appInfo = info.activityInfo?.applicationInfo
      val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
      val flags = appInfo?.flags ?: 0
      val isSystem = (flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
        (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

      val isGame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appInfo?.category == ApplicationInfo.CATEGORY_GAME
      } else {
        @Suppress("DEPRECATION")
        (flags and ApplicationInfo.FLAG_IS_GAME) != 0
      }

      InstalledAppEntry(
        packageName = pkg,
        appName = label,
        isSystemApp = isSystem,
        isGameCategory = isGame,
        isRunningBackground = pkg in runningPackages,
      )
    }.sortedBy { it.appName.lowercase() }
  }

  fun launchGamePackage(packageName: String): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return startIntentSafely(launchIntent)
  }

  fun launchAppDetails(packageName: String): Boolean {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", packageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return startIntentSafely(intent)
  }

  fun launchSystemShortcut(shortcut: SystemShortcut): Boolean {
    val primaryIntent = when (shortcut) {
      SystemShortcut.BATTERY_SAVER -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
      SystemShortcut.BATTERY_USAGE -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
      SystemShortcut.STORAGE_MANAGER -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
          Intent(StorageManager.ACTION_MANAGE_STORAGE)
        } else {
          Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
        }
      }
      SystemShortcut.DISPLAY_SETTINGS -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
      SystemShortcut.WIFI_SETTINGS -> Intent(Settings.ACTION_WIFI_SETTINGS)
      SystemShortcut.BLUETOOTH_SETTINGS -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
      SystemShortcut.LOCATION_SETTINGS -> Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
      SystemShortcut.DEVELOPER_OPTIONS -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
      SystemShortcut.OVERLAY_PERMISSION -> Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}"),
      )
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

    if (startIntentSafely(primaryIntent)) return true

    val fallback = when (shortcut) {
      SystemShortcut.STORAGE_MANAGER -> Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
      else -> Intent(Settings.ACTION_SETTINGS)
    }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
    return startIntentSafely(fallback)
  }

  private fun startIntentSafely(intent: Intent): Boolean {
    return try {
      context.startActivity(intent)
      true
    } catch (_: ActivityNotFoundException) {
      false
    } catch (_: SecurityException) {
      false
    }
  }

  private fun readSmallTextFile(path: String): String? {
    return try {
      val f = File(path)
      if (f.exists() && f.canRead()) f.readText() else null
    } catch (_: Throwable) {
      null
    }
  }

  private fun readSmallIntFile(path: String): Int? = readSmallTextFile(path)?.trim()?.toIntOrNull()

  private fun readSystemProperty(key: String): String {
    return runCatching {
      val cls = Class.forName("android.os.SystemProperties")
      val getMethod = cls.getMethod("get", String::class.java, String::class.java)
      (getMethod.invoke(null, key, "") as? String)?.trim().orEmpty()
    }.getOrDefault("")
  }

  private fun calculateLocalCacheBytes(): Long {
    var total = dirSize(context.cacheDir)
    context.externalCacheDir?.let { total += dirSize(it) }
    total += dirSize(context.codeCacheDir)
    return total
  }

  private fun dirSize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    val children = dir.listFiles() ?: return 0L
    var sum = 0L
    for (child in children) sum += dirSize(child)
    return sum
  }

  private fun clearDirectoryContents(dir: File?) {
    if (dir == null || !dir.exists() || !dir.isDirectory) return
    val children = dir.listFiles() ?: return
    for (child in children) deleteRecursively(child)
  }

  private fun deleteRecursively(file: File): Boolean {
    if (file.isDirectory) file.listFiles()?.forEach { deleteRecursively(it) }
    return file.delete()
  }
}
