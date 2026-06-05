package com.styleme.app.data.repository

import android.content.Context
import android.net.Uri
import com.google.gson.Gson
import com.google.gson.JsonArray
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
        private const val TIMEOUT_SECONDS = 240L // 4 min - ZeroGPU cold start can take 2-3 min
        private const val CATVTON_URL = "https://zhengchong-catvton.hf.space"
    }

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val quickClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // ==================== Health Check ====================
    override suspend fun checkServerHealth(url: String): Boolean {
        return try {
            val request = Request.Builder()
                .url("$url/health")
                .header("ngrok-skip-browser-warning", "true")
                .header("User-Agent", "StyleMe-App/1.0")
                .build()
            val response = quickClient.newCall(request).execute()
            if (!response.isSuccessful) return false
            // Check if response is JSON (our server) not HTML (ngrok warning page)
            val contentType = response.header("Content-Type") ?: ""
            val body = response.body?.string() ?: ""
            contentType.contains("json") || body.contains("\"status\"")
        } catch (e: Exception) {
            false
        }
    }

    // ==================== Generate Try-On ====================
    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
            val colabUrl = localDataSource.getColabUrl()

            // 1. Try Colab server if URL is saved
            if (colabUrl.isNotBlank()) {
                val colabResult = tryWithTimeout("Colab") { tryColabApi(colabUrl, request) }
                if (colabResult != null && colabResult.isSuccess) return@withContext colabResult
            }

            // 2. Try CatVTON HF Space (ZeroGPU - may take 2-3 min on cold start)
            val catResult = tryWithTimeout("CatVTON") { tryHfSpace(CATVTON_URL, "submit_function", request, useEditorData = true) }
            if (catResult != null && catResult.isSuccess) return@withContext catResult

            Result.failure(Exception("AI services unavailable. Check Colab connection or try again later."))
        }
    }

    private suspend fun tryWithTimeout(
        provider: String,
        block: suspend () -> Result<TryOnResult>
    ): Result<TryOnResult>? {
        return try {
            withTimeoutOrNull(TIMEOUT_SECONDS * 1000) { block() }
        } catch (e: Exception) { null }
    }

    // ==================== Colab API ====================
    private suspend fun tryColabApi(baseUrl: String, request: TryOnRequest): Result<TryOnResult> {
        val personBytes = loadImageBytes(request.personPhotoUri)
            ?: return Result.failure(Exception("Cannot read person photo"))
        val clothBytes = loadImageBytes(request.clothPhotoUri)
            ?: return Result.failure(Exception("Cannot read cloth photo"))

        val clothType = mapClothType(request.design.clothType)

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("person_image", "person.jpg", personBytes.toRequestBody("image/jpeg".toMediaType()))
            .addFormDataPart("cloth_image", "cloth.jpg", clothBytes.toRequestBody("image/jpeg".toMediaType()))
            .addFormDataPart("cloth_type", clothType)
            .addFormDataPart("model", "catvton")
            .build()

        val httpRequest = Request.Builder()
            .url("$baseUrl/tryon")
            .post(requestBody)
            .header("ngrok-skip-browser-warning", "true")
            .header("User-Agent", "StyleMe-App/1.0")
            .build()

        val response = apiClient.newCall(httpRequest).execute()
        if (!response.isSuccessful) {
            return Result.failure(Exception("Colab server error: ${response.code}"))
        }

        val contentType = response.header("Content-Type") ?: ""
        if (contentType.contains("image")) {
            // Direct image response
            val bytes = response.body?.bytes() ?: return Result.failure(Exception("Empty response"))
            val outputDir = File(context.filesDir, "results")
            outputDir.mkdirs()
            val outputFile = File(outputDir, "result_${UUID.randomUUID()}.png")
            FileOutputStream(outputFile).use { it.write(bytes) }
            return Result.success(makeResult(request, outputFile.absolutePath))
        } else {
            // JSON response with image URL
            val json = gson.fromJson(response.body?.string(), JsonObject::class.java)
            val imageUrl = json?.get("image_url")?.asString
                ?: json?.get("url")?.asString
                ?: return Result.failure(Exception("No image in response"))
            val resultPath = downloadImage(imageUrl, request.design.name)
            return Result.success(makeResult(request, resultPath))
        }
    }

    // ==================== HF Spaces (Gradio API) ====================
    private suspend fun tryHfSpace(
        spaceUrl: String,
        endpoint: String,
        request: TryOnRequest,
        useEditorData: Boolean
    ): Result<TryOnResult> {
        val personBytes = loadImageBytes(request.personPhotoUri)
            ?: return Result.failure(Exception("Cannot read person photo"))
        val clothBytes = loadImageBytes(request.clothPhotoUri)
            ?: return Result.failure(Exception("Cannot read cloth photo"))

        val personPath = uploadFile(spaceUrl, personBytes, "person.jpg")
            ?: return Result.failure(Exception("Upload person failed"))
        val clothPath = uploadFile(spaceUrl, clothBytes, "cloth.jpg")
            ?: return Result.failure(Exception("Upload cloth failed"))

        val clothType = mapClothType(request.design.clothType)

        val personFileData = JsonObject().apply {
            addProperty("path", personPath)
            add("meta", JsonObject().apply { addProperty("_type", "gradio.FileData") })
            addProperty("orig_name", "person.jpg")
        }
        val clothFileData = JsonObject().apply {
            addProperty("path", clothPath)
            add("meta", JsonObject().apply { addProperty("_type", "gradio.FileData") })
            addProperty("orig_name", "cloth.jpg")
        }

        val personInput = if (useEditorData) {
            JsonObject().apply {
                add("background", personFileData)
                add("layers", JsonArray())
                addProperty("composite", null as String?)
            }
        } else personFileData

        val data = JsonArray().apply {
            add(personInput)
            add(clothFileData)
            add(clothType)
            add(25)
            add(2.5)
            add(-1)
            if (useEditorData) add("result only")
        }

        val body = JsonObject().apply { add("data", data) }.toString()

        val submitRequest = Request.Builder()
            .url("$spaceUrl/gradio_api/call/$endpoint")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .build()

        val submitResponse = apiClient.newCall(submitRequest).execute()
        if (!submitResponse.isSuccessful) {
            return Result.failure(Exception("Submit failed: ${submitResponse.code}"))
        }

        val submitJson = gson.fromJson(submitResponse.body?.string(), JsonObject::class.java)
        val eventId = submitJson.get("event_id")?.asString
            ?: return Result.failure(Exception("No event_id"))

        val resultUrl = "$spaceUrl/gradio_api/call/$endpoint/$eventId"
        var attempts = 0
        while (attempts < 60) {
            delay(3000) // Poll every 3s (total: 180s max)
            attempts++
            try {
                val pollRequest = Request.Builder().url(resultUrl).build()
                val pollResponse = apiClient.newCall(pollRequest).execute()
                val responseText = pollResponse.body?.string() ?: continue

                if (responseText.contains("event: complete")) {
                    val imageUrl = extractImageUrl(responseText)
                        ?: return Result.failure(Exception("No image in result"))
                    val resultPath = downloadImage(imageUrl, request.design.name)
                    return Result.success(makeResult(request, resultPath))
                }
                if (responseText.contains("event: error")) {
                    return Result.failure(Exception("Generation failed"))
                }
            } catch (e: Exception) { continue }
        }
        return Result.failure(Exception("Timed out"))
    }

    // ==================== Helpers ====================
    private fun mapClothType(type: String): String = when (type) {
        "upper" -> "upper"; "lower" -> "lower"; "overall" -> "overall"
        "inner" -> "upper"; "outer" -> "upper"; else -> "upper"
    }

    private fun uploadFile(spaceUrl: String, bytes: ByteArray, filename: String): String? {
        return try {
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("files", filename, bytes.toRequestBody("image/jpeg".toMediaType()))
                .build()
            val request = Request.Builder().url("$spaceUrl/gradio_api/upload").post(requestBody).build()
            val response = apiClient.newCall(request).execute()
            if (response.isSuccessful) gson.fromJson(response.body?.string(), JsonArray::class.java)?.get(0)?.asString else null
        } catch (e: Exception) { null }
    }

    private fun extractImageUrl(sseResponse: String): String? {
        val urlPatterns = listOf(
            "\"url\"\\s*:\\s*\"(https?://[^\"]+)\"".toRegex(),
            "https?://[^\"]+\\.(?:png|jpg|jpeg|webp)".toRegex()
        )
        for (pattern in urlPatterns) {
            val match = pattern.find(sseResponse) ?: continue
            val url = if (pattern.pattern.startsWith("\"url\"")) match.groupValues[1] else match.value
            if (url.contains("file=") || url.contains("/file/") || url.endsWith(".png") || url.endsWith(".jpg")) return url
        }
        val dataLines = sseResponse.lines().filter { it.startsWith("data:") }
        for (dataLine in dataLines) {
            try {
                val jsonArray = gson.fromJson(dataLine.substringAfter("data:").trim(), JsonArray::class.java) ?: continue
                if (jsonArray.size() > 0 && jsonArray.get(0).isJsonObject) {
                    val obj = jsonArray.get(0).asJsonObject
                    obj?.get("url")?.asString?.let { return it }
                    obj?.get("path")?.asString?.let { if (it.startsWith("http")) return it }
                }
            } catch (e: Exception) { continue }
        }
        return null
    }

    private fun downloadImage(url: String, designName: String): String {
        val outputDir = File(context.filesDir, "results"); outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.png")
        val connection = URL(url).openConnection()
        connection.connectTimeout = 20000; connection.readTimeout = 20000
        connection.connect()
        connection.getInputStream().use { input -> FileOutputStream(outputFile).use { output -> input.copyTo(output) } }
        return outputFile.absolutePath
    }

    private fun loadImageBytes(uriString: String): ByteArray? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") File(uri.path ?: return null).readBytes()
            else if (uri.scheme == "content") context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            else File(uriString).takeIf { it.exists() }?.readBytes()
        } catch (e: Exception) { null }
    }

    private fun makeResult(request: TryOnRequest, imagePath: String) = TryOnResult(
        id = UUID.randomUUID().toString(), resultImageUri = imagePath,
        personPhotoUri = request.personPhotoUri, clothPhotoUri = request.clothPhotoUri,
        designName = request.design.name, timestamp = System.currentTimeMillis()
    )

    override suspend fun saveResult(result: TryOnResult) {
        val current = localDataSource.getResults().first().toMutableList(); current.add(0, result); localDataSource.saveResults(current)
    }
    override fun getSavedResults(): Flow<List<TryOnResult>> = localDataSource.getResults()
    override suspend fun deleteResult(id: String) {
        val current = localDataSource.getResults().first().toMutableList(); current.removeAll { it.id == id }; localDataSource.saveResults(current)
    }
    override suspend fun saveApiToken(token: String) = localDataSource.saveApiToken(token)
    override suspend fun getApiToken(): String = localDataSource.getApiToken()
}
