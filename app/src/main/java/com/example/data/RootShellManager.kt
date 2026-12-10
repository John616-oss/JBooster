package com.example.data

import com.example.model.GamingProfile
import com.example.model.GraphicsApiMode
import com.example.model.RootBackupState
import com.example.model.RootHardwareInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

data class RootActionResult(
  val success: Boolean,
  val message: String,
  val backupState: RootBackupState? = null,
)

class RootShellManager {

  private val suCandidates = listOf(
    "/system/bin/su",
    "/system/xbin/su",
    "/sbin/su",
    "/su/bin/su",
    "/vendor/bin/su",
    "/data/local/su",
  )

  suspend fun detectRootStatus(): Pair<Boolean, String?> = withContext(Dispatchers.IO) {
    val existingPath = suCandidates.firstOrNull { File(it).exists() }
    val idCheck = runRootCommand("id")
    val isRoot = idCheck.first && idCheck.second.contains("uid=0")
    Pair(isRoot, existingPath)
  }

  suspend fun readRootHardwareInfo(): RootHardwareInfo = withContext(Dispatchers.IO) {
    val (isRooted, suPath) = detectRootStatus()

    val governorRaw = readNode(
      "/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor",
      isRooted,
    )
    val availGovRaw = readNode(
      "/sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors",
      isRooted,
    )
    val cpuFreqKhz = readNode(
      "/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq",
      isRooted,
    )?.trim()?.toIntOrNull()

    val gpuFreqRaw = listOf(
      "/sys/class/kgsl/kgsl-3d0/gpuclk",
      "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
    ).firstNotNullOfOrNull { path -> readNode(path, isRooted)?.trim()?.toLongOrNull() }
    val gpuFreqMhz = gpuFreqRaw?.let { raw ->
      when {
        raw > 1_000_000L -> (raw / 1_000_000L).toInt()
        raw > 1_000L -> (raw / 1_000L).toInt()
        else -> raw.toInt()
      }
    }

    val hwuiProp = readHwuiProperty(isRooted)

    val schedulerNode = listOf(
      "/sys/block/sda/queue/scheduler",
      "/sys/block/mmcblk0/queue/scheduler",
      "/sys/block/nvme0n1/queue/scheduler",
    ).firstNotNullOfOrNull { path ->
      readNode(path, isRooted)?.let { path to it }
    }
    val (activeSched, availScheds) = parseSchedulerLine(schedulerNode?.second)

    val swappiness = readNode("/proc/sys/vm/swappiness", isRooted)?.trim()?.toIntOrNull()
    val thermalRaw = readNode("/sys/class/thermal/thermal_zone0/temp", isRooted)?.trim()?.toFloatOrNull()
    val thermalSummary = if (thermalRaw != null) {
      val c = if (thermalRaw > 1000f) thermalRaw / 1000f else thermalRaw
      "${"%.1f".format(c)} °C"
    } else {
      "OS Managed"
    }

    val statusLabel = when {
      isRooted -> "Root Granted (uid=0)"
      suPath != null -> "su Binary Found · Permission Denied"
      else -> "Not Rooted (Standard Non-Root Device)"
    }

    RootHardwareInfo(
      isRooted = isRooted,
      rootStatusLabel = statusLabel,
      suBinaryPath = suPath,
      cpuGovernor = governorRaw?.trim()?.takeIf { it.isNotEmpty() },
      availableGovernors = availGovRaw?.trim()?.split(Regex("\\s+"))?.filter { it.isNotBlank() } ?: emptyList(),
      cpuFreqMhz = cpuFreqKhz?.let { it / 1000 },
      gpuFreqMhz = gpuFreqMhz,
      hwuiRenderer = hwuiProp.takeIf { it.isNotBlank() },
      ioScheduler = activeSched,
      availableIoSchedulers = availScheds,
      swappiness = swappiness,
      thermalSummary = thermalSummary,
    )
  }

