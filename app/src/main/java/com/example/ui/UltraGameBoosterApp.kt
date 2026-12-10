package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.UltraGameBoosterTheme
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.overlay.FpsChoreographerMonitor
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.OptimizeScreen
import com.example.ui.screens.RootTurboScreen
import com.example.ui.screens.SettingsScreen

enum class BoosterDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val tag: String,
) {
  DASHBOARD(
    route = "dashboard",
    labelRes = R.string.nav_dashboard,
    selectedIcon = Icons.Filled.Speed,
    unselectedIcon = Icons.Outlined.Speed,
    tag = "nav_dashboard",
  ),
  GAMES(
    route = "games",
    labelRes = R.string.nav_games,
    selectedIcon = Icons.Filled.SportsEsports,
    unselectedIcon = Icons.Outlined.SportsEsports,
    tag = "nav_games",
  ),
  OPTIMIZE(
    route = "optimize",
    labelRes = R.string.nav_optimize,
    selectedIcon = Icons.Filled.Bolt,
    unselectedIcon = Icons.Outlined.Bolt,
    tag = "nav_optimize",
  ),
  ROOT_TURBO(
    route = "root_turbo",
    labelRes = R.string.nav_root_turbo,
    selectedIcon = Icons.Filled.AdminPanelSettings,
    unselectedIcon = Icons.Outlined.AdminPanelSettings,
    tag = "nav_root_turbo",
  ),
  SETTINGS(
    route = "settings",
    labelRes = R.string.nav_settings,
    selectedIcon = Icons.Filled.Settings,
    unselectedIcon = Icons.Outlined.Settings,
    tag = "nav_settings",
  ),
}

@Composable
fun UltraGameBoosterRoot(
  onPreferredRefreshRate: (Float) -> Unit,
  viewModel: OptimizerViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  LaunchedEffect(uiState.effectiveTargetFps, uiState.snapshot.maxSupportedRefreshRateHz) {
    val maxHz = uiState.snapshot.maxSupportedRefreshRateHz
    val target = uiState.effectiveTargetFps.toFloat().coerceIn(30f, maxHz.coerceAtLeast(60f))
    onPreferredRefreshRate(target)
  }

  UltraGameBoosterTheme(
    amoledDark = uiState.preferences.amoledDark,
    dynamicColor = uiState.preferences.dynamicColor,
  ) {
    UltraGameBoosterApp(
      uiState = uiState,
      viewModel = viewModel,
    )
  }
}

@Composable
fun UltraGameBoosterApp(
  uiState: OptimizerUiState,
  viewModel: OptimizerViewModel,
) {
  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route ?: BoosterDestination.DASHBOARD.route
  val snackbarHostState = remember { SnackbarHostState() }

  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val fpsMonitor = FpsChoreographerMonitor { fps ->
      viewModel.onLiveFpsMeasured(fps)
    }
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          viewModel.refreshPermissionsAndTelemetry()
          fpsMonitor.start()
        }
        Lifecycle.Event.ON_PAUSE -> fpsMonitor.stop()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    fpsMonitor.start()
    onDispose {
      fpsMonitor.stop()
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  LaunchedEffect(uiState.snackbarMessage) {
    val msg = uiState.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) {
        saveState = true
      }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            BoosterDestination.entries.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = {
                  Text(
                    text = stringResource(dest.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            BoosterDestination.entries.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.tag),
              )
            }
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        ) {
          NavHost(
            navController = navController,
            startDestination = BoosterDestination.DASHBOARD.route,
          ) {
            composable(BoosterDestination.DASHBOARD.route) {
              DashboardScreen(
                state = uiState,
                onBoostNow = viewModel::runBoostNow,
                onDismissReport = viewModel::dismissBoostReport,
                onToggleSession = viewModel::toggleSessionTimer,
                onRefresh = viewModel::refreshAll,
                onNavigateOptimize = { navigateTo(BoosterDestination.OPTIMIZE.route) },
              )
            }
            composable(BoosterDestination.GAMES.route) {
              GamesScreen(
                state = uiState,
                onAddManualGame = viewModel::addManualGame,
                onSaveProfile = viewModel::saveGameProfile,
                onRemoveProfile = viewModel::removeGameProfile,
                onBoostAndLaunch = viewModel::boostAndLaunchGame,
              )
            }
            composable(BoosterDestination.OPTIMIZE.route) {
              OptimizeScreen(
                state = uiState,
                onSelectTargetFps = viewModel::selectTargetFps,
                onToggleOverlay = viewModel::setFpsOverlayEnabled,
                onSelectGraphicsProfile = viewModel::selectGraphicsProfile,
                onSelectGraphicsApi = viewModel::selectGraphicsApi,
                onSelectRenderScale = viewModel::selectRenderScale,
                onSweepShaderCache = viewModel::sweepShaderAndAppCache,
                onTrimMemoryNow = viewModel::trimMemoryNow,
                onSelectBackgroundLimit = viewModel::selectBackgroundLimit,
                onToggleExcludedPackage = viewModel::toggleExcludedPackage,
                onTrimSingleApp = viewModel::trimSingleApp,
                onRestoreNormalBg = viewModel::restoreNormalBackgroundSettings,
                onSetAutoCleanup = viewModel::setAutoCleanupMinutes,
                onSelectGamingProfile = viewModel::selectGamingProfile,
                onOpenShortcut = viewModel::openSystemShortcut,
                onRequestShizukuPermission = viewModel::requestShizukuPermission,
                onRefreshShizuku = viewModel::refreshShizukuStatus,
                onResetWhitelistDefaults = viewModel::resetWhitelistDefaults,
              )
            }
            composable(BoosterDestination.ROOT_TURBO.route) {
              RootTurboScreen(
                state = uiState,
                onRefreshRoot = viewModel::refreshRootStatus,
                onApplyRootTweaks = viewModel::applyRootTweaks,
                onRestoreRootDefaults = viewModel::restoreRootDefaults,
              )
            }
            composable(BoosterDestination.SETTINGS.route) {
              SettingsScreen(
                state = uiState,
                onSetTheme = viewModel::setThemeConfig,
                onUpdateLowBatteryAlert = viewModel::updateLowBatteryAlert,
                onUpdateHighStorageAlert = viewModel::updateHighStorageAlert,
                onPermissionChanged = viewModel::refreshPermissionsAndTelemetry,
                onSendTestAlert = viewModel::sendTestAlert,
                onOpenShortcut = viewModel::openSystemShortcut,
                onRestoreAllDefaults = viewModel::restoreAllDefaults,
              )
            }
          }
        }
      }
    }
  }
}
