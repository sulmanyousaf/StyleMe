package com.styleme.app.data.repository

import com.styleme.app.data.local.LocalDataSource
import com.styleme.app.domain.model.User
import com.styleme.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val localDataSource: LocalDataSource
) : AuthRepository {

    override suspend fun login(name: String, email: String): Result<User> {
        return try {
            localDataSource.saveUser(name, email)
            Result.success(User(name = name, email = email, isLoggedIn = true))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logout() {
        localDataSource.clearUser()
    }

    override fun getLoggedInUser(): Flow<User?> {
        return localDataSource.getUser()
    }

    override suspend fun isLoggedIn(): Boolean {
        return localDataSource.isLoggedIn()
    }
}
