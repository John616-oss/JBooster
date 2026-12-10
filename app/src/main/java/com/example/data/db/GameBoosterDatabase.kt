package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [GameProfileEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class GameBoosterDatabase : RoomDatabase() {
  abstract fun gameProfileDao(): GameProfileDao

  companion object {
    @Volatile
    private var INSTANCE: GameBoosterDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE game_profiles ADD COLUMN graphicsApi TEXT NOT NULL DEFAULT 'AUTO'")
      }
    }

    fun getInstance(context: Context): GameBoosterDatabase {
      return INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          GameBoosterDatabase::class.java,
          "ultra_game_booster.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
    }
  }
}
