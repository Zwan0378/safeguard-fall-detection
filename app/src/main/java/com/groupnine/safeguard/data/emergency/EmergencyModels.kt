package com.groupnine.safeguard.data.emergency

data class AlertPatient(
    val name: String,
    val phoneNumber: String,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val triggeredMinutesAgo: Int
)

data class NearbyHospital(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val estimatedMinutes: Int
)

