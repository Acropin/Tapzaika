package com.acropin.owner

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.acropin.owner.data.model.ApprovalJwsCodec
import com.acropin.owner.data.model.ParsedApprovalJws
import com.acropin.owner.data.model.ApprovalJwsVerificationResult
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.QrCodeGenerator
import com.acropin.owner.data.model.QrErrorCorrectionLevel
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.StaffMember
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.ApprovalTokenRequestDto
import com.acropin.owner.data.remote.ApprovalTokenResponseDto
import com.acropin.owner.data.remote.AvailabilityRequest
import com.acropin.owner.data.remote.BrandingUpdateRequest
import com.acropin.owner.data.remote.BrandingUpdateResponse
import com.acropin.owner.data.remote.BusinessDetailEnvelope
import com.acropin.owner.data.remote.BusinessDiscountsResponseDto
import com.acropin.owner.data.remote.CashPaymentRequest
import com.acropin.owner.data.remote.CashfreeKycRequest
import com.acropin.owner.data.remote.CashfreeKycResponse
import com.acropin.owner.data.remote.CashfreeVerifyResponse
import com.acropin.owner.data.remote.OriginOrderPage
import com.acropin.owner.data.remote.OriginOrderResponse
import com.acropin.owner.data.remote.RotateTableTokenResponse
import com.acropin.owner.data.remote.StatusUpdateRequest
import com.acropin.owner.data.remote.UpdateBusinessDiscountsRequestDto
import com.acropin.owner.data.repository.AcropinRepository
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.theme.AcropinTheme
import com.acropin.owner.ui.screens.ApproveQrDialog
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response
import java.nio.charset.StandardCharsets
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RotatingQrApprovalTest {
    @Test
    fun payLaterMatchesServerAtWindowBoundary() {
        val secret = (0..31).joinToString("") { "%02x".format(it) }
        fun code(time: Long) = com.acropin.owner.data.qr.PayLater.code(secret, "cafe", "Table 1", time)
        assertEquals("42366800", code(19999))
        assertEquals("37619439", code(20000))
    }

    @Test
    fun deviceCodesRotateWithDistinctTenSecondProofs() {
        val pair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
        fun issue(time: Long) = com.acropin.owner.data.qr.ApprovalToken.issue(
            "cafe", "device", pair.private, time, ApprovalJwsCodec::encodeBase64Url
        )
        val token = issue(1000)
        val proof = ApprovalJwsCodec.verifyEs256Jws(token, mapOf("device" to pair.public), "cafe", 1015)
        assertTrue(proof is ApprovalJwsVerificationResult.Valid)
        val claims = ApprovalJwsCodec.parseCompactJws(token).getOrThrow().claims
        assertEquals(1010L, claims.exp)
        assertNotEquals(claims.jti, ApprovalJwsCodec.parseCompactJws(issue(1010)).getOrThrow().claims.jti)
        assertTrue(QrCodeGenerator.encode(token, QrErrorCorrectionLevel.M).size > 0)
    }


    @get:Rule
    val composeTestRule = createComposeRule()

    /**
     * Test-only ES256 backend simulator (never shipped in app/src/main).
     * Issues standard compact JWS tokens with RAW 64-byte R||S ES256 signatures.
     */
    private class TestBackendEs256Signer {
        private val keyPairs: Map<String, KeyPair> = mapOf(
            "key-rot-1" to generateP256KeyPair(),
            "key-rot-2" to generateP256KeyPair()
        )
        var activeKid: String = "key-rot-1"

        private fun generateP256KeyPair(): KeyPair =
            KeyPairGenerator.getInstance("EC").apply {
                initialize(ECGenParameterSpec("secp256r1"))
            }.generateKeyPair()

        fun publicKeysByKid(): Map<String, java.security.PublicKey> =
            keyPairs.mapValues { it.value.public }

        fun publicKeySpkiPem(kid: String): String {
            val encoded = Base64.getEncoder().encodeToString(keyPairs.getValue(kid).public.encoded)
            return "-----BEGIN PUBLIC KEY-----\n$encoded\n-----END PUBLIC KEY-----"
        }

        fun publicKeyJwk(kid: String): String {
            val ecPub = keyPairs.getValue(kid).public as ECPublicKey
            val x = toFixed32(ecPub.w.affineX.toByteArray())
            val y = toFixed32(ecPub.w.affineY.toByteArray())
            return JSONObject().apply {
                put("kty", "EC")
                put("crv", "P-256")
                put("kid", kid)
                put("x", ApprovalJwsCodec.encodeBase64Url(x))
                put("y", ApprovalJwsCodec.encodeBase64Url(y))
            }.toString()
        }

        fun signApprovalJws(
            iss: String,
            orderId: String? = null,
            table: String? = null,
            staffId: String? = null,
            staffRole: String? = null,
            iatSeconds: Long = System.currentTimeMillis() / 1000L,
            ttlSeconds: Long = 20L,
            kidOverride: String? = null,
            jti: String = UUID.randomUUID().toString()
        ): String {
            val kid = kidOverride ?: activeKid
            val headerJson = JSONObject().apply {
                put("alg", "ES256")
                put("typ", "acropin-approval+jwt")
                put("kid", kid)
            }.toString()

            val payloadJson = JSONObject().apply {
                put("v", 1)
                put("aud", "customer-order-approval")
                put("iss", iss)
                put("iat", iatSeconds)
                put("exp", iatSeconds + ttlSeconds)
                put("jti", jti)
                if (!orderId.isNullOrBlank()) put("orderId", orderId)
                if (!table.isNullOrBlank()) put("table", table)
                if (!staffId.isNullOrBlank()) put("staffId", staffId)
                if (!staffRole.isNullOrBlank()) put("staffRole", staffRole)
            }.toString()

            val headerB64u = ApprovalJwsCodec.encodeBase64Url(headerJson.toByteArray(StandardCharsets.UTF_8))
            val payloadB64u = ApprovalJwsCodec.encodeBase64Url(payloadJson.toByteArray(StandardCharsets.UTF_8))
            val signingInput = "$headerB64u.$payloadB64u".toByteArray(StandardCharsets.US_ASCII)

            val derSig = Signature.getInstance("SHA256withECDSA").apply {
                initSign(keyPairs.getValue(kid).private)
                update(signingInput)
            }.sign()
            val raw64Sig = derToRaw64(derSig)
            val sigB64u = ApprovalJwsCodec.encodeBase64Url(raw64Sig)
            return "$headerB64u.$payloadB64u.$sigB64u"
        }

        fun signDerOnlyForNegativeTest(iss: String): String {
            val kid = activeKid
            val headerB64u = ApprovalJwsCodec.encodeBase64Url(
                """{"alg":"ES256","typ":"acropin-approval+jwt","kid":"$kid"}""".toByteArray(StandardCharsets.UTF_8)
            )
            val iat = System.currentTimeMillis() / 1000L
            val payloadB64u = ApprovalJwsCodec.encodeBase64Url(
                """{"v":1,"aud":"customer-order-approval","iss":"$iss","iat":$iat,"exp":${iat + 20},"jti":"jti_der"}"""
                    .toByteArray(StandardCharsets.UTF_8)
            )
            val derSig = Signature.getInstance("SHA256withECDSA").apply {
                initSign(keyPairs.getValue(kid).private)
                update("$headerB64u.$payloadB64u".toByteArray(StandardCharsets.US_ASCII))
            }.sign()
            return "$headerB64u.$payloadB64u.${ApprovalJwsCodec.encodeBase64Url(derSig)}"
        }

        private fun derToRaw64(der: ByteArray): ByteArray {
            var offset = 2
            require(der[0] == 0x30.toByte())
            if ((der[1].toInt() and 0x80) != 0) {
                offset = 2 + (der[1].toInt() and 0x7F)
            }
            require(der[offset] == 0x02.toByte())
            val rLen = der[offset + 1].toInt() and 0xFF
            val rBytes = der.copyOfRange(offset + 2, offset + 2 + rLen)
            offset += 2 + rLen
            require(der[offset] == 0x02.toByte())
            val sLen = der[offset + 1].toInt() and 0xFF
            val sBytes = der.copyOfRange(offset + 2, offset + 2 + sLen)

            val out = ByteArray(64)
            copyUnsigned32(rBytes, out, 0)
            copyUnsigned32(sBytes, out, 32)
            return out
        }

        private fun copyUnsigned32(src: ByteArray, dest: ByteArray, destOffset: Int) {
            var start = 0
            while (start < src.size - 1 && src[start] == 0.toByte()) start++
            val len = src.size - start
            require(len <= 32)
            System.arraycopy(src, start, dest, destOffset + (32 - len), len)
        }

        private fun toFixed32(src: ByteArray): ByteArray {
            val out = ByteArray(32)
            var start = 0
            while (start < src.size - 1 && src[start] == 0.toByte()) start++
            val len = src.size - start
            System.arraycopy(src, start, out, 32 - len, len)
            return out
        }
    }

    private fun testApiService(
        signer: TestBackendEs256Signer,
        capturedRequests: MutableList<ApprovalTokenRequestDto> = mutableListOf(),
        failApprovalEndpoint: Boolean = false
    ): AcropinApiService = object : AcropinApiService by fastFallbackApiService() {
        override suspend fun getOrders(token: String, tenantId: String) = Response.success(emptyList<Order>())
        override suspend fun getCustomerOriginOrders(token: String, slug: String) =
            Response.error<OriginOrderPage>(501, "".toResponseBody(null))
        override suspend fun updateCustomerOriginOrder(token: String, id: String, request: Map<String, String>) =
            Response.error<OriginOrderResponse>(501, "".toResponseBody(null))
        override suspend fun updateCustomerMenuAvailability(token: String, businessSlug: String, itemId: String, request: Map<String, Boolean>) =
            Response.error<okhttp3.ResponseBody>(501, "".toResponseBody(null))
        override suspend fun updateOrderStatus(token: String, tenantId: String, orderId: String, request: StatusUpdateRequest): Response<Order> {
            val base = AcropinRepository().orders.value.firstOrNull { it.id == orderId }
                ?: return Response.error(404, "".toResponseBody(null))
            return Response.success(
                base.copy(
                    status = com.acropin.owner.data.model.OrderStatus.valueOf(request.status),
                    isRotatingQrApproved = request.isRotatingQrApproved == true,
                    paymentMethod = request.paymentMethod ?: base.paymentMethod
                )
            )
        }
        override suspend fun recordCashPayment(token: String, tenantId: String, orderId: String, request: CashPaymentRequest) =
            Response.error<Order>(501, "".toResponseBody(null))
        override suspend fun getMenu(token: String, tenantId: String) = Response.success(emptyList<MenuItem>())
        override suspend fun saveMenuItem(token: String, tenantId: String, item: MenuItem) = Response.success(item)
        override suspend fun toggleItemAvailability(token: String, tenantId: String, itemId: String, request: AvailabilityRequest) =
            Response.error<MenuItem>(501, "".toResponseBody(null))
        override suspend fun deleteMenuItem(token: String, tenantId: String, itemId: String) = Response.success(Unit)
        override suspend fun getTables(token: String, tenantId: String) = Response.success(emptyList<DiningTable>())
        override suspend fun saveTable(token: String, tenantId: String, table: DiningTable) = Response.success(table)
        override suspend fun getSettings(token: String, tenantId: String) = Response.success(RestaurantSettings())
        override suspend fun updateSettings(token: String, tenantId: String, settings: RestaurantSettings) = Response.success(settings)
        override suspend fun getBusinessProfile(slug: String) = Response.error<BusinessDetailEnvelope>(501, "".toResponseBody(null))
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
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))
        override suspend fun updateBusinessDiscounts(token: String, tenantId: String, slug: String, request: UpdateBusinessDiscountsRequestDto) =
            Response.error<BusinessDiscountsResponseDto>(501, "".toResponseBody(null))

        override suspend fun issueApprovalToken(
            token: String,
            tenantId: String,
            request: ApprovalTokenRequestDto
        ): Response<ApprovalTokenResponseDto> {
            capturedRequests.add(request)
            if (failApprovalEndpoint) {
                return Response.error(503, """{"error":"Signer unavailable"}""".toResponseBody(null))
            }
            val iat = System.currentTimeMillis() / 1000L
            val jws = signer.signApprovalJws(
                iss = request.slug,
                orderId = request.orderId,
                table = request.table,
                staffId = request.staffId,
                staffRole = request.staffRole,
                iatSeconds = iat,
                ttlSeconds = 20L
            )
            return Response.success(
                ApprovalTokenResponseDto(
                    jws = jws,
                    kid = signer.activeKid,
                    iat = iat,
                    exp = iat + 20L,
                    rotationIntervalSeconds = 15
                )
            )
        }
    }

    @Test
    fun `qr encoder encodes full signed ES256 JWS approval URL with Level-H error correction`() {
        val signer = TestBackendEs256Signer()
        val jws = signer.signApprovalJws(
            iss = "saffron-timber",
            orderId = "ORD-9201",
            table = "Table 4"
        )
        val url = StorefrontThemeCatalog.buildOrderApprovalQrUrl(
            serverBaseUrl = "https://acropin.com",
            businessKey = "saffron-timber",
            approvalToken = jws,
            shortCode = "K9X-2M4",
            orderId = "ORD-9201",
            tableNumber = "Table 4"
        )
        val matrix = QrCodeGenerator.encode(url, QrErrorCorrectionLevel.H)
        assertEquals(QrErrorCorrectionLevel.H, matrix.errorCorrectionLevel)
        assertTrue("Encoded version ${matrix.version} should fit cleanly", matrix.version in 1..28)
        assertEquals(17 + 4 * matrix.version, matrix.size)

        // Finder centers and alternating timing patterns must remain valid
        assertTrue(matrix[3, 3])
        assertTrue(matrix[matrix.size - 4, 3])
        assertTrue(matrix[3, matrix.size - 4])
        assertTrue(matrix[8, 6])
        assertTrue(!matrix[9, 6])
    }

    @Test
    fun `es256 jws codec validates raw 64-byte signatures, multiple kids, PEM and JWK keys, and rejects invalid tokens`() {
        val signer = TestBackendEs256Signer()
        val pemPub1 = ApprovalJwsCodec.parsePublicKey(signer.publicKeySpkiPem("key-rot-1"))
        val jwkPub2 = ApprovalJwsCodec.parsePublicKey(signer.publicKeyJwk("key-rot-2"))
        val keyRing = mapOf("key-rot-1" to pemPub1, "key-rot-2" to jwkPub2)
        val now = System.currentTimeMillis() / 1000L

        // Reject JWK containing private component 'd'
        val leakedJwk = JSONObject(signer.publicKeyJwk("key-rot-1")).put("d", "secret").toString()
        assertTrue(runCatching { ApprovalJwsCodec.parsePublicKey(leakedJwk) }.isFailure)

        // Valid order-specific ES256 JWS under kid 1
        val orderJws = signer.signApprovalJws(
            iss = "saffron-timber",
            orderId = "ORD-9201",
            table = "Table 4",
            iatSeconds = now,
            ttlSeconds = 20L,
            kidOverride = "key-rot-1"
        )
        val validOrder = ApprovalJwsCodec.verifyEs256Jws(
            token = orderJws,
            publicKeysByKid = keyRing,
            expectedIssuer = "saffron-timber",
            nowEpochSeconds = now + 2L
        )
        assertTrue(validOrder is ApprovalJwsVerificationResult.Valid)
        val parsed = (validOrder as ApprovalJwsVerificationResult.Valid).parsed
        assertEquals("ES256", parsed.header.alg)
        assertEquals("acropin-approval+jwt", parsed.header.typ)
        assertEquals("customer-order-approval", parsed.claims.aud)
        assertEquals("ORD-9201", parsed.claims.orderId)
        assertEquals("Table 4", parsed.claims.table)
        assertEquals(64, parsed.rawSignatureBytes.size)

        // Valid Counter QR under rotated kid 2 (no orderId/table)
        val counterJws = signer.signApprovalJws(
            iss = "saffron-timber",
            iatSeconds = now,
            ttlSeconds = 20L,
            kidOverride = "key-rot-2"
        )
        val validCounter = ApprovalJwsCodec.verifyEs256Jws(
            token = counterJws,
            publicKeysByKid = keyRing,
            expectedIssuer = "saffron-timber",
            nowEpochSeconds = now
        )
        assertTrue(validCounter is ApprovalJwsVerificationResult.Valid)
        assertNull((validCounter as ApprovalJwsVerificationResult.Valid).parsed.claims.orderId)

        // Reject expired (past 5s skew), wrong restaurant, replayed jti, tampered sig, and DER sig
        val expiredResult = ApprovalJwsCodec.verifyEs256Jws(orderJws, keyRing, "saffron-timber", now + 26L)
        assertTrue(expiredResult is ApprovalJwsVerificationResult.Invalid)

        val wrongIssResult = ApprovalJwsCodec.verifyEs256Jws(orderJws, keyRing, "other-bistro", now)
        assertTrue(wrongIssResult is ApprovalJwsVerificationResult.Invalid)

        val replayResult = ApprovalJwsCodec.verifyEs256Jws(
            orderJws, keyRing, "saffron-timber", now, consumedJtis = setOf(parsed.claims.jti)
        )
        assertTrue(replayResult is ApprovalJwsVerificationResult.Invalid)

        val parts = orderJws.split('.')
        val tampered = "${parts[0]}.${parts[1]}.${parts[2].reversed()}"
        assertTrue(ApprovalJwsCodec.verifyEs256Jws(tampered, keyRing, "saffron-timber", now) is ApprovalJwsVerificationResult.Invalid)

        val derJws = signer.signDerOnlyForNegativeTest("saffron-timber")
        assertTrue(ApprovalJwsCodec.verifyEs256Jws(derJws, keyRing, "saffron-timber", now) is ApprovalJwsVerificationResult.Invalid)
    }

    // Legacy server-issued staff credentials remain separate from the checkout QR.
    private suspend fun signed(signer: TestBackendEs256Signer, request: ApprovalTokenRequestDto): ParsedApprovalJws {
        val response = testApiService(signer).issueApprovalToken("Bearer fixture", request.slug, request)
        val body = requireNotNull(response.body())
        assertEquals(15, body.rotationIntervalSeconds)
        val token = requireNotNull(body.jws)
        assertFalse(token.startsWith("apr_"))
        val result = ApprovalJwsCodec.verifyEs256Jws(token, signer.publicKeysByKid(), request.slug, System.currentTimeMillis()/1000L)
        assertTrue(result is ApprovalJwsVerificationResult.Valid)
        return (result as ApprovalJwsVerificationResult.Valid).parsed
    }

    @Test
    fun signedOrderAndCounterHaveDistinctIdentifiersAndScopes() = runTest {
        val signer = TestBackendEs256Signer()
        val order = signed(signer, ApprovalTokenRequestDto("saffron", "ORD-9201", "Table 4"))
        val counter = signed(signer, ApprovalTokenRequestDto("saffron"))
        assertEquals("ORD-9201", order.claims.orderId)
        assertEquals("Table 4", order.claims.table)
        assertNull(counter.claims.orderId)
        assertNull(counter.claims.table)
        assertNotEquals(order.rawToken, counter.rawToken)
        assertNotEquals(order.claims.jti, counter.claims.jti)
    }

    @Test
    fun signingFailureDoesNotProduceFallbackCredentials() = runTest {
        val api = testApiService(TestBackendEs256Signer(), failApprovalEndpoint = true)
        val result = api.issueApprovalToken("Bearer fixture","saffron",ApprovalTokenRequestDto("saffron"))
        assertEquals(503,result.code())
        assertNull(result.body())
    }

    @Test
    fun signedStaffApprovalsPreserveWaiterAndCashierIdentity() = runTest {
        val signer = TestBackendEs256Signer()
        for ((id,role) in listOf("stf_01" to "WAITER","stf_02" to "CASHIER")) {
            val token = signed(signer,ApprovalTokenRequestDto("saffron",staffId=id,staffRole=role))
            assertEquals(id,token.claims.staffId)
            assertEquals(role,token.claims.staffRole)
        }
    }

    @Test
    fun ownerCanReturnToManualApprovalWithoutRegisteringAKey() {
        val order = AcropinRepository().orders.value.first().copy(status = OrderStatus.RECEIVED)
        composeTestRule.setContent {
            AcropinTheme(darkTheme = false) {
                ApproveQrDialog(listOf(order), emptyMap(), emptyList(), "₹", false, {}, {}, {}, {},
                    approvalSlug = "cafe", payLaterSecret = "")
            }
        }
        composeTestRule.onNodeWithTag("rotating_approval_qr").assertDoesNotExist()
        composeTestRule.onNodeWithText("Table QR Codes").assertDoesNotExist()
        composeTestRule.onNodeWithTag("manage_pending_orders").performClick()
        composeTestRule.onNodeWithTag("approve_qr_confirm_${order.id}").assertExists()
        composeTestRule.onNodeWithText("Table QR Codes").assertDoesNotExist()
    }

    @Test
    fun pendingConfirmationDisablesRepeatedApprovalAndExposesNoStaffQr() {
        val repo = AcropinRepository()
        val order = repo.orders.value.first().copy(status=OrderStatus.RECEIVED)
        composeTestRule.setContent {
            AcropinTheme(darkTheme=false) {
                ApproveQrDialog(listOf(order), mapOf(order.id to com.acropin.owner.ui.QrApprovalState.Submitting),
                    emptyList(), "₹", false, {}, {}, {}, {})
            }
        }
        composeTestRule.onNodeWithTag("approve_qr_confirm_${order.id}").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("approve_qr_cash_${order.id}").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("rotating_approval_qr_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("rotating_approval_qr_signin_notice").assertExists()
        composeTestRule.onNodeWithText("Table QR Codes").assertDoesNotExist()
    }
}
