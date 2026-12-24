package com.acropin.owner.payment

import com.acropin.owner.data.remote.AcropinApiService
import com.acropin.owner.data.remote.CashfreeKycRequest
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.util.Locale

/**
 * Cashfree implementation backed exclusively by Acropin server endpoints.
 * Handles coroutine cancellation, network errors, and null response bodies safely.
 */
class CashfreePaymentGateway(
    private val serviceProvider: () -> AcropinApiService?
) : PaymentGateway {

    override suspend fun submitKyc(
        bearerToken: String,
        businessKey: String,
        submission: MerchantKycSubmission
    ): PaymentResult<String> {
        val service = serviceProvider()
            ?: return PaymentResult.Failure(httpCode = -1, message = "Check the server URL.")
        return try {
            val response = service.syncCashfreeKyc(
                token = bearerToken,
                tenantId = businessKey,
                request = CashfreeKycRequest(
                    accountType = submission.accountType,
                    legalName = submission.legalName,
                    panNumber = submission.panNumber,
                    gstin = submission.gstin,
                    bankAccountNumber = submission.bankAccountNumber,
                    ifscCode = submission.ifscCode,
                    upiId = submission.upiId
                )
            )
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                return PaymentResult.Failure(
                    httpCode = response.code(),
                    message = "KYC sync failed (HTTP ${response.code()}).",
                    requiresReauth = response.code() == 401 || response.code() == 403
                )
            }
            PaymentResult.Success(body.message.orEmpty())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            PaymentResult.Failure(
                httpCode = -1,
                message = "KYC sync failed. Check the connection and retry.",
                isOffline = true
            )
        } catch (_: Exception) {
            PaymentResult.Failure(
                httpCode = -1,
                message = "KYC sync failed. Check the connection and retry."
            )
        }
    }

    override suspend fun checkStatus(
        bearerToken: String,
        businessKey: String
    ): PaymentResult<PaymentCapabilityStatus> {
        val service = serviceProvider()
            ?: return PaymentResult.Failure(
                httpCode = -1,
                message = "API client unavailable. Check server configuration."
            )
        return try {
            val response = service.verifyCashfreeIntegration(
                token = bearerToken,
                tenantId = businessKey
            )
            val body = response.body()
            if (!response.isSuccessful || body == null) {
                val code = response.code()
                val message = when (code) {
                    400, 422 -> "The server rejected the merchant profile (HTTP $code)."
                    401, 403 -> "Owner authorization failed (HTTP $code). Sign in with Google again."
                    else -> "Payment status server returned HTTP $code. Online checkout remains disabled."
                }
                return PaymentResult.Failure(
                    httpCode = code,
                    message = message,
                    requiresReauth = code == 401 || code == 403
                )
            }
            val rawStatus = (body.kycStatus ?: body.status).orEmpty().trim().uppercase(Locale.US)
            // Capability flags are authoritative; status labels alone never enable online checkout.
            val isVerified = body.verified == true &&
                body.onlineOrdersEnabled == true &&
                rawStatus in VERIFIED_STATUSES
            val normalizedStatus = when {
                isVerified -> "VERIFIED"
                rawStatus == "VENDOR_ACTIVE" -> "VENDOR_ACTIVE"
                rawStatus == "NOT_STARTED" -> "NOT_STARTED"
                rawStatus == "REJECTED" -> "REJECTED"
                else -> "PENDING_VERIFICATION"
            }
            val resolvedMessage = body.message?.trim()?.takeIf { it.isNotEmpty() }
                ?: if (isVerified) "The server confirmed online payment capability."
                else "Cashfree vendor status: $normalizedStatus. Online checkout remains disabled."
            PaymentResult.Success(
                PaymentCapabilityStatus(
                    kycStatus = normalizedStatus,
                    isVerified = isVerified,
                    onlineOrdersEnabled = isVerified,
                    message = resolvedMessage
                )
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            PaymentResult.Failure(
                httpCode = -1,
                message = "Payment status could not be confirmed by the server. Online checkout remains disabled.",
                isOffline = true
            )
        } catch (_: Exception) {
            PaymentResult.Failure(
                httpCode = -1,
                message = "Could not verify server-side payment status. Online checkout remains disabled."
            )
        }
    }

    private companion object {
        val VERIFIED_STATUSES = setOf("VERIFIED", "ACTIVE", "APPROVED")
    }
}
