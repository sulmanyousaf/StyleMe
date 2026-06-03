package com.styleme.app.di

import com.styleme.app.data.repository.AuthRepositoryImpl
import com.styleme.app.data.repository.TryOnRepositoryImpl
import com.styleme.app.domain.repository.AuthRepository
import com.styleme.app.domain.repository.TryOnRepository
import com.styleme.app.domain.usecase.GetDesignsUseCase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindTryOnRepository(impl: TryOnRepositoryImpl): TryOnRepository

    companion object {
        @Provides
        @Singleton
        fun provideGetDesignsUseCase(): GetDesignsUseCase = GetDesignsUseCase()
    }
}
