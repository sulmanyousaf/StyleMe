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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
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
        private const val HF_SPACE_URL = "https://cuuupid-idm-vton.hf.space"
        private const val API_TIMEOUT_SECONDS = 30L
    }

    // Short-timeout client for API calls
    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(API_TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
            // Try multiple APIs in sequence, fall back to local generation
            val apiKey = localDataSource.getApiToken().ifBlank { DEFAULT_FAL_KEY }

            // 1. Try fal.ai with timeout
            if (apiKey.isNotBlank()) {
                val falResult = tryWithTimeout("fal.ai") { tryFalApi(request, apiKey) }
                if (falResult != null && falResult.isSuccess) return@withContext falResult
            }

            // 2. Try Hugging Face Spaces (free, no key needed)
            val hfResult = tryWithTimeout("HF Spaces") { tryHuggingFaceApi(request) }
            if (hfResult != null && hfResult.isSuccess) return@withContext hfResult

            // 3. Fallback to enhanced local generation
            createLocalResult(request)
        }
    }

    private suspend fun tryWithTimeout(
        provider: String,
        block: suspend () -> Result<TryOnResult>
    ): Result<TryOnResult>? {
        return try {
            withTimeoutOrNull(API_TIMEOUT_SECONDS * 1000) {
                block()
            }
        } catch (e: Exception) {
            null // Timeout or error, move to next provider
        }
    }

    // ==================== fal.ai API ====================
    private suspend fun tryFalApi(request: TryOnRequest, apiKey: String): Result<TryOnResult> {
        val personDataUri = imageToDataUri(request.personPhotoUri)
            ?: return Result.failure(IllegalArgumentException("Cannot read person photo"))
        val clothDataUri = imageToDataUri(request.clothPhotoUri)
            ?: return Result.failure(IllegalArgumentException("Cannot read cloth photo"))

        val clothType = when (request.design.clothType) {
            "upper" -> "upper"; "lower" -> "lower"; "overall" -> "overall"
            "inner" -> "inner"; "outer" -> "outer"; else -> "upper"
        }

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

        val submitResponse = apiClient.newCall(submitRequest).execute()
        if (!submitResponse.isSuccessful) {
            throw Exception("fal.ai submit failed: ${submitResponse.code}")
        }

        val submitResult = gson.fromJson(submitResponse.body?.string(), JsonObject::class.java)
        val requestId = submitResult.get("request_id")?.asString
            ?: throw Exception("No request_id")
        val statusUrl = submitResult.get("status_url")?.asString ?: "$FAL_API_URL/requests/$requestId/status"

        // Poll for result
        var attempts = 0
        val maxAttempts = 25
        while (attempts < maxAttempts) {
            kotlinx.coroutines.delay(1500)
            attempts++

            val statusRequest = Request.Builder()
                .url(statusUrl)
                .header("Authorization", "Key $apiKey")
                .build()

            val statusResponse = apiClient.newCall(statusRequest).execute()
            val statusJson = gson.fromJson(statusResponse.body?.string(), JsonObject::class.java)
            val status = statusJson.get("status")?.asString

            if (status == "COMPLETED") {
                val resultUrl = statusJson.get("response_url")?.asString ?: "$FAL_API_URL/requests/$requestId"
                val resultRequest = Request.Builder()
                    .url(resultUrl)
                    .header("Authorization", "Key $apiKey")
                    .build()

                val resultResponse = apiClient.newCall(resultRequest).execute()
                val resultJson = gson.fromJson(resultResponse.body?.string(), JsonObject::class.java)
                val imageObj = resultJson.getAsJsonObject("image")
                val imageUrl = imageObj?.get("url")?.asString
                    ?: throw Exception("No image URL in result")

                val resultPath = downloadImage(imageUrl, request.design.name)
                return Result.success(makeResult(request, resultPath))
            } else if (status == "FAILED") {
                throw Exception("fal.ai generation failed")
            }
        }
        throw Exception("fal.ai timed out")
    }

    // ==================== Hugging Face Spaces API (FREE) ====================
    private suspend fun tryHuggingFaceApi(request: TryOnRequest): Result<TryOnResult> {
        // Upload person image
        val personPath = uploadImageToSpace(request.personPhotoUri)
            ?: return Result.failure(Exception("Cannot upload person image"))

        // Upload cloth image
        val clothPath = uploadImageToSpace(request.clothPhotoUri)
            ?: return Result.failure(Exception("Cannot upload cloth image"))

        // Submit prediction
        val garmentDesc = request.design.description.ifBlank { request.design.name }
        val predictBody = gson.toJson(mapOf(
            "data" to listOf(
                mapOf("path" to personPath),
                mapOf("path" to clothPath),
                garmentDesc,
                30, // num steps
                2.5 // guidance scale
            )
        ))

        val predictRequest = Request.Builder()
            .url("$HF_SPACE_URL/gradio_api/call/predict")
            .post(predictBody.toRequestBody("application/json".toMediaType()))
            .build()

        val predictResponse = apiClient.newCall(predictRequest).execute()
        if (!predictResponse.isSuccessful) {
            throw Exception("HF Space submit failed: ${predictResponse.code}")
        }

        val predictJson = gson.fromJson(predictResponse.body?.string(), JsonObject::class.java)
        val eventId = predictJson.get("event_id")?.asString
            ?: throw Exception("No event_id from HF Space")

        // Poll for result via SSE
        val resultUrl = "$HF_SPACE_URL/gradio_api/call/predict/$eventId"
        var pollAttempts = 0
        while (pollAttempts < 20) {
            kotlinx.coroutines.delay(2000)
            pollAttempts++

            val pollRequest = Request.Builder().url(resultUrl).build()
            try {
                val pollResponse = apiClient.newCall(pollRequest).execute()
                val body = pollResponse.body?.string() ?: continue

                // Parse SSE format: "event: complete\ndata: [...]"
                if (body.contains("event: complete") || body.contains("\"url\"")) {
                    // Extract image URL from response
                    val urlPattern = "https?://[^\"]+\\.(?:png|jpg|jpeg|webp)".toRegex()
                    val match = urlPattern.find(body)
                    if (match != null) {
                        val imageUrl = match.value
                        val resultPath = downloadImage(imageUrl, request.design.name)
                        return Result.success(makeResult(request, resultPath))
                    }
                    // Try parsing as JSON array
                    val dataLine = body.lines().find { it.startsWith("data:") }
                    if (dataLine != null) {
                        val dataStr = dataLine.substringAfter("data:").trim()
                        val dataJson = gson.fromJson(dataStr, com.google.gson.JsonArray::class.java)
                        if (dataJson != null && dataJson.size() > 0) {
                            val imgObj = dataJson.get(0).asJsonObject
                            val imgUrl = imgObj?.get("url")?.asString
                            if (imgUrl != null) {
                                val resultPath = downloadImage(imgUrl, request.design.name)
                                return Result.success(makeResult(request, resultPath))
                            }
                        }
                    }
                }
                if (body.contains("event: error")) {
                    throw Exception("HF Space generation failed")
                }
            } catch (e: Exception) {
                if (e.message?.contains("timeout") == true) continue
                throw e
            }
        }
        throw Exception("HF Space timed out")
    }

    private fun uploadImageToSpace(uriString: String): String? {
        return try {
            val fileBytes = loadImageBytes(uriString) ?: return null
            val tempFile = File.createTempFile("upload_", ".jpg", context.cacheDir)
            tempFile.writeBytes(fileBytes)

            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "files",
                    "image.jpg",
                    fileBytes.toRequestBody("image/jpeg".toMediaType())
                )
                .build()

            val uploadRequest = Request.Builder()
                .url("$HF_SPACE_URL/gradio_api/upload")
                .post(requestBody)
                .build()

            val response = apiClient.newCall(uploadRequest).execute()
            if (response.isSuccessful) {
                val json = gson.fromJson(response.body?.string(), com.google.gson.JsonArray::class.java)
                json?.get(0)?.asString
            } else null
        } catch (e: Exception) {
            null
        }
    }

    // ==================== Local Generation (Enhanced) ====================
    private fun createLocalResult(request: TryOnRequest): Result<TryOnResult> {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.jpg")

        val personBitmap = loadBitmap(request.personPhotoUri)
            ?: Bitmap.createBitmap(600, 900, Bitmap.Config.ARGB_8888)
        val clothBitmap = loadBitmap(request.clothPhotoUri)
            ?: Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)

        val targetW = 600
        val targetH = 900
        val scaledPerson = Bitmap.createScaledBitmap(personBitmap, targetW, targetH, true)
        val resultBitmap = scaledPerson.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(resultBitmap)

        // Determine overlay position based on clothType
        val (overlayX, overlayY, overlayW, overlayH) = when (request.design.clothType) {
            "upper" -> listOf(40, 120, targetW - 80, 320)
            "lower" -> listOf(40, 450, targetW - 80, 300)
            "overall" -> listOf(30, 100, targetW - 60, 600)
            "outer" -> listOf(20, 110, targetW - 40, 350)
            "inner" -> listOf(80, 150, targetW - 160, 280)
            else -> listOf(40, 120, targetW - 80, 320)
        }

        // Create cloth overlay with proper blending
        val clothOverlay = Bitmap.createScaledBitmap(clothBitmap, overlayW, overlayH, true)

        // Apply soft edges using a rounded mask
        val maskedCloth = createSoftEdgeOverlay(clothOverlay)

        // Draw with semi-transparency for natural blending
        val blendPaint = Paint().apply {
            alpha = 170
            isAntiAlias = true
            isFilterBitmap = true
        }
        canvas.drawBitmap(maskedCloth, overlayX.toFloat(), overlayY.toFloat(), blendPaint)

        // Design label overlay at top
        val topPaint = Paint().apply {
            color = Color.argb(200, 15, 52, 96)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val topRect = RectF(0f, 0f, targetW.toFloat(), 55f)
        canvas.drawRoundRect(topRect, 0f, 0f, topPaint)
        canvas.drawRect(0f, 20f, targetW.toFloat(), 55f, topPaint)

        val topTextPaint = Paint().apply {
            color = Color.WHITE; textSize = 28f; isAntiAlias = true; isFakeBoldText = true
        }
        canvas.drawText("Design: ${request.design.name}", 20f, 38f, topTextPaint)

        // Bottom info banner
        val bannerPaint = Paint().apply {
            color = Color.argb(210, 123, 94, 167)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val bannerRect = RectF(0f, targetH - 90f, targetW.toFloat(), targetH.toFloat())
        canvas.drawRoundRect(bannerRect, 0f, 0f, bannerPaint)
        canvas.drawRect(0f, targetH - 90f, targetW.toFloat(), targetH - 60f, bannerPaint)

        val titlePaint = Paint().apply {
            color = Color.WHITE; textSize = 30f; isAntiAlias = true; isFakeBoldText = true
            setShadowLayer(3f, 1f, 1f, Color.BLACK)
        }
        canvas.drawText("${request.design.name}", 25f, targetH - 50f, titlePaint)

        val subtitlePaint = Paint().apply {
            color = Color.WHITE; textSize = 18f; isAntiAlias = true; alpha = 200
        }
        canvas.drawText("StyleMe Preview - ${request.design.description}", 25f, targetH - 20f, subtitlePaint)

        // "Preview" watermark
        val watermarkPaint = Paint().apply {
            color = Color.argb(80, 255, 255, 255)
            textSize = 20f; isAntiAlias = true
        }
        canvas.drawText("PREVIEW", targetW - 120f, 30f, watermarkPaint)

        FileOutputStream(outputFile).use { out ->
            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
        }

        // Cleanup
        personBitmap.recycle(); clothBitmap.recycle()
        if (scaledPerson !== personBitmap) scaledPerson.recycle()
        clothOverlay.recycle(); maskedCloth.recycle(); resultBitmap.recycle()

        return Result.success(makeResult(request, outputFile.absolutePath))
    }

    private fun createSoftEdgeOverlay(bitmap: Bitmap): Bitmap {
        val result = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val paint = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            isAntiAlias = true
        }
        val rect = RectF(0f, 0f, result.width.toFloat(), result.height.toFloat())
        canvas.drawRoundRect(rect, 20f, 20f, paint)
        return result
    }

    // ==================== Helpers ====================
    private fun makeResult(request: TryOnRequest, imagePath: String): TryOnResult {
        return TryOnResult(
            id = UUID.randomUUID().toString(),
            resultImageUri = imagePath,
            personPhotoUri = request.personPhotoUri,
            clothPhotoUri = request.clothPhotoUri,
            designName = request.design.name,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun imageToDataUri(uriString: String): String? {
        val bytes = loadImageBytes(uriString) ?: return null
        val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return "data:image/jpeg;base64,$base64"
    }

    private fun loadImageBytes(uriString: String): ByteArray? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") File(uri.path ?: return null).readBytes()
            else if (uri.scheme == "content") context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            else File(uriString).takeIf { it.exists() }?.readBytes()
        } catch (e: Exception) { null }
    }

    private fun downloadImage(url: String, designName: String): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.png")

        val connection = URL(url).openConnection()
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.connect()
        connection.getInputStream().use { input ->
            FileOutputStream(outputFile).use { output ->
                input.copyTo(output)
            }
        }
        return outputFile.absolutePath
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

    override fun getSavedResults(): Flow<List<TryOnResult>> = localDataSource.getResults()

    override suspend fun deleteResult(id: String) {
        val current = localDataSource.getResults().first().toMutableList()
        current.removeAll { it.id == id }
        localDataSource.saveResults(current)
    }

    override suspend fun saveApiToken(token: String) = localDataSource.saveApiToken(token)

    override suspend fun getApiToken(): String = localDataSource.getApiToken()
}
