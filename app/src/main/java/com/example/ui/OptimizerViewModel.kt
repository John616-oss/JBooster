package com.example.ui

import android.app.Application
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alerts.AlertNotificationHelper
import com.example.alerts.AlertScheduler
import com.example.data.DeviceTelemetryRepository
import com.example.data.GameRepository
import com.example.data.PreferencesRepository
import com.example.data.RootShellManager
import com.example.data.db.GameBoosterDatabase
import com.example.data.db.GameProfileEntity
import com.example.model.BackgroundLimitMode
import com.example.model.BoostPhase
import com.example.model.BoostReport
import com.example.model.BoosterPreferences
import com.example.model.DeviceSnapshot
import com.example.model.GamingProfile
import com.example.model.GraphicsApiMode
import com.example.model.GraphicsProfile
import com.example.model.InstalledAppEntry
import com.example.model.RootHardwareInfo
import com.example.model.SystemShortcut
import com.example.overlay.FpsOverlayService
import com.example.shizuku.BoostWhitelistManager
import com.example.shizuku.ForceStopMethod
import com.example.shizuku.ShizukuBoostManager
import com.example.shizuku.ShizukuStatus
import com.example.ui.components.formatBytes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class OptimizerUiState(
  val snapshot: DeviceSnapshot = DeviceSnapshot(),
  val preferences: BoosterPreferences = BoosterPreferences(),
  val rootHardware: RootHardwareInfo = RootHardwareInfo(),
  val shizukuStatus: ShizukuStatus = ShizukuStatus(),
  val whitelistedPackages: Set<String> = emptySet(),
  val rootBusy: Boolean = false,
  val boostPhase: BoostPhase = BoostPhase.Idle,
  val gameProfiles: List<GameProfileEntity> = emptyList(),
  val installedApps: List<InstalledAppEntry> = emptyList(),
  val appsLoading: Boolean = true,
  val sessionActive: Boolean = false,
  val sessionElapsedSeconds: Long = 0L,
  val canDrawOverlays: Boolean = false,
  val hasNotificationPermission: Boolean = true,
  val liveFps: Int = 0,
  val snackbarMessage: String? = null,
) {
  val effectiveTargetFps: Int
    get() = if (preferences.selectedFps > 0) preferences.selectedFps else preferences.customFps
}

class OptimizerViewModel(application: Application) : AndroidViewModel(application) {

  private val telemetryRepo = DeviceTelemetryRepository(application)
  private val prefsRepo = PreferencesRepository(application)
  private val rootManager = RootShellManager()
  private val whitelistManager = BoostWhitelistManager(application)
  private val shizukuManager = ShizukuBoostManager(application, whitelistManager)
  private val gameRepo = GameRepository(
    GameBoosterDatabase.getInstance(application).gameProfileDao()
  )

  private val _uiState = MutableStateFlow(
    OptimizerUiState(
      canDrawOverlays = Settings.canDrawOverlays(application),
      hasNotificationPermission = AlertNotificationHelper.hasNotificationPermission(application),
      shizukuStatus = shizukuManager.status.value,
    )
  )
  val uiState: StateFlow<OptimizerUiState> = _uiState.asStateFlow()

  init {
    AlertNotificationHelper.ensureChannel(application)
    shizukuManager.startListening()
    viewModelScope.launch {
      whitelistManager.ensureDefaultsInitialized()
    }
    observePreferences()
    observeShizukuAndWhitelist()
    observeGameProfiles()
    refreshAll()
    startTelemetryTicker()
    startSessionTimerLoop()
  }

  override fun onCleared() {
    shizukuManager.stopListening()
    super.onCleared()
  }

  private fun observeShizukuAndWhitelist() {
    viewModelScope.launch {
      shizukuManager.status.collect { status ->
        _uiState.update { it.copy(shizukuStatus = status) }
      }
    }
    viewModelScope.launch {
      whitelistManager.whitelistFlow.collect { pkgs ->
        _uiState.update { it.copy(whitelistedPackages = pkgs) }
      }
    }
  }

