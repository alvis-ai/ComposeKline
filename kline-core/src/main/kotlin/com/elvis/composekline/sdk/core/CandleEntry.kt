package com.elvis.composekline.sdk.core

data class CandleEntry(
    val timeMillis: Long,
    val open: Float,
    val high: Float,
    val low: Float,
    val close: Float,
    val volume: Float,
    val isClosed: Boolean = true
)
