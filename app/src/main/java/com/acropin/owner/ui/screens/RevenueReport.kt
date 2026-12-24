package com.acropin.owner.ui.screens

import com.acropin.owner.data.remote.OriginRevenue
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.RevenueTimeRange
import com.acropin.owner.ui.WeeklyRevenueTrendUi

// Closed days use negative offsets. Today has six slots, shared by all three views.
internal fun OriginRevenue.chart(range: RevenueTimeRange): WeeklyRevenueTrendUi {
    val axis = AcropinOwnerViewModel.buildRevenueTrend(emptyList(), range, asOf)
    val grouped = buckets.groupBy { bucket ->
        val day = minOf(0, bucket.slot)
        when (range) {
            RevenueTimeRange.TODAY -> bucket.slot
            RevenueTimeRange.SEVEN_DAYS -> day + 6
            RevenueTimeRange.THIRTY_DAYS -> (day + 29) / 5
        }
    }
    val days = axis.days.mapIndexed { index, point ->
        val rows = grouped[index].orEmpty()
        point.copy(
            settledRevenue = rows.sumOf { it.paidPaise } / 100.0,
            pendingRevenue = rows.sumOf { it.duePaise } / 100.0,
            orderCount = rows.sumOf { it.orderCount }
        )
    }
    val paid = days.sumOf { it.settledRevenue }
    return axis.copy(
        days = days, totalSettledRevenue = paid, totalPendingRevenue = days.sumOf { it.pendingRevenue },
        totalOrdersCount = days.sumOf { it.orderCount }, peakDayRevenue = days.maxOf { it.settledRevenue },
        dailyAverageRevenue = paid / (if (range == RevenueTimeRange.THIRTY_DAYS) 30 else days.size)
    )
}
