package com.calcx.app.update

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface UpdateHistoryDao {
    @Query("SELECT * FROM update_history ORDER BY timestamp DESC LIMIT 200")
    suspend fun getAll(): List<UpdateHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: UpdateHistoryEntity): Long

    @Query("DELETE FROM update_history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM update_history")
    suspend fun clear()
}
