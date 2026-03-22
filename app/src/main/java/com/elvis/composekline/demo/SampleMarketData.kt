package com.elvis.composekline.demo

import com.elvis.composekline.sdk.core.CandleEntry
import java.util.Random
import kotlin.math.max

object SampleMarketData {
    fun generateHistory(
        count: Int,
        startTimeMillis: Long,
        intervalMillis: Long,
        seed: Long = 7L
    ): List<CandleEntry> {
        val random = Random(seed)
        val candles = ArrayList<CandleEntry>(count)
        var currentPrice = 64_000f
        repeat(count) { index ->
            val drift = ((random.nextFloat() - 0.48f) * 320f)
            val open = currentPrice
            val close = max(1f, open + drift)
            val high = max(open, close) + random.nextFloat() * 180f
            val low = max(1f, minOf(open, close) - random.nextFloat() * 180f)
            val volume = 180f + random.nextFloat() * 2_200f
            candles += CandleEntry(
                timeMillis = startTimeMillis + intervalMillis * index,
                open = open,
                high = high,
                low = low,
                close = close,
                volume = volume,
                isClosed = true
            )
            currentPrice = close
        }
        return candles
    }

    fun nextCandle(
        last: CandleEntry,
        intervalMillis: Long,
        seed: Long = System.nanoTime()
    ): CandleEntry {
        val random = Random(seed)
        val open = last.close
        val close = max(1f, open + ((random.nextFloat() - 0.5f) * 260f))
        val high = max(open, close) + random.nextFloat() * 120f
        val low = max(1f, minOf(open, close) - random.nextFloat() * 120f)
        return CandleEntry(
            timeMillis = last.timeMillis + intervalMillis,
            open = open,
            high = high,
            low = low,
            close = close,
            volume = 320f + random.nextFloat() * 3_200f,
            isClosed = true
        )
    }

    fun mutateLast(
        last: CandleEntry,
        seed: Long = System.nanoTime()
    ): CandleEntry {
        val random = Random(seed)
        val close = max(1f, last.close + ((random.nextFloat() - 0.5f) * 110f))
        return last.copy(
            high = max(last.high, close + random.nextFloat() * 24f),
            low = max(1f, minOf(last.low, close - random.nextFloat() * 24f)),
            close = close,
            volume = last.volume + random.nextFloat() * 280f,
            isClosed = false
        )
    }
}