  /**
   * Switches Android's HWUI Skia renderer (`debug.hwui.renderer`) between OpenGL ES (`skiagl`),
   * Vulkan (`skiavk`), or system default on rooted devices, verifying hardware support first.
   */
  suspend fun applyGraphicsApiRoot(
    mode: GraphicsApiMode,
    vulkanSupported: Boolean,
    currentBackup: RootBackupState,
  ): RootActionResult = withContext(Dispatchers.IO) {
    if (mode == GraphicsApiMode.VULKAN && !vulkanSupported) {
      return@withContext RootActionResult(
        success = false,
        message = "Vulkan is not supported by this device's GPU hardware.",
      )
    }

    val hw = readRootHardwareInfo()
    if (!hw.isRooted) {
      return@withContext RootActionResult(
        success = false,
        message = "Root access not granted. Preference saved; use Developer Options for non-root driver settings.",
      )
    }

    val backup = if (currentBackup.hasBackup) {
      currentBackup
    } else {
      RootBackupState(
        hasBackup = true,
        originalGovernor = hw.cpuGovernor.orEmpty(),
        originalIoScheduler = hw.ioScheduler.orEmpty(),
        originalSwappiness = hw.swappiness ?: 60,
        originalHwuiRenderer = hw.hwuiRenderer.orEmpty(),
      )
    }

    val targetValue = when (mode) {
      GraphicsApiMode.VULKAN -> "skiavk"
      GraphicsApiMode.OPENGL_ES -> "skiagl"
      GraphicsApiMode.AUTO -> sanitizeHwuiRenderer(backup.originalHwuiRenderer)
    }

    val (ok, _) = runRootCommand("setprop debug.hwui.renderer '$targetValue'")
    if (ok) {
      val label = if (targetValue.isEmpty()) "System Default" else "${mode.shortLabel} ($targetValue)"
      RootActionResult(
        success = true,
        message = "GPU pipeline set to $label (applies to newly launched apps)",
        backupState = backup,
      )
    } else {
      RootActionResult(
        success = false,
        message = "Unable to write debug.hwui.renderer on this ROM.",
        backupState = backup,
      )
    }
  }

  /**
   * Applies ONLY safe, compatible root tweaks (existing CPU governor from
   * scaling_available_governors, safe page-cache drop, conservative swappiness,
   * and verified HWUI OpenGL ES/Vulkan renderer).
   * Never removes thermal limits or modifies voltage/overclock tables.
   */
  suspend fun applySafeRootTweaks(
    profile: GamingProfile,
    requestedGovernor: String?,
    currentBackup: RootBackupState,
    graphicsApi: GraphicsApiMode? = null,
    vulkanSupported: Boolean = false,
  ): RootActionResult = withContext(Dispatchers.IO) {
    val hw = readRootHardwareInfo()
    if (!hw.isRooted) {
      return@withContext RootActionResult(
        success = false,
        message = "Root access not granted. Root Turbo requires a rooted device with su permission.",
      )
    }

    val backup = if (currentBackup.hasBackup) {
      currentBackup
    } else {
      RootBackupState(
        hasBackup = true,
        originalGovernor = hw.cpuGovernor.orEmpty(),
        originalIoScheduler = hw.ioScheduler.orEmpty(),
        originalSwappiness = hw.swappiness ?: 60,
        originalHwuiRenderer = hw.hwuiRenderer.orEmpty(),
      )
    }

    val appliedChanges = mutableListOf<String>()

    // 1. Safe governor switch only if validated against scaling_available_governors
    val targetGov = when {
      requestedGovernor != null && requestedGovernor in hw.availableGovernors -> requestedGovernor
      profile == GamingProfile.EXTREME_PERFORMANCE && "performance" in hw.availableGovernors -> "performance"
      profile == GamingProfile.BATTERY_SAVER && "powersave" in hw.availableGovernors -> "powersave"
      "schedutil" in hw.availableGovernors -> "schedutil"
      "interactive" in hw.availableGovernors -> "interactive"
      else -> null
    }
    if (targetGov != null) {
      val cmd = "for cpu in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do " +
        "[ -w \"\$cpu\" ] && echo '$targetGov' > \"\$cpu\"; done"
      val (ok, _) = runRootCommand(cmd)
      if (ok) appliedChanges.add("CPU governor -> $targetGov")
    }

    // 2. Safe kernel page-cache flush (does not touch dirty pages or kill apps)
    val (dropOk, _) = runRootCommand("sync && echo 1 > /proc/sys/vm/drop_caches")
    if (dropOk) appliedChanges.add("Flushed kernel page cache")

    // 3. Conservative swappiness within safe 20..80 bounds
    val targetSwappiness = when (profile) {
      GamingProfile.EXTREME_PERFORMANCE, GamingProfile.PERFORMANCE -> 30
      GamingProfile.BATTERY_SAVER -> 60
      else -> 45
    }
    val (swapOk, _) = runRootCommand(
      "[ -w /proc/sys/vm/swappiness ] && echo '$targetSwappiness' > /proc/sys/vm/swappiness"
    )
    if (swapOk) appliedChanges.add("vm.swappiness -> $targetSwappiness")

    // 4. Verified HWUI Graphics API switch (OpenGL ES <-> Vulkan)
    if (graphicsApi != null && graphicsApi != GraphicsApiMode.AUTO) {
      val allowVulkan = graphicsApi == GraphicsApiMode.VULKAN && vulkanSupported
      val targetValue = when {
        allowVulkan -> "skiavk"
        graphicsApi == GraphicsApiMode.OPENGL_ES -> "skiagl"
        else -> null
      }
      if (targetValue != null) {
        val (gfxOk, _) = runRootCommand("setprop debug.hwui.renderer '$targetValue'")
        if (gfxOk) appliedChanges.add("GPU API -> ${graphicsApi.shortLabel} ($targetValue)")
      }
    }

    if (appliedChanges.isEmpty()) {
      RootActionResult(
        success = false,
        message = "Root shell active, but kernel sysfs nodes are read-only on this ROM.",
        backupState = backup,
      )
    } else {
      RootActionResult(
        success = true,
        message = "Applied: ${appliedChanges.joinToString(" · ")}",
        backupState = backup,
      )
    }
  }

