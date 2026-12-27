package com.ambra.orb.ai

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Streaming
import retrofit2.http.Url

internal interface BackendApi {
    @Streaming
    @POST
    fun chat(
        @Url url: String,
        @Header("Authorization") authorization: String,
        @Body body: RequestBody
    ): Call<ResponseBody>

    @GET
    fun health(@Url url: String, @Header("Authorization") authorization: String): Call<ResponseBody>
}
