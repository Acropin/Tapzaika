package com.acropin.owner

import com.acropin.owner.data.remote.OriginRevenue
import com.acropin.owner.data.remote.OriginRevenueBucket
import com.acropin.owner.ui.RevenueTimeRange
import com.acropin.owner.ui.screens.chart
import org.junit.Assert.*
import org.junit.Test

class RevenueReportTest {
    private val now = 1_800_000_000_000L
    private val report = OriginRevenue("venue", now, listOf(
        OriginRevenueBucket(-29, 1, 100, 0),
        OriginRevenueBucket(-7, 1, 200, 0),
        OriginRevenueBucket(-6, 2, 300, 150),
        OriginRevenueBucket(0, 26, 27010, 0),
        OriginRevenueBucket(5, 2, 100, 456)
    ))

    @Test fun wholeDayAndLongerRangesDoNotDependOnTheRecentOrderPage() {
        val today = report.chart(RevenueTimeRange.TODAY)
        assertEquals(28, today.totalOrdersCount)
        assertEquals(271.10, today.totalSettledRevenue, 0.0001)
        assertEquals(4.56, today.totalPendingRevenue, 0.0001)
        assertEquals(26, today.days.first().orderCount)
        val week = report.chart(RevenueTimeRange.SEVEN_DAYS)
        assertEquals(30, week.totalOrdersCount)
        assertEquals(28, week.days.last().orderCount)
        assertEquals(6.06, week.totalPendingRevenue, 0.0001)
        val month = report.chart(RevenueTimeRange.THIRTY_DAYS)
        assertEquals(32, month.totalOrdersCount)
        assertEquals(1, month.days.first().orderCount)
        assertEquals(277.10 / 30, month.dailyAverageRevenue, 0.0001)
    }

    @Test fun staleOrWrongRestaurantReportsAreRejected() {
        assertTrue(report.validFor("venue"))
        assertFalse(report.validFor("elsewhere"))
        assertTrue(report.fromToday(now))
        assertFalse(report.fromToday(now + 2 * 86_400_000))
        assertFalse(report.copy(buckets = report.buckets + report.buckets.first()).validFor("venue"))
        assertFalse(report.copy(buckets = listOf(OriginRevenueBucket(6, 1, 0, 0))).validFor("venue"))
    }
}
