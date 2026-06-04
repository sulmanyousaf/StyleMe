package com.styleme.app.data.repository

import android.content.Context
import android.graphics.*
import android.net.Uri
import com.google.gson.Gson
import com.styleme.app.data.local.LocalDataSource
import com.styleme.app.domain.model.TryOnRequest
import com.styleme.app.domain.model.TryOnResult
import com.styleme.app.domain.repository.TryOnRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TryOnRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val localDataSource: LocalDataSource,
    private val gson: Gson
) : TryOnRepository {

    override suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult> {
        return withContext(Dispatchers.IO) {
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

    private fun createCompositeImage(request: TryOnRequest): String {
        val outputDir = File(context.filesDir, "results")
        outputDir.mkdirs()
        val outputFile = File(outputDir, "result_${UUID.randomUUID()}.jpg")

        // Load person photo
        val personBitmap = loadBitmap(request.personPhotoUri)
            ?: Bitmap.createBitmap(512, 768, Bitmap.Config.ARGB_8888)

        // Load cloth photo
        val clothBitmap = loadBitmap(request.clothPhotoUri)
            ?: Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)

        // Scale person to target size
        val targetW = 600
        val targetH = 900
        val scaledPerson = Bitmap.createScaledBitmap(personBitmap, targetW, targetH, true)
        val resultBitmap = scaledPerson.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(resultBitmap)

        // Draw cloth overlay with transparency in the body area
        val clothOverlay = Bitmap.createScaledBitmap(clothBitmap, targetW - 100, 300, true)
        val overlayPaint = Paint().apply { alpha = 180 }
        canvas.drawBitmap(clothOverlay, 50f, 200f, overlayPaint)

        // Draw design name banner at bottom
        val bannerPaint = Paint().apply {
            color = Color.argb(200, 123, 94, 167)
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        val bannerRect = RectF(0f, targetH - 100f, targetW.toFloat(), targetH.toFloat())
        canvas.drawRoundRect(bannerRect, 0f, 0f, bannerPaint)

        // Draw design name text
        val textPaint = Paint().apply {
            color = Color.WHITE
            textSize = 36f
            isAntiAlias = true
            isFakeBoldText = true
            setShadowLayer(4f, 2f, 2f, Color.BLACK)
        }
        canvas.drawText("${request.design.name}", 30f, targetH - 50f, textPaint)

        // Draw subtitle
        val subtitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 22f
            isAntiAlias = true
            alpha = 200
        }
        canvas.drawText("StyleMe Virtual Try-On", 30f, targetH - 15f, subtitlePaint)

        // Draw top label
        val topBannerPaint = Paint().apply {
            color = Color.argb(180, 15, 52, 96)
            style = Paint.Style.FILL
        }
        canvas.drawRect(0f, 0f, targetW.toFloat(), 50f, topBannerPaint)
        val topTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            isAntiAlias = true
        }
        canvas.drawText("Your Look: ${request.design.name}", 20f, 35f, topTextPaint)

        FileOutputStream(outputFile).use { out ->
            resultBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }

        // Cleanup
        personBitmap.recycle()
        clothBitmap.recycle()
        if (scaledPerson !== personBitmap) scaledPerson.recycle()
        clothOverlay.recycle()
        resultBitmap.recycle()

        return outputFile.absolutePath
    }

    private fun loadBitmap(uriString: String): Bitmap? {
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                BitmapFactory.decodeFile(uri.path)
            } else if (uri.scheme == "content") {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
            } else {
                BitmapFactory.decodeFile(uriString)
            }
        } catch (e: Exception) {
            try {
                BitmapFactory.decodeFile(uriString)
            } catch (e2: Exception) { null }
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
