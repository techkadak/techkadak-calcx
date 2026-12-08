package com.calcx.app.di

import com.calcx.app.data.HistoryStore
import com.calcx.app.update.UpdateHistoryStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {

    @Provides
    @Singleton
    fun provideHistoryStore(store: HistoryStore): HistoryStore = store

    @Provides
    @Singleton
    fun provideUpdateHistoryStore(store: UpdateHistoryStore): UpdateHistoryStore = store
}
