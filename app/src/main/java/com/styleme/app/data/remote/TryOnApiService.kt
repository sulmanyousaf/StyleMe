package com.styleme.app.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.*

interface TryOnApiService {

    // Free Hugging Face Spaces API - IDM-VTON
    @Multipart
    @POST("gradio_api/call/tryon")
    suspend fun generateTryOnHF(
        @Part personImage: MultipartBody.Part,
        @Part clothImage: MultipartBody.Part,
        @Part("design_description") designDescription: RequestBody
    ): ResponseBody

    // Replicate API fallback
    @POST("v1/predictions")
    suspend fun generateTryOnReplicate(
        @Header("Authorization") authToken: String,
        @Body request: Map<String, Any>
    ): ResponseBody
}
