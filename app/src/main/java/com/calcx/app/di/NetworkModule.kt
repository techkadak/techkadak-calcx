package com.calcx.app.di

import com.calcx.app.data.ApkStore
import com.calcx.app.update.UpdateManifestVerifier
import com.calcx.app.update.UpdateSettingsRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideOkHttp(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        return OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideApkStore(): ApkStore {
        // ApkStore lives in the data package and handles the cache directory.
        return ApkStore()
    }

    @Provides
    fun provideManifestVerifier(): UpdateManifestVerifier = UpdateManifestVerifier()

    @Provides
    fun provideUpdateSettingsRepository(): UpdateSettingsRepository = UpdateSettingsRepository()
}
