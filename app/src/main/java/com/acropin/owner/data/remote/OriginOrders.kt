package com.acropin.owner.data.remote

import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderItem
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.squareup.moshi.JsonClass
import java.text.SimpleDateFormat
import java.util.Locale

@JsonClass(generateAdapter = true)
data class OriginOrderPage(val orders: List<OriginOrder>, val revenue: OriginRevenue? = null)

@JsonClass(generateAdapter = true)
data class OriginRevenue(
    val businessSlug: String,
    val asOf: Long,
    val buckets: List<OriginRevenueBucket>
) {
    fun validFor(slug: String) = businessSlug == slug && asOf > 0 && buckets.size <= 35 &&
        buckets.all { it.slot in -29..5 && it.orderCount >= 0 && it.paidPaise >= 0 && it.duePaise >= 0 } &&
        buckets.distinctBy { it.slot }.size == buckets.size

    fun fromToday(now: Long = System.currentTimeMillis()): Boolean {
        val zone = java.util.TimeZone.getDefault()
        return (now + zone.getOffset(now)) / 86_400_000L == (asOf + zone.getOffset(asOf)) / 86_400_000L
    }
}

@JsonClass(generateAdapter = true)
data class OriginRevenueBucket(val slot: Int, val orderCount: Int, val paidPaise: Long, val duePaise: Long)

@JsonClass(generateAdapter = true)
data class OriginOrderResponse(val order: OriginOrder)

@JsonClass(generateAdapter = true)
data class OriginOrderItem(val productId: String, val productName: String, val unitPrice: Double,
                           val quantity: Int, val instructions: String? = null)

@JsonClass(generateAdapter = true)
data class OriginOrder(
    val id: String, val tableNumber: String, val customerName: String? = null, val customerPhone: String? = null,
    val items: List<OriginOrderItem>, val subtotal: Double, val taxAmount: Double, val totalAmount: Double,
    val status: String, val paymentState: String? = null, val paymentMethod: String? = null,
    val createdAt: String, val staffReleased: Boolean = false, val isRotatingQrApproved: Boolean = false,
    @param:com.squareup.moshi.Json(name = "session_id") val sessionId: String? = null
) {
    fun toOwnerOrder(): Order = Order(
        id = id, tableNumber = tableNumber, customerName = customerName.orEmpty(), customerPhone = customerPhone,
        items = items.map { OrderItem(it.productId, it.productName, it.unitPrice, it.quantity, it.instructions) },
        subtotal = subtotal, taxAmount = taxAmount, totalAmount = totalAmount,
        status = when (status) {
            "Order accepted", "Preparing" -> OrderStatus.IN_KITCHEN
            "Ready to serve" -> OrderStatus.READY_TO_SERVE
            "Completed" -> OrderStatus.COMPLETED
            "Cancelled", "Rejected" -> OrderStatus.CANCELLED
            else -> OrderStatus.RECEIVED
        },
        paymentState = PaymentState.entries.firstOrNull { it.name == paymentState } ?: PaymentState.UNPAID,
        paymentMethod = when (paymentMethod) {
            "cash" -> PaymentMethod.CASH
            "upi", "rotating_qr" -> PaymentMethod.UPI_DIRECT
            "card" -> PaymentMethod.CARD
            else -> PaymentMethod.UNSET
        },
        createdAt = runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).parse(createdAt)?.time ?: 0L }.getOrDefault(0L),
        staffReleased = staffReleased, isRotatingQrApproved = isRotatingQrApproved, sessionId = sessionId
    )
}
