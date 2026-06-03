package com.styleme.app.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.*

interface TryOnApiService {

    @Multipart
    @POST("models/IDM-Research/IDM-VTON")
    suspend fun generateTryOn(
        @Header("Authorization") authToken: String,
        @Part personImage: MultipartBody.Part,
        @Part clothImage: MultipartBody.Part,
        @Part("design_description") designDescription: RequestBody
    ): ResponseBody

    @POST("models/stabilityai/stable-diffusion-xl-base-1.0")
    suspend fun generateWithSDXL(
        @Header("Authorization") authToken: String,
        @Body request: Map<String, Any>
    ): ResponseBody
}
