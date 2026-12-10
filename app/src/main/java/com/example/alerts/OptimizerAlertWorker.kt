package com.example.alerts

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.DeviceTelemetryRepository
import com.example.data.PreferencesRepository
import java.util.concurrent.TimeUnit

class OptimizerAlertWorker(
  appContext: Context,
  workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

  override suspend fun doWork(): Result {
    val prefsRepo = PreferencesRepository(applicationContext)
    val telemetryRepo = DeviceTelemetryRepository(applicationContext)

    val prefs = prefsRepo.getCurrentPreferences()
    val snapshot = telemetryRepo.readSnapshot()
    val now = System.currentTimeMillis()
    val cooldownMillis = TimeUnit.HOURS.toMillis(4)

    if (prefs.autoCleanupMinutes > 0) {
      val swept = telemetryRepo.sweepAppCaches()
      val (ramFreed, _, _) = telemetryRepo.trimMemoryAndBackgroundApps(
        excludedPackages = prefs.excludedPackages,
        limitMode = prefs.backgroundLimitMode,
        customLimit = prefs.customBackgroundLimit,
      )
      if (swept > 0L || ramFreed > 0L) {
        prefsRepo.recordBoostMetrics(now, ramFreed, swept)
      }
    }

    if (
      prefs.lowBatteryEnabledOrFallback() &&
      !snapshot.isCharging &&
      snapshot.batteryPercent <= prefs.lowBatteryThreshold &&
      (now - prefs.lastLowBatteryAlertMillis) >= cooldownMillis
    ) {
      val sent = AlertNotificationHelper.showLowBatteryAlert(
        context = applicationContext,
        currentPercent = snapshot.batteryPercent,
        threshold = prefs.lowBatteryThreshold,
      )
      if (sent) {
        prefsRepo.recordLowBatteryAlertSent(now)
      }
    }

    if (
      prefs.highStorageAlertEnabled &&
      snapshot.storageUsedPercent >= prefs.highStorageThreshold &&
      (now - prefs.lastHighStorageAlertMillis) >= cooldownMillis
    ) {
      val sent = AlertNotificationHelper.showHighStorageAlert(
        context = applicationContext,
        usedPercent = snapshot.storageUsedPercent,
        threshold = prefs.highStorageThreshold,
      )
      if (sent) {
        prefsRepo.recordHighStorageAlertSent(now)
      }
    }

    return Result.success()
  }

  private fun com.example.model.BoosterPreferences.lowBatteryEnabledOrFallback(): Boolean =
    lowBatteryAlertEnabled
}

object AlertScheduler {
  private const val UNIQUE_WORK_NAME = "ultra_booster_monitor_work"

  fun syncSchedule(
    context: Context,
    lowBatteryEnabled: Boolean,
    highStorageEnabled: Boolean,
    autoCleanupMinutes: Int,
  ) {
    val workManager = WorkManager.getInstance(context)
    if (lowBatteryEnabled || highStorageEnabled || autoCleanupMinutes > 0) {
      val intervalMinutes = autoCleanupMinutes.coerceAtLeast(15).toLong()
      val request = PeriodicWorkRequestBuilder<OptimizerAlertWorker>(
        intervalMinutes,
        TimeUnit.MINUTES,
      ).build()
      workManager.enqueueUniquePeriodicWork(
        UNIQUE_WORK_NAME,
        ExistingPeriodicWorkPolicy.UPDATE,
        request,
      )
    } else {
      workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
    }
  }
}
