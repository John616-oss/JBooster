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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.OptimizerUiState
import com.example.ui.theme.StatusNeonOptimal
import com.example.ui.theme.StatusThermalWarm

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RootTurboScreen(
  state: OptimizerUiState,
  onRefreshRoot: () -> Unit,
  onApplyRootTweaks: (String?) -> Unit,
  onRestoreRootDefaults: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val root = state.rootHardware
  val backup = state.preferences.rootBackup
  var selectedGovernor by remember(root.cpuGovernor) { mutableStateOf(root.cpuGovernor) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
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
            text = stringResource(R.string.root_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = stringResource(R.string.root_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRefreshRoot,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("refresh_root_button"),
        ) {
          Icon(Icons.Filled.Refresh, contentDescription = "Re-check root status")
        }
      }
    }

    item {
      val badgeColor = if (root.isRooted) StatusNeonOptimal else StatusThermalWarm
      OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.outlinedCardColors(
          containerColor = badgeColor.copy(alpha = 0.08f),
        ),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f)),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = if (root.isRooted) Icons.Filled.AdminPanelSettings else Icons.Filled.Lock,
            contentDescription = null,
            tint = badgeColor,
            modifier = Modifier.size(30.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = root.rootStatusLabel,
              style = MaterialTheme.typography.titleMedium,
              color = badgeColor,
            )
            Text(
              text = if (root.isRooted) {
                "Root shell verified via su (uid=0). Original system values are backed up before applying any tweak."
              } else {
                "Root-only kernel controls are disabled. Standard Non-Root optimizations remain fully active in Optimize & Dashboard."
              },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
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
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Hardware & Kernel Telemetry", style = MaterialTheme.typography.titleLarge)
          SpecRow("su Binary", root.suBinaryPath ?: "Not Found")
          SpecRow("CPU Governor", root.cpuGovernor ?: "Restricted / Unavailable")
          SpecRow("CPU Frequency", root.cpuFreqMhz?.let { "$it MHz" } ?: "Unavailable")
          SpecRow("GPU Frequency", root.gpuFreqMhz?.let { "$it MHz" } ?: "Vendor Restricted")
          SpecRow("HWUI Renderer", root.hwuiRenderer ?: state.snapshot.gpuInfo.activeRendererLabel)
          SpecRow("I/O Scheduler", root.ioScheduler ?: "Unavailable")
          SpecRow("VM Swappiness", root.swappiness?.toString() ?: "Unavailable")
          SpecRow("Thermal Probe", root.thermalSummary)
          SpecRow(
            "Original Backup",
            if (backup.hasBackup) "Saved (${backup.originalGovernor.ifBlank { "default" }})" else "Not yet created",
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
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Safe Kernel Tuning", style = MaterialTheme.typography.titleLarge)

          if (root.availableGovernors.isNotEmpty()) {
            Text("Available CPU Governors", style = MaterialTheme.typography.labelMedium)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              root.availableGovernors.forEach { gov ->
                FilterChip(
                  selected = selectedGovernor == gov,
                  enabled = root.isRooted && !state.rootBusy,
                  onClick = { selectedGovernor = gov },
                  label = { Text(gov) },
                )
              }
            }
          } else {
            Text(
              text = "CPU governor list is readable only when exposed by the kernel or granted root access.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Button(
            onClick = { onApplyRootTweaks(selectedGovernor) },
            enabled = root.isRooted && !state.rootBusy,
            modifier = Modifier
              .fillMaxWidth()
              .height(50.dp)
              .testTag("apply_root_tweaks_button"),
          ) {
            if (state.rootBusy) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(8.dp))
            } else {
              Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(R.string.apply_root_tweaks))
          }

          OutlinedButton(
            onClick = onRestoreRootDefaults,
            enabled = root.isRooted && backup.hasBackup && !state.rootBusy,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("restore_root_defaults_button"),
          ) {
            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.restore_root_defaults))
          }

          Surface(
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
              Text(
                text = "Safety Policy: Ultra Game Booster never disables thermal throttling limits, never applies unsafe voltage/overclock tables, and always saves original sysfs values first.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
