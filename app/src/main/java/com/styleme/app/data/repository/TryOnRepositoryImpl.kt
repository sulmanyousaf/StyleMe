package com.styleme.app.data.repository

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.util.Base64
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.styleme.app.data.local.LocalDataSource
import com.styleme.app.domain.model.TryOnRequest
import com.styleme.app.domain.model.TryOnResult
import com.styleme.app.domain.repository.TryOnRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TryOnRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localDataSource: LocalDataSource,
    private val gson: Gson,
    private val client: OkHttpClient
) : TryOnRepository {

    companion object {
        private const val FAL_API_URL = "https://queue.fal.run/fal-ai/cat-vton"
        private const val DEFAULT_FAL_KEY = "be918ac5-01ae-4239-b6bc-f181bc2b0aca:33b5f05d9a9fb96f41a56c883c6149ae"
    }

    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
            try {
                val apiKey = localDataSource.getApiToken().ifBlank { DEFAULT_FAL_KEY }
                if (apiKey.isNotBlank()) {
                    tryFalApi(request, apiKey)
                } else {
                    // No API key - use local generation
                    createLocalResult(request)
                }
            } catch (e: Exception) {
                // Fallback to local generation on any error
                try {
                    createLocalResult(request)
                } catch (ex: Exception) {
                    Result.failure(ex)
                }
            }
        }
    }

    private suspend fun tryFalApi(request: TryOnRequest, apiKey: String): Result<TryOnResult> {
        // Convert images to base64 data URIs
        val personDataUri = imageToDataUri(request.personPhotoUri)
            ?: return Result.failure(IllegalArgumentException("Cannot read person photo"))
        val clothDataUri = imageToDataUri(request.clothPhotoUri)
            ?: return Result.failure(IllegalArgumentException("Cannot read cloth photo"))

        // Map clothType to cat-vton format
        val clothType = when (request.design.clothType) {
            "upper" -> "upper"
            "lower" -> "lower"
            "overall" -> "overall"
            "inner" -> "inner"
            "outer" -> "outer"
            else -> "upper"
        }

        // Step 1: Submit request to queue
        val submitBody = gson.toJson(mapOf(
            "human_image_url" to personDataUri,
            "garment_image_url" to clothDataUri,
            "cloth_type" to clothType,
            "image_size" to "portrait_4_3"
        ))

        val submitRequest = Request.Builder()
            .url(FAL_API_URL)
            .post(submitBody.toRequestBody("application/json".toMediaType()))
            .header("Authorization", "Key $apiKey")
            .header("Content-Type", "application/json")
            .build()

        val submitResponse = client.newCall(submitRequest).execute()
        if (!submitResponse.isSuccessful) {
            val errorBody = submitResponse.body?.string() ?: "Unknown error"
            throw Exception("API submit failed: ${submitResponse.code} - $errorBody")
        }

        val submitResult = gson.fromJson(submitResponse.body?.string(), JsonObject::class.java)
        val requestId = submitResult.get("request_id")?.asString
            ?: throw Exception("No request_id in response")
        val statusUrl = submitResult.get("status_url")?.asString ?: "$FAL_API_URL/requests/$requestId/status"

        // Step 2: Poll for result
        var attempts = 0
        val maxAttempts = 60 // 2 minutes max wait
        while (attempts < maxAttempts) {
            delay(2000)
            attempts++

            val statusRequest = Request.Builder()
                .url(statusUrl)
                .header("Authorization", "Key $apiKey")
                .build()

            val statusResponse = client.newCall(statusRequest).execute()
            val statusJson = gson.fromJson(statusResponse.body?.string(), JsonObject::class.java)
            val status = statusJson.get("status")?.asString

            if (status == "COMPLETED") {
                // Step 3: Get result
                val resultUrl = statusJson.get("response_url")?.asString ?: "$FAL_API_URL/requests/$requestId"
                val resultRequest = Request.Builder()
                    .url(resultUrl)
                    .header("Authorization", "Key $apiKey")
                    .build()

                val resultResponse = client.newCall(resultRequest).execute()
                val resultJson = gson.fromJson(resultResponse.body?.string(), JsonObject::class.java)

                // Extract image URL from response
                val imageObj = resultJson.getAsJsonObject("image")
                val imageUrl = imageObj?.get("url")?.asString
                    ?: throw Exception("No image URL in result")

                // Download result image
                val resultPath = downloadImage(imageUrl, request.design.name)

                return Result.success(
                    TryOnResult(
                        id = UUID.randomUUID().toString(),
                        resultImageUri = resultPath,
                        personPhotoUri = request.personPhotoUri,
                        clothPhotoUri = request.clothPhotoUri,
                        designName = request.design.name,
                        timestamp = System.currentTimeMillis()
                    )
                )
            } else if (status == "FAILED") {
                throw Exception("AI generation failed: ${statusJson.get("error")?.asString ?: "Unknown"}")
            }
            // else IN_QUEUE or IN_PROGRESS - keep polling
        }
        throw Exception("AI generation timed out. Please try again.")
    }

    private fun imageToDataUri(uriString: String): String? {
        val bytes = loadImageBytes(uriString) ?: return null
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }

    private fun loadImageBytes(uriString: String): ByteArray? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path ?: return null).readBytes()
            } else if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } else {
                File(uriString).takeIf { it.exists() }?.readBytes()
            }
        } catch (e: Exception) { null }
    }

    private fun downloadImage(url: String, designName: String): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.png")

        val connection = URL(url).openConnection()
        connection.connect()
        connection.getInputStream().use { input ->
            FileOutputStream(outputFile).use { output ->
                input.copyTo(output)
            }
        }
        return outputFile.absolutePath
    }

    // Fallback: local composite image generation
    private fun createLocalResult(request: TryOnRequest): Result<TryOnResult> {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.jpg")

        val personBitmap = loadBitmap(request.personPhotoUri)
            ?: Bitmap.createBitmap(512, 768, Bitmap.Config.ARGB_8888)
        val clothBitmap = loadBitmap(request.clothPhotoUri)
            ?: Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)

        val targetW = 600
        val targetH = 900
        val scaledPerson = Bitmap.createScaledBitmap(personBitmap, targetW, targetH, true)
        val resultBitmap = scaledPerson.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(resultBitmap)

        // Overlay cloth on body area
        val clothOverlay = Bitmap.createScaledBitmap(clothBitmap, targetW - 100, 300, true)
        val overlayPaint = Paint().apply { alpha = 180 }
        canvas.drawBitmap(clothOverlay, 50f, 200f, overlayPaint)

        // Bottom banner
        val bannerPaint = Paint().apply {
            color = Color.argb(200, 123, 94, 167)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(0f, targetH - 100f, targetW.toFloat(), targetH.toFloat(), bannerPaint)

        val textPaint = Paint().apply {
            color = Color.WHITE; textSize = 36f; isAntiAlias = true; isFakeBoldText = true
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }
        canvas.drawText("${request.design.name}", 30f, targetH - 50f, textPaint)

        val subtitlePaint = Paint().apply {
            color = Color.WHITE; textSize = 22f; isAntiAlias = true; alpha = 200
        }
        canvas.drawText("StyleMe Virtual Try-On", 30f, targetH - 15f, subtitlePaint)

        // Top label
        val topPaint = Paint().apply { color = Color.argb(180, 15, 52, 96); style = Paint.Style.FILL }
        canvas.drawRect(0f, 0f, targetW.toFloat(), 50f, topPaint)
        val topTextPaint = Paint().apply { color = Color.WHITE; textSize = 24f; isAntiAlias = true }
        canvas.drawText("Your Look: ${request.design.name}", 20f, 35f, topTextPaint)

        FileOutputStream(outputFile).use { out ->
            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }

        personBitmap.recycle()
        clothBitmap.recycle()
        if (scaledPerson !== personBitmap) scaledPerson.recycle()
        clothOverlay.recycle()
        resultBitmap.recycle()

        return Result.success(
            TryOnResult(
                id = UUID.randomUUID().toString(),
                resultImageUri = outputFile.absolutePath,
                personPhotoUri = request.personPhotoUri,
                clothPhotoUri = request.clothPhotoUri,
                designName = request.design.name,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    private fun loadBitmap(uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") BitmapFactory.decodeFile(uri.path)
            else if (uri.scheme == "content") context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            else BitmapFactory.decodeFile(uriString)
        } catch (e: Exception) {
            try { BitmapFactory.decodeFile(uriString) } catch (e2: Exception) { null }
        }
    }

    override suspend fun saveResult(result: TryOnResult) {
        val current = localDataSource.getResults().first().toMutableList()
        current.add(0, result)
        localDataSource.saveResults(current)
    }

    override fun getSavedResults(): Flow<List<TryOnResult>> {
        return localDataSource.getResults()
    }

    override suspend fun deleteResult(id: String) {
        val current = localDataSource.getResults().first().toMutableList()
        current.removeAll { it.id == id }
        localDataSource.saveResults(current)
    }

    override suspend fun saveApiToken(token: String) {
        localDataSource.saveApiToken(token)
    }

    override suspend fun getApiToken(): String {
        return localDataSource.getApiToken()
    }
}
