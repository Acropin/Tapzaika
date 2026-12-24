package com.acropin.owner.payment

/**
 * Outcome of a payment gateway call. Keeps HTTP/network details behind a stable boundary
 * so payment providers can be updated or replaced without changing UI or repository flows.
 */
sealed interface PaymentResult<out T> {
    data class Success<T>(val value: T) : PaymentResult<T>
    data class Failure(
        val httpCode: Int,
        val message: String,
        val isOffline: Boolean = false,
        val requiresReauth: Boolean = false
    ) : PaymentResult<Nothing>
}

/**
 * Merchant KYC fields submitted to the backend for payment onboarding.
 * Provider API secrets stay server-side and are never stored on the device.
 */
data class MerchantKycSubmission(
    val accountType: String,
    val legalName: String,
    val panNumber: String,
    val gstin: String,
    val bankAccountNumber: String,
    val ifscCode: String,
    val upiId: String
)

/**
 * Normalized merchant payment capability status returned by the server.
 * Online checkout is enabled only when the server confirms both verification and capability.
 */
data class PaymentCapabilityStatus(
    val kycStatus: String,
    val isVerified: Boolean,
    val onlineOrdersEnabled: Boolean,
    val message: String
)

/**
 * Provider-agnostic interface for merchant payment onboarding and status checks.
 */
interface PaymentGateway {
    suspend fun submitKyc(
        bearerToken: String,
        businessKey: String,
        submission: MerchantKycSubmission
    ): PaymentResult<String>

    suspend fun checkStatus(
        bearerToken: String,
        businessKey: String
    ): PaymentResult<PaymentCapabilityStatus>
}
