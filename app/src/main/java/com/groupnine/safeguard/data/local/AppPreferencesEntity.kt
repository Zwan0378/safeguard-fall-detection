package com.groupnine.safeguard.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_preferences")
data class AppPreferencesEntity(
    @PrimaryKey val id: String = SINGLETON_ID,
    val darkModeEnabled: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val demoTriggerCount: Long = 0L,
    val defaultDashboard: String = "Senior"
) {
    companion object {
        const val SINGLETON_ID = "global"
    }
}