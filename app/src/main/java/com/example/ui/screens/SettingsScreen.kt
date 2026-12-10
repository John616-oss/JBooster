package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.model.SystemShortcut
import com.example.ui.OptimizerUiState
import com.example.ui.components.formatBytes

@Composable
fun SettingsScreen(
  state: OptimizerUiState,
  onSetTheme: (Boolean, Boolean) -> Unit,
  onUpdateLowBatteryAlert: (Boolean, Int) -> Unit,
  onUpdateHighStorageAlert: (Boolean, Int) -> Unit,
  onPermissionChanged: () -> Unit,
  onSendTestAlert: () -> Unit,
  onOpenShortcut: (SystemShortcut) -> Unit,
  onRestoreAllDefaults: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val prefs = state.preferences
  val snap = state.snapshot
  var confirmRestore by remember { mutableStateOf(false) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
    onResult = { onPermissionChanged() },
  )

  fun ensureNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !state.hasNotificationPermission) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.settings_title),
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text = stringResource(R.string.settings_subtitle),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
            Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Interface & Theme", style = MaterialTheme.typography.titleLarge)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("AMOLED Black Gaming Theme", style = MaterialTheme.typography.titleMedium)
              Text(
                "Pure black canvas with Neon Green & Electric Blue accents",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = prefs.amoledDark,
              onCheckedChange = { onSetTheme(it, prefs.dynamicColor) },
              modifier = Modifier.testTag("amoled_theme_switch"),
            )
          }

          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Material You Dynamic Color", style = MaterialTheme.typography.titleMedium)
                Text(
                  "Adapt accents to device wallpaper instead of Neon Green",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = prefs.dynamicColor,
                onCheckedChange = { onSetTheme(prefs.amoledDark, it) },
                modifier = Modifier.testTag("dynamic_color_switch"),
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
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Text("Smart Alerts & Permissions", style = MaterialTheme.typography.titleLarge)
          }

          SpecRow(
            "Floating Overlay Permission",
            if (state.canDrawOverlays) "Granted" else "Not Granted",
          )
          if (!state.canDrawOverlays) {
            OutlinedButton(
              onClick = { onOpenShortcut(SystemShortcut.OVERLAY_PERMISSION) },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Allow Display Over Other Apps")
            }
          }

          SpecRow(
            "Notifications Permission",
            if (state.hasNotificationPermission) "Granted" else "Disabled",
          )
          if (!state.hasNotificationPermission) {
            OutlinedButton(
              onClick = { ensureNotificationPermission() },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Allow Notifications")
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("Low-Battery Alert (${prefs.lowBatteryThreshold}%)", style = MaterialTheme.typography.titleMedium)
            Switch(
              checked = prefs.lowBatteryAlertEnabled,
              onCheckedChange = {
                if (it) ensureNotificationPermission()
                onUpdateLowBatteryAlert(it, prefs.lowBatteryThreshold)
              },
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 20, 30).forEach { threshold ->
              FilterChip(
                selected = prefs.lowBatteryThreshold == threshold,
                enabled = prefs.lowBatteryAlertEnabled,
                onClick = { onUpdateLowBatteryAlert(prefs.lowBatteryAlertEnabled, threshold) },
                label = { Text("$threshold%") },
              )
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("High-Storage Alert (${prefs.highStorageThreshold}%)", style = MaterialTheme.typography.titleMedium)
            Switch(
              checked = prefs.highStorageAlertEnabled,
              onCheckedChange = {
                if (it) ensureNotificationPermission()
                onUpdateHighStorageAlert(it, prefs.highStorageThreshold)
              },
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(80, 85, 90).forEach { threshold ->
              FilterChip(
                selected = prefs.highStorageThreshold == threshold,
                enabled = prefs.highStorageAlertEnabled,
                onClick = { onUpdateHighStorageAlert(prefs.highStorageAlertEnabled, threshold) },
                label = { Text("$threshold%") },
              )
            }
          }

          FilledTonalButton(
            onClick = {
              if (!state.hasNotificationPermission) ensureNotificationPermission() else onSendTestAlert()
            },
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("settings_test_alert_button"),
          ) {
            Text("Send Test Alert")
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
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text("Device Compatibility & Lifetime Totals", style = MaterialTheme.typography.titleLarge)
          }
          SpecRow("Total RAM Reclaimed", formatBytes(prefs.totalRamFreedBytes))
          SpecRow("Total Cache Swept", formatBytes(prefs.totalCacheSweptBytes))
          SpecRow("Max Display Refresh", "${snap.maxSupportedRefreshRateHz.toInt()} Hz")
          SpecRow("Vulkan Support", snap.gpuInfo.vulkanVersion)
          SpecRow("Shizuku Engine", state.shizukuStatus.statusLabel)
          SpecRow("Root Access", state.rootHardware.rootStatusLabel)
        }
      }
    }

    item {
      Button(
        onClick = { confirmRestore = true },
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("restore_all_defaults_button"),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.errorContainer,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
      ) {
        Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.restore_all_defaults))
      }
    }
  }

  if (confirmRestore) {
    AlertDialog(
      onDismissRequest = { confirmRestore = false },
      title = { Text("Restore All Defaults?") },
      text = {
        Text("This resets FPS, graphics profile, render scale, background limits, and restores backed-up root kernel settings if active.")
      },
      confirmButton = {
        Button(
          onClick = {
            confirmRestore = false
            onRestoreAllDefaults()
          }
        ) {
          Text("Restore")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmRestore = false }) {
          Text("Cancel")
        }
      },
    )
  }
}
