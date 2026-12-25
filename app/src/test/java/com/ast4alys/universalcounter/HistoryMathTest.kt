package com.ast4alys.universalcounter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class HistoryMathTest {

    @Test
    fun parsePriceValidAndBounds() {
        assertEquals(1L, parsePrice("0.01"))
        assertEquals(1500L, parsePrice("15"))
        assertEquals(1550L, parsePrice("15.5"))
        assertEquals(1550L, parsePrice(" 15.50 "))
        assertEquals(999_999_999L, parsePrice("9999999.99"))
    }

    @Test
    fun parsePriceRejectsInvalidInputs() {
        assertNull(parsePrice(""))
        assertNull(parsePrice("0"))
        assertNull(parsePrice("0.00"))
        assertNull(parsePrice("-5"))
        assertNull(parsePrice(".50"))
        assertNull(parsePrice("15."))
        assertNull(parsePrice("15.123"))
        assertNull(parsePrice("10000000.00"))
        assertNull(parsePrice("abc"))
    }

    @Test
    fun validateCounterNameAndPrice() {
        assertNotNull(validateCounterName(""))
        assertNotNull(validateCounterName("   "))
        assertNull(validateCounterName("Tea"))
        assertNull(validateCounterName("a".repeat(32)))
        assertNotNull(validateCounterName("a".repeat(33)))

        assertNotNull(validateCounterPrice(""))
        assertNotNull(validateCounterPrice("0"))
        assertNotNull(validateCounterPrice("1.234"))
        assertNull(validateCounterPrice("10.00"))
    }

    @Test
    fun moneyAndLabelsFormatProperly() {
        assertEquals("BDT 0.00", money(0L))
        assertEquals("BDT 30.00", money(3_000L))
        assertEquals("BDT 180.00", money(18_000L))
        assertEquals("1 unit", unitsLabel(1L))
        assertEquals("0 units", unitsLabel(0L))
        assertEquals("3 units", unitsLabel(3L))
        assertEquals("1 entry", entriesLabel(1L))
        assertEquals("3 entries", entriesLabel(3L))
    }

    @Test
    fun weekStartsMondayAndLeapFebruaryLength() {
        val friday = LocalDate.of(2026, 12, 25)
        val weekStart = periodStart(friday, HistoryPeriod.WEEK, 0L)
        assertEquals(LocalDate.of(2026, 12, 21), weekStart)
        assertEquals(7, periodLength(weekStart, HistoryPeriod.WEEK))
        assertEquals("21–27 December 2026", formatPeriodTitle(weekStart, HistoryPeriod.WEEK))

        // Leap February 2024
        val feb2024Start = periodStart(LocalDate.of(2024, 2, 15), HistoryPeriod.MONTH, 0L)
        assertEquals(LocalDate.of(2024, 2, 1), feb2024Start)
        assertEquals(29, periodLength(feb2024Start, HistoryPeriod.MONTH))
        assertEquals("February 2024", formatPeriodTitle(feb2024Start, HistoryPeriod.MONTH))

        // Non-leap February 2026
        val feb2026Start = periodStart(LocalDate.of(2026, 2, 15), HistoryPeriod.MONTH, 0L)
        assertEquals(28, periodLength(feb2026Start, HistoryPeriod.MONTH))

        // Cross-year week title
        val crossYearStart = LocalDate.of(2026, 12, 28)
        assertEquals("28 Dec 2026–3 Jan 2027", formatPeriodTitle(crossYearStart, HistoryPeriod.WEEK))
    }

    @Test
    fun fixtureAxisScalesMatchReference() {
        val friday = LocalDate.of(2026, 12, 25)
        val weekDays = listOf(
            DaySummary(LocalDate.of(2026, 12, 21), 2, 2_000),
            DaySummary(LocalDate.of(2026, 12, 22), 5, 7_000),
            DaySummary(LocalDate.of(2026, 12, 23), 1, 1_000),
            DaySummary(LocalDate.of(2026, 12, 24), 4, 5_000),
            DaySummary(friday, 3, 3_000),
            DaySummary(LocalDate.of(2026, 12, 26), 0, 0),
            DaySummary(LocalDate.of(2026, 12, 27), 0, 0),
        )
        assertEquals(15L, weekDays.sumOf { it.units })
        assertEquals(18_000L, weekDays.sumOf { it.spent })

        val unitsScale = computeUnitsAxisScale(weekDays)
        assertEquals(listOf(0L, 3L, 6L), unitsScale.ticks)

        val spendingScale = computeSpendingAxisScale(weekDays)
        assertEquals(listOf(0L, 4_000L, 8_000L), spendingScale.ticks)
        assertEquals("80", formatAxisTick(spendingScale.ticks.last(), HistoryMetric.SPENDING))
        assertEquals("Fri 25 Dec  ·  3 units  ·  BDT 30.00", formatDaySummaryLine(weekDays[4], friday))
        assertEquals("Sat 26 Dec  ·  Upcoming", formatDaySummaryLine(weekDays[5], friday))
    }

    @Test
    fun allZeroAndSparseMonthTicks() {
        val emptyMonth = List(31) { i ->
            DaySummary(LocalDate.of(2026, 12, 1).plusDays(i.toLong()), 0L, 0L)
        }
        assertEquals(listOf(0L, 3L, 6L), computeUnitsAxisScale(emptyMonth).ticks)
        assertEquals(listOf(0L, 1_000L, 2_000L), computeSpendingAxisScale(emptyMonth).ticks)
        assertEquals(listOf(0, 7, 14, 21, 30), xAxisTickIndices(emptyMonth, HistoryPeriod.MONTH))

        val singleDay = listOf(DaySummary(LocalDate.of(2026, 12, 25), 1L, 50L))
        assertTrue(computeUnitsAxisScale(singleDay).ticks.all { it >= 0L })
        assertEquals(listOf(0L, 1L, 2L), computeUnitsAxisScale(singleDay).ticks)
        assertEquals(listOf(0L, 100L, 200L), computeSpendingAxisScale(singleDay).ticks)
    }

    @Test
    fun widgetSizingAndSubtotalFormatting() {
        assertEquals(1, Controls.widgetMaxRows(0))
        assertEquals(1, Controls.widgetMaxRows(102))
        assertEquals(1, Controls.widgetMaxRows(140))
        assertEquals(2, Controls.widgetMaxRows(152))
        assertEquals(2, Controls.widgetMaxRows(190))
        assertEquals(3, Controls.widgetMaxRows(206))
        assertEquals(3, Controls.widgetMaxRows(300))

        assertEquals("0 units · ৳0.00", Controls.widgetRowSummary(0L, 0L))
        assertEquals("1 unit · ৳10.00", Controls.widgetRowSummary(1L, 1_000L))
        assertEquals("3 units · ৳30.00", Controls.widgetRowSummary(3L, 3_000L))
        assertEquals("4 units · ৳40.00", Controls.widgetRowSummary(4L, 4_000L))
        assertEquals("5 units · ৳50.00", Controls.widgetRowSummary(5L, 5_000L))
    }
}
