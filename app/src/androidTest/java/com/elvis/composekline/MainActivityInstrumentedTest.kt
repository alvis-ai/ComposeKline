package com.elvis.composekline

import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Rule
import org.junit.Test

class MainActivityInstrumentedTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun klineChart_isRendered() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("kline_chart").assertExists()
    }
}
