package com.calcx.app.update

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records update attempts (success, cancelled, failed) in local history.
 */
@Singleton
class UpdateHistoryRepository @Inject constructor(
    private val dao: UpdateHistoryDao,
    private val factory: UpdateHistoryEntity.Factory
) {
    fun observeAll(): kotlinx.coroutines.flow.Flow<List<UpdateHistoryEntity>> = dao.observeAll()

    suspend fun getAll(): List<UpdateHistoryEntity> = dao.getAll()

    suspend fun record(
        previousVersion: String,
        installedVersion: String,
        versionCode: Int,
        channel: UpdateChannel,
        result: UpdateResult
    ) {
        dao.insert(
            factory.create(
                previousVersion = previousVersion,
                installedVersion = installedVersion,
                versionCode = versionCode,
                channel = channel,
                downloadedAt = System.currentTimeMillis(),
                result = result
            )
        )
    }

    suspend fun clear() = dao.clear()
}
