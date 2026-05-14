package com.groupnine.safeguard.data.auth

import com.google.firebase.Timestamp


data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phoneNumber: String? = null,
    val createdAt: Timestamp? = null,
    val carers: List<SimpleProfile> = mutableListOf(),
    val patients: List<SimpleProfile> = mutableListOf()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "email" to email,
        "fullName" to fullName,
        "phoneNumber" to phoneNumber,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "carers" to carers.map { it.toMap() },
        "patients" to patients.map { it.toMap() }
    )

    companion object {
        fun fromMap(data: Map<String, Any?>): UserProfile? {
            val uid = data["uid"] as? String ?: return null
            return UserProfile(
                uid = uid,
                email = data["email"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String,
                createdAt = data["createdAt"] as? Timestamp,
                carers = (data["carers"] as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>()
                    ?.mapNotNull { SimpleProfile.fromMap(it) } ?: mutableListOf(),
                patients = (data["patients"] as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>()
                    ?.mapNotNull { SimpleProfile.fromMap(it) } ?: mutableListOf()
            )
        }
    }
}

data class SimpleProfile(
    val uid: String,
    val fullName: String
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "fullName" to fullName
    )

    companion object {
        fun fromMap(data: Map<String, Any?>): SimpleProfile? {
            val uid = data["uid"] as? String ?: return null
            return SimpleProfile(
                uid = uid,
                fullName = data["fullName"] as? String ?: ""
            )
        }
    }
}