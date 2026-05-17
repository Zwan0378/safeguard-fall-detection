package com.groupnine.safeguard.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppPreferencesDao {

    @Query("SELECT * FROM app_preferences WHERE id = :id LIMIT 1")
    fun observe(id: String = AppPreferencesEntity.SINGLETON_ID): Flow<AppPreferencesEntity?>

    @Query("SELECT * FROM app_preferences WHERE id = :id LIMIT 1")
    suspend fun get(id: String = AppPreferencesEntity.SINGLETON_ID): AppPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.Companion.REPLACE)
    suspend fun upsert(prefs: AppPreferencesEntity)
}