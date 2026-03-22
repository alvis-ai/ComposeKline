package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.CandleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CandleBufferTest {
    @Test
    fun setHistory_append_updateLast_and_expandWorkTogether() {
        val buffer = CandleBuffer(initialCapacity = 2)
        buffer.setHistory(
            listOf(
                candle(time = 1L, close = 10f),
                candle(time = 2L, close = 12f)
            )
        )

        buffer.append(candle(time = 3L, close = 15f))
        buffer.updateLast(candle(time = 3L, close = 16f))

        assertEquals(3, buffer.size)
        assertEquals(16f, buffer.closeAt(2))
        assertEquals(3L, buffer.timeAt(2))
        assertTrue(buffer.capacity() >= 3)
    }

    private fun candle(time: Long, close: Float) = CandleEntry(
        timeMillis = time,
        open = close - 1f,
        high = close + 1f,
        low = close - 2f,
        close = close,
        volume = close * 10f,
        isClosed = true
    )
}
