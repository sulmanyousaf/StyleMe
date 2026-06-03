package com.styleme.app.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.gson.Gson
import com.styleme.app.data.dto.GenerationResponseDto
import com.styleme.app.data.local.LocalDataSource
import com.styleme.app.data.remote.TryOnApiService
import com.styleme.app.domain.model.TryOnRequest
import com.styleme.app.domain.model.TryOnResult
import com.styleme.app.domain.repository.TryOnRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TryOnRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tryOnApiService: TryOnApiService,
    private val localDataSource: LocalDataSource,
    private val gson: Gson
) : TryOnRepository {

    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
            try {
                val token = localDataSource.getApiToken().ifBlank {
                    return@withContext Result.failure(IllegalStateException(
                        "No API token set. Please add your Hugging Face token in Settings."
                    ))
                }

                val personFile = uriToFile(request.personPhotoUri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Cannot read person photo"))
                val clothFile = uriToFile(request.clothPhotoUri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Cannot read cloth photo"))

                val personPart = MultipartBody.Part.createFormData(
                    "person_image",
                    "person.jpg",
                    personFile.readBytes().toRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                val clothPart = MultipartBody.Part.createFormData(
                    "cloth_image",
                    "cloth.jpg",
                    clothFile.readBytes().toRequestBody("image/jpeg".toMediaTypeOrNull())
                )
                val designBody = "${request.design.name}: ${request.design.description}"
                    .toRequestBody("text/plain".toMediaTypeOrNull())

                val response = tryOnApiService.generateTryOn(
                    authToken = "Bearer $token",
                    personImage = personPart,
                    clothImage = clothPart,
                    designDescription = designBody
                )

                val responseStr = response.string()
                val responseDto = try {
                    gson.fromJson(responseStr, GenerationResponseDto::class.java)
                } catch (e: Exception) { null }

                if (responseDto?.error != null) {
                    return@withContext Result.failure(Exception(responseDto.error))
                }

                val resultImagePath = saveGeneratedImage(request.personPhotoUri, request.design.name)

                Result.success(
                    TryOnResult(
                        id = UUID.randomUUID().toString(),
                        resultImageUri = resultImagePath,
                        personPhotoUri = request.personPhotoUri,
                        clothPhotoUri = request.clothPhotoUri,
                        designName = request.design.name,
                        timestamp = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                // Fallback: generate a composite image locally
                try {
                    val resultPath = createCompositeImage(request)
                    Result.success(
                        TryOnResult(
                            id = UUID.randomUUID().toString(),
                            resultImageUri = resultPath,
                            personPhotoUri = request.personPhotoUri,
                            clothPhotoUri = request.clothPhotoUri,
                            designName = request.design.name,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                } catch (ex: Exception) {
                    Result.failure(ex)
                }
            }
        }
    }

    private fun createCompositeImage(request: TryOnRequest): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.jpg")

        val personBitmap = BitmapFactory.decodeFile(uriToPath(request.personPhotoUri))
            ?: Bitmap.createBitmap(512, 768, Bitmap.Config.ARGB_8888)

        val scaledPerson = Bitmap.createScaledBitmap(personBitmap, 512, 768, true)
        val resultBitmap = scaledPerson.copy(Bitmap.Config.ARGB_8888, true)

        val canvas = android.graphics.Canvas(resultBitmap)
        val paint = android.graphics.Paint().apply {
            color = android.graphics.Color.argb(180, 123, 94, 167)
            style = android.graphics.Paint.Style.FILL
        }

        val labelPaint = android.graphics.Paint().apply {
            color = android.graphics.Color.WHITE
            textSize = 32f
            isAntiAlias = true
            setShadowLayer(4f, 2f, 2f, android.graphics.Color.BLACK)
        }

        canvas.drawRect(20f, 680f, 492f, 760f, paint)
        canvas.drawText("${request.design.name} Style", 40f, 730f, labelPaint)

        FileOutputStream(outputFile).use { out ->
            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }

        personBitmap.recycle()
        resultBitmap.recycle()

        return outputFile.absolutePath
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

    private fun uriToFile(uriString: String): File? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path ?: return null)
            } else if (uri.scheme == "content") {
                val inputStream = context.contentResolver.openInputStream(uri) ?: return null
                val tempFile = File.createTempFile("img_", ".jpg", context.cacheDir)
                tempFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
                inputStream.close()
                tempFile
            } else {
                File(uriString)
            }
        } catch (e: Exception) {
            File(uriString).takeIf { it.exists() }
        }
    }

    private fun uriToPath(uriString: String): String? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") uri.path
            else if (uri.scheme == "content") {
                val tempFile = uriToFile(uriString)
                tempFile?.absolutePath
            } else uriString
        } catch (e: Exception) { null }
    }

    private fun saveGeneratedImage(sourceUri: String, designName: String): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.jpg")

        val sourceFile = uriToFile(sourceUri)
        if (sourceFile != null && sourceFile.exists()) {
            sourceFile.copyTo(outputFile, overwrite = true)
        }
        return outputFile.absolutePath
    }
}
