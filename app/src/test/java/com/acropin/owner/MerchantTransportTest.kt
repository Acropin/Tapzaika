package com.acropin.owner

import com.acropin.owner.data.remote.*
import com.squareup.moshi.Moshi
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.*
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MerchantTransportTest {
    @Test fun merchantStatusHasNoBodyAndNeverUsesCustomerCheckout() = runBlocking {
        val calls = mutableListOf<String>()
        val client = OkHttpClient.Builder().addInterceptor { chain ->
            val request = chain.request()
            calls.add(request.method + " " + request.url.encodedPath)
            assertEquals("Bearer test", request.header("Authorization"))
            assertNull(request.url.query)
            if (request.method == "GET") {
                assertNull(request.body)
            } else {
                val json = Buffer().also { request.body!!.writeTo(it) }.readUtf8()
                assertTrue(json.contains("\"businessLegalName\":\"Cafe\""))
                assertTrue(json.contains("\"upiVpa\":\"cafe@upi\""))
                assertFalse(json.contains("clientSecret"))
            }
            Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("""{"status":"PENDING","verified":false}""".toResponseBody()).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://example.invalid/").client(client)
            .addConverterFactory(MoshiConverterFactory.create(Moshi.Builder().build()))
            .build().create(AcropinApiService::class.java)
        api.syncCashfreeKyc("Bearer test", "cafe", CashfreeKycRequest(legalName = "Cafe",
            panNumber = "", bankAccountNumber = "", ifscCode = "", upiId = "cafe@upi"))
        api.verifyCashfreeIntegration("Bearer test", "cafe")
        assertEquals(listOf("POST /api/businesses/cafe/payments/cashfree/kyc",
            "GET /api/businesses/cafe/payments/cashfree/status"), calls)
    }
}
