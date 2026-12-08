package com.calcx.app.probe

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Temporary diagnostic database to isolate KSP/Room resolution behavior.
 * Will be removed once the root cause is fixed.
 */
@Database(version = 1, exportSchema = false)
abstract class ProbeDb : RoomDatabase()
