package com.styleme.app.domain.repository

import com.styleme.app.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(name: String, email: String): Result<User>
    suspend fun logout()
    fun getLoggedInUser(): Flow<User?>
    suspend fun isLoggedIn(): Boolean
}
