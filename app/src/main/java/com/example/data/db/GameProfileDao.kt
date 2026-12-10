package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameProfileDao {
  @Query("SELECT * FROM game_profiles ORDER BY lastPlayedMillis DESC, appName ASC")
  fun observeAllProfiles(): Flow<List<GameProfileEntity>>

  @Query("SELECT * FROM game_profiles WHERE packageName = :packageName LIMIT 1")
  suspend fun getProfile(packageName: String): GameProfileEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProfile(profile: GameProfileEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertIfAbsent(profiles: List<GameProfileEntity>)

  @Query("DELETE FROM game_profiles WHERE packageName = :packageName")
  suspend fun deleteByPackage(packageName: String)

  @Query("DELETE FROM game_profiles")
  suspend fun clearAll()
}