  private fun observePreferences() {
    viewModelScope.launch {
      prefsRepo.preferencesFlow.collect { prefs ->
        _uiState.update { it.copy(preferences = prefs) }
        AlertScheduler.syncSchedule(
          context = getApplication(),
          lowBatteryEnabled = prefs.lowBatteryAlertEnabled,
          highStorageEnabled = prefs.highStorageAlertEnabled,
          autoCleanupMinutes = prefs.autoCleanupMinutes,
        )
      }
    }
  }

  private fun observeGameProfiles() {
    viewModelScope.launch {
      gameRepo.allProfiles.collect { profiles ->
        _uiState.update { it.copy(gameProfiles = profiles) }
      }
    }
  }

  private fun startTelemetryTicker() {
    viewModelScope.launch {
      var ticks = 0
      while (isActive) {
        delay(2_500L)
        ticks++
        val latest = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
        _uiState.update { it.copy(snapshot = latest) }

        val cleanupMinutes = _uiState.value.preferences.autoCleanupMinutes
        if (_uiState.value.sessionActive && cleanupMinutes == 5 && ticks % 120 == 0) {
          telemetryRepo.sweepAppCaches()
        }
      }
    }
  }

  private fun startSessionTimerLoop() {
    viewModelScope.launch {
      while (isActive) {
        delay(1_000L)
        if (_uiState.value.sessionActive) {
          _uiState.update { it.copy(sessionElapsedSeconds = it.sessionElapsedSeconds + 1L) }
        }
      }
    }
  }

  fun onLiveFpsMeasured(fps: Int) {
    _uiState.update { state ->
      state.copy(
        liveFps = fps,
        snapshot = state.snapshot.copy(liveFps = fps),
      )
    }
  }

  fun refreshAll() {
    viewModelScope.launch {
      val snapshot = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      val rootInfo = rootManager.readRootHardwareInfo()
      val apps = telemetryRepo.loadInstalledApps()
      gameRepo.syncDetectedGames(apps)
      _uiState.update {
        it.copy(
          snapshot = snapshot,
          rootHardware = rootInfo,
          installedApps = apps,
          appsLoading = false,
          canDrawOverlays = Settings.canDrawOverlays(getApplication()),
          hasNotificationPermission = AlertNotificationHelper.hasNotificationPermission(getApplication()),
        )
      }
    }
  }

  fun refreshPermissionsAndTelemetry() {
    viewModelScope.launch {
      val snapshot = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      _uiState.update {
        it.copy(
          snapshot = snapshot,
          canDrawOverlays = Settings.canDrawOverlays(getApplication()),
          hasNotificationPermission = AlertNotificationHelper.hasNotificationPermission(getApplication()),
        )
      }
    }
  }

  fun runBoostNow() {
    if (_uiState.value.boostPhase is BoostPhase.Running) return
    viewModelScope.launch {
      val startedAt = System.currentTimeMillis()
      val logs = mutableListOf<String>()

      // Step 1: Detect device capabilities
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(1, "Detecting device capabilities…")) }
      val preSnap = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      val capSummary = "${preSnap.cpuInfo.socName} · ${preSnap.maxSupportedRefreshRateHz.toInt()}Hz · ${preSnap.gpuInfo.vulkanVersion}"
      logs.add("1. Capabilities: $capSummary")
      delay(240L)

