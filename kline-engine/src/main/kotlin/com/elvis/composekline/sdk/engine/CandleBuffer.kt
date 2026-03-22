package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.CandleDataset
import com.elvis.composekline.sdk.core.CandleEntry
import kotlin.math.max

internal class CandleBuffer(initialCapacity: Int = 256) {
    private var head = 0
    private var capacity = max(16, initialCapacity)

    private var timeMillis = LongArray(capacity)
    private var open = FloatArray(capacity)
    private var high = FloatArray(capacity)
    private var low = FloatArray(capacity)
    private var close = FloatArray(capacity)
    private var volume = FloatArray(capacity)
    private var isClosed = BooleanArray(capacity)

    var size: Int = 0
        private set

    val lastIndex: Int
        get() = size - 1

    fun capacity(): Int = capacity

    fun setHistory(entries: List<CandleEntry>) {
        ensureCapacity(entries.size)
        head = 0
        size = entries.size
        for (index in entries.indices) {
            val entry = entries[index]
            timeMillis[index] = entry.timeMillis
            open[index] = entry.open
            high[index] = entry.high
            low[index] = entry.low
            close[index] = entry.close
            volume[index] = entry.volume
            isClosed[index] = entry.isClosed
        }
    }

    fun append(entry: CandleEntry) {
        ensureCapacity(size + 1)
        val physical = physicalIndex(size)
        timeMillis[physical] = entry.timeMillis
        open[physical] = entry.open
        high[physical] = entry.high
        low[physical] = entry.low
        close[physical] = entry.close
        volume[physical] = entry.volume
        isClosed[physical] = entry.isClosed
        size += 1
    }

    fun updateLast(entry: CandleEntry) {
        if (size == 0) {
            append(entry)
            return
        }
        val physical = physicalIndex(lastIndex)
        timeMillis[physical] = entry.timeMillis
        open[physical] = entry.open
        high[physical] = entry.high
        low[physical] = entry.low
        close[physical] = entry.close
        volume[physical] = entry.volume
        isClosed[physical] = entry.isClosed
    }

    fun entryAt(index: Int): CandleEntry = CandleEntry(
        timeMillis = timeAt(index),
        open = openAt(index),
        high = highAt(index),
        low = lowAt(index),
        close = closeAt(index),
        volume = volumeAt(index),
        isClosed = isClosedAt(index)
    )

    fun timeAt(index: Int): Long = timeMillis[physicalIndex(index)]
    fun openAt(index: Int): Float = open[physicalIndex(index)]
    fun highAt(index: Int): Float = high[physicalIndex(index)]
    fun lowAt(index: Int): Float = low[physicalIndex(index)]
    fun closeAt(index: Int): Float = close[physicalIndex(index)]
    fun volumeAt(index: Int): Float = volume[physicalIndex(index)]
    fun isClosedAt(index: Int): Boolean = isClosed[physicalIndex(index)]

    fun copyToDataset(): CandleDataset {
        val outTime = LongArray(size)
        val outOpen = FloatArray(size)
        val outHigh = FloatArray(size)
        val outLow = FloatArray(size)
        val outClose = FloatArray(size)
        val outVolume = FloatArray(size)
        val outClosed = BooleanArray(size)
        for (index in 0 until size) {
            val physical = physicalIndex(index)
            outTime[index] = timeMillis[physical]
            outOpen[index] = open[physical]
            outHigh[index] = high[physical]
            outLow[index] = low[physical]
            outClose[index] = close[physical]
            outVolume[index] = volume[physical]
            outClosed[index] = isClosed[physical]
        }
        return CandleDataset(
            timeMillis = outTime,
            open = outOpen,
            high = outHigh,
            low = outLow,
            close = outClose,
            volume = outVolume,
            isClosed = outClosed,
            size = size
        )
    }

    private fun ensureCapacity(required: Int) {
        if (required <= capacity) return
        var nextCapacity = capacity
        while (nextCapacity < required) {
            nextCapacity *= 2
        }
        val newTimeMillis = LongArray(nextCapacity)
        val newOpen = FloatArray(nextCapacity)
        val newHigh = FloatArray(nextCapacity)
        val newLow = FloatArray(nextCapacity)
        val newClose = FloatArray(nextCapacity)
        val newVolume = FloatArray(nextCapacity)
        val newClosed = BooleanArray(nextCapacity)
        for (index in 0 until size) {
            val physical = physicalIndex(index)
            newTimeMillis[index] = timeMillis[physical]
            newOpen[index] = open[physical]
            newHigh[index] = high[physical]
            newLow[index] = low[physical]
            newClose[index] = close[physical]
            newVolume[index] = volume[physical]
            newClosed[index] = isClosed[physical]
        }
        head = 0
        capacity = nextCapacity
        timeMillis = newTimeMillis
        open = newOpen
        high = newHigh
        low = newLow
        close = newClose
        volume = newVolume
        isClosed = newClosed
    }

    private fun physicalIndex(logicalIndex: Int): Int = (head + logicalIndex) % capacity
}
