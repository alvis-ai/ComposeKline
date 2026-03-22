package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.IndicatorPane
import com.elvis.composekline.sdk.core.IndicatorSet
import com.elvis.composekline.sdk.core.KlineSnapshot
import com.elvis.composekline.sdk.core.PriceBounds
import kotlin.math.abs
import kotlin.math.max

internal class KlineEngine(
    indicatorSet: IndicatorSet = IndicatorSet()
) {
    private val buffer = CandleBuffer()
    private var indicators: List<IndicatorRuntime> = IndicatorRuntimeFactory.create(indicatorSet)
    private var latestSnapshot: KlineSnapshot = KlineSnapshot()

    fun setHistory(entries: List<com.elvis.composekline.sdk.core.CandleEntry>) {
        buffer.setHistory(entries)
        indicators.forEach { runtime ->
            runtime.ensureCapacity(buffer.capacity())
            runtime.recalculate(buffer)
        }
        latestSnapshot = snapshot()
    }

    fun append(entry: com.elvis.composekline.sdk.core.CandleEntry) {
        val newIndex = buffer.size
        buffer.append(entry)
        indicators.forEach { runtime ->
            runtime.ensureCapacity(buffer.capacity())
            runtime.onAppend(buffer, newIndex)
        }
        latestSnapshot = snapshot()
    }

    fun updateLast(entry: com.elvis.composekline.sdk.core.CandleEntry) {
        buffer.updateLast(entry)
        if (buffer.size == 0) {
            latestSnapshot = KlineSnapshot()
            return
        }
        val index = buffer.lastIndex
        indicators.forEach { runtime ->
            runtime.ensureCapacity(buffer.capacity())
            runtime.onUpdateLast(buffer, index)
        }
        latestSnapshot = snapshot()
    }

    fun setIndicators(set: IndicatorSet) {
        indicators = IndicatorRuntimeFactory.create(set)
        indicators.forEach { runtime ->
            runtime.ensureCapacity(buffer.capacity())
            runtime.recalculate(buffer)
        }
        latestSnapshot = snapshot()
    }

    fun snapshot(): KlineSnapshot {
        if (buffer.size == 0) {
            return KlineSnapshot()
        }
        val dataset = buffer.copyToDataset()
        val series = indicators.map { it.toSeries() }
        return KlineSnapshot(
            candles = dataset,
            indicators = series,
            latestPrice = dataset.close[dataset.size - 1],
            priceChangePercent = calculatePriceChangePercent(dataset),
            priceBounds = calculatePriceBounds(dataset),
            volumeBounds = PriceBounds(0f, dataset.volume.maxOrNull() ?: 0f),
            subBounds = calculateSubBounds(series, dataset.size),
            defaultVisibleCount = minOf(120, dataset.size)
        )
    }

    fun latestSnapshot(): KlineSnapshot = latestSnapshot

    private fun calculatePriceChangePercent(dataset: com.elvis.composekline.sdk.core.CandleDataset): Float {
        if (dataset.size < 2) return 0f
        val previousClose = dataset.close[dataset.size - 2]
        if (previousClose == 0f) return 0f
        return ((dataset.close[dataset.size - 1] - previousClose) / previousClose) * 100f
    }

    private fun calculatePriceBounds(dataset: com.elvis.composekline.sdk.core.CandleDataset): PriceBounds {
        var min = Float.MAX_VALUE
        var max = Float.MIN_VALUE
        for (index in 0 until dataset.size) {
            min = minOf(min, dataset.low[index])
            max = maxOf(max, dataset.high[index])
        }
        return PriceBounds(min = min, max = max)
    }

    private fun calculateSubBounds(
        series: List<com.elvis.composekline.sdk.core.IndicatorSeries>,
        size: Int
    ): PriceBounds {
        var min = Float.MAX_VALUE
        var max = Float.MIN_VALUE
        var hasData = false
        series.filter { it.pane == IndicatorPane.SUB }.forEach { indicator ->
            indicator.lines.forEach { line ->
                for (index in 0 until size) {
                    val value = line.values[index]
                    min = minOf(min, value)
                    max = maxOf(max, value)
                    hasData = true
                }
            }
            indicator.histogram?.let { bars ->
                for (index in 0 until size) {
                    val value = bars[index]
                    min = minOf(min, value)
                    max = maxOf(max, value)
                    hasData = true
                }
            }
        }
        if (!hasData) {
            return PriceBounds(0f, 0f)
        }
        if (min == max) {
            val padding = max(abs(max) * 0.1f, 1f)
            return PriceBounds(min - padding, max + padding)
        }
        return PriceBounds(min, max)
    }
}
