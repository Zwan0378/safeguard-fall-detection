package com.groupnine.safeguard.data.auth

import com.google.firebase.Timestamp


data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phoneNumber: String? = null,
    val createdAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "email" to email,
        "fullName" to fullName,
        "phoneNumber" to phoneNumber,
        "createdAt" to (createdAt ?: Timestamp.now())
    )

    companion object {
        fun fromMap(data: Map<String, Any?>): UserProfile? {
            val uid = data["uid"] as? String ?: return null
            return UserProfile(
                uid = uid,
                email = data["email"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String,
                createdAt = data["createdAt"] as? Timestamp
            )
        }
    }
}