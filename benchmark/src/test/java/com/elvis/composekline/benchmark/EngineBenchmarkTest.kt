package com.elvis.composekline.benchmark

import com.elvis.composekline.sdk.core.CandleEntry
import com.elvis.composekline.sdk.engine.KlineController
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineBenchmarkTest {
    @Test
    fun loads20kHistoryWithinReasonableBudget() {
        val controller = KlineController()
        val history = buildList(20_000) {
            var price = 52_000f
            repeat(20_000) { index ->
                val close = price + (((index % 13) - 6) * 18f)
                add(
                    CandleEntry(
                        timeMillis = 1_700_000_000_000L + index * 60_000L,
                        open = price,
                        high = maxOf(price, close) + 16f,
                        low = minOf(price, close) - 16f,
                        close = close,
                        volume = 200f + (index % 500),
                        isClosed = true
                    )
                )
                price = close
            }
        }

        val elapsed = measureTimeMillis {
            controller.setHistory(history)
        }

        assertTrue("20k history load took ${elapsed}ms", elapsed < 2_000)
    }
}
