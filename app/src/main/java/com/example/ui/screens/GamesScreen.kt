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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.GameProfileEntity
import com.example.model.BackgroundLimitMode
import com.example.model.GraphicsApiMode
import com.example.model.GraphicsProfile
import com.example.model.InstalledAppEntry
import com.example.ui.OptimizerUiState
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.JetBrainsMono
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GamesScreen(
  state: OptimizerUiState,
  onAddManualGame: (InstalledAppEntry) -> Unit,
  onSaveProfile: (GameProfileEntity) -> Unit,
  onRemoveProfile: (String) -> Unit,
  onBoostAndLaunch: (GameProfileEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  var showAddSheet by remember { mutableStateOf(false) }
  var editingProfile by remember { mutableStateOf<GameProfileEntity?>(null) }
  var appSearch by remember { mutableStateOf("") }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.games_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = stringResource(R.string.games_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        OutlinedButton(
          onClick = { showAddSheet = true },
          modifier = Modifier
            .height(48.dp)
            .testTag("add_game_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Add,
            contentDescription = stringResource(R.string.add_game_manually),
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Add")
        }
      }
    }

    if (state.gameProfiles.isEmpty()) {
      item {
        OutlinedCard(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
          ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.SportsEsports,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(40.dp),
            )
            Text(
              text = "No Games Detected Automatically",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = "Tap 'Add' to add any installed game or app and configure its dedicated FPS, graphics profile, and render scale.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
              onClick = { showAddSheet = true },
              modifier = Modifier.height(48.dp),
            ) {
              Text(stringResource(R.string.add_game_manually))
            }
          }
        }
      }
    } else {
      items(state.gameProfiles, key = { it.packageName }) { game ->
        GameProfileCard(
          profile = game,
          onConfigure = { editingProfile = game },
          onBoostAndLaunch = { onBoostAndLaunch(game) },
        )
      }
    }
  }

  if (showAddSheet) {
    val existingPackages = state.gameProfiles.map { it.packageName }.toSet()
    val candidates = state.installedApps.filter { app ->
      app.packageName !in existingPackages &&
        (appSearch.isBlank() ||
          app.appName.contains(appSearch, ignoreCase = true) ||
          app.packageName.contains(appSearch, ignoreCase = true))
    }

    ModalBottomSheet(onDismissRequest = { showAddSheet = false }) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.add_game_manually),
          style = MaterialTheme.typography.titleLarge,
        )
        OutlinedTextField(
          value = appSearch,
          onValueChange = { appSearch = it },
          placeholder = { Text("Search installed apps…") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .height(340.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(candidates, key = { it.packageName }) { app ->
            OutlinedCard(
              onClick = {
                onAddManualGame(app)
                showAddSheet = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(app.appName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                  Text(
                    app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = "Add ${app.appName}",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }

  editingProfile?.let { profile ->
    GameProfileEditorDialog(
      profile = profile,
      maxDeviceHz = state.snapshot.maxSupportedRefreshRateHz.roundToInt(),
      vulkanSupported = state.snapshot.gpuInfo.vulkanSupported,
      onDismiss = { editingProfile = null },
      onSave = { updated ->
        onSaveProfile(updated)
        editingProfile = null
      },
      onRemove = {
        onRemoveProfile(profile.packageName)
        editingProfile = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameProfileCard(
  profile: GameProfileEntity,
  onConfigure: () -> Unit,
  onBoostAndLaunch: () -> Unit,
) {
  OutlinedCard(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("game_card_${profile.packageName}"),
    colors = CardDefaults.outlinedCardColors(
      containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
          modifier = Modifier.size(44.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
          ) {
            Icon(
              imageVector = Icons.Filled.SportsEsports,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = profile.appName,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Last played: ${formatRelativeTime(profile.lastPlayedMillis)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onConfigure,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("configure_game_${profile.packageName}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = "Configure ${profile.appName}",
            tint = MaterialTheme.colorScheme.secondary,
          )
        }
      }

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val apiLabel = runCatching { GraphicsApiMode.valueOf(profile.graphicsApi).shortLabel }
          .getOrDefault("Auto")
        ProfileBadgeChip("${profile.preferredFps} FPS")
        ProfileBadgeChip(apiLabel)
        ProfileBadgeChip(profile.graphicsProfile)
        ProfileBadgeChip("Scale ${profile.renderScalePercent}%")
        if (profile.autoBoostOnLaunch) {
          ProfileBadgeChip("Auto-Boost")
        }
      }

      Button(
        onClick = onBoostAndLaunch,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("launch_game_${profile.packageName}"),
      ) {
        Icon(
          imageVector = Icons.Filled.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Boost & Play")
      }
    }
  }
}

@Composable
private fun ProfileBadgeChip(text: String) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameProfileEditorDialog(
  profile: GameProfileEntity,
  maxDeviceHz: Int,
  vulkanSupported: Boolean,
  onDismiss: () -> Unit,
  onSave: (GameProfileEntity) -> Unit,
  onRemove: () -> Unit,
) {
  var fps by remember { mutableIntStateOf(profile.preferredFps) }
  var gfx by remember {
    mutableStateOf(
      runCatching { GraphicsProfile.valueOf(profile.graphicsProfile) }
        .getOrDefault(GraphicsProfile.PERFORMANCE)
    )
  }
  var gfxApi by remember {
    val parsed = runCatching { GraphicsApiMode.valueOf(profile.graphicsApi) }
      .getOrDefault(GraphicsApiMode.AUTO)
    mutableStateOf(if (parsed == GraphicsApiMode.VULKAN && !vulkanSupported) GraphicsApiMode.OPENGL_ES else parsed)
  }
  var scale by remember { mutableIntStateOf(profile.renderScalePercent) }
  var autoBoost by remember { mutableStateOf(profile.autoBoostOnLaunch) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(profile.appName) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Target FPS (Max ${maxDeviceHz}Hz)", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(30, 45, 60, 90, 120, 144).forEach { candidate ->
            val supported = candidate <= maxDeviceHz + 1
            FilterChip(
              selected = fps == candidate,
              enabled = supported,
              onClick = { fps = candidate },
              label = { Text("$candidate") },
            )
          }
        }

        Text("Graphics API (OpenGL ES ↔ Vulkan)", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GraphicsApiMode.entries.forEach { api ->
            val supported = api != GraphicsApiMode.VULKAN || vulkanSupported
            FilterChip(
              selected = gfxApi == api,
              enabled = supported,
              onClick = { gfxApi = api },
              label = {
                Text(if (api == GraphicsApiMode.VULKAN && !supported) "Vulkan (N/A)" else api.shortLabel)
              },
            )
          }
        }

        Text("Graphics Profile", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GraphicsProfile.entries.forEach { entry ->
            FilterChip(
              selected = gfx == entry,
              onClick = { gfx = entry },
              label = { Text(entry.label) },
            )
          }
        }

        Text("Render Scale: $scale%", style = MaterialTheme.typography.labelMedium)
        Slider(
          value = scale.toFloat(),
          onValueChange = { scale = it.roundToInt() },
          valueRange = 50f..100f,
          steps = 9,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("Auto-boost before launch", style = MaterialTheme.typography.bodyMedium)
          Switch(checked = autoBoost, onCheckedChange = { autoBoost = it })
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            profile.copy(
              preferredFps = fps,
              graphicsProfile = gfx.name,
              graphicsApi = gfxApi.name,
              renderScalePercent = scale,
              autoBoostOnLaunch = autoBoost,
            )
          )
        }
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onRemove) {
          Icon(
            imageVector = Icons.Filled.DeleteOutline,
            contentDescription = "Remove",
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text("Remove")
        }
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
      }
    },
  )
}
