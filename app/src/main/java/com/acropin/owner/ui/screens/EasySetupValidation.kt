package com.acropin.owner.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import java.util.Locale

internal enum class PaymentValidationField {
    CLIENT_ID,
    CLIENT_SECRET,
    LEGAL_NAME,
    PAN,
    BANK_ACCOUNT,
    CONFIRM_BANK,
    IFSC,
    GSTIN,
    UPI
}

internal object EasySetupFieldValidator {
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

    fun isOwnerNameValid(raw: String): Boolean = raw.trim().length >= 2

    fun validateOwnerName(raw: String, active: Boolean): String? {
        if (!active) return null
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Please enter your name"
            trimmed.length < 2 -> "Your name must be at least 2 characters"
            else -> null
        }
    }

    fun isRestaurantNameValid(raw: String): Boolean = raw.trim().length >= 2

    fun validateRestaurantName(raw: String, active: Boolean): String? {
        if (!active) return null
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Please enter your restaurant name"
            trimmed.length < 2 -> "Restaurant name must be at least 2 characters"
            else -> null
        }
    }

    fun isAddressValid(raw: String): Boolean = raw.trim().length >= 4

    fun validateAddress(raw: String, active: Boolean): String? {
        if (!active) return null
        val trimmed = raw.trim()
        return when {
            trimmed.isEmpty() -> "Use current location or type your address"
            trimmed.length < 4 -> "Please enter a complete street or area address"
            else -> null
        }
    }

    fun validateCashfreeClientId(
        clientId: String,
        clientSecret: String,
        active: Boolean
    ): String? {
        if (!active) return null
        val cleanId = clientId.trim()
        val hasSecret = clientSecret.trim().isNotEmpty()
        if (cleanId.isEmpty() && !hasSecret) return null
        return if (cleanId.length < 6) {
            "Enter your Cashfree App ID (min 6 characters)"
        } else {
            null
        }
    }

    fun validateCashfreeClientSecret(
        clientId: String,
        clientSecret: String,
        hasSavedSecret: Boolean,
        active: Boolean
    ): String? {
        if (!active) return null
        val cleanId = clientId.trim()
        val cleanSecret = clientSecret.trim()
        if (cleanId.isEmpty() && cleanSecret.isEmpty()) return null
        return when {
            cleanSecret.isEmpty() && !hasSavedSecret -> "Enter your Cashfree Client Secret (min 8 characters)"
            cleanSecret.isNotEmpty() && cleanSecret.length < 8 -> "Client Secret must be at least 8 characters"
            else -> null
        }
    }

    fun validateLegalName(raw: String, active: Boolean): String? {
        if (!active) return null
        return if (raw.trim().isEmpty()) "Enter account holder or business name" else null
    }

    fun isPanValid(raw: String): Boolean = PAN_REGEX.matches(raw.trim().uppercase(Locale.US))

    fun validatePan(raw: String, active: Boolean): String? {
        if (!active) return null
        val clean = raw.trim().uppercase(Locale.US)
        return when {
            clean.isEmpty() -> "Enter 10-character PAN (e.g. ABCDE1234F)"
            !PAN_REGEX.matches(clean) -> "Enter valid 10-character PAN (e.g. ABCDE1234F)"
            else -> null
        }
    }

    fun validateGstin(raw: String, active: Boolean): String? {
        if (!active) return null
        val clean = raw.trim().uppercase(Locale.US)
        if (clean.isEmpty()) return null
        return if (!GSTIN_REGEX.matches(clean)) {
            "Enter valid 15-character GSTIN or leave blank"
        } else {
            null
        }
    }

    fun isBankAccountValid(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isNotEmpty() && clean.all { it.isDigit() } && clean.length in 9..18
    }

    fun validateBankAccount(raw: String, active: Boolean): String? {
        if (!active) return null
        val clean = raw.trim()
        return when {
            clean.isEmpty() -> "Enter 9 to 18 digit bank account number"
            !clean.all { it.isDigit() } || clean.length !in 9..18 ->
                "Enter valid 9 to 18 digit bank account number"
            else -> null
        }
    }

    fun validateConfirmBankAccount(
        bankAccount: String,
        confirmBankAccount: String,
        active: Boolean
    ): String? {
        if (!active) return null
        val cleanBank = bankAccount.trim()
        val cleanConfirm = confirmBankAccount.trim()
        return when {
            cleanConfirm.isEmpty() -> "Re-enter your bank account number"
            cleanConfirm != cleanBank -> "Bank account numbers do not match"
            else -> null
        }
    }

    fun isIfscValid(raw: String): Boolean = IFSC_REGEX.matches(raw.trim().uppercase(Locale.US))

    fun validateIfsc(raw: String, active: Boolean): String? {
        if (!active) return null
        val clean = raw.trim().uppercase(Locale.US)
        return when {
            clean.isEmpty() -> "Enter 11-character IFSC (e.g. HDFC0001234)"
            !IFSC_REGEX.matches(clean) -> "Enter valid 11-character IFSC (e.g. HDFC0001234)"
            else -> null
        }
    }

    fun validateUpi(raw: String, active: Boolean): String? {
        if (!active) return null
        val clean = raw.trim()
        if (clean.isEmpty()) return null
        return if (!clean.contains("@") || clean.contains(" ")) {
            "Enter valid UPI ID (e.g. merchant@okaxis)"
        } else {
            null
        }
    }
}

/**
 * Applies a subtle, damped horizontal shake whenever [shakeTrigger] increments (> 0).
 */
internal fun Modifier.subtleValidationShake(shakeTrigger: Int): Modifier = composed {
    val offsetX = remember { Animatable(0f) }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            offsetX.snapTo(0f)
            val keyframes = listOf(-6f, 6f, -4.5f, 4.5f, -2f, 2f, 0f)
            keyframes.forEach { target ->
                offsetX.animateTo(
                    targetValue = target,
                    animationSpec = tween(durationMillis = 36, easing = FastOutLinearInEasing)
                )
            }
        }
    }

    this.offset { IntOffset(offsetX.value.dp.roundToPx(), 0) }
}
