package com.calcx.app.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.calcx.app.calc.CalcHistoryEntity
import com.calcx.app.update.UpdateHistoryEntity

@Database(
    entities = [
        CalcHistoryEntity::class,
        UpdateHistoryEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class CalcXDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun updateHistoryDao(): UpdateHistoryDao
}
