package com.elvis.composekline.sdk.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment.Companion.TopEnd
import androidx.compose.ui.Alignment.Companion.TopStart
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import com.elvis.composekline.sdk.core.CrosshairInfo
import com.elvis.composekline.sdk.core.IndicatorPane
import com.elvis.composekline.sdk.core.IndicatorSeries
import com.elvis.composekline.sdk.engine.KlineController
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class CrosshairPanelSide {
    Start,
    End
}

@Immutable
data class CrosshairOverlayState(
    val info: CrosshairInfo,
    val side: CrosshairPanelSide
)

/**
 * Compose K line chart.
 *
 * The SDK itself only draws the crosshair and emits [onCrosshairChanged].
 * Consumers can either observe [onCrosshairChanged] or provide [crosshairOverlay]
 * to render an in-chart floating panel.
 */
@Composable
fun KlineChart(
    controller: KlineController,
    state: KlineChartState,
    modifier: Modifier = Modifier,
    style: KlineStyle = KlineStyle(),
    showMainLegend: Boolean = true,
    showSubIndicatorTabs: Boolean = true,
    preferredCrosshairOverlaySide: CrosshairPanelSide? = null,
    crosshairOverlayPadding: PaddingValues = PaddingValues(12.dp),
    crosshairOverlayModifier: Modifier = Modifier,
    crosshairOverlay: (@Composable BoxScope.(CrosshairOverlayState) -> Unit)? = null,
    onCrosshairChanged: (CrosshairInfo?) -> Unit = {}
) {
    val snapshot by controller.snapshot.collectAsState()
    val textMeasurer = rememberTextMeasurer()
    val candles = snapshot.candles
    val totalCount = candles.size
    val viewport = state.viewport(totalCount, snapshot.defaultVisibleCount)
    val visibleRange = viewport.indices
    val mainIndicators = remember(snapshot.indicators) {
        snapshot.indicators.filter { it.pane == IndicatorPane.MAIN }
    }
    val volumeIndicator = remember(snapshot.indicators) {
        snapshot.indicators.firstOrNull { it.pane == IndicatorPane.VOLUME }
    }
    val subIndicators = remember(snapshot.indicators) {
        snapshot.indicators.filter { it.pane == IndicatorPane.SUB }
    }
    val selectedSub = remember(subIndicators, state.selectedSubIndicatorId) {
        subIndicators.firstOrNull { it.spec.id == state.selectedSubIndicatorId } ?: subIndicators.firstOrNull()
    }
    if (state.selectedSubIndicatorId == null && selectedSub != null) {
        state.updateSelectedSubIndicator(selectedSub.spec.id)
    }

    var chartWidthPx by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .background(style.backgroundColor)
            .padding(12.dp)
    ) {
        PriceSummary(
            latestPrice = snapshot.latestPrice,
            priceChangePercent = snapshot.priceChangePercent,
            style = style
        )
        if (showMainLegend) {
            LegendRow(
                indicators = mainIndicators,
                state = state,
                style = style
            )
        }
        if (showSubIndicatorTabs && subIndicators.isNotEmpty()) {
            SubIndicatorTabs(
                indicators = subIndicators,
                selectedId = selectedSub?.spec?.id,
                onSelected = { state.updateSelectedSubIndicator(it) },
                style = style
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(520.dp)
                .testTag("kline_chart")
                .background(style.backgroundColor, RoundedCornerShape(20.dp))
                .onSizeChanged { chartWidthPx = it.width.toFloat() }
                .pointerInput(totalCount, snapshot.defaultVisibleCount, chartWidthPx) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val candleWidth = if (viewport.visibleCount == 0) 0f else chartWidthPx / viewport.visibleCount
                        state.applyZoom(zoom, totalCount, snapshot.defaultVisibleCount)
                        state.applyPan(pan.x, candleWidth, totalCount, snapshot.defaultVisibleCount)
                    }
                }
                .pointerInput(totalCount, viewport.start, viewport.end, chartWidthPx) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            val index = xToIndex(offset.x, viewport, chartWidthPx)
                            state.updateCrosshairIndex(index)
                            onCrosshairChanged(index.toCrosshairOrNull(candles))
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val index = xToIndex(change.position.x, viewport, chartWidthPx)
                            state.updateCrosshairIndex(index)
                            onCrosshairChanged(index.toCrosshairOrNull(candles))
                        }
                    )
                }
                .pointerInput(totalCount) {
                    detectTapGestures(
                        onDoubleTap = {
                            state.resetViewport()
                            onCrosshairChanged(null)
                        },
                        onTap = { offset ->
                            val index = xToIndex(offset.x, viewport, chartWidthPx)
                            state.updateCrosshairIndex(index)
                            onCrosshairChanged(index.toCrosshairOrNull(candles))
                        }
                    )
                }
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                if (totalCount == 0 || visibleRange.isEmpty()) return@Canvas
                val mainTop = 0f
                val mainHeight = size.height * 0.60f
                val volumeTop = size.height * 0.62f
                val volumeHeight = size.height * 0.16f
                val subTop = size.height * 0.80f
                val subHeight = size.height * 0.20f
                val mainRect = Rect(0f, mainTop, size.width, mainTop + mainHeight)
                val volumeRect = Rect(0f, volumeTop, size.width, volumeTop + volumeHeight)
                val subRect = Rect(0f, subTop, size.width, subTop + subHeight)
                val candleWidth = size.width / (visibleRange.last - visibleRange.first + 1).toFloat()

                drawPaneGrid(mainRect, style.gridColor)
                drawPaneGrid(volumeRect, style.gridColor)
                drawPaneGrid(subRect, style.gridColor)

                val mainBounds = calculatePriceRange(candles, mainIndicators, visibleRange)
                val volumeBounds = calculateVolumeRange(candles, volumeIndicator, visibleRange)
                val subBounds = calculateSubRange(selectedSub, visibleRange)

                drawCandles(
                    candles = candles,
                    viewport = viewport,
                    bounds = mainBounds,
                    rect = mainRect,
                    candleWidth = candleWidth,
                    style = style
                )
                mainIndicators.forEach { indicator ->
                    indicator.lines.forEach { line ->
                        val lineAlpha = lineAlpha(
                            selectedKey = state.selectedMainLegendKey,
                            currentKey = line.key
                        )
                        drawLineSeries(
                            values = line.values,
                            viewport = viewport,
                            bounds = mainBounds,
                            rect = mainRect,
                            candleWidth = candleWidth,
                            color = style.lineColor(line.key).copy(alpha = lineAlpha),
                            strokeWidth = style.indicatorStrokeWidth.toPx()
                        )
                    }
                }
                drawVolumes(
                    candles = candles,
                    viewport = viewport,
                    bounds = volumeBounds,
                    rect = volumeRect,
                    candleWidth = candleWidth,
                    style = style
                )
                volumeIndicator?.lines?.forEach { line ->
                    drawLineSeries(
                        values = line.values,
                        viewport = viewport,
                        bounds = volumeBounds,
                        rect = volumeRect,
                        candleWidth = candleWidth,
                        color = style.lineColor(line.key),
                        strokeWidth = style.indicatorStrokeWidth.toPx()
                    )
                }
                selectedSub?.let { indicator ->
                    indicator.histogram?.let { histogram ->
                        drawHistogram(
                            histogram = histogram,
                            viewport = viewport,
                            bounds = subBounds,
                            rect = subRect,
                            candleWidth = candleWidth,
                            style = style
                        )
                    }
                    indicator.lines.forEach { line ->
                        drawLineSeries(
                            values = line.values,
                            viewport = viewport,
                            bounds = subBounds,
                            rect = subRect,
                            candleWidth = candleWidth,
                            color = style.lineColor(line.key),
                            strokeWidth = style.indicatorStrokeWidth.toPx()
                        )
                    }
                }

                drawYAxisLabels(
                    rect = mainRect,
                    min = mainBounds.first,
                    max = mainBounds.second,
                    style = style,
                    textMeasurer = textMeasurer
                )
                drawYAxisLabels(
                    rect = volumeRect,
                    min = volumeBounds.first,
                    max = volumeBounds.second,
                    style = style,
                    textMeasurer = textMeasurer,
                    useVolumeFormatter = true
                )
                drawYAxisLabels(
                    rect = subRect,
                    min = subBounds.first,
                    max = subBounds.second,
                    style = style,
                    textMeasurer = textMeasurer
                )
                drawXAxisLabels(
                    candles = candles,
                    visibleRange = visibleRange,
                    rect = subRect,
                    style = style,
                    textMeasurer = textMeasurer
                )

                val crosshairIndex = state.crosshairIndex.takeIf { it in visibleRange }
                if (crosshairIndex != null) {
                    drawCrosshair(
                        index = crosshairIndex,
                        candles = candles,
                        viewport = viewport,
                        mainRect = mainRect,
                        fullRect = Rect(0f, 0f, size.width, size.height),
                        bounds = mainBounds,
                        candleWidth = candleWidth,
                        style = style,
                        textMeasurer = textMeasurer
                    )
                }
            }
            val crosshairIndex = state.crosshairIndex.takeIf { it in visibleRange }
            val crosshairInfo = crosshairIndex?.toCrosshairOrNull(candles)
            if (crosshairOverlay != null && crosshairInfo != null) {
                val overlaySide = preferredCrosshairOverlaySide ?: crosshairIndex.toPanelSide(viewport, chartWidthPx)
                val panelSide = if (overlaySide == CrosshairPanelSide.Start) {
                    TopStart
                } else {
                    TopEnd
                }
                Box(
                    modifier = crosshairOverlayModifier
                        .align(panelSide)
                        .padding(crosshairOverlayPadding)
                ) {
                    crosshairOverlay(
                        CrosshairOverlayState(
                            info = crosshairInfo,
                            side = overlaySide
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun DefaultCrosshairTooltip(
    state: CrosshairOverlayState,
    style: KlineStyle,
    modifier: Modifier = Modifier
) {
    val candle = state.info.candle
    val change = candle.close - candle.open
    val changePercent = if (candle.open == 0f) 0f else (change / candle.open) * 100f
    val changeColor = if (change >= 0f) style.bullishColor else style.bearishColor

    Surface(
        modifier = modifier.widthIn(max = 104.dp),
        color = Color(0xD9111A23),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TooltipRow("T", style.timeFormatter.format(state.info.timeMillis), style.legendTextColor)
            TooltipRow("O", style.priceFormatter.format(candle.open), style.legendTextColor)
            TooltipRow("H", style.priceFormatter.format(candle.high), style.bullishColor)
            TooltipRow("L", style.priceFormatter.format(candle.low), style.bearishColor)
            TooltipRow("C", style.priceFormatter.format(candle.close), changeColor)
            TooltipRow("%", "${if (changePercent >= 0f) "+" else ""}${"%.2f".format(changePercent)}%", changeColor)
            TooltipRow("V", style.volumeFormatter.format(candle.volume), Color(0xFFF4C95D))
        }
    }
}

@Composable
private fun TooltipRow(
    label: String,
    value: String,
    valueColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = label,
            color = Color(0xFF94A3B8),
            fontSize = 9.sp,
            modifier = Modifier.weight(1f, fill = false)
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun PriceSummary(
    latestPrice: Float,
    priceChangePercent: Float,
    style: KlineStyle
) {
    val changeColor = if (priceChangePercent >= 0f) style.bullishColor else style.bearishColor
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = style.priceFormatter.format(latestPrice),
            style = TextStyle(
                color = style.legendTextColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "${if (priceChangePercent >= 0f) "+" else ""}${"%.2f".format(priceChangePercent)}%",
            style = TextStyle(
                color = changeColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

@Composable
private fun LegendRow(
    indicators: List<IndicatorSeries>,
    state: KlineChartState,
    style: KlineStyle
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        indicators.flatMap { it.lines }.forEach { line ->
            val selected = state.selectedMainLegendKey == null || state.selectedMainLegendKey == line.key
            Text(
                text = line.label,
                color = if (selected) style.lineColor(line.key) else style.axisTextColor,
                fontSize = 12.sp,
                modifier = Modifier
                    .background(
                        color = if (state.selectedMainLegendKey == line.key) style.gridColor else Color.Transparent,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable { state.toggleMainLegend(line.key) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun SubIndicatorTabs(
    indicators: List<IndicatorSeries>,
    selectedId: String?,
    onSelected: (String) -> Unit,
    style: KlineStyle
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        indicators.forEach { indicator ->
            val selected = indicator.spec.id == selectedId
            val background = if (selected) style.gridColor else Color.Transparent
            Text(
                text = indicator.spec.displayName,
                color = if (selected) style.legendTextColor else style.axisTextColor,
                modifier = Modifier
                    .background(background, RoundedCornerShape(999.dp))
                    .clickable { onSelected(indicator.spec.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                fontSize = 12.sp
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPaneGrid(rect: Rect, color: Color) {
    val rowCount = 4
    val columnCount = 4
    repeat(rowCount + 1) { row ->
        val y = rect.top + (rect.height / rowCount) * row
        drawLine(
            color = color,
            start = Offset(rect.left, y),
            end = Offset(rect.right, y),
            strokeWidth = 1f
        )
    }
    repeat(columnCount + 1) { column ->
        val x = rect.left + (rect.width / columnCount) * column
        drawLine(
            color = color,
            start = Offset(x, rect.top),
            end = Offset(x, rect.bottom),
            strokeWidth = 1f
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCandles(
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    viewport: KlineViewport,
    bounds: Pair<Float, Float>,
    rect: Rect,
    candleWidth: Float,
    style: KlineStyle
) {
    val min = bounds.first
    val max = bounds.second
    for (index in viewport.indices) {
        val x = rect.left + ((index - viewport.start) + 0.5f) * candleWidth
        val open = candles.open[index]
        val close = candles.close[index]
        val high = candles.high[index]
        val low = candles.low[index]
        val color = if (close >= open) style.bullishColor else style.bearishColor
        val highY = valueToY(high, min, max, rect)
        val lowY = valueToY(low, min, max, rect)
        val openY = valueToY(open, min, max, rect)
        val closeY = valueToY(close, min, max, rect)
        drawLine(
            color = color,
            start = Offset(x, highY),
            end = Offset(x, lowY),
            strokeWidth = style.candleStrokeWidth.toPx(),
            cap = StrokeCap.Round
        )
        val bodyTop = minOf(openY, closeY)
        val bodyBottom = maxOf(openY, closeY)
        val bodyHeight = max(2f, bodyBottom - bodyTop)
        drawRect(
            color = color,
            topLeft = Offset(x - candleWidth * 0.32f, bodyTop),
            size = androidx.compose.ui.geometry.Size(candleWidth * 0.64f, bodyHeight)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawVolumes(
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    viewport: KlineViewport,
    bounds: Pair<Float, Float>,
    rect: Rect,
    candleWidth: Float,
    style: KlineStyle
) {
    val maxVolume = bounds.second.coerceAtLeast(1f)
    for (index in viewport.indices) {
        val x = rect.left + ((index - viewport.start) + 0.5f) * candleWidth
        val open = candles.open[index]
        val close = candles.close[index]
        val volume = candles.volume[index]
        val color = if (close >= open) style.bullishColor.copy(alpha = 0.7f) else style.bearishColor.copy(alpha = 0.7f)
        val top = valueToY(volume, 0f, maxVolume, rect)
        drawRect(
            color = color,
            topLeft = Offset(x - candleWidth * 0.32f, top),
            size = androidx.compose.ui.geometry.Size(candleWidth * 0.64f, rect.bottom - top)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHistogram(
    histogram: FloatArray,
    viewport: KlineViewport,
    bounds: Pair<Float, Float>,
    rect: Rect,
    candleWidth: Float,
    style: KlineStyle
) {
    val zeroY = valueToY(0f, bounds.first, bounds.second, rect)
    for (index in viewport.indices) {
        val value = histogram[index]
        val x = rect.left + ((index - viewport.start) + 0.5f) * candleWidth
        val y = valueToY(value, bounds.first, bounds.second, rect)
        drawRect(
            color = if (value >= 0f) style.bullishColor.copy(alpha = 0.65f) else style.bearishColor.copy(alpha = 0.65f),
            topLeft = Offset(x - candleWidth * 0.26f, minOf(y, zeroY)),
            size = androidx.compose.ui.geometry.Size(candleWidth * 0.52f, abs(zeroY - y).coerceAtLeast(1f))
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLineSeries(
    values: FloatArray,
    viewport: KlineViewport,
    bounds: Pair<Float, Float>,
    rect: Rect,
    candleWidth: Float,
    color: Color,
    strokeWidth: Float
) {
    val path = Path()
    var started = false
    for (index in viewport.indices) {
        val value = values[index]
        if (!value.isFinite()) continue
        val x = rect.left + ((index - viewport.start) + 0.5f) * candleWidth
        val y = valueToY(value, bounds.first, bounds.second, rect)
        if (!started) {
            path.moveTo(x, y)
            started = true
        } else {
            path.lineTo(x, y)
        }
    }
    if (started) {
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawYAxisLabels(
    rect: Rect,
    min: Float,
    max: Float,
    style: KlineStyle,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    useVolumeFormatter: Boolean = false
) {
    val formatter = if (useVolumeFormatter) style.volumeFormatter else style.priceFormatter
    repeat(4) { index ->
        val fraction = index / 3f
        val value = max - (max - min) * fraction
        drawText(
            textMeasurer = textMeasurer,
            text = AnnotatedString(formatter.format(value)),
            topLeft = Offset(rect.right - 96.dp.toPx(), rect.top + rect.height * fraction - 8.dp.toPx()),
            style = TextStyle(color = style.axisTextColor, fontSize = 10.sp)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawXAxisLabels(
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    visibleRange: IntRange,
    rect: Rect,
    style: KlineStyle,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val steps = 3
    repeat(steps + 1) { step ->
        val fraction = step / steps.toFloat()
        val index = (visibleRange.first + ((visibleRange.last - visibleRange.first) * fraction)).roundToInt()
        val label = style.timeFormatter.format(candles.timeMillis[index])
        drawText(
            textMeasurer = textMeasurer,
            text = AnnotatedString(label),
            topLeft = Offset(rect.left + rect.width * fraction - 20.dp.toPx(), rect.bottom - 18.dp.toPx()),
            style = TextStyle(color = style.axisTextColor, fontSize = 10.sp)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCrosshair(
    index: Int,
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    viewport: KlineViewport,
    mainRect: Rect,
    fullRect: Rect,
    bounds: Pair<Float, Float>,
    candleWidth: Float,
    style: KlineStyle,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    val x = ((index - viewport.start) + 0.5f) * candleWidth
    val price = candles.close[index]
    val y = valueToY(price, bounds.first, bounds.second, mainRect)
    drawLine(
        color = style.crosshairColor,
        start = Offset(x, fullRect.top),
        end = Offset(x, fullRect.bottom),
        strokeWidth = 1f
    )
    drawLine(
        color = style.crosshairColor,
        start = Offset(fullRect.left, y),
        end = Offset(fullRect.right, y),
        strokeWidth = 1f
    )
    drawRect(
        color = style.tooltipBackground,
        topLeft = Offset(fullRect.right - 96.dp.toPx(), y - 12.dp.toPx()),
        size = androidx.compose.ui.geometry.Size(92.dp.toPx(), 24.dp.toPx())
    )
    drawText(
        textMeasurer = textMeasurer,
        text = AnnotatedString(style.priceFormatter.format(price)),
        topLeft = Offset(fullRect.right - 90.dp.toPx(), y - 8.dp.toPx()),
        style = TextStyle(color = style.legendTextColor, fontSize = 10.sp)
    )
    drawRect(
        color = style.tooltipBackground,
        topLeft = Offset(x - 48.dp.toPx(), fullRect.bottom - 24.dp.toPx()),
        size = androidx.compose.ui.geometry.Size(96.dp.toPx(), 24.dp.toPx())
    )
    drawText(
        textMeasurer = textMeasurer,
        text = AnnotatedString(style.timeFormatter.format(candles.timeMillis[index])),
        topLeft = Offset(x - 42.dp.toPx(), fullRect.bottom - 20.dp.toPx()),
        style = TextStyle(color = style.legendTextColor, fontSize = 10.sp)
    )
}

private fun calculatePriceRange(
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    indicators: List<IndicatorSeries>,
    visibleRange: IntRange
): Pair<Float, Float> {
    var min = Float.MAX_VALUE
    var max = -Float.MAX_VALUE
    for (index in visibleRange) {
        min = minOf(min, candles.low[index])
        max = maxOf(max, candles.high[index])
    }
    indicators.forEach { indicator ->
        indicator.lines.forEach { line ->
            for (index in visibleRange) {
                val value = line.values[index]
                if (!value.isFinite()) continue
                min = minOf(min, value)
                max = maxOf(max, value)
            }
        }
    }
    if (min == max) {
        val padding = max(abs(max) * 0.05f, 1f)
        return min - padding to max + padding
    }
    val padding = (max - min) * 0.06f
    return min - padding to max + padding
}

private fun calculateVolumeRange(
    candles: com.elvis.composekline.sdk.core.CandleDataset,
    indicator: IndicatorSeries?,
    visibleRange: IntRange
): Pair<Float, Float> {
    var max = 0f
    for (index in visibleRange) {
        max = maxOf(max, candles.volume[index])
    }
    indicator?.lines?.forEach { line ->
        for (index in visibleRange) {
            max = maxOf(max, line.values[index])
        }
    }
    return 0f to max.coerceAtLeast(1f)
}

private fun calculateSubRange(
    indicator: IndicatorSeries?,
    visibleRange: IntRange
): Pair<Float, Float> {
    if (indicator == null) return -1f to 1f
    var min = Float.MAX_VALUE
    var max = -Float.MAX_VALUE
    var hasValue = false
    indicator.lines.forEach { line ->
        for (index in visibleRange) {
            val value = line.values[index]
            if (!value.isFinite()) continue
            min = minOf(min, value)
            max = maxOf(max, value)
            hasValue = true
        }
    }
    indicator.histogram?.forEachIndexed { index, value ->
        if (index !in visibleRange) return@forEachIndexed
        min = minOf(min, value)
        max = maxOf(max, value)
        hasValue = true
    }
    if (!hasValue) return -1f to 1f
    if (min == max) {
        val padding = max(abs(max) * 0.1f, 1f)
        return min - padding to max + padding
    }
    val padding = (max - min) * 0.1f
    return min - padding to max + padding
}

private fun valueToY(value: Float, min: Float, max: Float, rect: Rect): Float {
    if (max - min == 0f) return rect.center.y
    val fraction = (value - min) / (max - min)
    return rect.bottom - (fraction * rect.height)
}

private fun xToIndex(x: Float, viewport: KlineViewport, width: Float): Int {
    if (viewport.indices.isEmpty() || width <= 0f || viewport.visibleCount == 0) return 0
    val candleWidth = width / viewport.visibleCount.toFloat()
    val offset = (x / candleWidth).roundToInt().coerceIn(0, viewport.visibleCount - 1)
    return (viewport.start + offset).roundToInt().coerceIn(viewport.indices.first, viewport.indices.last)
}

private fun lineAlpha(selectedKey: String?, currentKey: String): Float {
    return when {
        selectedKey == null -> 1f
        selectedKey == currentKey -> 1f
        else -> 0.22f
    }
}

private fun Int.toCrosshairOrNull(
    candles: com.elvis.composekline.sdk.core.CandleDataset
): CrosshairInfo? {
    if (this !in 0 until candles.size) return null
    val candle = candles.entryAt(this)
    return CrosshairInfo(
        index = this,
        timeMillis = candle.timeMillis,
        price = candle.close,
        candle = candle
    )
}

private fun Int.toPanelSide(
    viewport: KlineViewport,
    chartWidthPx: Float
): CrosshairPanelSide {
    if (chartWidthPx <= 0f || viewport.visibleCount == 0) return CrosshairPanelSide.Start
    val candleWidth = chartWidthPx / viewport.visibleCount.toFloat()
    val x = ((this - viewport.start) + 0.5f) * candleWidth
    return if (x <= chartWidthPx / 2f) CrosshairPanelSide.End else CrosshairPanelSide.Start
}
