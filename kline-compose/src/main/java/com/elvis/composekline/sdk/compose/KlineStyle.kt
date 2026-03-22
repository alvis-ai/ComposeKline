package com.elvis.composekline.sdk.compose

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.elvis.composekline.sdk.core.DefaultAxisFormatters
import com.elvis.composekline.sdk.core.FloatValueFormatter
import com.elvis.composekline.sdk.core.TimeValueFormatter

@Immutable
data class KlineStyle(
    val backgroundColor: Color = Color(0xFF09121E),
    val gridColor: Color = Color(0xFF1B2B3B),
    val axisTextColor: Color = Color(0xFF90A4B8),
    val bullishColor: Color = Color(0xFF00C087),
    val bearishColor: Color = Color(0xFFFF5B6E),
    val neutralColor: Color = Color(0xFFF4C95D),
    val crosshairColor: Color = Color(0x66FFFFFF),
    val legendTextColor: Color = Color(0xFFE5EEF7),
    val tooltipBackground: Color = Color(0xFF13202C),
    val candleStrokeWidth: Dp = 1.dp,
    val indicatorStrokeWidth: Dp = 1.25.dp,
    val priceFormatter: FloatValueFormatter = DefaultAxisFormatters.price,
    val volumeFormatter: FloatValueFormatter = DefaultAxisFormatters.volume,
    val timeFormatter: TimeValueFormatter = DefaultAxisFormatters.time
) {
    fun lineColor(key: String): Color = when {
        key.startsWith("ma_5") || key == "vol_ma_5" -> Color(0xFFF4C95D)
        key.startsWith("ma_10") || key == "vol_ma_10" -> Color(0xFF64B5F6)
        key.startsWith("ma_20") -> Color(0xFFEF5350)
        key.startsWith("ma_60") -> Color(0xFFAB47BC)
        key.startsWith("ema_7") -> Color(0xFF26C6DA)
        key.startsWith("ema_25") -> Color(0xFFFFA726)
        key.startsWith("ema_99") -> Color(0xFF7E57C2)
        key.startsWith("boll_mid") -> Color(0xFF80CBC4)
        key.startsWith("boll_upper") -> Color(0xFFE57373)
        key.startsWith("boll_lower") -> Color(0xFF81C784)
        key.startsWith("rsi_6") -> Color(0xFFF4C95D)
        key.startsWith("rsi_12") -> Color(0xFF64B5F6)
        key.startsWith("rsi_24") -> Color(0xFFE57373)
        key.startsWith("macd_dif") -> Color(0xFFF4C95D)
        key.startsWith("macd_dea") -> Color(0xFF64B5F6)
        else -> neutralColor
    }
}
