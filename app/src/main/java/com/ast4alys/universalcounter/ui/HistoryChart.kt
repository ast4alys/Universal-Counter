package com.ast4alys.universalcounter.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ast4alys.universalcounter.AxisScale
import com.ast4alys.universalcounter.DaySummary
import com.ast4alys.universalcounter.HistoryMetric
import com.ast4alys.universalcounter.HistoryPeriod
import com.ast4alys.universalcounter.formatAxisTick
import com.ast4alys.universalcounter.formatFullDayWithYear
import com.ast4alys.universalcounter.money
import com.ast4alys.universalcounter.ui.theme.CounterTheme
import com.ast4alys.universalcounter.ui.theme.TABULAR_DIGITS
import com.ast4alys.universalcounter.unitsLabel
import com.ast4alys.universalcounter.xAxisLabel
import com.ast4alys.universalcounter.xAxisTickIndices
import java.time.LocalDate
import kotlin.math.min

private data class BarGeometry(
    val index: Int,
    val centerX: Float,
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val isFuture: Boolean,
    val isSelected: Boolean,
    val cornerRadius: Float,
)

private data class ChartGeometry(
    val plotLeft: Float,
    val plotRight: Float,
    val plotTop: Float,
    val plotBottom: Float,
    val slotWidth: Float,
    val bars: List<BarGeometry>,
    val tickIndices: List<Int>,
)

