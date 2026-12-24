package com.acropin.owner.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.model.CashfreeCredentials
import com.acropin.owner.data.model.CashfreeVerificationState
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.components.AcropinFastSwitch
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinChampagneText
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkInput
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinIndigoBorder
import com.acropin.owner.ui.theme.AcropinIndigoDarkBorder
import com.acropin.owner.ui.theme.AcropinIndigoDarkTint
import com.acropin.owner.ui.theme.AcropinIndigoWash
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmIvory
import com.acropin.owner.ui.theme.InterFontFamily
import com.acropin.owner.ui.theme.ManropeFontFamily
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import java.util.Locale

private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$")

@Composable
internal fun PaymentIntegrationWizardCard(
    viewModel: AcropinOwnerViewModel,
    settings: RestaurantSettings,
    credentials: CashfreeCredentials,
    verificationState: CashfreeVerificationState,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    eyebrowColor: Color,
    iconBg: Color,
    iconTint: Color,
    inputBg: Color,
    inputBorder: Color,
    saveBtnBg: Color,
    saveBtnText: Color,
    focusBorderColor: Color,
    requestedStep: Int? = null,
    onRequestedStepHandled: () -> Unit = {}
) {
    val kycComplete = settings.cashfreeLegalName.isNotBlank() &&
        settings.cashfreePanNumber.isNotBlank() &&
        settings.cashfreeBankAccountNumber.isNotBlank() &&
        settings.cashfreeIfscCode.isNotBlank()
    val submitted = settings.cashfreeKycStatus.uppercase(Locale.US) in
        setOf("SUBMITTED", "PENDING", "PENDING_VERIFICATION", "VENDOR_ACTIVE", "REJECTED", "VERIFIED")
    var currentStep by rememberSaveable(settings.restaurantId) {
        mutableStateOf(if (kycComplete || submitted) 2 else 1)
    }
    LaunchedEffect(requestedStep) {
        requestedStep?.let {
            currentStep = it.coerceIn(0, 2)
            onRequestedStepHandled()
        }
    }

    var legalName by remember(settings.restaurantId, settings.cashfreeLegalName) { mutableStateOf(settings.cashfreeLegalName) }
    var pan by remember(settings.restaurantId, settings.cashfreePanNumber) { mutableStateOf(settings.cashfreePanNumber) }
    var gstin by remember(settings.restaurantId, settings.cashfreeGstin) { mutableStateOf(settings.cashfreeGstin) }
    var bankAccount by remember(settings.restaurantId, settings.cashfreeBankAccountNumber) { mutableStateOf(settings.cashfreeBankAccountNumber) }
    var confirmBankAccount by remember(settings.restaurantId, settings.cashfreeBankAccountNumber) { mutableStateOf(settings.cashfreeBankAccountNumber) }
    var ifsc by remember(settings.restaurantId, settings.cashfreeIfscCode) { mutableStateOf(settings.cashfreeIfscCode) }
    var upi by remember(settings.restaurantId, settings.cashfreeUpiId) { mutableStateOf(settings.cashfreeUpiId) }
    var accountType by remember(settings.restaurantId, settings.cashfreeAccountType) {
        mutableStateOf(settings.cashfreeAccountType.ifBlank { "BUSINESS" })
    }
    var submitAttempted by remember(settings.restaurantId) { mutableStateOf(false) }

    val checking = verificationState is CashfreeVerificationState.Verifying
    val serverResult = verificationState as? CashfreeVerificationState.ResultStatus
    val serverSaysOnlineEnabled = serverResult?.onlineOrdersEnabled == true &&
        settings.cashfreeKycStatus == "VERIFIED"
    val panValid = PAN_REGEX.matches(pan.trim().uppercase(Locale.US))
    val gstinValid = gstin.isBlank() || GSTIN_REGEX.matches(gstin.trim().uppercase(Locale.US))
    val ifscValid = IFSC_REGEX.matches(ifsc.trim().uppercase(Locale.US))
    val bankValid = bankAccount.trim().matches(Regex("[0-9]{6,18}"))
    val kycFormValid = legalName.trim().length >= 2 && panValid && gstinValid &&
        bankValid && bankAccount == confirmBankAccount && ifscValid

    Card(
        modifier = Modifier.fillMaxWidth().testTag("cashfree_kyc_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = iconBg) {
                    Icon(
                        androidx.compose.material.icons.Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.padding(12.dp).size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Cashfree merchant setup", color = textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Server-managed integration", color = eyebrowColor, style = MaterialTheme.typography.labelSmall)
                }
                Surface(shape = CircleShape, color = if (serverSaysOnlineEnabled) StatusEmeraldBg else inputBg) {
                    Text(
                        if (serverSaysOnlineEnabled) "ENABLED" else "NOT LIVE",
                        color = if (serverSaysOnlineEnabled) StatusEmeraldLightText else textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Server status", "Merchant KYC", "Capability").forEachIndexed { index, label ->
                    val selected = currentStep == index
                    Surface(
                        modifier = Modifier.weight(1f).clickable { currentStep = index },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) iconBg else inputBg,
                        border = BorderStroke(1.dp, if (selected) focusBorderColor else cardBorder)
                    ) {
                        Text(
                            label,
                            color = if (selected) iconTint else textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            when (currentStep) {
                0 -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = inputBg,
                        border = BorderStroke(1.dp, inputBorder)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Credentials stay on the server", color = textPrimary, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Cashfree Client ID, Client Secret and webhook secrets are configured as Cloudflare Worker secrets. The Owner APK never collects or stores them.",
                                color = textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (credentials.hasCredentials) {
                                Text(
                                    "Legacy device credentials were detected. They are no longer used and will be cleared.",
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Text(
                                "Current server status: ${settings.cashfreeKycStatus.replace('_', ' ')}",
                                color = textPrimary,
                                fontWeight = FontWeight.Medium
                            )
                            Button(
                                onClick = { viewModel.verifyCashfreeKycStatus() },
                                enabled = !checking,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg, contentColor = saveBtnText),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(androidx.compose.material.icons.Icons.Outlined.VerifiedUser, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Check server status", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    TextButton(onClick = { currentStep = 1 }) {
                        Text("Continue to merchant KYC", color = iconTint, fontWeight = FontWeight.Bold)
                    }
                }
                1 -> {
                    Text(
                        "Submit the merchant profile for server-side verification. Bank and tax fields are encrypted in local app storage and sent only over HTTPS to the central backend.",
                        color = textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("BUSINESS", "INDIVIDUAL").forEach { value ->
                            val selected = accountType == value
                            Surface(
                                modifier = Modifier.weight(1f).clickable { accountType = value },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) iconBg else inputBg,
                                border = BorderStroke(1.dp, if (selected) focusBorderColor else cardBorder)
                            ) {
                                Text(
                                    value.lowercase(Locale.US).replaceFirstChar { it.uppercase() },
                                    color = if (selected) iconTint else textSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    CashfreeKycTextField("cashfree_legal_name_input", "Legal name", legalName, { legalName = it }, inputBg, inputBorder, textPrimary, focusBorderColor)
                    CashfreeKycTextField("cashfree_pan_input", "PAN", pan, { pan = it.uppercase(Locale.US) }, inputBg, inputBorder, textPrimary, focusBorderColor,
                        isError = submitAttempted && !panValid, supportingText = if (submitAttempted && !panValid) "Enter a valid PAN." else null,
                        keyboardType = KeyboardType.Ascii, capitalization = KeyboardCapitalization.Characters)
                    CashfreeKycTextField("cashfree_bank_account_input", "Bank account number", bankAccount, { bankAccount = it.filter(Char::isDigit).take(18) }, inputBg, inputBorder, textPrimary, focusBorderColor,
                        isError = submitAttempted && !bankValid, supportingText = if (submitAttempted && !bankValid) "Enter a 6–18 digit account number." else null,
                        keyboardType = KeyboardType.Number)
                    CashfreeKycTextField("cashfree_confirm_bank_account_input", "Confirm bank account number", confirmBankAccount, { confirmBankAccount = it.filter(Char::isDigit).take(18) }, inputBg, inputBorder, textPrimary, focusBorderColor,
                        isError = submitAttempted && confirmBankAccount != bankAccount, supportingText = if (submitAttempted && confirmBankAccount != bankAccount) "Account numbers do not match." else null,
                        keyboardType = KeyboardType.Number)
                    CashfreeKycTextField("cashfree_ifsc_input", "IFSC", ifsc, { ifsc = it.uppercase(Locale.US) }, inputBg, inputBorder, textPrimary, focusBorderColor,
                        isError = submitAttempted && !ifscValid, supportingText = if (submitAttempted && !ifscValid) "Enter a valid IFSC code." else null,
                        keyboardType = KeyboardType.Ascii, capitalization = KeyboardCapitalization.Characters)
                    var expanded by remember(settings.restaurantId, settings.cashfreeGstin, settings.cashfreeUpiId) {
                        mutableStateOf(gstin.isNotBlank() || upi.isNotBlank())
                    }
                    val invalidGstin = submitAttempted && !gstinValid
                    TextButton(
                        onClick = { expanded = !expanded },
                        enabled = !invalidGstin,
                        modifier = Modifier.testTag("toggle_optional_kyc_fields_btn")
                    ) {
                        Text((if (expanded || invalidGstin) "− " else "+ ") +
                            androidx.compose.ui.res.stringResource(com.acropin.owner.R.string.optional_cashfree_details))
                    }
                    if (expanded || invalidGstin) {
                        CashfreeKycTextField("cashfree_gstin_input", "GSTIN (optional)", gstin, { gstin = it.uppercase(Locale.US) }, inputBg, inputBorder, textPrimary, focusBorderColor,
                            isError = submitAttempted && !gstinValid, supportingText = if (submitAttempted && !gstinValid) "Enter a valid GSTIN or leave it blank." else null,
                            keyboardType = KeyboardType.Ascii, capitalization = KeyboardCapitalization.Characters)
                        CashfreeKycTextField("cashfree_upi_input", "UPI ID (optional)", upi, { upi = it.trim() }, inputBg, inputBorder, textPrimary, focusBorderColor)
                    }
                    Button(
                        onClick = {
                            submitAttempted = true
                            if (kycFormValid) {
                                viewModel.saveAndSyncCashfreeKyc(
                                    settings.copy(
                                        cashfreeAccountType = accountType,
                                        cashfreeLegalName = legalName.trim(),
                                        cashfreePanNumber = pan.trim().uppercase(Locale.US),
                                        cashfreeGstin = gstin.trim().uppercase(Locale.US),
                                        cashfreeBankAccountNumber = bankAccount,
                                        cashfreeIfscCode = ifsc.trim().uppercase(Locale.US),
                                        cashfreeUpiId = upi.trim()
                                    ),
                                    verifyAfterSave = true
                                )
                                currentStep = 2
                            }
                        },
                        enabled = !checking,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg, contentColor = saveBtnText),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        else Icon(androidx.compose.material.icons.Icons.Default.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Submit merchant profile", fontWeight = FontWeight.Bold)
                    }
                }
                else -> {
                    val resultMessage = serverResult?.message ?: settings.cashfreeKycMessage
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = inputBg,
                        border = BorderStroke(1.dp, inputBorder)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Server capability", color = textPrimary, fontWeight = FontWeight.Bold)
                            Text(
                                resultMessage.ifBlank { "Check the server to retrieve the current merchant and payment status." },
                                color = textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                if (serverSaysOnlineEnabled) "Online checkout is enabled by the server."
                                else "Online checkout and payouts remain disabled until the server explicitly confirms both verification and capability.",
                                color = if (serverSaysOnlineEnabled) StatusEmeraldLightText else textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Merchant status: ${settings.cashfreeKycStatus.replace('_', ' ')}",
                                color = textSecondary,
                                style = MaterialTheme.typography.labelMedium
                            )
                            Button(
                                onClick = { viewModel.verifyCashfreeKycStatus() },
                                enabled = !checking,
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg, contentColor = saveBtnText),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (checking) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                else Icon(androidx.compose.material.icons.Icons.Outlined.VerifiedUser, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Recheck server capability", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (serverSaysOnlineEnabled) {
                        Surface(color = StatusEmeraldBg, shape = RoundedCornerShape(12.dp)) {
                            Text(
                                "The central backend confirmed online payment capability.",
                                color = StatusEmeraldLightText,
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text(
                            "Sandbox/vendor status is not the same as production checkout readiness. Do not accept online payments based on this screen alone.",
                            color = textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    TextButton(onClick = { currentStep = 1 }) {
                        Text("Edit merchant profile", color = iconTint)
                    }
                }
            }

            if (checking) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = iconTint)
            }
        }
    }
}

@Composable
private fun CashfreeKycTextField(
    tag: String,
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    background: Color,
    border: Color,
    textColor: Color,
    focusColor: Color,
    isError: Boolean = false,
    supportingText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        isError = isError,
        supportingText = supportingText?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, capitalization = capitalization),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            focusedBorderColor = focusColor,
            unfocusedBorderColor = border,
            focusedContainerColor = background,
            unfocusedContainerColor = background,
            focusedLabelColor = focusColor,
            unfocusedLabelColor = textColor.copy(alpha = 0.7f)
        ),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag(tag)
    )
}

@Composable
internal fun StepSelectorChip(
    stepNumber: Int,
    label: String,
    isSelected: Boolean,
    isCompleted: Boolean,
    darkTheme: Boolean,
    focusBorderColor: Color,
    textPrimary: Color,
    textSecondary: Color,
    cardBg: Color,
    cardBorder: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        isSelected && darkTheme -> AcropinIndigoDarkTint
        isSelected -> AcropinIndigoWash
        else -> cardBg
    }
    val borderColor = when {
        isSelected -> focusBorderColor
        isCompleted -> Color(0xFF10B981).copy(alpha = 0.55f)
        else -> cardBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCompleted -> Color(0xFF047857)
                            isSelected -> focusBorderColor
                            else -> if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                } else {
                    Text(
                        text = "$stepNumber",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isSelected && darkTheme -> Color(0xFF111930)
                            isSelected -> Color.White
                            else -> textPrimary
                        }
                    )
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) textPrimary else textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun EnvironmentOptionPill(
    title: String,
    selected: Boolean,
    focusBorderColor: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash
        } else {
            inputBg
        },
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) focusBorderColor else inputBorder),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Text(
                text = title,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) textPrimary else textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ReadinessSummaryRow(
    title: String,
    subtitle: String,
    isReady: Boolean,
    icon: ImageVector,
    onEditClick: () -> Unit,
    editTag: String,
    darkTheme: Boolean,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = inputBg,
        border = BorderStroke(1.dp, inputBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (isReady) {
                            if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
                        } else {
                            if (darkTheme) AcropinDarkInput else AcropinWarmIvory
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isReady) Icons.Default.CheckCircle else icon,
                    contentDescription = null,
                    tint = if (isReady) StatusEmeraldLightText else textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            TextButton(
                onClick = onEditClick,
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag(editTag)
            ) {
                Text(
                    text = if (isReady) "Edit" else "Fix",
                    color = focusBorderColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                )
            }
        }
    }
}

@Composable
internal fun PaymentCardContainer(
    cardBg: Color,
    cardBorder: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
internal fun PaymentSectionHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    eyebrowColor: Color,
    titleColor: Color,
    subtitleColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = eyebrow,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                color = eyebrowColor
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor
            )
        }
    }
}

@Composable
internal fun PaymentRateSummaryRow(
    title: String,
    subtitle: String,
    valueText: String,
    pillBg: Color,
    pillBorder: Color,
    titleColor: Color,
    subtitleColor: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = subtitleColor
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = pillBg,
            border = BorderStroke(1.dp, pillBorder)
        ) {
            Text(
                text = valueText,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    color = titleColor
                ),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
internal fun PaymentToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    titleColor: Color,
    descriptionColor: Color,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = descriptionColor
            )
        }
        AcropinFastSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            checkedTrackColor = Color(0xFF047857),
            modifier = Modifier.testTag(testTag)
        )
    }
}
