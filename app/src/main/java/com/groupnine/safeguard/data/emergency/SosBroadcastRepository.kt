package com.groupnine.safeguard.data.emergency

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface SosBroadcastApi {
    @GET("api/sos-broadcast")
    suspend fun broadcastSos(@Query("data") query: String): Response<*>
}


object SosBroadcastRepository {
    private const val URL = "https://sos-broadcast-f47gturt6a-uc.a.run.app"

    // Single Retrofit instance shared across calls.
    private val api: SosBroadcastApi by lazy {
        val httpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()

        Retrofit.Builder()
            .baseUrl(URL)
            .client(httpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SosBroadcastApi::class.java)
    }

    suspend fun broadcastSos(
        uid: String,
        latitude: Double,
        longitude: Double
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = """
                {
                    "uid": "$uid",
                    "latitude": "$latitude",
                    "longitude": "$longitude"
                }
            """.trimIndent()
            val response = api.broadcastSos(body)
            (response.body() as ResponseBody?)?.string() ?: ""
        }
    }
}