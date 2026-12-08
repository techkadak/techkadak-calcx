package com.calcx.app.calc

import kotlinx.serialization.Serializable

@Serializable
data class CalcHistoryEntity(
    val id: Long = 0,
    val expression: String,
    val result: String,
    val timestamp: Long = System.currentTimeMillis()
)