      // Step 2: Check available RAM
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(2, "Analyzing available RAM & caches…")) }
      val ramBefore = preSnap.ramAvailableBytes
      logs.add("2. RAM before boost: ${formatBytes(ramBefore)} free (${preSnap.ramUsedPercent}% used)")
      delay(220L)

      // Step 3: Check root access
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(3, "Checking root access & kernel state…")) }
      val rootInfo = rootManager.readRootHardwareInfo()
      logs.add("3. Root status: ${rootInfo.rootStatusLabel}")
      delay(220L)

      // Step 4: Apply compatible optimization settings
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(4, "Sweeping shader/app cache & stopping background apps…")) }
      val prefs = _uiState.value.preferences
      val protectedPkgs = prefs.excludedPackages + _uiState.value.whitelistedPackages
      val cacheSwept = telemetryRepo.sweepAppCaches()
      val trimSummary = telemetryRepo.trimMemoryWithShizuku(
        excludedPackages = protectedPkgs,
        limitMode = prefs.backgroundLimitMode,
        customLimit = prefs.customBackgroundLimit,
        shizukuManager = shizukuManager,
      )
      val ramFreed = trimSummary.ramFreedBytes
      val trimmedCount = trimSummary.trimmedCount
      val stopEngine = if (trimSummary.shizukuForceStoppedCount > 0) {
        "Shizuku force-stopped ${trimSummary.shizukuForceStoppedCount} apps (${trimmedCount} total)"
      } else {
        "Trimmed $trimmedCount background apps (ActivityManager)"
      }
      logs.add("4. Swept ${formatBytes(cacheSwept)} cache · $stopEngine")

      var rootApplied = false
      if (rootInfo.isRooted) {
        val rootRes = rootManager.applySafeRootTweaks(
          profile = prefs.gamingProfile,
          requestedGovernor = null,
          currentBackup = prefs.rootBackup,
          graphicsApi = prefs.graphicsApiMode,
          vulkanSupported = preSnap.gpuInfo.vulkanSupported,
        )
        rootApplied = rootRes.success
        rootRes.backupState?.let { prefsRepo.saveRootBackup(it) }
        logs.add("   Root Turbo: ${rootRes.message}")
      }
      delay(220L)

      // Step 5: Activate selected gaming profile
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(5, "Activating ${prefs.gamingProfile.label} profile…")) }
      val targetFps = _uiState.value.effectiveTargetFps.coerceAtMost(preSnap.maxSupportedRefreshRateHz.toInt())
      logs.add("5. Profile: ${prefs.gamingProfile.label} · Target ${targetFps} FPS · ${prefs.graphicsProfile.label} · ${prefs.graphicsApiMode.shortLabel}")
      delay(200L)

      // Step 6: Start performance monitoring
      _uiState.update { it.copy(boostPhase = BoostPhase.Running(6, "Starting real-time performance monitoring…")) }
      if (prefs.fpsOverlayEnabled && Settings.canDrawOverlays(getApplication())) {
        FpsOverlayService.start(getApplication())
      }
      val postSnap = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      val measuredRamFreed = (postSnap.ramAvailableBytes - ramBefore).coerceAtLeast(ramFreed)
      prefsRepo.recordBoostMetrics(System.currentTimeMillis(), measuredRamFreed, cacheSwept)
      logs.add("6. Session monitor & telemetry active")
      delay(180L)

      // Step 7: Show detailed optimization report
      val report = BoostReport(
        timestampMillis = System.currentTimeMillis(),
        durationMillis = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L),
        deviceCapabilitySummary = capSummary,
        ramBeforeAvailableBytes = ramBefore,
        ramAfterAvailableBytes = postSnap.ramAvailableBytes,
        ramFreedBytes = measuredRamFreed,
        cacheSweptBytes = cacheSwept,
        trimmedProcessesCount = trimmedCount,
        isRooted = rootInfo.isRooted,
        rootTweaksApplied = rootApplied,
        activeProfile = prefs.gamingProfile,
        targetFps = targetFps,
        graphicsApiMode = prefs.graphicsApiMode,
        stepLogs = logs,
      )

      _uiState.update {
        it.copy(
          snapshot = postSnap,
          rootHardware = rootInfo,
          sessionActive = true,
          boostPhase = BoostPhase.Completed(report),
        )
      }
    }
  }

  fun dismissBoostReport() {
    _uiState.update { it.copy(boostPhase = BoostPhase.Idle) }
  }

  fun toggleSessionTimer() {
    _uiState.update { state ->
      if (state.sessionActive) {
        state.copy(sessionActive = false)
      } else {
        state.copy(sessionActive = true, sessionElapsedSeconds = 0L)
      }
    }
  }

  fun resetSessionTimer() {
    _uiState.update { it.copy(sessionActive = false, sessionElapsedSeconds = 0L) }
  }

  // FPS & Overlay
  fun selectTargetFps(fps: Int, isCustom: Boolean = false) {
    viewModelScope.launch {
      val current = _uiState.value.preferences
      if (isCustom) {
        prefsRepo.setFpsConfig(0, fps)
      } else {
        prefsRepo.setFpsConfig(fps, current.customFps)
      }
    }
  }

  fun setFpsOverlayEnabled(enabled: Boolean) {
    viewModelScope.launch {
      if (enabled && !Settings.canDrawOverlays(getApplication())) {
        _uiState.update {
          it.copy(snackbarMessage = "Grant 'Display over other apps' permission to launch the floating FPS HUD.")
        }
        telemetryRepo.launchSystemShortcut(SystemShortcut.OVERLAY_PERMISSION)
        return@launch
      }
      prefsRepo.setFpsOverlayEnabled(enabled)
      if (enabled) {
        FpsOverlayService.start(getApplication())
      } else {
        FpsOverlayService.stop(getApplication())
      }
    }
  }

  // Graphics & Render Scale
  fun selectGraphicsProfile(profile: GraphicsProfile) {
    viewModelScope.launch {
      prefsRepo.setGraphicsProfile(profile)
    }
  }

  fun selectGraphicsApi(mode: GraphicsApiMode) {
    viewModelScope.launch {
      val currentSnap = _uiState.value.snapshot
      if (mode == GraphicsApiMode.VULKAN && !currentSnap.isGraphicsApiSupported(GraphicsApiMode.VULKAN)) {
        _uiState.update {
          it.copy(snackbarMessage = "Vulkan is not supported by this device's GPU hardware.")
        }
        return@launch
      }

      prefsRepo.setGraphicsApiMode(mode)

      val rootInfo = _uiState.value.rootHardware
      if (rootInfo.isRooted) {
        val result = rootManager.applyGraphicsApiRoot(
          mode = mode,
          vulkanSupported = currentSnap.gpuInfo.vulkanSupported,
          currentBackup = _uiState.value.preferences.rootBackup,
        )
        result.backupState?.let { prefsRepo.saveRootBackup(it) }
        val refreshedSnap = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
        val refreshedRoot = rootManager.readRootHardwareInfo()
        _uiState.update {
          it.copy(
            snapshot = refreshedSnap,
            rootHardware = refreshedRoot,
            snackbarMessage = result.message,
          )
        }
      } else {
        _uiState.update {
          it.copy(
            snackbarMessage = "Graphics API set to ${mode.label}. Open Developer Options to adjust system Graphics Driver on non-root devices.",
          )
        }
      }
    }
  }

  fun selectRenderScale(scalePercent: Int, isCustom: Boolean = false) {
    viewModelScope.launch {
      val current = _uiState.value.preferences
      if (isCustom) {
        prefsRepo.setRenderScale(scalePercent, scalePercent)
      } else {
        prefsRepo.setRenderScale(scalePercent, current.customRenderScale)
      }
    }
  }

  fun sweepShaderAndAppCache() {
    viewModelScope.launch {
      val swept = telemetryRepo.sweepAppCaches()
      val updated = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      prefsRepo.recordBoostMetrics(System.currentTimeMillis(), 0L, swept)
      _uiState.update {
        it.copy(
          snapshot = updated,
          snackbarMessage = if (swept > 0L) {
            "Cleared ${formatBytes(swept)} of shader & app cache"
          } else {
            "Shader & app cache already clean (0 B)"
          },
        )
      }
    }
  }

  // RAM & Background Limiter + Shizuku Non-Root Force Stop
  fun requestShizukuPermission() {
    val status = shizukuManager.refreshStatus()
    when {
      status.isReady -> {
        shizukuManager.bindUserServiceIfReady()
        _uiState.update { it.copy(snackbarMessage = "Shizuku permission already granted") }
      }
      status.isBinderAlive -> {
        shizukuManager.requestShizukuPermission()
      }
      status.isInstalled -> {
        val opened = shizukuManager.openShizukuApp()
        _uiState.update {
          it.copy(
            snackbarMessage = if (opened) {
              "Start the Shizuku service first, then return here."
            } else {
              "Please open the Shizuku app and start its service."
            }
          )
        }
      }
      else -> {
        _uiState.update {
          it.copy(snackbarMessage = "Shizuku app not installed. Using standard ActivityManager fallback.")
        }
      }
    }
  }

  fun refreshShizukuStatus() {
    val updated = shizukuManager.refreshStatus()
    if (updated.isReady) {
      shizukuManager.bindUserServiceIfReady()
    }
    _uiState.update { it.copy(shizukuStatus = updated) }
  }

  fun trimMemoryNow() {
    viewModelScope.launch {
      val prefs = _uiState.value.preferences
      val protectedPkgs = prefs.excludedPackages + _uiState.value.whitelistedPackages
      val before = _uiState.value.snapshot.ramAvailableBytes
      val summary = telemetryRepo.trimMemoryWithShizuku(
        excludedPackages = protectedPkgs,
        limitMode = prefs.backgroundLimitMode,
        customLimit = prefs.customBackgroundLimit,
        shizukuManager = shizukuManager,
      )
      val updated = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      val delta = (updated.ramAvailableBytes - before).coerceAtLeast(summary.ramFreedBytes)
      prefsRepo.recordBoostMetrics(System.currentTimeMillis(), delta, 0L)
      val actionDesc = if (summary.shizukuForceStoppedCount > 0) {
        "${summary.shizukuForceStoppedCount} force-stopped via Shizuku"
      } else {
        "${summary.trimmedCount} background apps paused"
      }
      _uiState.update {
        it.copy(
          snapshot = updated,
          snackbarMessage = "Memory trimmed · ${formatBytes(delta)} reclaimed · $actionDesc",
        )
      }
    }
  }

  fun trimSingleApp(packageName: String, appName: String) {
    viewModelScope.launch {
      val res = shizukuManager.forceStopPackage(
        packageName = packageName,
        extraProtectedPackages = _uiState.value.preferences.excludedPackages,
      )
      val updated = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      val msg = when (res.method) {
        ForceStopMethod.SHIZUKU_USER_SERVICE, ForceStopMethod.SHIZUKU_BINDER ->
          "Force-stopped $appName via Shizuku"
        ForceStopMethod.ACTIVITY_MANAGER_FALLBACK ->
          "Trimmed $appName (ActivityManager fallback)"
        ForceStopMethod.SKIPPED_WHITELIST ->
          "$appName is protected in Whitelist"
        ForceStopMethod.FAILED ->
          "Unable to stop $appName"
      }
      _uiState.update {
        it.copy(
          snapshot = updated,
          snackbarMessage = msg,
        )
      }
    }
  }

  fun toggleExcludedPackage(packageName: String) {
    viewModelScope.launch {
      whitelistManager.togglePackage(packageName)
      if (packageName in _uiState.value.preferences.excludedPackages) {
        prefsRepo.toggleExcludedPackage(packageName)
      }
    }
  }

  fun resetWhitelistDefaults() {
    viewModelScope.launch {
      whitelistManager.resetToDefaults()
      _uiState.update {
        it.copy(snackbarMessage = "Whitelist reset (Discord, Messenger, WhatsApp protected)")
      }
    }
  }

  fun selectBackgroundLimit(mode: BackgroundLimitMode, customLimit: Int = _uiState.value.preferences.customBackgroundLimit) {
    viewModelScope.launch {
      prefsRepo.setBackgroundLimit(mode, customLimit)
    }
  }

  fun restoreNormalBackgroundSettings() {
    viewModelScope.launch {
      prefsRepo.setBackgroundLimit(BackgroundLimitMode.NO_LIMIT, 4)
      _uiState.update { it.copy(sessionActive = false, snackbarMessage = "Background limits restored to normal") }
    }
  }

  fun setAutoCleanupMinutes(minutes: Int) {
    viewModelScope.launch {
      prefsRepo.setAutoCleanupMinutes(minutes)
    }
  }

  // Gaming Profiles
  fun selectGamingProfile(profile: GamingProfile) {
    viewModelScope.launch {
      prefsRepo.setGamingProfile(profile)
      when (profile) {
        GamingProfile.EXTREME_PERFORMANCE -> {
          val maxHz = _uiState.value.snapshot.maxSupportedRefreshRateHz.toInt()
          prefsRepo.setFpsConfig(maxHz, maxHz)
          prefsRepo.setGraphicsProfile(GraphicsProfile.ULTRA_PERFORMANCE)
          prefsRepo.setBackgroundLimit(BackgroundLimitMode.AGGRESSIVE, 2)
        }
        GamingProfile.PERFORMANCE -> {
          val target = _uiState.value.snapshot.maxSupportedRefreshRateHz.toInt().coerceAtMost(120)
          prefsRepo.setFpsConfig(target, target)
          prefsRepo.setGraphicsProfile(GraphicsProfile.PERFORMANCE)
          prefsRepo.setBackgroundLimit(BackgroundLimitMode.STANDARD, 6)
        }
        GamingProfile.BALANCED -> {
          prefsRepo.setFpsConfig(60, 60)
          prefsRepo.setGraphicsProfile(GraphicsProfile.BALANCED)
          prefsRepo.setBackgroundLimit(BackgroundLimitMode.STANDARD, 6)
        }
        GamingProfile.BATTERY_SAVER -> {
          prefsRepo.setFpsConfig(30, 30)
          prefsRepo.setGraphicsProfile(GraphicsProfile.PERFORMANCE)
          prefsRepo.setBackgroundLimit(BackgroundLimitMode.AGGRESSIVE, 2)
        }
        GamingProfile.CUSTOM -> Unit
      }
    }
  }

  // Games Library (Room)
  fun addManualGame(app: InstalledAppEntry) {
    viewModelScope.launch {
      gameRepo.addOrUpdateGame(
        GameProfileEntity(
          packageName = app.packageName,
          appName = app.appName,
          isDetectedGame = app.isGameCategory,
          isManuallyAdded = true,
          preferredFps = _uiState.value.effectiveTargetFps,
          graphicsProfile = _uiState.value.preferences.graphicsProfile.name,
          graphicsApi = _uiState.value.preferences.graphicsApiMode.name,
          renderScalePercent = _uiState.value.preferences.renderScalePercent,
          backgroundLimitMode = _uiState.value.preferences.backgroundLimitMode.name,
        )
      )
      _uiState.update { it.copy(snackbarMessage = "Added ${app.appName} to Game Library") }
    }
  }

  fun saveGameProfile(profile: GameProfileEntity) {
    viewModelScope.launch {
      gameRepo.addOrUpdateGame(profile)
      _uiState.update { it.copy(snackbarMessage = "Saved profile for ${profile.appName}") }
    }
  }

  fun removeGameProfile(packageName: String) {
    viewModelScope.launch {
      gameRepo.removeGame(packageName)
    }
  }

  fun boostAndLaunchGame(profile: GameProfileEntity) {
    viewModelScope.launch {
      val bgMode = runCatching { BackgroundLimitMode.valueOf(profile.backgroundLimitMode) }
        .getOrDefault(BackgroundLimitMode.STANDARD)
      val apiMode = runCatching { GraphicsApiMode.valueOf(profile.graphicsApi) }
        .getOrDefault(_uiState.value.preferences.graphicsApiMode)

      val protectedPkgs = _uiState.value.preferences.excludedPackages +
        _uiState.value.whitelistedPackages +
        profile.packageName

      telemetryRepo.sweepAppCaches()
      telemetryRepo.trimMemoryWithShizuku(
        excludedPackages = protectedPkgs,
        limitMode = bgMode,
        customLimit = _uiState.value.preferences.customBackgroundLimit,
        shizukuManager = shizukuManager,
      )
      if (_uiState.value.rootHardware.isRooted && apiMode != GraphicsApiMode.AUTO) {
        val gfxRes = rootManager.applyGraphicsApiRoot(
          mode = apiMode,
          vulkanSupported = _uiState.value.snapshot.gpuInfo.vulkanSupported,
          currentBackup = _uiState.value.preferences.rootBackup,
        )
        gfxRes.backupState?.let { prefsRepo.saveRootBackup(it) }
      }
      gameRepo.markLaunched(profile.packageName, System.currentTimeMillis())
      _uiState.update { it.copy(sessionActive = true, sessionElapsedSeconds = 0L) }
      if (_uiState.value.preferences.fpsOverlayEnabled && Settings.canDrawOverlays(getApplication())) {
        FpsOverlayService.start(getApplication())
      }
      val launched = telemetryRepo.launchGamePackage(profile.packageName)
      if (!launched) {
        _uiState.update { it.copy(snackbarMessage = "Unable to launch ${profile.appName}") }
      }
    }
  }

  // Root Turbo
  fun refreshRootStatus() {
    viewModelScope.launch {
      _uiState.update { it.copy(rootBusy = true) }
      val info = rootManager.readRootHardwareInfo()
      _uiState.update { it.copy(rootHardware = info, rootBusy = false) }
    }
  }

  fun applyRootTweaks(selectedGovernor: String?) {
    viewModelScope.launch {
      _uiState.update { it.copy(rootBusy = true) }
      val prefs = _uiState.value.preferences
      val result = rootManager.applySafeRootTweaks(
        profile = prefs.gamingProfile,
        requestedGovernor = selectedGovernor,
        currentBackup = prefs.rootBackup,
        graphicsApi = prefs.graphicsApiMode,
        vulkanSupported = _uiState.value.snapshot.gpuInfo.vulkanSupported,
      )
      result.backupState?.let { prefsRepo.saveRootBackup(it) }
      val refreshed = rootManager.readRootHardwareInfo()
      val refreshedSnap = telemetryRepo.readSnapshot(liveFps = _uiState.value.liveFps)
      _uiState.update {
        it.copy(
          snapshot = refreshedSnap,
          rootHardware = refreshed,
          rootBusy = false,
          snackbarMessage = result.message,
        )
      }
    }
  }

  fun restoreRootDefaults() {
    viewModelScope.launch {
      _uiState.update { it.copy(rootBusy = true) }
      val result = rootManager.restoreOriginalSettings(_uiState.value.preferences.rootBackup)
      result.backupState?.let { prefsRepo.saveRootBackup(it) }
      val refreshed = rootManager.readRootHardwareInfo()
      _uiState.update {
        it.copy(
          rootHardware = refreshed,
          rootBusy = false,
          snackbarMessage = result.message,
        )
      }
    }
  }

  // Settings, Theme, Alerts & Restore
  fun setThemeConfig(amoledDark: Boolean, dynamicColor: Boolean) {
    viewModelScope.launch {
      prefsRepo.setThemeConfig(amoledDark, dynamicColor)
    }
  }

  fun updateLowBatteryAlert(enabled: Boolean, threshold: Int) {
    viewModelScope.launch {
      prefsRepo.setLowBatteryAlert(enabled, threshold)
    }
  }

  fun updateHighStorageAlert(enabled: Boolean, threshold: Int) {
    viewModelScope.launch {
      prefsRepo.setHighStorageAlert(enabled, threshold)
    }
  }

  fun sendTestAlert() {
    val snap = _uiState.value.snapshot
    val sent = AlertNotificationHelper.showTestAlert(
      context = getApplication(),
      batteryPercent = snap.batteryPercent,
      storageUsedPercent = snap.storageUsedPercent,
    )
    _uiState.update {
      it.copy(
        hasNotificationPermission = AlertNotificationHelper.hasNotificationPermission(getApplication()),
        snackbarMessage = if (sent) "Test alert delivered" else "Allow notifications permission first",
      )
    }
  }

  fun restoreAllDefaults() {
    viewModelScope.launch {
      FpsOverlayService.stop(getApplication())
      if (_uiState.value.rootHardware.isRooted && _uiState.value.preferences.rootBackup.hasBackup) {
        val res = rootManager.restoreOriginalSettings(_uiState.value.preferences.rootBackup)
        res.backupState?.let { prefsRepo.saveRootBackup(it) }
      }
      prefsRepo.restoreAllDefaults()
      val refreshedRoot = rootManager.readRootHardwareInfo()
      _uiState.update {
        it.copy(
          sessionActive = false,
          sessionElapsedSeconds = 0L,
          rootHardware = refreshedRoot,
          snackbarMessage = "All optimization settings restored to defaults",
        )
      }
    }
  }

  fun openSystemShortcut(shortcut: SystemShortcut) {
    val ok = telemetryRepo.launchSystemShortcut(shortcut)
    if (!ok) {
      _uiState.update { it.copy(snackbarMessage = "Settings screen unavailable on this device") }
    }
  }

  fun openAppDetails(packageName: String) {
    telemetryRepo.launchAppDetails(packageName)
  }

  fun clearSnackbar() {
    _uiState.update { it.copy(snackbarMessage = null) }
  }
}
