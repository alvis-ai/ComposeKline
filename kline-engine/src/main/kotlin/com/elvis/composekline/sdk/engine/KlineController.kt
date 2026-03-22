package com.elvis.composekline.sdk.engine

import com.elvis.composekline.sdk.core.CandleEntry
import com.elvis.composekline.sdk.core.IndicatorSet
import com.elvis.composekline.sdk.core.KlineSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class KlineController(
    indicatorSet: IndicatorSet = IndicatorSet()
) {
    private val engine = KlineEngine(indicatorSet)
    private val _snapshot = MutableStateFlow(engine.latestSnapshot())
    val snapshot: StateFlow<KlineSnapshot> = _snapshot.asStateFlow()

    @Synchronized
    fun setHistory(entries: List<CandleEntry>) {
        engine.setHistory(entries)
        _snapshot.value = engine.latestSnapshot()
    }

    @Synchronized
    fun append(entry: CandleEntry) {
        engine.append(entry)
        _snapshot.value = engine.latestSnapshot()
    }

    @Synchronized
    fun updateLast(entry: CandleEntry) {
        engine.updateLast(entry)
        _snapshot.value = engine.latestSnapshot()
    }

    @Synchronized
    fun setIndicators(indicatorSet: IndicatorSet) {
        engine.setIndicators(indicatorSet)
        _snapshot.value = engine.latestSnapshot()
    }
}
