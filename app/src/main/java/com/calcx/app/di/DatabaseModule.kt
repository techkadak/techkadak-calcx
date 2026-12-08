package com.calcx.app.di

import android.content.Context
import androidx.room.Room
import com.calcx.app.data.CalcXDatabase
import com.calcx.app.data.HistoryDao
import com.calcx.app.update.UpdateHistoryDao
import com.calcx.app.update.UpdateHistoryEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CalcXDatabase =
        Room.databaseBuilder(context, CalcXDatabase::class.java, "calcx.db")
            .fallbackToDestructiveMigration(false)
            .build()

    @Provides
    fun provideHistoryDao(db: CalcXDatabase): HistoryDao = db.historyDao()

    @Provides
    fun provideUpdateHistoryDao(db: CalcXDatabase): UpdateHistoryDao = db.updateHistoryDao()

    @Provides
    fun provideUpdateHistoryEntityFactory(): UpdateHistoryEntity.Factory = UpdateHistoryEntity.Factory()
}
