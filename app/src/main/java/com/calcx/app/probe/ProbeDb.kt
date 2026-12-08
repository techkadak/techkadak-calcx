package com.calcx.app.probe

import androidx.room.Database
import androidx.room.RoomDatabase
import com.calcx.app.calc.CalcHistoryEntity
import com.calcx.app.data.HistoryDao

/**
 * Temporary diagnostic database to isolate KSP/Room resolution behavior.
 * Will be removed once the root cause is fixed.
 */
@Database(
    entities = [CalcHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class ProbeDb : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
}
