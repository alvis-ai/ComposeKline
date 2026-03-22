package com.elvis.composekline.sdk.core

enum class KlinePeriod(val durationMillis: Long) {
    MINUTE_1(60_000L),
    MINUTE_5(5 * 60_000L),
    MINUTE_15(15 * 60_000L),
    HOUR_1(60 * 60_000L),
    HOUR_4(4 * 60 * 60_000L),
    DAY_1(24 * 60 * 60_000L)
}
