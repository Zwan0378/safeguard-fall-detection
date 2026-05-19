package com.groupnine.safeguard.data.emergency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt


data class OverpassResponse(
    val elements: List<OverpassElement> = emptyList()
)

data class OverpassElement(
    val type: String? = null,
    val id: Long? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val tags: OverpassTags? = null
)

data class OverpassTags(
    val name: String? = null,
    val amenity: String? = null
)

// ===== Retrofit service interface =====
// The Overpass interpreter takes a free-form OverpassQL string in the `data` query parameter.
interface OverpassApi {
    @GET("api/interpreter")
    suspend fun queryHospitals(@Query("data") query: String): OverpassResponse
}


object HospitalRepository {

    private const val BASE_URL = "https://overpass-api.de/"

    // Single Retrofit instance shared across calls.
    private val api: OverpassApi by lazy {
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OverpassApi::class.java)
    }

    suspend fun findNearestHospital(
        latitude: Double,
        longitude: Double,
        radiusMeters: Int = 5000
    ): NearbyHospital? = withContext(Dispatchers.IO) {
        runCatching {
            // OverpassQL: ask for every node tagged as a hospital within `radius` of (lat, lon).
            val query = """
                [out:json][timeout:10];
                node["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
                out center 10;
            """.trimIndent()

            val response = api.queryHospitals(query)

            var nearestHospital: NearbyHospital? = null

            for (item in response.elements) {
                val hospitalLat = item.lat ?: continue
                val hospitalLng = item.lon ?: continue

                val hospitalName = item.tags?.name?.takeIf { it.isNotBlank() }
                    ?: "Nearest Hospital"

                val distance = calculateDistanceKm(latitude, longitude, hospitalLat, hospitalLng)
                // Assume an average 35 km/h urban driving speed, minimum 3 minutes.
                val estimateMinutes = ((distance / 35.0) * 60).roundToInt().coerceAtLeast(3)

                val hospital = NearbyHospital(
                    name = hospitalName,
                    latitude = hospitalLat,
                    longitude = hospitalLng,
                    distanceKm = distance,
                    estimatedMinutes = estimateMinutes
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
                cos(Math.toRadians(startLat)) * cos(Math.toRadians(endLat)) *
                sin(dLng / 2) * sin(dLng / 2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }
}