  suspend fun restoreOriginalSettings(backup: RootBackupState): RootActionResult = withContext(Dispatchers.IO) {
    val (isRooted, _) = detectRootStatus()
    if (!isRooted) {
      return@withContext RootActionResult(
        success = false,
        message = "Root access required to restore kernel settings.",
      )
    }
    if (!backup.hasBackup) {
      return@withContext RootActionResult(
        success = false,
        message = "No backed-up original root values found yet.",
      )
    }

    val restored = mutableListOf<String>()
    if (backup.originalGovernor.isNotBlank()) {
      val gov = backup.originalGovernor.replace(Regex("[^a-zA-Z0-9_-]"), "")
      val cmd = "for cpu in /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do " +
        "[ -w \"\$cpu\" ] && echo '$gov' > \"\$cpu\"; done"
      if (runRootCommand(cmd).first) restored.add("CPU governor -> $gov")
    }
    if (backup.originalSwappiness in 1..100) {
      val (ok, _) = runRootCommand(
        "[ -w /proc/sys/vm/swappiness ] && echo '${backup.originalSwappiness}' > /proc/sys/vm/swappiness"
      )
      if (ok) restored.add("vm.swappiness -> ${backup.originalSwappiness}")
    }
    val origRenderer = sanitizeHwuiRenderer(backup.originalHwuiRenderer)
    if (runRootCommand("setprop debug.hwui.renderer '$origRenderer'").first) {
      val label = origRenderer.ifBlank { "default" }
      restored.add("HWUI renderer -> $label")
    }

    RootActionResult(
      success = restored.isNotEmpty(),
      message = if (restored.isNotEmpty()) {
        "Restored: ${restored.joinToString(" · ")}"
      } else {
        "Unable to restore backed-up values on this kernel."
      },
      backupState = RootBackupState(hasBackup = false),
    )
  }

  private fun sanitizeHwuiRenderer(raw: String): String {
    return when (raw.trim().lowercase()) {
      "skiavk", "skiagl", "vulkan", "opengl" -> raw.trim().lowercase()
      else -> ""
    }
  }

  private fun readHwuiProperty(isRooted: Boolean): String {
    val direct = runCatching {
      val cls = Class.forName("android.os.SystemProperties")
      val getMethod = cls.getMethod("get", String::class.java, String::class.java)
      (getMethod.invoke(null, "debug.hwui.renderer", "") as? String)?.trim().orEmpty()
    }.getOrDefault("")
    if (direct.isNotEmpty() || !isRooted) return direct
    val (ok, out) = runRootCommand("getprop debug.hwui.renderer")
    return if (ok) out.trim() else ""
  }

  private fun readNode(path: String, isRooted: Boolean): String? {
    val file = File(path)
    try {
      if (file.exists() && file.canRead()) {
        return file.readText()
      }
    } catch (_: SecurityException) {
    } catch (_: Throwable) {
    }
    if (isRooted) {
      val (ok, out) = runRootCommand("cat '$path' 2>/dev/null")
      if (ok && out.isNotBlank()) return out
    }
    return null
  }

  private fun parseSchedulerLine(raw: String?): Pair<String?, List<String>> {
    if (raw.isNullOrBlank()) return null to emptyList()
    val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    var active: String? = null
    val all = tokens.map { token ->
      if (token.startsWith("[") && token.endsWith("]")) {
        val clean = token.removePrefix("[").removeSuffix("]")
        active = clean
        clean
      } else {
        token
      }
    }
    return active to all
  }

  private fun runRootCommand(command: String): Pair<Boolean, String> {
    return try {
      val process = ProcessBuilder("su", "-c", command)
        .redirectErrorStream(true)
        .start()
      val finished = process.waitFor(2, TimeUnit.SECONDS)
      if (!finished) {
        process.destroyForcibly()
        return false to ""
      }
      val output = process.inputStream.bufferedReader().readText()
      (process.exitValue() == 0) to output
    } catch (_: Throwable) {
      false to ""
    }
  }
}
