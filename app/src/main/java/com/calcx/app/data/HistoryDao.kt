package com.calcx.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM calc_history ORDER BY id DESC LIMIT 200")
    fun observeAll(): Flow<List<CalcHistoryEntity>>

    @Query("SELECT * FROM calc_history ORDER BY id DESC LIMIT 200")
    suspend fun getAll(): List<CalcHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CalcHistoryEntity): Long

    @Query("DELETE FROM calc_history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM calc_history")
    suspend fun clear()
}
