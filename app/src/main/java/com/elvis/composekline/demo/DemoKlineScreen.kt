package com.elvis.composekline.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.elvis.composekline.sdk.core.IndicatorSet
import com.elvis.composekline.sdk.core.IndicatorSpec
import com.elvis.composekline.sdk.compose.DefaultCrosshairTooltip
import com.elvis.composekline.sdk.compose.KlineChart
import com.elvis.composekline.sdk.compose.KlineStyle
import com.elvis.composekline.sdk.compose.rememberKlineChartState
import com.elvis.composekline.sdk.engine.KlineController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun DemoKlineScreen(
    modifier: Modifier = Modifier
) {
    val controller = remember { KlineController() }
    val chartState = rememberKlineChartState()
    val snapshot by controller.snapshot.collectAsState()
    var selectedMainGroup by remember { mutableStateOf(DemoMainIndicatorGroup.MA) }
    var selectedSubGroup by remember { mutableStateOf(DemoSubIndicatorGroup.MACD) }
    val style = remember {
        KlineStyle(
            backgroundColor = Color(0xFF081119),
            gridColor = Color(0xFF132636),
            axisTextColor = Color(0xFF7E95AB),
            legendTextColor = Color(0xFFF1F5F9),
            tooltipBackground = Color(0xFF142433)
        )
    }

    LaunchedEffect(selectedMainGroup, selectedSubGroup) {
        controller.setIndicators(
            IndicatorSet(
                main = selectedMainGroup.specs(),
                sub = listOf(selectedSubGroup.spec())
            )
        )
    }

    LaunchedEffect(Unit) {
        val history = withContext(Dispatchers.Default) {
            SampleMarketData.generateHistory(
                count = 2_400,
                startTimeMillis = System.currentTimeMillis() - (2_400L * 60_000L),
                intervalMillis = 60_000L
            )
        }
        controller.setHistory(history)
        var last = history.last()
        while (true) {
            delay(1_500L)
            last = SampleMarketData.mutateLast(last)
            controller.updateLast(last)
            delay(1_000L)
            last = SampleMarketData.nextCandle(last.copy(isClosed = true), 60_000L)
            controller.append(last)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF02070D))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF09131E), RoundedCornerShape(28.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "BTC/USDT Perpetual",
                color = Color(0xFFF1F5F9),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Realtime Snapshot",
                    color = Color(0xFF7E95AB),
                    fontSize = 13.sp
                )
                Text(
                    text = "${snapshot.candles.size} bars",
                    color = Color(0xFF7E95AB),
                    fontSize = 13.sp
                )
            }
            Text(
                text = "Tap for crosshair, drag to pan, pinch to zoom, double tap to reset",
                color = Color(0xFF7E95AB),
                fontSize = 12.sp
            )
        }
        IndicatorSelectorPanel(
            selectedMainGroup = selectedMainGroup,
            selectedSubGroup = selectedSubGroup,
            onMainGroupSelected = { selectedMainGroup = it },
            onSubGroupSelected = { selectedSubGroup = it }
        )
        KlineChart(
            controller = controller,
            state = chartState,
            modifier = Modifier.fillMaxWidth(),
            style = style,
            showMainLegend = false,
            showSubIndicatorTabs = false,
            crosshairOverlayPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 8.dp,
                top = 8.dp,
                end = 8.dp,
                bottom = 8.dp
            ),
            crosshairOverlay = { overlayState ->
                DefaultCrosshairTooltip(
                    state = overlayState,
                    style = style,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
            }
        )
    }
}

@Composable
private fun IndicatorSelectorPanel(
    selectedMainGroup: DemoMainIndicatorGroup,
    selectedSubGroup: DemoSubIndicatorGroup,
    onMainGroupSelected: (DemoMainIndicatorGroup) -> Unit,
    onSubGroupSelected: (DemoSubIndicatorGroup) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF09131E), RoundedCornerShape(20.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SelectorRow(
            title = "Main",
            options = DemoMainIndicatorGroup.entries,
            selected = selectedMainGroup,
            labelOf = { it.label },
            onSelected = onMainGroupSelected
        )
        SelectorRow(
            title = "Sub",
            options = DemoSubIndicatorGroup.entries,
            selected = selectedSubGroup,
            labelOf = { it.label },
            onSelected = onSubGroupSelected
        )
    }
}

@Composable
private fun <T> SelectorRow(
    title: String,
    options: Iterable<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            color = Color(0xFF7E95AB),
            fontSize = 14.sp
        )
        options.forEach { option ->
            val active = option == selected
            Text(
                text = labelOf(option),
                color = if (active) Color(0xFFF1F5F9) else Color(0xFF7E95AB),
                fontSize = 14.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .background(
                        color = if (active) Color(0xFF142433) else Color.Transparent,
                        shape = RoundedCornerShape(999.dp)
                    )
                    .clickable { onSelected(option) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

private enum class DemoMainIndicatorGroup(val label: String) {
    MA("MA"),
    EMA("EMA"),
    BOLL("BOLL");

    fun specs(): List<IndicatorSpec.Main> = when (this) {
        MA -> listOf(
            IndicatorSpec.Candles,
            IndicatorSpec.MovingAverage(5),
            IndicatorSpec.MovingAverage(10),
            IndicatorSpec.MovingAverage(20),
            IndicatorSpec.MovingAverage(60)
        )
        EMA -> listOf(
            IndicatorSpec.Candles,
            IndicatorSpec.ExponentialMovingAverage(7),
            IndicatorSpec.ExponentialMovingAverage(25),
            IndicatorSpec.ExponentialMovingAverage(99)
        )
        BOLL -> listOf(
            IndicatorSpec.Candles,
            IndicatorSpec.BollingerBands()
        )
    }
}

private enum class DemoSubIndicatorGroup(val label: String) {
    MACD("MACD"),
    RSI("RSI"),
    VOL("VOL");

    fun spec(): IndicatorSpec.Sub = when (this) {
        MACD -> IndicatorSpec.Macd()
        RSI -> IndicatorSpec.Rsi()
        VOL -> IndicatorSpec.Volume()
    }
}
