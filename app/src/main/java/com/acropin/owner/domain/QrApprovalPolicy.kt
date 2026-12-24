package com.acropin.owner.domain

/**
 * Domain rules separating permanent printed table QR codes from short-lived rotating approval QRs.
 */
object QrApprovalPolicy {
    /** Rotating Pay Later approval window in milliseconds (matches server HMAC step). */
    const val PAY_LATER_STEP_MILLIS = 10_000L

    /** Remaining seconds left in the current rotating QR window. */
    fun secondsRemainingInWindow(nowMillis: Long, stepMillis: Long = PAY_LATER_STEP_MILLIS): Int {
        val safeStep = stepMillis.coerceAtLeast(1_000L)
        val elapsed = ((nowMillis % safeStep) + safeStep) % safeStep
        return ((safeStep - elapsed + 999L) / 1_000L).toInt().coerceAtLeast(1)
    }

    /** True when the QR secret is a valid 32-byte lowercase hex key. */
    fun isValidPayLaterSecret(secret: String?): Boolean =
        secret != null && secret.matches(HEX_64_REGEX)

    /** Printed table QRs must always be static so owners can print once and reuse indefinitely. */
    const val ALLOW_AUTO_ROTATE_TABLE_QR = false

    private val HEX_64_REGEX = Regex("[0-9a-f]{64}")
}
