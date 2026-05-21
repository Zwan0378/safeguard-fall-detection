package com.groupnine.safeguard.data

import com.groupnine.safeguard.data.local.AppPreferencesDao
import com.groupnine.safeguard.data.local.AppPreferencesEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PreferencesRepository(
    private val dao: AppPreferencesDao
) {

    fun observePreferences(): Flow<AppPreferencesEntity> =
        dao.observe().map { it ?: AppPreferencesEntity() }

    suspend fun getPreferences(): AppPreferencesEntity {
        ensureExists()
        return dao.get() ?: AppPreferencesEntity()
    }

    suspend fun setDarkMode(enabled: Boolean) {
        val current = dao.get() ?: AppPreferencesEntity()
        dao.upsert(current.copy(darkModeEnabled = enabled))
    }

    suspend fun setNotifications(enabled: Boolean) {
        val current = dao.get() ?: AppPreferencesEntity()
        dao.upsert(current.copy(notificationsEnabled = enabled))
    }

    suspend fun setDefaultDashboard(dashboard: String) {
        val current = dao.get() ?: AppPreferencesEntity()
        dao.upsert(current.copy(defaultDashboard = dashboard))
    }

    suspend fun triggerDemoFall() {
        val current = dao.get() ?: AppPreferencesEntity()
        dao.upsert(current.copy(demoTriggerCount = current.demoTriggerCount + 1))
    }

    private suspend fun ensureExists() {
        if (dao.get() == null) {
            dao.upsert(AppPreferencesEntity())
        }
    }
}