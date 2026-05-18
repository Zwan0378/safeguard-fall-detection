package com.groupnine.safeguard.api

import retrofit2.Call
import retrofit2.http.*

interface SosBroadcastAPI {
    @POST("sos_broadcast")
    fun postSos(@Body model: SosModel?): Call<SosModel?>?
}