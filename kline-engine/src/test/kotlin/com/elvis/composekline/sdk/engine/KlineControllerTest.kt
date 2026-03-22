package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.CandleEntry
import com.elvis.composekline.sdk.core.IndicatorSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KlineControllerTest {
    @Test
    fun append_matches_full_history_rebuild_for_core_indicators() {
        val history = sampleHistory(240)
        val incremental = KlineController(IndicatorSet())
        incremental.setHistory(history.dropLast(1))
        incremental.append(history.last())

        val full = KlineController(IndicatorSet())
        full.setHistory(history)

        val incrementalSnapshot = incremental.snapshot.value
        val fullSnapshot = full.snapshot.value

        assertEquals(fullSnapshot.latestPrice, incrementalSnapshot.latestPrice)
        assertEquals(fullSnapshot.priceChangePercent, incrementalSnapshot.priceChangePercent)
        assertIndicatorTailMatches(incrementalSnapshot, fullSnapshot)
    }

    @Test
    fun updateLast_keeps_preceding_indicator_values_stable() {
        val history = sampleHistory(160)
        val controller = KlineController(IndicatorSet())
        controller.setHistory(history)
        val before = controller.snapshot.value

        val updatedLast = history.last().copy(close = history.last().close + 320f, high = history.last().high + 320f)
        controller.updateLast(updatedLast)
        val after = controller.snapshot.value

        val beforeMa5 = before.indicators.first { it.spec.id == "ma_5" }.lines.first().values.copyOf()
        val afterMa5 = after.indicators.first { it.spec.id == "ma_5" }.lines.first().values
        val lastIndex = before.candles.size - 1
        assertEquals(before.candles.size, after.candles.size)
        for (index in 0 until lastIndex) {
            assertEquals(beforeMa5[index], afterMa5[index])
        }
        assertTrue(before.latestPrice != after.latestPrice)
    }

    @Test
    fun setHistory_populates_expected_snapshot_shape() {
        val controller = KlineController(IndicatorSet())
        controller.setHistory(sampleHistory(90))
        val snapshot = controller.snapshot.value

        assertEquals(90, snapshot.candles.size)
        assertTrue(snapshot.indicators.isNotEmpty())
        assertTrue(snapshot.defaultVisibleCount in 1..90)
        assertTrue(snapshot.priceBounds.max > snapshot.priceBounds.min)
    }

    private fun assertIndicatorTailMatches(
        incremental: com.elvis.composekline.sdk.core.KlineSnapshot,
        full: com.elvis.composekline.sdk.core.KlineSnapshot
    ) {
        val fullById = full.indicators.associateBy { it.spec.id }
        incremental.indicators.forEach { series ->
            val target = fullById.getValue(series.spec.id)
            series.lines.forEachIndexed { lineIndex, line ->
                val targetLine = target.lines[lineIndex]
                for (index in incremental.candles.size - 5 until incremental.candles.size) {
                    assertEquals(targetLine.values[index], line.values[index], 0.001f)
                }
            }
            series.histogram?.let { bars ->
                val targetBars = target.histogram ?: return@let
                for (index in incremental.candles.size - 5 until incremental.candles.size) {
                    assertEquals(targetBars[index], bars[index], 0.001f)
                }
            }
        }
    }

    private fun sampleHistory(count: Int): List<CandleEntry> = buildList(count) {
        var price = 40_000f
        repeat(count) { index ->
            val close = price + (((index % 11) - 5) * 37f)
            add(
                CandleEntry(
                    timeMillis = 1_700_000_000_000L + index * 60_000L,
                    open = price,
                    high = maxOf(price, close) + 24f,
                    low = minOf(price, close) - 24f,
                    close = close,
                    volume = 100f + index * 3f,
                    isClosed = true
                )
            )
            price = close
        }
    }
}
