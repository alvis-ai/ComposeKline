package com.elvis.composekline.sdk.compose

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

data class KlineViewport(
    val visibleCount: Int,
    val start: Float,
    val end: Float,
    val indices: IntRange
) {
    companion object {
        val Empty = KlineViewport(
            visibleCount = 0,
            start = 0f,
            end = 0f,
            indices = IntRange.EMPTY
        )
    }
}

@Stable
class KlineChartState internal constructor() {
    var zoomScale by mutableFloatStateOf(1f)
        private set

    var scrollOffsetBars by mutableFloatStateOf(0f)
        private set

    var crosshairIndex by mutableIntStateOf(-1)
        private set

    var selectedSubIndicatorId by mutableStateOf<String?>(null)
        private set

    var selectedMainLegendKey by mutableStateOf<String?>(null)
        private set

    fun updateCrosshairIndex(index: Int) {
        crosshairIndex = index
    }

    fun clearCrosshair() {
        crosshairIndex = -1
    }

    fun updateSelectedSubIndicator(id: String?) {
        selectedSubIndicatorId = id
    }

    fun toggleMainLegend(key: String) {
        selectedMainLegendKey = if (selectedMainLegendKey == key) null else key
    }

    fun resetViewport() {
        zoomScale = 1f
        scrollOffsetBars = 0f
        clearCrosshair()
    }

    fun applyPan(deltaX: Float, candleWidth: Float, totalCount: Int, defaultVisibleCount: Int) {
        if (candleWidth <= 0f) return
        val deltaBars = deltaX / candleWidth
        val maxOffset = maxScrollBars(totalCount, defaultVisibleCount)
        scrollOffsetBars = (scrollOffsetBars + deltaBars).coerceIn(0f, maxOffset)
    }

    fun applyZoom(zoomChange: Float, totalCount: Int, defaultVisibleCount: Int) {
        zoomScale = (zoomScale * zoomChange).coerceIn(0.5f, 6f)
        scrollOffsetBars = scrollOffsetBars.coerceIn(0f, maxScrollBars(totalCount, defaultVisibleCount))
    }

    fun visibleCount(totalCount: Int, defaultVisibleCount: Int): Int {
        if (totalCount <= 0) return 0
        val base = defaultVisibleCount.coerceAtLeast(32)
        return (base / zoomScale).roundToInt().coerceIn(24, totalCount)
    }

    fun viewport(totalCount: Int, defaultVisibleCount: Int): KlineViewport {
        if (totalCount <= 0) return KlineViewport.Empty
        val visibleCount = visibleCount(totalCount, defaultVisibleCount)
        val rawEnd = (totalCount - 1f - scrollOffsetBars).coerceIn(0f, (totalCount - 1).toFloat())
        val rawStart = (rawEnd - visibleCount + 1f).coerceAtLeast(0f)
        val startIndex = floor(rawStart).toInt().coerceIn(0, totalCount - 1)
        val endIndex = ceil(rawEnd).toInt().coerceIn(0, totalCount - 1)
        return KlineViewport(
            visibleCount = visibleCount,
            start = rawStart,
            end = rawEnd,
            indices = startIndex..endIndex
        )
    }

    private fun maxScrollBars(totalCount: Int, defaultVisibleCount: Int): Float {
        val visibleCount = visibleCount(totalCount, defaultVisibleCount)
        return (totalCount - visibleCount).coerceAtLeast(0).toFloat()
    }
}

@Composable
fun rememberKlineChartState(): KlineChartState = remember { KlineChartState() }
