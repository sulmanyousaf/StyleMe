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
        private const val TIMEOUT_SECONDS = 90L
        // CatVTON Space (official, free ZeroGPU)
        private const val CATVTON_URL = "https://zhengchong-catvton.hf.space"
        // IDM-VTON Space (official, free ZeroGPU)
        private const val IDMVTON_URL = "https://yisol-idm-vton.hf.space"
    }

    private val apiClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
            // Try CatVTON first, then IDM-VTON
            val catResult = trySpace("CatVTON", CATVTON_URL, "submit_function", request)
            if (catResult != null && catResult.isSuccess) return@withContext catResult

            val idmResult = trySpace("IDM-VTON", IDMVTON_URL, "tryon", request)
            if (idmResult != null && idmResult.isSuccess) return@withContext idmResult

            Result.failure(Exception("All AI services unavailable. Please check your internet connection and try again."))
        }
    }

    private suspend fun trySpace(
        name: String,
        spaceUrl: String,
        endpoint: String,
        request: TryOnRequest
    ): Result<TryOnResult>? {
        return try {
            withTimeoutOrNull(TIMEOUT_SECONDS * 1000) {
                callGradioSpace(name, spaceUrl, endpoint, request)
            }
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun callGradioSpace(
        name: String,
        spaceUrl: String,
        endpoint: String,
        request: TryOnRequest
    ): Result<TryOnResult> {
        // Step 1: Upload both images
        val personBytes = loadImageBytes(request.personPhotoUri)
            ?: return Result.failure(Exception("Cannot read person photo"))
        val clothBytes = loadImageBytes(request.clothPhotoUri)
            ?: return Result.failure(Exception("Cannot read cloth photo"))

        val personPath = uploadFile(spaceUrl, personBytes, "person.jpg")
            ?: return Result.failure(Exception("$name: upload person failed"))
        val clothPath = uploadFile(spaceUrl, clothBytes, "cloth.jpg")
            ?: return Result.failure(Exception("$name: upload cloth failed"))

        // Step 2: Build prediction payload
        val clothType = when (request.design.clothType) {
            "upper" -> "upper"; "lower" -> "lower"; "overall" -> "overall"
            else -> "upper"
        }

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

        // CatVTON uses EditorData for person_image (with background/layers/composite)
        val personEditorData = if (name == "CatVTON") {
            JsonObject().apply {
                add("background", personFileData)
                add("layers", JsonArray())
                addProperty("composite", null as String?)
            }
        } else {
            personFileData // IDM-VTON uses plain FileData
        }

        val data = JsonArray().apply {
            add(personEditorData)
            add(clothFileData)
            add(clothType) // cloth_type
            add(25)       // num_inference_steps
            add(2.5)      // guidance_scale
            add(-1)       // seed (random)
            if (name == "CatVTON") add("result only") // show_type
        }

        val body = JsonObject().apply {
            add("data", data)
        }.toString()

        // Step 3: Submit to queue
        val submitRequest = Request.Builder()
            .url("$spaceUrl/gradio_api/call/$endpoint")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("Content-Type", "application/json")
            .build()

        val submitResponse = apiClient.newCall(submitRequest).execute()
        if (!submitResponse.isSuccessful) {
            return Result.failure(Exception("$name submit failed: ${submitResponse.code}"))
        }

        val submitJson = gson.fromJson(submitResponse.body?.string(), JsonObject::class.java)
        val eventId = submitJson.get("event_id")?.asString
            ?: return Result.failure(Exception("$name: no event_id"))

        // Step 4: Poll for result
        val resultUrl = "$spaceUrl/gradio_api/call/$endpoint/$eventId"
        var attempts = 0
        val maxAttempts = 40 // 80 seconds max polling

        while (attempts < maxAttempts) {
            delay(2000)
            attempts++

            try {
                val pollRequest = Request.Builder().url(resultUrl).build()
                val pollResponse = apiClient.newCall(pollRequest).execute()
                val responseText = pollResponse.body?.string() ?: continue

                if (responseText.contains("event: complete")) {
                    // Extract image URL from SSE response
                    val imageUrl = extractImageUrl(responseText)
                        ?: return Result.failure(Exception("$name: no image in result"))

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
                }

                if (responseText.contains("event: error")) {
                    return Result.failure(Exception("$name generation failed"))
                }
            } catch (e: Exception) {
                // Network timeout on poll - continue trying
                continue
            }
        }

        return Result.failure(Exception("$name timed out"))
    }

    private fun uploadFile(spaceUrl: String, bytes: ByteArray, filename: String): String? {
        return try {
            val requestBody = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "files",
                    filename,
                    bytes.toRequestBody("image/jpeg".toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url("$spaceUrl/gradio_api/upload")
                .post(requestBody)
                .build()

            val response = apiClient.newCall(request).execute()
            if (response.isSuccessful) {
                val json = gson.fromJson(response.body?.string(), JsonArray::class.java)
                json?.get(0)?.asString
            } else null
        } catch (e: Exception) {
            null
        }
    }

    private fun extractImageUrl(sseResponse: String): String? {
        // Try regex for URL in the response
        val urlPatterns = listOf(
            "https?://[^\"]+\\.(?:png|jpg|jpeg|webp)".toRegex(),
            "\"url\"\\s*:\\s*\"(https?://[^\"]+)\"".toRegex()
        )

        for (pattern in urlPatterns) {
            val match = pattern.find(sseResponse)
            if (match != null) {
                val url = if (pattern.pattern.startsWith("\"url\"")) match.groupValues[1] else match.value
                if (url.contains("file=") || url.contains("/file/") || url.endsWith(".png") || url.endsWith(".jpg")) {
                    return url
                }
            }
        }

        // Try parsing as JSON data line
        val dataLines = sseResponse.lines().filter { it.startsWith("data:") }
        for (dataLine in dataLines) {
            try {
                val dataStr = dataLine.substringAfter("data:").trim()
                val jsonArray = gson.fromJson(dataStr, JsonArray::class.java)
                if (jsonArray != null && jsonArray.size() > 0) {
                    val first = jsonArray.get(0)
                    if (first.isJsonObject) {
                        val url = first.asJsonObject?.get("url")?.asString
                        if (url != null) return url
                        val path = first.asJsonObject?.get("path")?.asString
                        if (path != null && path.startsWith("http")) return path
                    }
                }
            } catch (e: Exception) { continue }
        }
        return null
    }

    private fun downloadImage(url: String, designName: String): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.png")

        val connection = URL(url).openConnection()
        connection.connectTimeout = 20000
        connection.readTimeout = 20000
        connection.connect()
        connection.getInputStream().use { input ->
            FileOutputStream(outputFile).use { output ->
                input.copyTo(output)
            }
        }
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
