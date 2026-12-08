package com.calcx.app.update

import kotlinx.serialization.Serializable

@Serializable
data class UpdateHistoryEntity(
    val id: Long = 0,
    val previousVersion: String,
    val installedVersion: String,
    val versionCode: Int,
    val channel: String,
    val downloadedAt: Long,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
)
