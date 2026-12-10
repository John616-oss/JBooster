package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.BackgroundLimitMode
import com.example.model.GraphicsApiMode
import com.example.model.GraphicsProfile

@Entity(tableName = "game_profiles")
data class GameProfileEntity(
  @PrimaryKey val packageName: String,
  val appName: String,
  val isDetectedGame: Boolean = false,
  val isManuallyAdded: Boolean = false,
  val preferredFps: Int = 60,
  val graphicsProfile: String = GraphicsProfile.PERFORMANCE.name,
  val graphicsApi: String = GraphicsApiMode.AUTO.name,
  val renderScalePercent: Int = 100,
  val backgroundLimitMode: String = BackgroundLimitMode.STANDARD.name,
  val autoBoostOnLaunch: Boolean = true,
  val lastPlayedMillis: Long = 0L,
)
