package com.groupnine.safeguard.data.auth

import com.google.firebase.Timestamp
import com.groupnine.safeguard.data.ActiveUser

data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phoneNumber: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "email" to email,
        "fullName" to fullName,
        "phoneNumber" to phoneNumber,
        "createdAt" to (if (createdAt > 0) Timestamp(createdAt / 1000, 0) else Timestamp.now())
    )

    fun toActiveUser(): ActiveUser {
        return ActiveUser(
            uid,
            fullName
        )
    }

    companion object {
        fun fromMap(data: Map<String, Any?>): UserProfile? {
            val uid = data["uid"] as? String ?: return null
            val tsField = data["createdAt"]
            val createdAtMs = when (tsField) {
                is Timestamp -> tsField.seconds * 1000
                is Long -> tsField
                else -> System.currentTimeMillis()
            }
            return UserProfile(
                uid = uid,
                email = data["email"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String ?: "",
                createdAt = createdAtMs
            )
        }
    }
}