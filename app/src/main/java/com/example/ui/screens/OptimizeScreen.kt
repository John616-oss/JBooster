package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BackgroundLimitMode
import com.example.model.GamingProfile
import com.example.model.GraphicsApiMode
import com.example.model.GraphicsProfile
import com.example.model.SystemShortcut
import com.example.ui.OptimizerUiState
import com.example.ui.components.formatBytes
import com.example.ui.theme.CyberAmber
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusNeonOptimal
import com.example.ui.theme.StatusThermalWarm
import kotlin.math.roundToInt

private enum class OptimizeSubTab(val label: String) {
  FPS_SCALE("FPS & Scale"),
  GRAPHICS("Graphics"),
  RAM_LIMIT("RAM & Limit"),
  TWEAKS("Tweaks"),
}

@Composable
fun OptimizeScreen(
  state: OptimizerUiState,
  onSelectTargetFps: (Int, Boolean) -> Unit,
  onToggleOverlay: (Boolean) -> Unit,
  onSelectGraphicsProfile: (GraphicsProfile) -> Unit,
  onSelectGraphicsApi: (GraphicsApiMode) -> Unit,
  onSelectRenderScale: (Int, Boolean) -> Unit,
  onSweepShaderCache: () -> Unit,
  onTrimMemoryNow: () -> Unit,
  onSelectBackgroundLimit: (BackgroundLimitMode, Int) -> Unit,
  onToggleExcludedPackage: (String) -> Unit,
  onTrimSingleApp: (String, String) -> Unit,
  onRestoreNormalBg: () -> Unit,
  onSetAutoCleanup: (Int) -> Unit,
  onSelectGamingProfile: (GamingProfile) -> Unit,
  onOpenShortcut: (SystemShortcut) -> Unit,
  onRequestShizukuPermission: () -> Unit,
  onRefreshShizuku: () -> Unit,
  onResetWhitelistDefaults: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var activeTab by remember { mutableIntStateOf(0) }

  Column(modifier = modifier.fillMaxSize()) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = stringResource(R.string.optimize_title),
        style = MaterialTheme.typography.headlineMedium,
      )
      Text(
        text = stringResource(R.string.optimize_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    ScrollableTabRow(
      selectedTabIndex = activeTab,
      edgePadding = 16.dp,
    ) {
      OptimizeSubTab.entries.forEachIndexed { index, tab ->
        Tab(
          selected = activeTab == index,
          onClick = { activeTab = index },
          text = { Text(tab.label) },
          modifier = Modifier.testTag("optimize_subtab_${tab.name.lowercase()}"),
        )
      }
    }

    when (OptimizeSubTab.entries[activeTab]) {
      OptimizeSubTab.FPS_SCALE -> FpsAndScaleTab(
        state = state,
        onSelectTargetFps = onSelectTargetFps,
        onToggleOverlay = onToggleOverlay,
        onSelectRenderScale = onSelectRenderScale,
        onOpenOverlaySettings = { onOpenShortcut(SystemShortcut.OVERLAY_PERMISSION) },
      )
      OptimizeSubTab.GRAPHICS -> GraphicsPipelineTab(
        state = state,
        onSelectGraphicsProfile = onSelectGraphicsProfile,
        onSelectGraphicsApi = onSelectGraphicsApi,
        onSweepShaderCache = onSweepShaderCache,
        onOpenDeveloperOptions = { onOpenShortcut(SystemShortcut.DEVELOPER_OPTIONS) },
      )
      OptimizeSubTab.RAM_LIMIT -> RamAndBackgroundTab(
        state = state,
        onTrimMemoryNow = onTrimMemoryNow,
        onSelectBackgroundLimit = onSelectBackgroundLimit,
        onToggleExcludedPackage = onToggleExcludedPackage,
        onTrimSingleApp = onTrimSingleApp,
        onRestoreNormalBg = onRestoreNormalBg,
        onSetAutoCleanup = onSetAutoCleanup,
        onRequestShizukuPermission = onRequestShizukuPermission,
        onRefreshShizuku = onRefreshShizuku,
        onResetWhitelistDefaults = onResetWhitelistDefaults,
      )
      OptimizeSubTab.TWEAKS -> TweaksCenterTab(
        state = state,
        onSelectGamingProfile = onSelectGamingProfile,
        onOpenShortcut = onOpenShortcut,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FpsAndScaleTab(
  state: OptimizerUiState,
  onSelectTargetFps: (Int, Boolean) -> Unit,
  onToggleOverlay: (Boolean) -> Unit,
  onSelectRenderScale: (Int, Boolean) -> Unit,
  onOpenOverlaySettings: () -> Unit,
) {
  val snap = state.snapshot
  val prefs = state.preferences
  val presets = listOf(30, 45, 60, 90, 120, 144)
  val maxHz = snap.maxSupportedRefreshRateHz.roundToInt()

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("FPS Control", style = MaterialTheme.typography.titleLarge)
            }
            Text(
              text = if (snap.liveFps > 0) "${snap.liveFps} FPS · ${snap.currentRefreshRateHz.toInt()}Hz"
              else "${snap.currentRefreshRateHz.toInt()} Hz",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.secondary,
            )
          }

          Text(
            text = "Device-supported refresh rates: ${snap.supportedRefreshRates.joinToString(", ") { "${it}Hz" }}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            presets.forEach { fps ->
              val supported = snap.isFpsSupported(fps)
              FilterChip(
                selected = prefs.selectedFps == fps,
                enabled = supported,
                onClick = { onSelectTargetFps(fps, false) },
                label = {
                  Text(if (supported) "$fps FPS" else "$fps (Unsupported)")
                },
                modifier = Modifier.testTag("fps_chip_$fps"),
              )
            }
            FilterChip(
              selected = prefs.selectedFps == 0,
              onClick = { onSelectTargetFps(prefs.customFps, true) },
              label = { Text("Custom (${prefs.customFps})") },
              modifier = Modifier.testTag("fps_chip_custom"),
            )
          }

          if (prefs.selectedFps == 0) {
            Text(
              text = "Custom FPS Target: ${prefs.customFps} FPS (Device Max ${maxHz}Hz)",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = prefs.customFps.coerceAtMost(maxHz).toFloat(),
              onValueChange = { onSelectTargetFps(it.roundToInt(), true) },
              valueRange = 24f..maxHz.coerceAtLeast(30).toFloat(),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Floating FPS Overlay HUD", style = MaterialTheme.typography.titleMedium)
              Text(
                text = if (state.canDrawOverlays) "Overlay permission granted"
                else "Requires Display Over Other Apps permission",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = prefs.fpsOverlayEnabled && state.canDrawOverlays,
              onCheckedChange = onToggleOverlay,
              modifier = Modifier.testTag("fps_overlay_switch"),
            )
          }
          if (!state.canDrawOverlays) {
            TextButton(onClick = onOpenOverlaySettings) {
              Text("Grant Overlay Permission")
            }
          }
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Render Scale Control", style = MaterialTheme.typography.titleLarge)
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            listOf(50, 60, 70, 80, 90, 100).forEach { scale ->
              FilterChip(
                selected = prefs.renderScalePercent == scale,
                onClick = { onSelectRenderScale(scale, false) },
                label = { Text("$scale%") },
                modifier = Modifier.testTag("render_scale_$scale"),
              )
            }
          }

          Text(
            text = "Custom Render Scale: ${prefs.renderScalePercent}%",
            style = MaterialTheme.typography.labelMedium,
          )
          Slider(
            value = prefs.renderScalePercent.toFloat(),
            onValueChange = { onSelectRenderScale(it.roundToInt(), true) },
            valueRange = 50f..100f,
          )

          Surface(
            shape = MaterialTheme.shapes.small,
            color = CyberAmber.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, CyberAmber.copy(alpha = 0.5f)),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.WarningAmber, contentDescription = "Compatibility notice", tint = CyberAmber)
              Text(
                text = stringResource(R.string.render_scale_warning),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GraphicsPipelineTab(
  state: OptimizerUiState,
  onSelectGraphicsProfile: (GraphicsProfile) -> Unit,
  onSelectGraphicsApi: (GraphicsApiMode) -> Unit,
  onSweepShaderCache: () -> Unit,
  onOpenDeveloperOptions: () -> Unit,
) {
  val gpu = state.snapshot.gpuInfo
  val selected = state.preferences.graphicsProfile
  val selectedApi = state.preferences.graphicsApiMode
  val isRooted = state.rootHardware.isRooted

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
              Text("Graphics API (OpenGL ES ↔ Vulkan)", style = MaterialTheme.typography.titleLarge)
            }
            val badgeColor = if (gpu.vulkanSupported) StatusNeonOptimal else StatusThermalWarm
            Surface(
              shape = MaterialTheme.shapes.small,
              color = badgeColor.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f)),
            ) {
              Text(
                text = if (gpu.vulkanSupported) "Vulkan Ready" else "No Vulkan",
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            GraphicsApiMode.entries.forEach { api ->
              val supported = state.snapshot.isGraphicsApiSupported(api)
              val chipLabel = when {
                api == GraphicsApiMode.VULKAN && !supported -> "Vulkan (Unsupported)"
                api == GraphicsApiMode.VULKAN -> "Vulkan (${gpu.vulkanVersion.removePrefix("Vulkan ").trim()})"
                else -> api.label
              }
              FilterChip(
                selected = selectedApi == api,
                enabled = supported,
                onClick = { onSelectGraphicsApi(api) },
                label = { Text(chipLabel) },
                modifier = Modifier.testTag("gfx_api_${api.name.lowercase()}"),
              )
            }
          }

          Text(
            text = selectedApi.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          SpecRow("Selected Pipeline", selectedApi.label)
          SpecRow("Active HWUI Backend", gpu.activeRendererLabel)

          if (gpu.vulkanSupported) {
            val nextMode = if (selectedApi == GraphicsApiMode.VULKAN) {
              GraphicsApiMode.OPENGL_ES
            } else {
              GraphicsApiMode.VULKAN
            }
            FilledTonalButton(
              onClick = { onSelectGraphicsApi(nextMode) },
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("quick_switch_gfx_api_button"),
            ) {
              Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                if (nextMode == GraphicsApiMode.VULKAN) {
                  "Switch OpenGL ES → Vulkan"
                } else {
                  "Switch Vulkan → OpenGL ES"
                }
              )
            }
          }

          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = if (isRooted) {
                  "Root Mode Active: Switching between OpenGL ES (skiagl) and Vulkan (skiavk) updates Android's HWUI backend immediately for newly launched apps."
                } else {
                  "Non-Root Compatibility: Android restricts system-wide driver overrides without root. Your choice is saved per profile; you can also configure per-app Graphics Driver / ANGLE inside Developer Options."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (!isRooted) {
                OutlinedButton(
                  onClick = onOpenDeveloperOptions,
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("open_dev_graphics_driver_button"),
                ) {
                  Text("Open Developer Options (Graphics Driver)")
                }
              }
            }
          }
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Graphics Profile Selector", style = MaterialTheme.typography.titleLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            GraphicsProfile.entries.forEach { profile ->
              FilterChip(
                selected = selected == profile,
                onClick = { onSelectGraphicsProfile(profile) },
                label = { Text(profile.label) },
                modifier = Modifier.testTag("gfx_profile_${profile.name.lowercase()}"),
              )
            }
          }
          Text(
            text = selected.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Graphics Pipeline & Driver Info", style = MaterialTheme.typography.titleLarge)
          SpecRow("GPU Renderer", gpu.gpuRenderer)
          SpecRow("GPU Vendor", gpu.gpuVendor)
          SpecRow("OpenGL ES", gpu.glEsVersion)
          SpecRow("Vulkan Support", gpu.vulkanVersion)
          SpecRow("Active HWUI Backend", gpu.activeRendererLabel)
          SpecRow("Hardware Acceleration", if (gpu.hardwareAccelerated) "Active" else "Software")
          SpecRow("Driver String", gpu.glVersionString.ifBlank { "Standard System Driver" })
          SpecRow("Shader & Code Cache", formatBytes(gpu.shaderCacheBytes))

          Spacer(modifier = Modifier.height(4.dp))
          Button(
            onClick = onSweepShaderCache,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("sweep_shader_cache_button"),
          ) {
            Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Clear Shader & App Cache")
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RamAndBackgroundTab(
  state: OptimizerUiState,
  onTrimMemoryNow: () -> Unit,
  onSelectBackgroundLimit: (BackgroundLimitMode, Int) -> Unit,
  onToggleExcludedPackage: (String) -> Unit,
  onTrimSingleApp: (String, String) -> Unit,
  onRestoreNormalBg: () -> Unit,
  onSetAutoCleanup: (Int) -> Unit,
  onRequestShizukuPermission: () -> Unit,
  onRefreshShizuku: () -> Unit,
  onResetWhitelistDefaults: () -> Unit,
) {
  val snap = state.snapshot
  val prefs = state.preferences
  val shizuku = state.shizukuStatus
  val protectedSet = state.whitelistedPackages + prefs.excludedPackages
  val userApps = state.installedApps.filter { !it.isSystemApp }.take(30)

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      val badgeColor = if (shizuku.isReady) StatusNeonOptimal else StatusThermalWarm
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.55f)),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Filled.Shield, contentDescription = null, tint = badgeColor)
              Text("Shizuku Force-Stop Engine", style = MaterialTheme.typography.titleLarge)
            }
            IconButton(
              onClick = onRefreshShizuku,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("refresh_shizuku_button"),
            ) {
              Icon(Icons.Filled.Refresh, contentDescription = "Refresh Shizuku status")
            }
          }

          SpecRow("Service Status", shizuku.statusLabel)
          SpecRow(
            "Stop Mode",
            if (shizuku.isReady) "am force-stop (Non-Root)" else "ActivityManager Fallback",
          )
          Text(
            text = if (shizuku.isReady) {
              "Shizuku permission granted. Background apps not in your whitelist can be cleanly force-stopped without Root."
            } else {
              "When Shizuku is running and authorized, Ultra Game Booster upgrades from background process trimming to real non-root force-stop."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          if (!shizuku.isReady) {
            FilledTonalButton(
              onClick = onRequestShizukuPermission,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("request_shizuku_button"),
            ) {
              Text(
                when {
                  shizuku.isBinderAlive -> "Grant Shizuku Permission"
                  shizuku.isInstalled -> "Open Shizuku to Start Service"
                  else -> "Check Shizuku (Fallback Active)"
                }
              )
            }
          }
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text("Memory Trim & RAM", style = MaterialTheme.typography.titleLarge)
            }
            Text(
              text = "${snap.ramUsedPercent}% Used",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          LinearProgressIndicator(
            progress = { snap.ramUsedFraction },
            modifier = Modifier
              .fillMaxWidth()
              .height(8.dp),
            strokeCap = StrokeCap.Round,
          )

          SpecRow("Available RAM", formatBytes(snap.ramAvailableBytes))
          SpecRow("Used / Total", "${formatBytes(snap.ramUsedBytes)} / ${formatBytes(snap.ramTotalBytes)}")
          SpecRow("Cached Memory", snap.ramCachedBytes?.let { formatBytes(it) } ?: "Kernel Managed")
          SpecRow("Status", if (snap.isLowMemory) "Low Memory Pressure" else "Healthy Headroom")

          Button(
            onClick = onTrimMemoryNow,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("trim_memory_button"),
          ) {
            Text(if (shizuku.isReady) "Force-Stop & Trim Now" else "Memory Trim Now")
          }

          Text("Automatic Cleanup Interval", style = MaterialTheme.typography.labelMedium)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0 to "Off", 5 to "5m", 15 to "15m", 30 to "30m").forEach { (mins, label) ->
              FilterChip(
                selected = prefs.autoCleanupMinutes == mins,
                onClick = { onSetAutoCleanup(mins) },
                label = { Text(label) },
              )
            }
          }
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Background Process Limiter", style = MaterialTheme.typography.titleLarge)
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            BackgroundLimitMode.entries.forEach { mode ->
              FilterChip(
                selected = prefs.backgroundLimitMode == mode,
                onClick = { onSelectBackgroundLimit(mode, prefs.customBackgroundLimit) },
                label = { Text(mode.label) },
                modifier = Modifier.testTag("bg_limit_${mode.name.lowercase()}"),
              )
            }
          }

          if (prefs.backgroundLimitMode == BackgroundLimitMode.CUSTOM) {
            Text(
              text = "Keep max ${prefs.customBackgroundLimit} background user apps",
              style = MaterialTheme.typography.labelMedium,
            )
            Slider(
              value = prefs.customBackgroundLimit.toFloat(),
              onValueChange = { onSelectBackgroundLimit(BackgroundLimitMode.CUSTOM, it.roundToInt()) },
              valueRange = 1f..12f,
              steps = 10,
            )
          }

          OutlinedButton(
            onClick = onRestoreNormalBg,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("restore_bg_normal_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Restore Normal Background Settings")
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "App Whitelist (Checked = Protected)",
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onResetWhitelistDefaults) {
          Text("Reset Defaults")
        }
      }
    }

    items(userApps, key = { it.packageName }) { app ->
      val isProtected = app.packageName in protectedSet
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Checkbox(
            checked = isProtected,
            onCheckedChange = { onToggleExcludedPackage(app.packageName) },
            modifier = Modifier.minimumInteractiveComponentSize(),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(app.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
              text = when {
                isProtected -> "Whitelisted · ${app.packageName}"
                app.isRunningBackground -> "Running · ${app.packageName}"
                else -> app.packageName
              },
              style = MaterialTheme.typography.labelSmall,
              color = when {
                isProtected -> StatusNeonOptimal
                app.isRunningBackground -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
              },
              maxLines = 1,
            )
          }
          FilledTonalButton(
            onClick = { onTrimSingleApp(app.packageName, app.appName) },
            enabled = !isProtected,
            modifier = Modifier.height(40.dp),
          ) {
            Text(
              when {
                isProtected -> "Safe"
                shizuku.isReady -> "Force Stop"
                else -> "Trim"
              }
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TweaksCenterTab(
  state: OptimizerUiState,
  onSelectGamingProfile: (GamingProfile) -> Unit,
  onOpenShortcut: (SystemShortcut) -> Unit,
) {
  val snap = state.snapshot
  val prefs = state.preferences

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(18.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Gaming Profiles", style = MaterialTheme.typography.titleLarge)
          }
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            GamingProfile.entries.forEach { profile ->
              FilterChip(
                selected = prefs.gamingProfile == profile,
                onClick = { onSelectGamingProfile(profile) },
                label = { Text(profile.label) },
                modifier = Modifier.testTag("gaming_profile_${profile.name.lowercase()}"),
              )
            }
          }
          Text(
            text = prefs.gamingProfile.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.DeveloperBoard, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("CPU & GPU Tweaks Telemetry", style = MaterialTheme.typography.titleLarge)
          }
          SpecRow("SoC / Hardware", "${snap.cpuInfo.socName} (${snap.cpuInfo.coreCount} cores)")
          SpecRow("CPU Governor", snap.cpuInfo.currentGovernor ?: "OS Managed (Root for write)")
          SpecRow(
            "CPU Frequency",
            snap.cpuInfo.currentFreqMhz?.let { "$it MHz (Max ${snap.cpuInfo.maxFreqMhz ?: it} MHz)" }
              ?: "Kernel Restricted",
          )
          SpecRow("CPU Load", snap.cpuInfo.cpuUsagePercent?.let { "$it%" } ?: "OS Restricted (Android 8+)")
          SpecRow("Thermal Status", snap.cpuInfo.thermalStatusLabel)
          SpecRow("GPU Driver", snap.gpuInfo.gpuRenderer)
        }
      }
    }

    item {
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NetworkCheck, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("System, Network & Power", style = MaterialTheme.typography.titleLarge)
          }
          SpecRow("Android Game Mode", snap.systemGameModeLabel)
          SpecRow(
            "Network Link",
            "${snap.networkInfo.transportLabel} · ↓${snap.networkInfo.downstreamKbps / 1000} Mbps",
          )
          SpecRow(
            "Animation Scales",
            "Win ${snap.animationScales.windowScale ?: 1f}x · Trans ${snap.animationScales.transitionScale ?: 1f}x · Anim ${snap.animationScales.animatorScale ?: 1f}x",
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = { onOpenShortcut(SystemShortcut.DEVELOPER_OPTIONS) },
              modifier = Modifier.weight(1f),
            ) {
              Text("Anim / Dev")
            }
            OutlinedButton(
              onClick = { onOpenShortcut(SystemShortcut.DISPLAY_SETTINGS) },
              modifier = Modifier.weight(1f),
            ) {
              Text("Display / Touch")
            }
            OutlinedButton(
              onClick = { onOpenShortcut(SystemShortcut.BATTERY_SAVER) },
              modifier = Modifier.weight(1f),
            ) {
              Text("Power")
            }
          }
        }
      }
    }
  }
}

@Composable
internal fun SpecRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.42f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.58f),
    )
  }
}
