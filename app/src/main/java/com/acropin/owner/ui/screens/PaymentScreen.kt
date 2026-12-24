package com.acropin.owner.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.theme.AcropinChampagneBorder
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinChampagneText
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkCard
import com.acropin.owner.ui.theme.AcropinDarkInput
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinIndigoDarkTint
import com.acropin.owner.ui.theme.AcropinIndigoDeep
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmIvory
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.TextMutedDark
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun PaymentScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val cashfreeCredentials by viewModel.cashfreeCredentials.collectAsStateWithLifecycle()
    val verificationState by viewModel.cashfreeVerificationState.collectAsStateWithLifecycle()

    var showEditTaxesDialog by remember { mutableStateOf(false) }
    var showEditBrandingSheet by remember { mutableStateOf(false) }
    var requestedWizardStep by remember { mutableStateOf<Int?>(null) }

    val pickRestaurantImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                val savedLocalUri = copyPickedImageToInternalStorage(context, pickedUri)
                if (savedLocalUri != null) {
                    viewModel.syncVenueBranding(
                        settings.copy(logoUrl = savedLocalUri),
                        confirmationMessage = "Restaurant image updated"
                    )
                } else {
                    viewModel.showMessage("Could not load selected image")
                }
            }
        }
    }

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val eyebrowColor = if (darkTheme) TextMutedDark else AcropinInkMuted
    val iconBg = if (darkTheme) AcropinIndigoDarkTint else AcropinChampagneCream
    val iconTint = if (darkTheme) AcropinLuminousIndigo else Color(0xFF855812)
    val inputBg = if (darkTheme) AcropinDarkInput else AcropinWarmIvory
    val inputBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val pillBadgeBg = if (darkTheme) Color(0xFF282013) else AcropinChampagneCream
    val pillBadgeBorder = if (darkTheme) Color(0xFF473720) else AcropinChampagneBorder
    val dividerColor = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val chevronTint = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val saveBtnBg = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
    val saveBtnText = if (darkTheme) AcropinIndigoDeep else Color.White
    val focusBorderColor = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo

    val listState = rememberLazyListState()
    var secondaryCardsMounted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        secondaryCardsMounted = true
    }

    fun jumpToWizardStep(step: Int) {
        requestedWizardStep = step
        scope.launch {
            listState.animateScrollToItem(1)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("payment_screen")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("payment_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 12.dp,
                bottom = LocalAcropinBottomClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Console Header
            item(key = "payment_header", contentType = "payment_header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Payment Integration",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Text(
                        text = "Merchant profile, KYC verification & billing rules",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            }

            // Card 1: Guided 3-Step Cashfree Payment Integration & KYC Verification
            item(key = "cashfree_kyc_card", contentType = "payment_card") {
                PaymentIntegrationWizardCard(
                    viewModel = viewModel,
                    settings = settings,
                    credentials = cashfreeCredentials,
                    verificationState = verificationState,
                    darkTheme = darkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    eyebrowColor = eyebrowColor,
                    iconBg = iconBg,
                    iconTint = iconTint,
                    inputBg = inputBg,
                    inputBorder = inputBorder,
                    saveBtnBg = saveBtnBg,
                    saveBtnText = saveBtnText,
                    focusBorderColor = focusBorderColor,
                    requestedStep = requestedWizardStep,
                    onRequestedStepHandled = { requestedWizardStep = null }
                )
            }

            if (!secondaryCardsMounted) {
                item(key = "payment_lazy_spacer", contentType = "lazy_spacer") {
                    Spacer(modifier = Modifier.height(140.dp))
                }
            } else {
                // Card 1B: Linked Business, Bank & Payout Profile (Easy Setup mirror & quick update)
                item(key = "payment_linked_profile_card", contentType = "payment_card") {
                    val activeTheme = StorefrontThemeCatalog.findById(settings.themeId)
                    val slugDisplay = settings.businessSlug.ifBlank { settings.restaurantId }
                    val maskedAcct = if (settings.cashfreeBankAccountNumber.isNotBlank()) {
                        "••••${settings.cashfreeBankAccountNumber.takeLast(4)}"
                    } else {
                        "Not linked"
                    }
                    val maskedPan = if (settings.cashfreePanNumber.length >= 4) {
                        "${settings.cashfreePanNumber.take(2)}••••${settings.cashfreePanNumber.takeLast(3)}"
                    } else {
                        settings.cashfreePanNumber.ifBlank { "—" }
                    }
                    val isKycVerified = settings.cashfreeKycStatus == "VERIFIED"

                    PaymentCardContainer(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        darkTheme = darkTheme,
                        modifier = Modifier.testTag("payment_linked_profile_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                PaymentSectionHeader(
                                    eyebrow = "LINKED SETUP PROFILE",
                                    title = "Business, Bank & Payout Profile",
                                    subtitle = "Easy Setup details — view or update anytime",
                                    icon = Icons.Outlined.AccountBalance,
                                    iconBg = iconBg,
                                    iconTint = iconTint,
                                    eyebrowColor = eyebrowColor,
                                    titleColor = textPrimary,
                                    subtitleColor = textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isKycVerified) {
                                    if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
                                } else {
                                    if (darkTheme) Color(0xFF3A280E) else AcropinChampagneCream
                                },
                                modifier = Modifier.testTag("payment_profile_kyc_badge")
                            ) {
                                Text(
                                    text = if (isKycVerified) "DIRECT BANK ACTIVE" else settings.cashfreeKycStatus.replace("_", " "),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isKycVerified) {
                                        if (darkTheme) Color(0xFF6EE7B7) else StatusEmeraldLightText
                                    } else {
                                        if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        LinkedProfileInfoGroup(
                            groupTitle = "Business & Branding",
                            icon = Icons.Outlined.Storefront,
                            actionLabel = "Edit Branding",
                            actionTag = "payment_edit_branding_btn",
                            onActionClick = { showEditBrandingSheet = true },
                            rows = listOfNotNull(
                                settings.ownerName.takeIf { it.isNotBlank() }?.let { "Owner" to it },
                                "Restaurant" to "${settings.name} (${settings.venueType})",
                                settings.restaurantAddress.takeIf { it.isNotBlank() }?.let { "Address" to it },
                                "Menu Currency" to if (settings.currencySymbol == "$") "$ USD" else "₹ INR",
                                "Menu Theme" to activeTheme.name,
                                "Logo" to if (isValidImageSource(settings.logoUrl)) "Configured" else "Not added"
                            ),
                            inputBg = inputBg,
                            inputBorder = inputBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            focusBorderColor = focusBorderColor
                        )

                        LinkedProfileInfoGroup(
                            groupTitle = "Cashfree Gateway",
                            icon = Icons.Outlined.Key,
                            actionLabel = "Server status",
                            actionTag = "payment_server_status_btn",
                            onActionClick = { jumpToWizardStep(0) },
                            rows = listOf(
                                "Credentials" to "Managed on the server",
                                "Merchant Entity" to if (settings.cashfreeAccountType.equals("INDIVIDUAL", true)) "Individual" else "Business Entity"
                            ),
                            inputBg = inputBg,
                            inputBorder = inputBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            focusBorderColor = focusBorderColor
                        )

                        LinkedProfileInfoGroup(
                            groupTitle = "Direct Bank Settlement & KYC",
                            icon = Icons.Outlined.AccountBalance,
                            actionLabel = "Update Bank / KYC",
                            actionTag = "payment_update_bank_btn",
                            onActionClick = { jumpToWizardStep(1) },
                            rows = listOf(
                                "Account Holder" to settings.cashfreeLegalName.ifBlank { "Not added" },
                                "Linked Bank Account" to if (settings.cashfreeIfscCode.isNotBlank()) "$maskedAcct · ${settings.cashfreeIfscCode}" else maskedAcct,
                                "PAN / UPI" to "$maskedPan · ${settings.cashfreeUpiId.ifBlank { "No UPI" }}"
                            ),
                            inputBg = inputBg,
                            inputBorder = inputBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            focusBorderColor = focusBorderColor
                        )

                        OutlinedButton(
                            onClick = { viewModel.openEasySetup() },
                            border = BorderStroke(1.dp, cardBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("payment_open_easy_setup_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoFixHigh,
                                contentDescription = null,
                                tint = focusBorderColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Re-run Easy Setup Wizard",
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                        }
                    }
                }

                // Card 2A: Taxes & Service Charge
                item(key = "taxes_charges_card", contentType = "payment_card") {
                    val formattedTax = String.format(Locale.US, "%.1f", settings.taxPercentage)
                    val formattedService = String.format(Locale.US, "%.1f", settings.serviceChargePercentage)

                    PaymentCardContainer(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        darkTheme = darkTheme,
                        modifier = Modifier.testTag("taxes_charges_card")
                    ) {
                        PaymentSectionHeader(
                            eyebrow = "BILLING & OPERATIONS",
                            title = "Taxes, fees & checkout",
                            subtitle = "Active rates and cash-handling rules for staff",
                            icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                            iconBg = iconBg,
                            iconTint = iconTint,
                            eyebrowColor = eyebrowColor,
                            titleColor = textPrimary,
                            subtitleColor = textSecondary
                        )

                        PaymentRateSummaryRow(
                            title = "GST / Sales tax",
                            subtitle = "Applied to order subtotals",
                            valueText = "$formattedTax%",
                            pillBg = pillBadgeBg,
                            pillBorder = pillBadgeBorder,
                            titleColor = textPrimary,
                            subtitleColor = textSecondary
                        )

                        HorizontalDivider(color = dividerColor, thickness = 1.dp)

                        PaymentRateSummaryRow(
                            title = "Service charge",
                            subtitle = "Added to dine-in guest bills",
                            valueText = "$formattedService%",
                            pillBg = pillBadgeBg,
                            pillBorder = pillBadgeBorder,
                            titleColor = textPrimary,
                            subtitleColor = textSecondary
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(inputBg)
                                .border(1.dp, inputBorder, RoundedCornerShape(10.dp))
                                .clickable { showEditTaxesDialog = true }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("edit_taxes_action"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Edit tax & service rates",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Open rate editor",
                                tint = chevronTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Card 2B: Checkout & Cash Rules
                item(key = "checkout_rules_card", contentType = "payment_card") {
                    PaymentCardContainer(
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        darkTheme = darkTheme,
                        modifier = Modifier.testTag("checkout_rules_card")
                    ) {
                        PaymentSectionHeader(
                            eyebrow = "CHECKOUT CONTROLS",
                            title = "Cash & order acceptance",
                            subtitle = "Manage staff cash clearance and kitchen auto-routing",
                            icon = Icons.Outlined.Tune,
                            iconBg = iconBg,
                            iconTint = iconTint,
                            eyebrowColor = eyebrowColor,
                            titleColor = textPrimary,
                            subtitleColor = textSecondary
                        )

                        PaymentToggleRow(
                            title = "Manual cash settlement",
                            description = "Allow staff to mark unpaid orders paid with a 4-digit PIN",
                            checked = settings.allowStaffManualCash,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings(
                                    settings.copy(allowStaffManualCash = enabled),
                                    confirmationMessage = if (enabled) {
                                        "Manual cash settlement enabled"
                                    } else {
                                        "Manual cash settlement disabled"
                                    }
                                )
                            },
                            titleColor = textPrimary,
                            descriptionColor = textSecondary,
                            testTag = "manual_cash_switch"
                        )

                        HorizontalDivider(color = dividerColor, thickness = 1.dp)

                        PaymentToggleRow(
                            title = "Auto-accept paid orders",
                            description = "Route incoming verified orders directly to In Kitchen",
                            checked = settings.autoAcceptOrders,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings(
                                    settings.copy(autoAcceptOrders = enabled),
                                    confirmationMessage = if (enabled) {
                                        "Auto-accept enabled for verified orders"
                                    } else {
                                        "Auto-accept turned off"
                                    }
                                )
                            },
                            titleColor = textPrimary,
                            descriptionColor = textSecondary,
                            testTag = "auto_accept_switch"
                        )
                    }
                }
            }
        }
    }

    // Dialog: Edit Taxes & Service Charge
    if (showEditTaxesDialog) {
        var tempTax by remember(settings.taxPercentage) {
            mutableStateOf(String.format(Locale.US, "%.1f", settings.taxPercentage))
        }
        var tempService by remember(settings.serviceChargePercentage) {
            mutableStateOf(String.format(Locale.US, "%.1f", settings.serviceChargePercentage))
        }
        var taxError by remember { mutableStateOf<String?>(null) }
        var serviceError by remember { mutableStateOf<String?>(null) }

        val previewTax = tempTax.toDoubleOrNull()?.coerceIn(0.0, 100.0)
        val previewService = tempService.toDoubleOrNull()?.coerceIn(0.0, 100.0)

        AlertDialog(
            onDismissRequest = { showEditTaxesDialog = false },
            title = {
                Text(
                    text = "Edit taxes & service charge",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Configure standard rates between 0% and 100% applied to guest orders.",
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )

                    OutlinedTextField(
                        value = tempTax,
                        onValueChange = {
                            tempTax = it
                            taxError = null
                        },
                        label = { Text("GST / Sales tax (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = taxError != null,
                        supportingText = taxError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = textPrimary,
                            unfocusedTextColor = textPrimary,
                            focusedBorderColor = focusBorderColor,
                            unfocusedBorderColor = inputBorder,
                            focusedContainerColor = inputBg,
                            unfocusedContainerColor = inputBg,
                            focusedLabelColor = focusBorderColor,
                            unfocusedLabelColor = textSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_tax_input")
                    )

                    OutlinedTextField(
                        value = tempService,
                        onValueChange = {
                            tempService = it
                            serviceError = null
                        },
                        label = { Text("Service charge (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        isError = serviceError != null,
                        supportingText = serviceError?.let { err -> { Text(err) } },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = textPrimary,
                            unfocusedTextColor = textPrimary,
                            focusedBorderColor = focusBorderColor,
                            unfocusedBorderColor = inputBorder,
                            focusedContainerColor = inputBg,
                            unfocusedContainerColor = inputBg,
                            focusedLabelColor = focusBorderColor,
                            unfocusedLabelColor = textSecondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_service_charge_input")
                    )

                    if (previewTax != null && previewService != null) {
                        val sampleSubtotal = 1000.0
                        val taxAmt = sampleSubtotal * (previewTax / 100.0)
                        val serviceAmt = sampleSubtotal * (previewService / 100.0)
                        val totalAmt = sampleSubtotal + taxAmt + serviceAmt
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = inputBg,
                            border = BorderStroke(1.dp, inputBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "SAMPLE BILL PREVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    color = eyebrowColor
                                )
                                Text(
                                    text = String.format(
                                        Locale.US,
                                        "%s1000.00 + %s%.2f tax + %s%.2f service = %s%.2f",
                                        settings.currencySymbol,
                                        settings.currencySymbol,
                                        taxAmt,
                                        settings.currencySymbol,
                                        serviceAmt,
                                        settings.currencySymbol,
                                        totalAmt
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsedTax = tempTax.trim().toDoubleOrNull()
                        val parsedService = tempService.trim().toDoubleOrNull()
                        var valid = true
                        if (parsedTax == null || parsedTax < 0.0 || parsedTax > 100.0) {
                            taxError = "Enter a valid rate from 0 to 100"
                            valid = false
                        }
                        if (parsedService == null || parsedService < 0.0 || parsedService > 100.0) {
                            serviceError = "Enter a valid rate from 0 to 100"
                            valid = false
                        }
                        if (valid && parsedTax != null && parsedService != null) {
                            viewModel.updateSettings(
                                settings.copy(
                                    taxPercentage = parsedTax,
                                    serviceChargePercentage = parsedService
                                ),
                                confirmationMessage = "Tax & service rates updated"
                            )
                            showEditTaxesDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Apply", color = saveBtnText, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditTaxesDialog = false }) {
                    Text("Cancel", color = textSecondary)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }

    if (showEditBrandingSheet) {
        EditVenueProfileSheet(
            settings = settings,
            darkTheme = darkTheme,
            onPickImageClick = {
                pickRestaurantImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showEditBrandingSheet = false },
            onSave = { updatedSettings ->
                viewModel.syncVenueBranding(
                    updatedSettings,
                    confirmationMessage = "Business & menu branding updated"
                )
                showEditBrandingSheet = false
            }
        )
    }
}

@Composable
private fun LinkedProfileInfoGroup(
    groupTitle: String,
    icon: ImageVector,
    actionLabel: String,
    actionTag: String,
    onActionClick: () -> Unit,
    rows: List<Pair<String, String>>,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = inputBg,
        border = BorderStroke(1.dp, inputBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = focusBorderColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = groupTitle,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onActionClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag(actionTag)
                ) {
                    Text(
                        text = actionLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = focusBorderColor
                    )
                }
            }

            rows.forEach { (label, value) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        color = textSecondary,
                        modifier = Modifier.padding(end = 10.dp)
                    )
                    Text(
                        text = value,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
