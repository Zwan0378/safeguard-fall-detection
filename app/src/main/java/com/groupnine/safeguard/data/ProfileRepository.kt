package com.groupnine.safeguard.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.data.auth.UserProfile
import com.groupnine.safeguard.data.local.UserProfileDao
import com.groupnine.safeguard.data.local.UserProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ProfileRepository(
    private val dao: UserProfileDao,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val uid: String? get() = auth.currentUser?.uid

    fun observeCurrentProfile(): Flow<UserProfile?> {
        val currentUid = uid ?: return flowOf(null)
        return dao.observeProfile(currentUid).map { it?.toDomain() }
    }

    suspend fun refreshFromCloud(): Result<Unit> = runCatching {
        val currentUid = uid ?: throw IllegalStateException("Not signed in")
        val snapshot = firestore.collection("users").document(currentUid).get().await()
        val data = snapshot.data ?: throw IllegalStateException("Profile not found in cloud")
        val profile = UserProfile.fromMap(data)
            ?: throw IllegalStateException("Invalid profile data in cloud")
        dao.upsert(profile.toEntity())
    }


    suspend fun updateProfile(fullName: String, phoneNumber: String): Result<Unit> = runCatching {
        val currentUid = uid ?: throw IllegalStateException("Not signed in")

        val updates = mapOf(
            "fullName" to fullName.trim(),
            "phoneNumber" to phoneNumber.trim()
        )
        firestore.collection("users").document(currentUid).update(updates).await()

        // Mirror to Room
        val existing = dao.getProfile(currentUid)
        if (existing != null) {
            dao.upsert(
                existing.copy(
                    fullName = fullName.trim(),
                    phoneNumber = phoneNumber.trim(),
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun clearCache() = dao.clearAll()
}

// ----- Mapping helpers -----

private fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    uid = uid,
    email = email,
    fullName = fullName,
    phoneNumber = phoneNumber,
    createdAt = createdAt
)

private fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    uid = uid,
    email = email,
    fullName = fullName,
    phoneNumber = phoneNumber,
    createdAt = createdAt,
    updatedAt = System.currentTimeMillis()
)