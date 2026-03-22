package com.elvis.composekline.sdk.core

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun interface FloatValueFormatter {
    fun format(value: Float): String
}

fun interface TimeValueFormatter {
    fun format(timeMillis: Long): String
}

object DefaultAxisFormatters {
    val price = FloatValueFormatter { value ->
        when {
            value >= 1_000f -> DecimalFormat("#,##0.00").format(value)
            value >= 1f -> DecimalFormat("0.0000").format(value)
            else -> DecimalFormat("0.000000").format(value)
        }
    }

    val volume = FloatValueFormatter { value ->
        when {
            value >= 1_000_000f -> DecimalFormat("0.00M").format(value / 1_000_000f)
            value >= 1_000f -> DecimalFormat("0.00K").format(value / 1_000f)
            else -> DecimalFormat("0.00").format(value)
        }
    }

    val time = TimeValueFormatter { timeMillis ->
        SimpleDateFormat("MM-dd HH:mm", Locale.US).format(Date(timeMillis))
    }
}
