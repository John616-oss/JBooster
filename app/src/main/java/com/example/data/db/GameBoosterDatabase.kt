package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [GameProfileEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class GameBoosterDatabase : RoomDatabase() {
  abstract fun gameProfileDao(): GameProfileDao

  companion object {
    @Volatile
    private var INSTANCE: GameBoosterDatabase? = null

    fun getInstance(context: Context): GameBoosterDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          GameBoosterDatabase::class.java,
          "ultra_game_booster.db",
        ).build().also { INSTANCE = it }
      }
    }
  }
}
