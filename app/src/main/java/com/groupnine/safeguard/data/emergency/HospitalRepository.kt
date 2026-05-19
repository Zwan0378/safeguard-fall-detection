package com.groupnine.safeguard.data.emergency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object HospitalRepository {

    suspend fun findNearestHospital(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 5000
    ): NearbyHospital? = withContext(Dispatchers.IO) {
        runCatching {
            val query = """
                [out:json][timeout:10];
                (
                  node["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                  way["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                  relation["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                );
                out center 20;
            """.trimIndent()

            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = URL("https://overpass-api.de/api/interpreter?data=$encodedQuery")
            val connection = url.openConnection() as HttpURLConnection

            connection.requestMethod = "GET"
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val response = try {
                connection.inputStream.bufferedReader().use { it.readText() }
            } finally {
                connection.disconnect()
            }

            val elements = JSONObject(response).getJSONArray("elements")
            var nearestHospital: NearbyHospital? = null

            for (index in 0 until elements.length()) {
                val item = elements.getJSONObject(index)
                val tags = item.optJSONObject("tags")

                val hospitalName = tags?.optString("name")?.takeIf { it.isNotBlank() }
                    ?: "Nearest Hospital"

                val hospitalLat = if (item.has("lat")) {
                    item.optDouble("lat")
                } else {
                    item.optJSONObject("center")?.optDouble("lat") ?: continue
                }

                val hospitalLng = if (item.has("lon")) {
                    item.optDouble("lon")
                } else {
                    item.optJSONObject("center")?.optDouble("lon") ?: continue
                }

                val distanceKm = calculateDistanceKm(
                    latitude,
                    longitude,
                    hospitalLat,
                    hospitalLng
                )

                val estimatedMinutes = ((distanceKm / 35.0) * 60)
                    .roundToInt()
                    .coerceAtLeast(3)

                val hospital = NearbyHospital(
                    name = hospitalName,
                    latitude = hospitalLat,
                    longitude = hospitalLng,
                    distanceKm = distanceKm,
                    estimatedMinutes = estimatedMinutes
                )

                if (nearestHospital == null || hospital.distanceKm < nearestHospital.distanceKm) {
                    nearestHospital = hospital
                }
            }

            nearestHospital
        }.getOrNull()
    }

    private fun calculateDistanceKm(
        startLat: Double,
        startLng: Double,
        endLat: Double,
        endLng: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(endLat - startLat)
        val dLng = Math.toRadians(endLng - startLng)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(startLat)) *
                cos(Math.toRadians(endLat)) *
                sin(dLng / 2) *
                sin(dLng / 2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }
}