# ComposeKline SDK

Android Compose K 线 SDK，目标是对齐一线 Web3 交易所常见的图表能力：高频增量更新、主图/副图指标、缩放拖拽、十字线和可扩展的渲染层。

## Current Modules

- `:kline-core`
  - 公共模型、指标定义、快照结构、格式化接口。
- `:kline-engine`
  - SoA K 线缓冲、指标计算器、控制器和快照生产。
- `:kline-compose`
  - Compose 图表状态、样式、Canvas 渲染和交互。
- `:benchmark`
  - 基础性能回归测试。
- `:app`
  - demo 容器，提供假数据回放和实时更新效果。

## Implemented v1 Scope

- 数据输入
  - `setHistory(List<CandleEntry>)`
  - `append(CandleEntry)`
  - `updateLast(CandleEntry)`
- 指标
  - Main: `MA`, `EMA`, `BOLL`
  - Sub: `VOL`, `MACD`, `RSI`
- 交互
  - 横向拖拽
  - 捏合缩放
  - 长按十字线
  - 副图切换
  - 主图 legend 点击高亮
- 渲染
  - 主图区 / 成交量区 / 副图区三段式布局
  - 仅渲染可见区间
  - 坐标轴和 tooltip 标签

## Quick Start

```kotlin
val controller = KlineController()
val chartState = rememberKlineChartState()

LaunchedEffect(Unit) {
    controller.setHistory(history)
}

KlineChart(
    controller = controller,
    state = chartState,
    style = KlineStyle()
)
```

数据模型入口：

```kotlin
CandleEntry(
    timeMillis = 1_700_000_000_000L,
    open = 64000f,
    high = 64250f,
    low = 63800f,
    close = 64120f,
    volume = 1820f,
    isClosed = true
)
```

## Public API

- `CandleEntry`
- `KlinePeriod`
- `IndicatorSpec`
- `IndicatorSet`
- `KlineSnapshot`
- `KlineController`
- `KlineChartState`
- `rememberKlineChartState()`
- `KlineStyle`
- `KlineChart(...)`

十字线事件通过 `KlineChart(..., onCrosshairChanged = { info -> ... })` 暴露。
如果需要图内透明悬浮窗，可以传入 `crosshairOverlay`、`crosshairOverlayModifier`、`crosshairOverlayPadding`。
也可以通过 `preferredCrosshairOverlaySide` 强制悬浮窗固定在左上或右上，而不是跟随点击位置自动选择。
SDK 内置 `DefaultCrosshairTooltip(...)` 作为参考实现，宿主也可以完全自定义。
主图和副图显示内容由宿主通过 `IndicatorSet` / `controller.setIndicators(...)` 控制。

## Demo

启动 `:app` 后会进入 `BTC/USDT Perpetual` demo 页面，页面会：

- 先加载 2400 根 1m K 线历史
- 周期性执行 `updateLast`
- 再追加新 bar，模拟实时行情

demo 入口在 [app/src/main/java/com/elvis/composekline/demo/DemoKlineScreen.kt](/Users/aicong/WorkSpaces/StudioProjects/ComposeKline/app/src/main/java/com/elvis/composekline/demo/DemoKlineScreen.kt)。

## Verification

本地已通过：

- `./gradlew build`
- `./gradlew :kline-compose:build`

包含：

- 引擎单元测试
- benchmark 模块测试
- Compose/library lint 和构建检查

## Known Gaps

- 自定义公式引擎 / JIT 还未进入当前版本
- 网络接入层仍由宿主负责
- `androidTest` 已编写基础用例，但未在当前回合实际连设备执行
