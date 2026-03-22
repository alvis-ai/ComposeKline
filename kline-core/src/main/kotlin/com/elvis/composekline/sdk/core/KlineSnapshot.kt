package com.elvis.composekline.sdk.core

enum class IndicatorPane {
    MAIN,
    VOLUME,
    SUB
}

data class CandleDataset(
    val timeMillis: LongArray,
    val open: FloatArray,
    val high: FloatArray,
    val low: FloatArray,
    val close: FloatArray,
    val volume: FloatArray,
    val isClosed: BooleanArray,
    val size: Int
) {
    fun entryAt(index: Int): CandleEntry = CandleEntry(
        timeMillis = timeMillis[index],
        open = open[index],
        high = high[index],
        low = low[index],
        close = close[index],
        volume = volume[index],
        isClosed = isClosed[index]
    )

    companion object {
        val EMPTY = CandleDataset(
            timeMillis = LongArray(0),
            open = FloatArray(0),
            high = FloatArray(0),
            low = FloatArray(0),
            close = FloatArray(0),
            volume = FloatArray(0),
            isClosed = BooleanArray(0),
            size = 0
        )
    }
}

data class IndicatorLine(
    val key: String,
    val label: String,
    val values: FloatArray
)

data class IndicatorSeries(
    val spec: IndicatorSpec,
    val pane: IndicatorPane,
    val lines: List<IndicatorLine> = emptyList(),
    val histogram: FloatArray? = null
)

data class PriceBounds(
    val min: Float,
    val max: Float
) {
    companion object {
        val EMPTY = PriceBounds(0f, 0f)
    }
}

/**
 * Crosshair payload emitted by the chart layer.
 *
 * SDK consumers can use this payload to render their own quote panel,
 * marker overlay, floating tooltip, or any custom interaction UI.
 */
data class CrosshairInfo(
    val index: Int,
    val timeMillis: Long,
    val price: Float,
    val candle: CandleEntry
)

data class KlineSnapshot(
    val candles: CandleDataset = CandleDataset.EMPTY,
    val indicators: List<IndicatorSeries> = emptyList(),
    val latestPrice: Float = 0f,
    val priceChangePercent: Float = 0f,
    val priceBounds: PriceBounds = PriceBounds.EMPTY,
    val volumeBounds: PriceBounds = PriceBounds.EMPTY,
    val subBounds: PriceBounds = PriceBounds.EMPTY,
    val defaultVisibleCount: Int = 120
)