@Composable
fun ActivityBarChart(
    days: List<DaySummary>,
    period: HistoryPeriod,
    metric: HistoryMetric,
    axisScale: AxisScale,
    today: LocalDate,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = CounterTheme.palette
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    val selectedIndex = remember(days, selectedDay) {
        days.indexOfFirst { it.date == selectedDay }.takeIf { it >= 0 } ?: 0
    }
    val selectedSummary = days.getOrNull(selectedIndex)
    val accessibilityDescription = remember(selectedSummary, today) {
        if (selectedSummary == null) {
            "Activity chart, no dates available."
        } else if (selectedSummary.date.isAfter(today)) {
            "Activity chart. Selected ${formatFullDayWithYear(selectedSummary.date)}, upcoming."
        } else {
            "Activity chart. Selected ${formatFullDayWithYear(selectedSummary.date)}, " +
                "${unitsLabel(selectedSummary.units)}, ${money(selectedSummary.spent)}."
        }
    }

    val axisLabelStyle = remember(palette.supportingText) {
        TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontSize = 11.sp,
            color = palette.supportingText,
            fontFeatureSettings = TABULAR_DIGITS,
        )
    }

    // Reserve label space dynamically so large Y-axis numbers never clip.
    val maxTickLabelWidth = remember(axisScale, metric, axisLabelStyle, textMeasurer) {
        axisScale.ticks.maxOfOrNull { tick ->
            textMeasurer.measure(formatAxisTick(tick, metric), axisLabelStyle).size.width
        } ?: 0
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(142.dp),
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val labelGapPx = with(density) { 18.dp.toPx() }
        val rightPadPx = with(density) { 4.dp.toPx() }
        val topPadPx = with(density) { 8.dp.toPx() }
        val bottomLabelReservePx = with(density) { 24.dp.toPx() }
        val xLabelOffsetPx = with(density) { 8.dp.toPx() }
        val gridStrokePx = with(density) { 1.dp.toPx() }
        val selectedTickHPx = with(density) { 3.dp.toPx() }
        val futureDotRadiusPx = with(density) { 1.5.dp.toPx() }
        val weekCornerCapPx = with(density) { 5.dp.toPx() }
        val monthCornerCapPx = with(density) { 3.dp.toPx() }
        val minBarWidthPx = with(density) { 2.dp.toPx() }

        val geometry = remember(
            days,
            period,
            metric,
            axisScale,
            today,
            selectedIndex,
            widthPx,
            heightPx,
            maxTickLabelWidth,
        ) {
            if (widthPx <= 0f || heightPx <= 0f || days.isEmpty()) {
                null
            } else {
                val plotLeft = (maxTickLabelWidth + labelGapPx).coerceAtLeast(with(density) { 28.dp.toPx() })
                val plotRight = (widthPx - rightPadPx).coerceAtLeast(plotLeft + 1f)
                val plotTop = topPadPx
                val plotBottom = (heightPx - bottomLabelReservePx).coerceAtLeast(plotTop + 1f)
                val plotWidth = plotRight - plotLeft
                val plotHeight = plotBottom - plotTop
                val slotWidth = plotWidth / days.size.toFloat()
                val barWidth = (slotWidth * 0.62f).coerceAtLeast(minBarWidthPx)
                val corner = min(
                    barWidth / 2f,
                    if (period == HistoryPeriod.WEEK) weekCornerCapPx else monthCornerCapPx,
                )
                val maxVal = axisScale.maxValue.coerceAtLeast(1L).toFloat()

                val bars = days.mapIndexed { i, day ->
                    val value = if (metric == HistoryMetric.UNITS) day.units else day.spent
                    val ratio = (value.toFloat() / maxVal).coerceIn(0f, 1f)
                    val barHeight = plotHeight * ratio
                    val centerX = plotLeft + slotWidth * (i + 0.5f)
                    BarGeometry(
                        index = i,
                        centerX = centerX,
                        left = centerX - barWidth / 2f,
                        top = plotBottom - barHeight,
                        width = barWidth,
                        height = barHeight,
                        isFuture = day.date.isAfter(today),
                        isSelected = i == selectedIndex,
                        cornerRadius = corner,
                    )
                }
                ChartGeometry(
                    plotLeft = plotLeft,
                    plotRight = plotRight,
                    plotTop = plotTop,
                    plotBottom = plotBottom,
                    slotWidth = slotWidth,
                    bars = bars,
                    tickIndices = xAxisTickIndices(days, period),
                )
            }
        }

        fun pickDayAtX(x: Float) {
            val g = geometry ?: return
            if (days.isEmpty()) return
            val raw = ((x - g.plotLeft) / g.slotWidth).toInt().coerceIn(0, days.lastIndex)
            onSelectDay(days[raw].date)
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(days, geometry) {
                    detectTapGestures { offset -> pickDayAtX(offset.x) }
                }
                .pointerInput(days, geometry) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        pickDayAtX(change.position.x)
                    }
                }
                .semantics {
                    contentDescription = accessibilityDescription
                    customActions = buildList {
                        if (selectedIndex > 0) {
                            add(
                                CustomAccessibilityAction("Previous day") {
                                    onSelectDay(days[selectedIndex - 1].date)
                                    true
                                },
                            )
                        }
                        if (selectedIndex < days.lastIndex) {
                            add(
                                CustomAccessibilityAction("Next day") {
                                    onSelectDay(days[selectedIndex + 1].date)
                                    true
                                },
                            )
                        }
                    }
                },
        ) {
            val g = geometry ?: return@Canvas
            val plotHeight = g.plotBottom - g.plotTop

            // Gridlines and Y-axis ticks (0, mid, top)
            val tickCount = (axisScale.ticks.size - 1).coerceAtLeast(1)
            axisScale.ticks.forEachIndexed { idx, tickValue ->
                val fraction = idx.toFloat() / tickCount.toFloat()
                val y = g.plotBottom - plotHeight * fraction
                drawLine(
                    color = palette.track,
                    start = Offset(g.plotLeft, y),
                    end = Offset(g.plotRight, y),
                    strokeWidth = gridStrokePx,
                )
                val labelText = formatAxisTick(tickValue, metric)
                val layout = textMeasurer.measure(labelText, axisLabelStyle)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x = 0f, y = y - layout.size.height / 2f),
                )
            }

            // Bars with rounded top corners and subtle future-date markers
            val path = Path()
            g.bars.forEach { bar ->
                if (bar.height > 0f) {
                    val radius = CornerRadius(bar.cornerRadius, bar.cornerRadius)
                    path.reset()
                    path.addRoundRect(
                        RoundRect(
                            rect = Rect(Offset(bar.left, bar.top), Size(bar.width, bar.height)),
                            topLeft = radius,
                            topRight = radius,
                            bottomLeft = CornerRadius.Zero,
                            bottomRight = CornerRadius.Zero,
                        ),
                    )
                    drawPath(
                        path = path,
                        color = if (bar.isSelected) palette.action else palette.chartMutedBar,
                    )
                } else if (bar.isSelected) {
                    drawRoundRect(
                        color = palette.action,
                        topLeft = Offset(bar.left, g.plotBottom - selectedTickHPx),
                        size = Size(bar.width, selectedTickHPx),
                        cornerRadius = CornerRadius(selectedTickHPx / 2f, selectedTickHPx / 2f),
                    )
                } else if (bar.isFuture) {
                    drawCircle(
                        color = palette.track,
                        radius = futureDotRadiusPx,
                        center = Offset(bar.centerX, g.plotBottom - selectedTickHPx),
                    )
                }
            }

            // Sparse X-axis labels
            g.tickIndices.forEach { idx ->
                val day = days[idx]
                val bar = g.bars[idx]
                val labelText = xAxisLabel(day.date, period)
                val layout = textMeasurer.measure(labelText, axisLabelStyle)
                val x = (bar.centerX - layout.size.width / 2f)
                    .coerceIn(g.plotLeft - 2f, g.plotRight - layout.size.width + 2f)
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(x = x, y = g.plotBottom + xLabelOffsetPx),
                )
            }
        }
    }
}
