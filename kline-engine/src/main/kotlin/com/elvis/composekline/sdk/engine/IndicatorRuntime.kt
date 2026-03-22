package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.IndicatorLine
import com.elvis.composekline.sdk.core.IndicatorPane
import com.elvis.composekline.sdk.core.IndicatorSeries
import com.elvis.composekline.sdk.core.IndicatorSet
import com.elvis.composekline.sdk.core.IndicatorSpec
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

internal abstract class IndicatorRuntime(
    val spec: IndicatorSpec,
    private val pane: IndicatorPane
) {
    abstract fun recalculate(buffer: CandleBuffer)
    open fun onAppend(buffer: CandleBuffer, index: Int) = recalculate(buffer)
    open fun onUpdateLast(buffer: CandleBuffer, index: Int) = recalculate(buffer)
    abstract fun ensureCapacity(capacity: Int)
    abstract fun toSeries(): IndicatorSeries

    protected fun series(
        lines: List<IndicatorLine> = emptyList(),
        histogram: FloatArray? = null
    ) = IndicatorSeries(
        spec = spec,
        pane = pane,
        lines = lines,
        histogram = histogram
    )
}

internal object IndicatorRuntimeFactory {
    fun create(set: IndicatorSet): List<IndicatorRuntime> {
        val main = set.main.mapNotNull(::createMain)
        val sub = set.sub.mapNotNull(::createSub)
        return main + sub
    }

    private fun createMain(spec: IndicatorSpec.Main): IndicatorRuntime? = when (spec) {
        IndicatorSpec.Candles -> null
        is IndicatorSpec.MovingAverage -> MovingAverageRuntime(spec, Source.Close, IndicatorPane.MAIN)
        is IndicatorSpec.ExponentialMovingAverage -> EmaRuntime(spec, Source.Close, IndicatorPane.MAIN)
        is IndicatorSpec.BollingerBands -> BollingerRuntime(spec)
    }

    private fun createSub(spec: IndicatorSpec.Sub): IndicatorRuntime? = when (spec) {
        is IndicatorSpec.Volume -> VolumeRuntime(spec)
        is IndicatorSpec.Macd -> MacdRuntime(spec)
        is IndicatorSpec.Rsi -> RsiRuntime(spec)
    }
}

private enum class Source {
    Close,
    Volume
}

