package com.acropin.owner.domain

import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.SalesSummary

/**
 * Pure domain helpers for computing dashboard order metrics without Android dependencies.
 */
object OrderMetrics {

    fun countAwaitingApproval(orders: List<Order>): Int =
        orders.count { it.status == OrderStatus.RECEIVED }

    fun countActiveKitchenOrders(orders: List<Order>): Int =
        orders.count { it.status == OrderStatus.IN_KITCHEN || it.status == OrderStatus.READY_TO_SERVE }

    fun summarizeSales(orders: List<Order>, activeTablesCount: Int): SalesSummary {
        val confirmedRevenue = orders
            .filter { it.status != OrderStatus.CANCELLED && it.paymentState.isAuthoritativeConfirmed }
            .sumOf { it.totalAmount }
        val pendingRevenue = orders
            .filter { it.status != OrderStatus.CANCELLED && !it.paymentState.isAuthoritativeConfirmed }
            .sumOf { it.totalAmount }
        val completedCount = orders.count { it.status == OrderStatus.COMPLETED }
        val billableCount = orders.count { it.status != OrderStatus.CANCELLED }
        val averageOrderValue = if (billableCount > 0) {
            (confirmedRevenue + pendingRevenue) / billableCount
        } else {
            0.0
        }
        return SalesSummary(
            confirmedRevenue = confirmedRevenue,
            pendingRevenue = pendingRevenue,
            totalOrdersCount = orders.size,
            completedOrdersCount = completedCount,
            activeTablesCount = activeTablesCount,
            averageOrderValue = averageOrderValue
        )
    }
}
