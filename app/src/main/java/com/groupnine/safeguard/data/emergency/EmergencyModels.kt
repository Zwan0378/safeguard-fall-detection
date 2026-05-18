package com.groupnine.safeguard.data.emergency

data class AlertPatient(
    val uid: String,
    val latitude: Double,
    val longitude: Double
)

data class NearbyHospital(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double,
    val estimatedMinutes: Int
)
