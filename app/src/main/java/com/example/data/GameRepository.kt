package com.example.data

import com.example.data.db.GameProfileDao
import com.example.data.db.GameProfileEntity
import com.example.model.InstalledAppEntry
import kotlinx.coroutines.flow.Flow

class GameRepository(private val dao: GameProfileDao) {

  val allProfiles: Flow<List<GameProfileEntity>> = dao.observeAllProfiles()

  suspend fun syncDetectedGames(installedApps: List<InstalledAppEntry>) {
    val detected = installedApps.filter { it.isGameCategory }.map { app ->
      GameProfileEntity(
        packageName = app.packageName,
        appName = app.appName,
        isDetectedGame = true,
        isManuallyAdded = false,
      )
    }
    if (detected.isNotEmpty()) {
      dao.insertIfAbsent(detected)
    }
  }

  suspend fun addOrUpdateGame(profile: GameProfileEntity) {
    dao.upsertProfile(profile)
  }

  suspend fun removeGame(packageName: String) {
    dao.deleteByPackage(packageName)
  }

  suspend fun markLaunched(packageName: String, timestampMillis: Long) {
    val existing = dao.getProfile(packageName) ?: return
    dao.upsertProfile(existing.copy(lastPlayedMillis = timestampMillis))
  }

  suspend fun clearAll() {
    dao.clearAll()
  }
}
