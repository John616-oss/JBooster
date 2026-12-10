package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BoostPhase
import com.example.model.GraphicsApiMode
import com.example.ui.OptimizerUiState
import com.example.ui.components.NeonPerformanceGauge
import com.example.ui.components.TelemetryTileCard
import com.example.ui.components.formatBytes
import com.example.ui.components.formatDurationSeconds
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusElectricActive
import com.example.ui.theme.StatusNeonOptimal
import com.example.ui.theme.StatusThermalCritical
import com.example.ui.theme.StatusThermalWarm

@Composable
fun DashboardScreen(
  state: OptimizerUiState,
  onBoostNow: () -> Unit,
  onDismissReport: () -> Unit,
  onToggleSession: () -> Unit,
  onRefresh: () -> Unit,
  onNavigateOptimize: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val snap = state.snapshot
  val isBusy = state.boostPhase is BoostPhase.Running

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWide = maxWidth >= 700.dp

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = stringResource(R.string.dashboard_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          IconButton(
            onClick = onRefresh,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("dashboard_refresh_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Refresh,
              contentDescription = "Refresh telemetry",
              tint = MaterialTheme.colorScheme.secondary,
            )
          }
        }
      }

      item {
        SessionTimerBar(
          sessionActive = state.sessionActive,
          elapsedSeconds = state.sessionElapsedSeconds,
          activeProfileLabel = state.preferences.gamingProfile.label,
          rootActive = state.rootHardware.isRooted,
          onToggleSession = onToggleSession,
        )
      }

      if (isWide) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top,
          ) {
            BoostHeroCard(
              state = state,
              isBusy = isBusy,
              onBoostNow = onBoostNow,
              onDismissReport = onDismissReport,
              onNavigateOptimize = onNavigateOptimize,
              modifier = Modifier.weight(1f),
            )
            LiveTelemetryGrid(
              state = state,
              modifier = Modifier.weight(1f),
            )
          }
        }
      } else {
        item {
          BoostHeroCard(
            state = state,
            isBusy = isBusy,
            onBoostNow = onBoostNow,
            onDismissReport = onDismissReport,
            onNavigateOptimize = onNavigateOptimize,
          )
        }
        item {
          LiveTelemetryGrid(state = state)
        }
      }
    }
  }
}

