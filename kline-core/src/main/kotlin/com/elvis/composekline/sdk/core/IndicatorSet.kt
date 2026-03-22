package com.elvis.composekline.sdk.core

data class IndicatorSet(
    val main: List<IndicatorSpec.Main> = defaultMain(),
    val sub: List<IndicatorSpec.Sub> = defaultSub()
) {
    companion object {
        fun defaultMain(): List<IndicatorSpec.Main> = listOf(
            IndicatorSpec.Candles,
            IndicatorSpec.MovingAverage(5),
            IndicatorSpec.MovingAverage(10),
            IndicatorSpec.MovingAverage(20),
            IndicatorSpec.MovingAverage(60),
            IndicatorSpec.ExponentialMovingAverage(7),
            IndicatorSpec.ExponentialMovingAverage(25),
            IndicatorSpec.ExponentialMovingAverage(99),
            IndicatorSpec.BollingerBands()
        )

        fun defaultSub(): List<IndicatorSpec.Sub> = listOf(
            IndicatorSpec.Volume(),
            IndicatorSpec.Macd(),
            IndicatorSpec.Rsi()
        )
    }
}
