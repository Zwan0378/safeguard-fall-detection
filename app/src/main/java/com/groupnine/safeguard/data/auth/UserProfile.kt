package com.groupnine.safeguard.data.auth

import com.google.firebase.Timestamp
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.Status
import com.groupnine.safeguard.data.User
import java.util.Date


data class UserProfile(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val phoneNumber: String? = null,
    val createdAt: Timestamp? = null,
    val seniors: List<SimpleProfile> = mutableListOf(),
    val carers: List<SimpleProfile> = mutableListOf()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "email" to email,
        "fullName" to fullName,
        "phoneNumber" to phoneNumber,
        "createdAt" to (createdAt ?: Timestamp.now()),
        "seniors" to seniors.map { it.toMap() },
        "carers" to carers.map { it.toMap() },
    )

    fun toActiveUser(): ActiveUser {
        return ActiveUser(
            uid,
            fullName,
            seniors.map { it.toUser() } as MutableList<User>,
            carers.map { it.toUser() } as MutableList<User>
        )
    }

    companion object {
        fun fromMap(data: Map<String, Any?>): UserProfile? {
            val uid = data["uid"] as? String ?: return null
            return UserProfile(
                uid = uid,
                email = data["email"] as? String ?: "",
                fullName = data["fullName"] as? String ?: "",
                phoneNumber = data["phoneNumber"] as? String,
                createdAt = data["createdAt"] as? Timestamp,
                seniors = (data["seniors"] as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>()
                    ?.mapNotNull { SimpleProfile.fromMap(it) } ?: mutableListOf(),
                carers = (data["carers"] as? List<*>)
                    ?.filterIsInstance<Map<String, Any?>>()
                    ?.mapNotNull { SimpleProfile.fromMap(it) } ?: mutableListOf()
            )
        }
    }
}

data class SimpleProfile(
    val uid: String,
    val fullName: String,
    val lastIncident: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "uid" to uid,
        "fullName" to fullName,
        "lastIncident" to lastIncident
    )

    fun toUser(): User {
        val oneHourAgo = Timestamp(Date(System.currentTimeMillis() - 60 * 60 * 1000))
        val status =
            if (lastIncident == null) Status.SAFE
            else if (lastIncident >= oneHourAgo) Status.ALERT
            else Status.SAFE
        return User(uid, fullName, status)
    }

    companion object {
        fun fromMap(data: Map<String, Any?>): SimpleProfile? {
            val uid = data["uid"] as? String ?: return null
            return SimpleProfile(
                uid = uid,
                fullName = data["fullName"] as? String ?: "",
                lastIncident = data["lastIncident"] as? Timestamp
            )
        }
    }
}