package com.elvis.composekline.sdk.core

sealed interface IndicatorSpec {
    val id: String
    val displayName: String

    sealed interface Main : IndicatorSpec
    sealed interface Sub : IndicatorSpec

    data object Candles : Main {
        override val id: String = "candles"
        override val displayName: String = "Candles"
    }

    data class MovingAverage(val period: Int) : Main {
        override val id: String = "ma_$period"
        override val displayName: String = "MA$period"
    }

    data class ExponentialMovingAverage(val period: Int) : Main {
        override val id: String = "ema_$period"
        override val displayName: String = "EMA$period"
    }

    data class BollingerBands(
        val period: Int = 20,
        val multiplier: Float = 2f
    ) : Main {
        override val id: String = "boll_${period}_${multiplier}"
        override val displayName: String = "BOLL"
    }

    data class Volume(val maPeriods: IntArray = intArrayOf(5, 10)) : Sub {
        override val id: String = "volume_${maPeriods.joinToString("_")}"
        override val displayName: String = "VOL"
    }

    data class Macd(
        val fastPeriod: Int = 12,
        val slowPeriod: Int = 26,
        val signalPeriod: Int = 9
    ) : Sub {
        override val id: String = "macd_${fastPeriod}_${slowPeriod}_$signalPeriod"
        override val displayName: String = "MACD"
    }

    data class Rsi(val periods: IntArray = intArrayOf(6, 12, 24)) : Sub {
        override val id: String = "rsi_${periods.joinToString("_")}"
        override val displayName: String = "RSI"
    }
}
