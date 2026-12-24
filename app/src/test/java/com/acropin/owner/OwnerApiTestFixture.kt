package com.acropin.owner

import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentMethod
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.OriginOrderPage
import com.acropin.owner.data.remote.OriginOrderResponse
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.repository.AcropinRepository
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.Response

internal fun fastFallbackApiService(
    onOriginUpdate: (String, String, Map<String, String>) -> Response<OriginOrderResponse> = { _, _, _ ->
        Response.error(501, "".toResponseBody(null))
    },
    onStatusUpdate: (String, StatusUpdateRequest) -> Response<Order> = { _, _ ->
        Response.error(501, "".toResponseBody(null))
    }
): AcropinApiService = object : AcropinApiService {
    override suspend fun getOrders(token: String, tenantId: String) =
        Response.success(emptyList<Order>())
    override suspend fun getCustomerOriginOrders(token: String, slug: String) =
        Response.error<OriginOrderPage>(501, "".toResponseBody(null))
    override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>) =
        onOriginUpdate(token, id, request)
    override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>) =
        Response.error<okhttp3.ResponseBody>(501, "".toResponseBody(null))
    override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: StatusUpdateRequest) =
        onStatusUpdate(orderId, request)
    override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: CashPaymentRequest) =
        Response.error<Order>(501, "".toResponseBody(null))
    override suspend fun getMenu(token: String, tenantId: String) =
        Response.success(emptyList<MenuItem>())
    override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) =
        Response.success(item)
    override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: AvailabilityRequest) =
        Response.error<MenuItem>(501, "".toResponseBody(null))
    override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) =
        Response.success(Unit)
    override suspend fun getTables(token: String, tenantId: String) =
        Response.success(emptyList<DiningTable>())
    override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) =
        Response.success(table)
    override suspend fun getSettings(token: String, tenantId: String) =
        Response.success(RestaurantSettings())
    override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) =
        Response.success(settings)
    override suspend fun getBusinessProfile(slug: String) =
        Response.error<BusinessDetailEnvelope>(501, "".toResponseBody(null))
    override suspend fun updateBusinessBranding(token: String, slug: String, request: BrandingUpdateRequest) =
        Response.error<BrandingUpdateResponse>(501, "".toResponseBody(null))
    override suspend fun patchCustomerOrderStatus(token: String, orderId: String, request: StatusUpdateRequest) =
        Response.error<Order>(501, "".toResponseBody(null))
    override suspend fun rotateTableToken(token: String, tenantId: String, tableNumber: String) =
        Response.error<RotateTableTokenResponse>(501, "".toResponseBody(null))
    override suspend fun syncCashfreeKyc(token: String, tenantId: String, request: CashfreeKycRequest) =
        Response.error<CashfreeKycResponse>(501, "".toResponseBody(null))
    override suspend fun verifyCashfreeIntegration(token: String, tenantId: String) =
        Response.error<CashfreeVerifyResponse>(501, "".toResponseBody(null))
    override suspend fun getBusinessDiscounts(token: String, tenantId: String, slug: String) =
        Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
    override suspend fun updateBusinessDiscounts(
        token: String,
        tenantId: String,
        slug: String,
        request: com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
    ) = Response.error<com.acropin.owner.data.remote.BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
    override suspend fun issueApprovalToken(
        token: String,
        tenantId: String,
        request: com.acropin.owner.data.remote.ApprovalTokenRequestDto
    ) = Response.error<com.acropin.owner.data.remote.ApprovalTokenResponseDto>(501, "".toResponseBody(null))
}

internal fun confirmedQrApi(): AcropinApiService {
    val orders = AcropinRepository().orders.value
    return fastFallbackApiService { id, request ->
        val order = orders.first { it.id == id }
        val cash = request.paymentMethod == PaymentMethod.CASH
        Response.success(order.copy(
            status = OrderStatus.valueOf(request.status),
            isRotatingQrApproved = request.isRotatingQrApproved == true,
            paymentMethod = request.paymentMethod ?: order.paymentMethod,
            paymentState = if (cash) PaymentState.UNPAID else order.paymentState,
            isAttentionRequired = cash
        ))
    }
}
