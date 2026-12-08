package com.calcx.app.update

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records update attempts (success, cancelled, failed) in persistent history.
 */
@Singleton
class UpdateHistoryRepository @Inject constructor(
    private val store: UpdateHistoryStore
) {
    suspend fun observeAll(): List<UpdateHistoryEntity> = store.getAll()

    suspend fun getAll(): List<UpdateHistoryEntity> = store.getAll()

    suspend fun record(
        previousVersion: String,
        installedVersion: String,
        versionCode: Int,
        channel: UpdateChannel,
        result: UpdateResult
    ) {
        store.insert(
            UpdateHistoryEntity(
                previousVersion = previousVersion,
                installedVersion = installedVersion,
                versionCode = versionCode,
                channel = channel.id,
                downloadedAt = System.currentTimeMillis(),
                result = result.name
            )
        )
    }

    suspend fun clear() = store.clear()
}
