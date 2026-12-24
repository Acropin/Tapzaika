package com.acropin.owner

import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.remote.OriginOrder
import com.acropin.owner.data.remote.OriginOrderResponse
import com.acropin.owner.data.repository.AcropinRepository
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class QrApprovalTest {
    private val repository = AcropinRepository()

    @Test
    fun `Cloudflare fallback uses the same order and confirms cash remains unpaid`() = runTest {
        val pending = repository.orders.value.first { it.id == "ORD-9201" }
        val repo = AcropinRepository(fastFallbackApiService(onOriginUpdate = { token, id, request ->
            assertTrue(token.startsWith("Bearer "))
            assertEquals(pending.id, id)
            assertEquals(mapOf("qrApproval" to "cash_due"), request)
            retrofit2.Response.success(OriginOrderResponse(OriginOrder(
                id = id, tableNumber = pending.tableNumber, items = emptyList(), subtotal = 10.0, taxAmount = 0.0,
                totalAmount = 10.0, status = "Order accepted", paymentState = "UNPAID", paymentMethod = "cash",
                createdAt = "2026-12-02T12:00:00.000Z", staffReleased = true, isRotatingQrApproved = true
            )))
        }) { _, _ -> retrofit2.Response.error(404, "".toResponseBody()) })

        val order = repo.approveRotatingQrOrder(pending.id, markCashPayment = true).getOrThrow()
        assertEquals(OrderStatus.IN_KITCHEN, order.status)
        assertEquals(PaymentMethod.CASH, order.paymentMethod)
        assertEquals(PaymentState.UNPAID, order.paymentState)
        assertTrue(order.staffReleased)
        assertEquals(order, repo.orders.value.first { it.id == pending.id })
    }

    @Test
    fun `QR approval rejects mismatched server replies and preserves the pending order`() = runTest {
        val pending = repository.orders.value.first { it.id == "ORD-9201" }
        val confirmed = pending.copy(
            status = OrderStatus.IN_KITCHEN,
            isRotatingQrApproved = true,
            paymentMethod = PaymentMethod.CASH
        )
        for (reply in listOf(
            confirmed.copy(id = "other"),
            confirmed.copy(status = OrderStatus.RECEIVED),
            confirmed.copy(isRotatingQrApproved = false),
            confirmed.copy(paymentMethod = PaymentMethod.UPI_DIRECT)
        )) {
            val repo = AcropinRepository(fastFallbackApiService { _, _ -> retrofit2.Response.success(reply) })
            val before = repo.orders.value
            assertTrue(repo.approveRotatingQrOrder(pending.id, markCashPayment = true).isFailure)
            assertEquals(before, repo.orders.value)
        }
    }

    @Test
    fun `QR approval can retry after a lost connection and uses the returned order`() = runTest {
        val pending = repository.orders.value.first { it.id == "ORD-9201" }
        val confirmed = pending.copy(status = OrderStatus.IN_KITCHEN, isRotatingQrApproved = true)
        var attempts = 0
        val repo = AcropinRepository(fastFallbackApiService { id, request ->
            attempts++
            assertEquals(pending.id, id)
            assertEquals(true, request.isRotatingQrApproved)
            assertNull(request.paymentMethod)
            if (attempts == 1) throw java.io.IOException("Connection lost")
            retrofit2.Response.success(confirmed)
        })
        val before = repo.orders.value
        assertTrue(repo.approveRotatingQrOrder(pending.id).isFailure)
        assertEquals(before, repo.orders.value)
        assertEquals(confirmed, repo.approveRotatingQrOrder(pending.id).getOrThrow())
        assertEquals(confirmed, repo.orders.value.first { it.id == pending.id })
        assertTrue(repo.approveRotatingQrOrder(pending.id).isFailure)
        assertEquals(2, attempts)
    }
}