private class MovingAverageRuntime(
    spec: IndicatorSpec.MovingAverage,
    private val source: Source,
    pane: IndicatorPane
) : IndicatorRuntime(spec, pane) {
    private val period = spec.period
    private var values = FloatArray(0)
    private var rollingSum = 0f

    override fun ensureCapacity(capacity: Int) {
        if (values.size < capacity) {
            values = values.copyOf(capacity)
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        rollingSum = 0f
        for (index in 0 until buffer.size) {
            val value = source.valueAt(buffer, index)
            rollingSum += value
            if (index >= period) {
                rollingSum -= source.valueAt(buffer, index - period)
            }
            val count = minOf(period, index + 1)
            values[index] = rollingSum / count
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val value = source.valueAt(buffer, index)
        rollingSum += value
        if (index >= period) {
            rollingSum -= source.valueAt(buffer, index - period)
        }
        val count = minOf(period, index + 1)
        values[index] = rollingSum / count
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val start = max(0, index - period + 1)
        var sum = 0f
        for (cursor in start..index) {
            sum += source.valueAt(buffer, cursor)
        }
        values[index] = sum / (index - start + 1)
        rollingSum = sum
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = listOf(
            IndicatorLine(
                key = spec.id,
                label = spec.displayName,
                values = values
            )
        )
    )
}

private class VolumeRuntime(spec: IndicatorSpec.Volume) : IndicatorRuntime(spec, IndicatorPane.VOLUME) {
    private val periods = spec.maPeriods.toList()
    private var lines = periods.map { FloatArray(0) }.toMutableList()
    private var rollingSums = FloatArray(periods.size)

    override fun ensureCapacity(capacity: Int) {
        for (index in lines.indices) {
            if (lines[index].size < capacity) {
                lines[index] = lines[index].copyOf(capacity)
            }
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        rollingSums = FloatArray(periods.size)
        for (index in 0 until buffer.size) {
            val volume = buffer.volumeAt(index)
            for (lineIndex in periods.indices) {
                val period = periods[lineIndex]
                rollingSums[lineIndex] += volume
                if (index >= period) {
                    rollingSums[lineIndex] -= buffer.volumeAt(index - period)
                }
                lines[lineIndex][index] = rollingSums[lineIndex] / minOf(period, index + 1)
            }
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val volume = buffer.volumeAt(index)
        for (lineIndex in periods.indices) {
            val period = periods[lineIndex]
            rollingSums[lineIndex] += volume
            if (index >= period) {
                rollingSums[lineIndex] -= buffer.volumeAt(index - period)
            }
            lines[lineIndex][index] = rollingSums[lineIndex] / minOf(period, index + 1)
        }
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        for (lineIndex in periods.indices) {
            val period = periods[lineIndex]
            val start = max(0, index - period + 1)
            var sum = 0f
            for (cursor in start..index) {
                sum += buffer.volumeAt(cursor)
            }
            lines[lineIndex][index] = sum / (index - start + 1)
            rollingSums[lineIndex] = sum
        }
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = periods.mapIndexed { index, period ->
            IndicatorLine(
                key = "vol_ma_$period",
                label = "MA$period",
                values = lines[index]
            )
        }
    )
}

private class EmaRuntime(
    spec: IndicatorSpec.ExponentialMovingAverage,
    private val source: Source,
    pane: IndicatorPane
) : IndicatorRuntime(spec, pane) {
    private val period = spec.period
    private val alpha = 2f / (period + 1)
    private var values = FloatArray(0)

    override fun ensureCapacity(capacity: Int) {
        if (values.size < capacity) {
            values = values.copyOf(capacity)
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        for (index in 0 until buffer.size) {
            val value = source.valueAt(buffer, index)
            values[index] = if (index == 0) {
                value
            } else {
                values[index - 1] + alpha * (value - values[index - 1])
            }
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val value = source.valueAt(buffer, index)
        values[index] = if (index == 0) {
            value
        } else {
            values[index - 1] + alpha * (value - values[index - 1])
        }
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val value = source.valueAt(buffer, index)
        values[index] = if (index == 0) {
            value
        } else {
            values[index - 1] + alpha * (value - values[index - 1])
        }
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = listOf(
            IndicatorLine(
                key = spec.id,
                label = spec.displayName,
                values = values
            )
        )
    )
}

private class BollingerRuntime(
    spec: IndicatorSpec.BollingerBands
) : IndicatorRuntime(spec, IndicatorPane.MAIN) {
    private val period = spec.period
    private val multiplier = spec.multiplier
    private var middle = FloatArray(0)
    private var upper = FloatArray(0)
    private var lower = FloatArray(0)
    private var rollingSum = 0f
    private var rollingSquareSum = 0f

    override fun ensureCapacity(capacity: Int) {
        if (middle.size < capacity) {
            middle = middle.copyOf(capacity)
            upper = upper.copyOf(capacity)
            lower = lower.copyOf(capacity)
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        rollingSum = 0f
        rollingSquareSum = 0f
        for (index in 0 until buffer.size) {
            val close = buffer.closeAt(index)
            rollingSum += close
            rollingSquareSum += close.pow(2)
            if (index >= period) {
                val dropped = buffer.closeAt(index - period)
                rollingSum -= dropped
                rollingSquareSum -= dropped.pow(2)
            }
            updateBand(index, minOf(period, index + 1))
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val close = buffer.closeAt(index)
        rollingSum += close
        rollingSquareSum += close.pow(2)
        if (index >= period) {
            val dropped = buffer.closeAt(index - period)
            rollingSum -= dropped
            rollingSquareSum -= dropped.pow(2)
        }
        updateBand(index, minOf(period, index + 1))
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val start = max(0, index - period + 1)
        var sum = 0f
        var squareSum = 0f
        for (cursor in start..index) {
            val close = buffer.closeAt(cursor)
            sum += close
            squareSum += close.pow(2)
        }
        rollingSum = sum
        rollingSquareSum = squareSum
        updateBand(index, index - start + 1)
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = listOf(
            IndicatorLine("boll_mid", "MID", middle),
            IndicatorLine("boll_upper", "UP", upper),
            IndicatorLine("boll_lower", "LOW", lower)
        )
    )

    private fun updateBand(index: Int, count: Int) {
        val mean = rollingSum / count
        val variance = (rollingSquareSum / count) - mean.pow(2)
        val deviation = sqrt(variance.coerceAtLeast(0f))
        middle[index] = mean
        upper[index] = mean + multiplier * deviation
        lower[index] = mean - multiplier * deviation
    }
}

private class RsiRuntime(spec: IndicatorSpec.Rsi) : IndicatorRuntime(spec, IndicatorPane.SUB) {
    private val periods = spec.periods.toList()
    private var values = periods.map { FloatArray(0) }.toMutableList()
    private var avgGains = periods.map { FloatArray(0) }.toMutableList()
    private var avgLosses = periods.map { FloatArray(0) }.toMutableList()

    override fun ensureCapacity(capacity: Int) {
        for (index in periods.indices) {
            if (values[index].size < capacity) {
                values[index] = values[index].copyOf(capacity)
                avgGains[index] = avgGains[index].copyOf(capacity)
                avgLosses[index] = avgLosses[index].copyOf(capacity)
            }
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        for (periodIndex in periods.indices) {
            val period = periods[periodIndex]
            if (buffer.size == 0) continue
            values[periodIndex][0] = 50f
            avgGains[periodIndex][0] = 0f
            avgLosses[periodIndex][0] = 0f
            var seedGain = 0f
            var seedLoss = 0f
            for (index in 1 until buffer.size) {
                val delta = buffer.closeAt(index) - buffer.closeAt(index - 1)
                val gain = delta.coerceAtLeast(0f)
                val loss = (-delta).coerceAtLeast(0f)
                when {
                    index < period -> {
                        seedGain += gain
                        seedLoss += loss
                        values[periodIndex][index] = 50f
                        avgGains[periodIndex][index] = 0f
                        avgLosses[periodIndex][index] = 0f
                    }
                    index == period -> {
                        val averageGain = (seedGain + gain) / period
                        val averageLoss = (seedLoss + loss) / period
                        avgGains[periodIndex][index] = averageGain
                        avgLosses[periodIndex][index] = averageLoss
                        values[periodIndex][index] = calculateRsi(averageGain, averageLoss)
                    }
                    else -> {
                        val averageGain = ((avgGains[periodIndex][index - 1] * (period - 1)) + gain) / period
                        val averageLoss = ((avgLosses[periodIndex][index - 1] * (period - 1)) + loss) / period
                        avgGains[periodIndex][index] = averageGain
                        avgLosses[periodIndex][index] = averageLoss
                        values[periodIndex][index] = calculateRsi(averageGain, averageLoss)
                    }
                }
            }
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        for (periodIndex in periods.indices) {
            val period = periods[periodIndex]
            if (index <= period) {
                recalculate(buffer)
                return
            }
            val delta = buffer.closeAt(index) - buffer.closeAt(index - 1)
            val gain = delta.coerceAtLeast(0f)
            val loss = (-delta).coerceAtLeast(0f)
            val averageGain = ((avgGains[periodIndex][index - 1] * (period - 1)) + gain) / period
            val averageLoss = ((avgLosses[periodIndex][index - 1] * (period - 1)) + loss) / period
            avgGains[periodIndex][index] = averageGain
            avgLosses[periodIndex][index] = averageLoss
            values[periodIndex][index] = calculateRsi(averageGain, averageLoss)
        }
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        for (periodIndex in periods.indices) {
            val period = periods[periodIndex]
            if (index <= period) {
                recalculate(buffer)
                return
            }
            val delta = buffer.closeAt(index) - buffer.closeAt(index - 1)
            val gain = delta.coerceAtLeast(0f)
            val loss = (-delta).coerceAtLeast(0f)
            val averageGain = ((avgGains[periodIndex][index - 1] * (period - 1)) + gain) / period
            val averageLoss = ((avgLosses[periodIndex][index - 1] * (period - 1)) + loss) / period
            avgGains[periodIndex][index] = averageGain
            avgLosses[periodIndex][index] = averageLoss
            values[periodIndex][index] = calculateRsi(averageGain, averageLoss)
        }
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = periods.mapIndexed { index, period ->
            IndicatorLine(
                key = "rsi_$period",
                label = "RSI$period",
                values = values[index]
            )
        }
    )

    private fun calculateRsi(avgGain: Float, avgLoss: Float): Float {
        if (avgLoss == 0f) return 100f
        val relativeStrength = avgGain / avgLoss
        return 100f - (100f / (1f + relativeStrength))
    }
}

private class MacdRuntime(spec: IndicatorSpec.Macd) : IndicatorRuntime(spec, IndicatorPane.SUB) {
    private val fastPeriod = spec.fastPeriod
    private val slowPeriod = spec.slowPeriod
    private val signalPeriod = spec.signalPeriod
    private val fastAlpha = 2f / (fastPeriod + 1)
    private val slowAlpha = 2f / (slowPeriod + 1)
    private val signalAlpha = 2f / (signalPeriod + 1)

    private var emaFast = FloatArray(0)
    private var emaSlow = FloatArray(0)
    private var dif = FloatArray(0)
    private var dea = FloatArray(0)
    private var histogram = FloatArray(0)

    override fun ensureCapacity(capacity: Int) {
        if (emaFast.size < capacity) {
            emaFast = emaFast.copyOf(capacity)
            emaSlow = emaSlow.copyOf(capacity)
            dif = dif.copyOf(capacity)
            dea = dea.copyOf(capacity)
            histogram = histogram.copyOf(capacity)
        }
    }

    override fun recalculate(buffer: CandleBuffer) {
        ensureCapacity(buffer.capacity())
        for (index in 0 until buffer.size) {
            val close = buffer.closeAt(index)
            if (index == 0) {
                emaFast[index] = close
                emaSlow[index] = close
                dif[index] = 0f
                dea[index] = 0f
                histogram[index] = 0f
            } else {
                emaFast[index] = emaFast[index - 1] + fastAlpha * (close - emaFast[index - 1])
                emaSlow[index] = emaSlow[index - 1] + slowAlpha * (close - emaSlow[index - 1])
                dif[index] = emaFast[index] - emaSlow[index]
                dea[index] = dea[index - 1] + signalAlpha * (dif[index] - dea[index - 1])
                histogram[index] = (dif[index] - dea[index]) * 2f
            }
        }
    }

    override fun onAppend(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val close = buffer.closeAt(index)
        if (index == 0) {
            emaFast[index] = close
            emaSlow[index] = close
            dif[index] = 0f
            dea[index] = 0f
            histogram[index] = 0f
            return
        }
        emaFast[index] = emaFast[index - 1] + fastAlpha * (close - emaFast[index - 1])
        emaSlow[index] = emaSlow[index - 1] + slowAlpha * (close - emaSlow[index - 1])
        dif[index] = emaFast[index] - emaSlow[index]
        dea[index] = dea[index - 1] + signalAlpha * (dif[index] - dea[index - 1])
        histogram[index] = (dif[index] - dea[index]) * 2f
    }

    override fun onUpdateLast(buffer: CandleBuffer, index: Int) {
        ensureCapacity(buffer.capacity())
        val close = buffer.closeAt(index)
        if (index == 0) {
            emaFast[index] = close
            emaSlow[index] = close
            dif[index] = 0f
            dea[index] = 0f
            histogram[index] = 0f
            return
        }
        emaFast[index] = emaFast[index - 1] + fastAlpha * (close - emaFast[index - 1])
        emaSlow[index] = emaSlow[index - 1] + slowAlpha * (close - emaSlow[index - 1])
        dif[index] = emaFast[index] - emaSlow[index]
        dea[index] = dea[index - 1] + signalAlpha * (dif[index] - dea[index - 1])
        histogram[index] = (dif[index] - dea[index]) * 2f
    }

    override fun toSeries(): IndicatorSeries = series(
        lines = listOf(
            IndicatorLine("macd_dif", "DIF", dif),
            IndicatorLine("macd_dea", "DEA", dea)
        ),
        histogram = histogram
    )
}

private fun Source.valueAt(buffer: CandleBuffer, index: Int): Float = when (this) {
    Source.Close -> buffer.closeAt(index)
    Source.Volume -> buffer.volumeAt(index)
}
