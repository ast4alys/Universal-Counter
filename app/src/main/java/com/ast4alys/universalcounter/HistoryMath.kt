package com.ast4alys.universalcounter

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.ceil

enum class HistoryPeriod { WEEK, MONTH }
enum class HistoryMetric { UNITS, SPENDING }

data class AxisScale(
    val maxValue: Long,
    val ticks: List<Long>,
)

fun periodStart(today: LocalDate, period: HistoryPeriod, offset: Long): LocalDate {
    return when (period) {
        HistoryPeriod.WEEK -> today
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusWeeks(offset)
        HistoryPeriod.MONTH -> today
            .withDayOfMonth(1)
            .plusMonths(offset)
    }
}

fun periodLength(start: LocalDate, period: HistoryPeriod): Int {
    return when (period) {
        HistoryPeriod.WEEK -> 7
        HistoryPeriod.MONTH -> start.lengthOfMonth()
    }
}

fun formatPeriodTitle(start: LocalDate, period: HistoryPeriod): String {
    return when (period) {
        HistoryPeriod.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
        HistoryPeriod.WEEK -> {
            val end = start.plusDays(6)
            when {
                start.year != end.year -> {
                    val full = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
                    "${start.format(full)}–${end.format(full)}"
                }
                start.month != end.month -> {
                    val short = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
                    "${start.format(short)}–${end.format(short)} ${end.year}"
                }
                else -> {
                    val monthYear = end.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
                    "${start.dayOfMonth}–${end.dayOfMonth} $monthYear"
                }
            }
        }
    }
}

/** Picks a zero-anchored axis ceiling and 3 evenly spaced whole-number ticks. */
fun computeUnitsAxisScale(days: List<DaySummary>): AxisScale {
    val maxUnits = days.maxOfOrNull { it.units } ?: 0L
    if (maxUnits <= 0L) return AxisScale(maxValue = 6L, ticks = listOf(0L, 3L, 6L))

    val halfTarget = ceil(maxUnits / 2.0).toLong().coerceAtLeast(1L)
    val niceHalf = niceWholeHalfStep(halfTarget)
    val top = niceHalf * 2L
    return AxisScale(maxValue = top, ticks = listOf(0L, niceHalf, top))
}

/** Picks a zero-anchored axis ceiling and 3 evenly spaced ticks in integer poisha (whole BDT labels). */
fun computeSpendingAxisScale(days: List<DaySummary>): AxisScale {
    val maxPoisha = days.maxOfOrNull { it.spent } ?: 0L
    if (maxPoisha <= 0L) return AxisScale(maxValue = 2_000L, ticks = listOf(0L, 1_000L, 2_000L))

    val maxBdtCeil = ceil(maxPoisha / 100.0).toLong().coerceAtLeast(1L)
    val halfTarget = ceil(maxBdtCeil / 2.0).toLong().coerceAtLeast(1L)
    val niceHalfBdt = niceWholeHalfStep(halfTarget)
    val topPoisha = niceHalfBdt * 2L * 100L
    return AxisScale(
        maxValue = topPoisha,
        ticks = listOf(0L, niceHalfBdt * 100L, topPoisha),
    )
}

private fun niceWholeHalfStep(minHalf: Long): Long {
    val candidates = longArrayOf(1, 2, 3, 4, 5, 6, 8, 10)
    var scale = 1L
    while (true) {
        for (c in candidates) {
            val value = c * scale
            if (value >= minHalf) return value
        }
        scale *= 10L
    }
}

/** Sparse X-axis tick indices for week (all 7 days) or month (1, 8, 15, 22, last day). */
fun xAxisTickIndices(days: List<DaySummary>, period: HistoryPeriod): List<Int> {
    if (days.isEmpty()) return emptyList()
    return when (period) {
        HistoryPeriod.WEEK -> days.indices.toList()
        HistoryPeriod.MONTH -> {
            val lastIdx = days.lastIndex
            buildList {
                add(0)
                if (7 < lastIdx) add(7)
                if (14 < lastIdx) add(14)
                if (21 < lastIdx) add(21)
                if (lastIdx !in this) add(lastIdx)
            }
        }
    }
}

fun xAxisLabel(day: LocalDate, period: HistoryPeriod): String {
    return when (period) {
        HistoryPeriod.WEEK -> when (day.dayOfWeek) {
            DayOfWeek.MONDAY -> "M"
            DayOfWeek.TUESDAY -> "T"
            DayOfWeek.WEDNESDAY -> "W"
            DayOfWeek.THURSDAY -> "T"
            DayOfWeek.FRIDAY -> "F"
            DayOfWeek.SATURDAY -> "S"
            DayOfWeek.SUNDAY -> "S"
        }
        HistoryPeriod.MONTH -> day.dayOfMonth.toString()
    }
}

fun clampSelectedDay(current: LocalDate, start: LocalDate, length: Int, today: LocalDate): LocalDate {
    val end = start.plusDays((length - 1).toLong())
    if (current in start..end) return current
    return if (today in start..end) today else end
}

/** Formats axis tick label for display (whole units or whole BDT). */
fun formatAxisTick(value: Long, metric: HistoryMetric): String {
    return when (metric) {
        HistoryMetric.UNITS -> value.toString()
        HistoryMetric.SPENDING -> (value / 100L).toString()
    }
}

/** Formats day summary text: "Fri 25 Dec  ·  3 units  ·  BDT 30.00" (+ Upcoming for future dates). */
fun formatDaySummaryLine(day: DaySummary, today: LocalDate): String {
    val dateLabel = day.date.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
    return if (day.date.isAfter(today)) {
        "$dateLabel  ·  Upcoming"
    } else {
        "$dateLabel  ·  ${unitsLabel(day.units)}  ·  ${money(day.spent)}"
    }
}

fun formatFullDayHeading(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH))

fun formatFullDayWithYear(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH))
