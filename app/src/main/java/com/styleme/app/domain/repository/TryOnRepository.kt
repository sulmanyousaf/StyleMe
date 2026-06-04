package com.styleme.app.domain.repository

import com.styleme.app.domain.model.TryOnRequest
import com.styleme.app.domain.model.TryOnResult
import kotlinx.coroutines.flow.Flow

interface TryOnRepository {
    suspend fun generateTryOn(request: TryOnRequest): Result<TryOnResult>
    suspend fun saveResult(result: TryOnResult)
    fun getSavedResults(): Flow<List<TryOnResult>>
    suspend fun deleteResult(id: String)
    suspend fun saveApiToken(token: String)
    suspend fun getApiToken(): String
    suspend fun checkServerHealth(url: String): Boolean
}
