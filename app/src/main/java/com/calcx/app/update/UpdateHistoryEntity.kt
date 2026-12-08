package com.calcx.app.update

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "update_history")
data class UpdateHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val previousVersion: String,
    val installedVersion: String,
    val versionCode: Int,
    val channel: String,
    val downloadedAt: Long,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    class Factory {
        fun create(
            previousVersion: String,
            installedVersion: String,
            versionCode: Int,
            channel: UpdateChannel,
            downloadedAt: Long,
            result: UpdateResult
        ) = UpdateHistoryEntity(
            previousVersion = previousVersion,
            installedVersion = installedVersion,
            versionCode = versionCode,
            channel = channel.id,
            downloadedAt = downloadedAt,
            result = result.name
        )
    }
}
