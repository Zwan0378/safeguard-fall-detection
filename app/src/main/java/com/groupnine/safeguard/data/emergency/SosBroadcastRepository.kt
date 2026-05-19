package com.groupnine.safeguard.data.emergency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.POST
import retrofit2.http.Body
import java.util.concurrent.TimeUnit

data class SosBroadcastRequest(
    val uid: String,
    val latitude: Double,
    val longitude: Double
)

data class SosBroadcastResponse(
    val success: Boolean,
    val message: String,
    val successCount: Int,
    val failureCount: Int,
    val total: Int
)

interface SosBroadcastApi {
    @POST("sos_broadcast")
    suspend fun broadcastSos(@Body body: SosBroadcastRequest): Response<SosBroadcastResponse>
}


object SosBroadcastRepository {
    private const val BASE_URL = "https://us-central1-safeguard-158ac.cloudfunctions.net/"

    // Single Retrofit instance shared across calls.
    private val api: SosBroadcastApi by lazy {
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SosBroadcastApi::class.java)
    }

    suspend fun broadcastSos(
        uid: String,
        latitude: Double,
        longitude: Double
    ): Result<SosBroadcastResponse?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.broadcastSos(SosBroadcastRequest(uid, latitude, longitude))
            response.body()
        }
    }
}