@Composable
private fun SessionTimerBar(
  sessionActive: Boolean,
  elapsedSeconds: Long,
  activeProfileLabel: String,
  rootActive: Boolean,
  onToggleSession: () -> Unit,
) {
  OutlinedCard(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.outlinedCardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    border = BorderStroke(
      1.dp,
      if (sessionActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
      else MaterialTheme.colorScheme.outline,
    ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Timer,
        contentDescription = stringResource(R.string.session_timer_label),
        tint = if (sessionActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "$activeProfileLabel · ${if (rootActive) "ROOT" else "NON-ROOT"}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.secondary,
        )
        Text(
          text = "${stringResource(R.string.session_timer_label)}: ${formatDurationSeconds(elapsedSeconds)}",
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      TextButton(
        onClick = onToggleSession,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("session_timer_toggle"),
      ) {
        Icon(
          imageVector = if (sessionActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
          text = if (sessionActive) {
            stringResource(R.string.stop_session)
          } else {
            stringResource(R.string.start_session)
          },
        )
      }
    }
  }
}

@Composable
private fun BoostHeroCard(
  state: OptimizerUiState,
  isBusy: Boolean,
  onBoostNow: () -> Unit,
  onDismissReport: () -> Unit,
  onNavigateOptimize: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val snap = state.snapshot
  val score = snap.performanceIndex
  val statusLabel = when {
    score >= 75 -> "GAMING READY"
    score >= 50 -> "BALANCED"
    else -> "TRIM ADVISED"
  }

  OutlinedCard(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.linearGradient(
            colors = listOf(
              MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
              MaterialTheme.colorScheme.surfaceContainerLow,
              MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
            )
          )
        )
        .padding(18.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
          ) {
            Text(
              text = "Last Boost: ${formatRelativeTime(state.preferences.lastBoostMillis)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
          ) {
            Text(
              text = "Target ${state.effectiveTargetFps} FPS",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }

        NeonPerformanceGauge(
          score = score,
          centerTitle = "BOOST INDEX",
          statusLabel = statusLabel,
          isBusy = isBusy,
        )

        if (state.boostPhase is BoostPhase.Running) {
          Text(
            text = "Step ${state.boostPhase.stepIndex}/7 · ${state.boostPhase.stepTitle}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        } else {
          Text(
            text = "${snap.cpuInfo.socName} · ${snap.gpuInfo.gpuRenderer}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Button(
          onClick = onBoostNow,
          enabled = !isBusy,
          modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("boost_now_button"),
          shape = MaterialTheme.shapes.medium,
          colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        ) {
          if (isBusy) {
            CircularProgressIndicator(
              modifier = Modifier.size(20.dp),
              strokeWidth = 2.5.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
              text = stringResource(R.string.boost_running),
              style = MaterialTheme.typography.labelLarge,
            )
          } else {
            Icon(
              imageVector = Icons.Filled.Bolt,
              contentDescription = null,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(R.string.boost_now_cta),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }

        val completed = state.boostPhase as? BoostPhase.Completed
        AnimatedVisibility(
          visible = completed != null,
          enter = fadeIn() + expandVertically(),
          exit = fadeOut() + shrinkVertically(),
        ) {
          completed?.report?.let { report ->
            Surface(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("boost_report_card"),
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, StatusNeonOptimal.copy(alpha = 0.5f)),
            ) {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.CheckCircle,
                      contentDescription = "Boost complete",
                      tint = StatusNeonOptimal,
                    )
                    Text(
                      text = "Optimization Report (${report.durationMillis}ms)",
                      style = MaterialTheme.typography.titleMedium,
                    )
                  }
                  IconButton(
                    onClick = onDismissReport,
                    modifier = Modifier.minimumInteractiveComponentSize(),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Close,
                      contentDescription = "Close report",
                    )
                  }
                }

                Text(
                  text = "RAM Reclaimed: ${formatBytes(report.ramFreedBytes)} · Cache Swept: ${formatBytes(report.cacheSweptBytes)}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                report.stepLogs.forEach { logLine ->
                  Text(
                    text = logLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                TextButton(
                  onClick = onNavigateOptimize,
                  modifier = Modifier.align(Alignment.End),
                ) {
                  Text("Fine-Tune in Optimize Center")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LiveTelemetryGrid(
  state: OptimizerUiState,
  modifier: Modifier = Modifier,
) {
  val snap = state.snapshot
  val fpsValue = if (snap.liveFps > 0) "${snap.liveFps} FPS" else "${snap.currentRefreshRateHz.toInt()} Hz"
  val ramColor = when {
    snap.ramUsedPercent >= 85 -> StatusThermalCritical
    snap.ramUsedPercent >= 70 -> StatusThermalWarm
    else -> StatusElectricActive
  }
  val batteryColor = when {
    snap.batteryPercent <= 20 && !snap.isCharging -> StatusThermalCritical
    snap.batteryTempCelsius >= 41f -> StatusThermalWarm
    else -> StatusNeonOptimal
  }
  val thermalColor = when {
    snap.batteryTempCelsius >= 42f -> StatusThermalCritical
    snap.batteryTempCelsius >= 38f -> StatusThermalWarm
    else -> StatusNeonOptimal
  }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryTileCard(
        title = "FPS & Refresh",
        primaryValue = fpsValue,
        subtitle = "Display ${snap.currentRefreshRateHz.toInt()}Hz · Max ${snap.maxSupportedRefreshRateHz.toInt()}Hz",
        progress = (snap.liveFps.toFloat() / snap.maxSupportedRefreshRateHz.coerceAtLeast(60f))
          .takeIf { snap.liveFps > 0 },
        icon = Icons.Filled.Speed,
        accentColor = StatusNeonOptimal,
        modifier = Modifier.weight(1f),
      )
      TelemetryTileCard(
        title = "Memory (RAM)",
        primaryValue = "${snap.ramUsedPercent}%",
        subtitle = "${formatBytes(snap.ramAvailableBytes)} free · ${
          snap.ramCachedBytes?.let { "${formatBytes(it)} cached" } ?: formatBytes(snap.ramTotalBytes)
        }",
        progress = snap.ramUsedFraction,
        icon = Icons.Filled.Memory,
        accentColor = ramColor,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryTileCard(
        title = "CPU & Governor",
        primaryValue = snap.cpuInfo.cpuUsagePercent?.let { "$it%" }
          ?: snap.cpuInfo.currentFreqMhz?.let { "$it MHz" }
          ?: "${snap.cpuInfo.coreCount} Cores",
        subtitle = buildString {
          append(snap.cpuInfo.currentGovernor ?: "OS Managed")
          snap.cpuInfo.cpuTempCelsius?.let { append(" · ${"%.1f".format(it)}°C") }
            ?: append(" · ${snap.cpuInfo.thermalStatusLabel}")
        },
        progress = snap.cpuInfo.cpuUsagePercent?.let { it / 100f },
        icon = Icons.Filled.DeveloperBoard,
        accentColor = thermalColor,
        modifier = Modifier.weight(1f),
      )
      val selectedApi = state.preferences.graphicsApiMode
      val gpuPrimary = when (selectedApi) {
        GraphicsApiMode.VULKAN -> if (snap.gpuInfo.vulkanSupported) snap.gpuInfo.vulkanVersion else snap.gpuInfo.glEsVersion
        GraphicsApiMode.OPENGL_ES -> snap.gpuInfo.glEsVersion
        GraphicsApiMode.AUTO -> if (snap.gpuInfo.vulkanSupported) snap.gpuInfo.vulkanVersion else snap.gpuInfo.glEsVersion
      }
      TelemetryTileCard(
        title = "GPU Pipeline",
        primaryValue = gpuPrimary,
        subtitle = "${snap.gpuInfo.gpuRenderer} · ${selectedApi.shortLabel}",
        progress = null,
        icon = Icons.Filled.Thermostat,
        accentColor = StatusElectricActive,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TelemetryTileCard(
        title = "Battery & Temp",
        primaryValue = "${snap.batteryPercent}%",
        subtitle = "${"%.1f".format(snap.batteryTempCelsius)}°C · ${snap.chargingSource}",
        progress = snap.batteryFraction,
        icon = if (snap.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
        accentColor = batteryColor,
        modifier = Modifier.weight(1f),
      )
      TelemetryTileCard(
        title = "Storage & Cache",
        primaryValue = "${snap.storageUsedPercent}%",
        subtitle = "${formatBytes(snap.storageAvailableBytes)} free · ${formatBytes(snap.appCacheBytes)} cache",
        progress = snap.storageUsedFraction,
        icon = Icons.Filled.Storage,
        accentColor = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.weight(1f),
      )
    }
  }
}
