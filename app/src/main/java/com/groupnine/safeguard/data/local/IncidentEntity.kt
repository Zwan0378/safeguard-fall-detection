package com.groupnine.safeguard.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "incidents")
data class IncidentEntity(
    @PrimaryKey val id: String,
    val seniorUid: String,
    val seniorName: String,
    val triggeredAt: Long,
    val type: String,
    val status: String,
    val location: String? = null,

    val carerUidsCsv: String = ""
)
