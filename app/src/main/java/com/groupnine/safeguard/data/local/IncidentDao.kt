package com.groupnine.safeguard.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IncidentDao {

    @Query("""
        SELECT * FROM incidents
        WHERE seniorUid = :uid OR carerUidsCsv LIKE '%' || :uid || '%'
        ORDER BY triggeredAt DESC
    """)
    fun observeRelevantIncidents(uid: String): Flow<List<IncidentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(incident: IncidentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(incidents: List<IncidentEntity>)

    @Query("DELETE FROM incidents")
    suspend fun clearAll()
}