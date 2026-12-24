package com.acropin.owner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.R
import com.acropin.owner.data.local.rememberDeviceGoogleSignInLauncher
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.theme.OnboardingBgBottomDark
import com.acropin.owner.ui.theme.OnboardingBgBottomLight
import com.acropin.owner.ui.theme.OnboardingBgTopDark
import com.acropin.owner.ui.theme.OnboardingBgTopLight
import com.acropin.owner.ui.theme.OnboardingBorderDark
import com.acropin.owner.ui.theme.OnboardingBorderLight
import com.acropin.owner.ui.theme.OnboardingCardDark
import com.acropin.owner.ui.theme.OnboardingCardLight
import com.acropin.owner.ui.theme.OnboardingShadowColor
import com.acropin.owner.ui.theme.OnboardingSlateAccentDark
import com.acropin.owner.ui.theme.OnboardingSlateAccentLight
import com.acropin.owner.ui.theme.OnboardingSlatePrimaryDark
import com.acropin.owner.ui.theme.OnboardingSlatePrimaryLight
import com.acropin.owner.ui.theme.OnboardingSurfaceDark
import com.acropin.owner.ui.theme.OnboardingSurfaceLight
import com.acropin.owner.ui.theme.OnboardingTextPrimaryDark
import com.acropin.owner.ui.theme.OnboardingTextPrimaryLight
import com.acropin.owner.ui.theme.OnboardingTextSecondaryDark
import com.acropin.owner.ui.theme.OnboardingTextSecondaryLight
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun EasySetupScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    isReopenedFromApp: Boolean = false,
    onComplete: () -> Unit,
    onPrintTableQrs: () -> Unit = {},
    onSkipOrClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val ownerAuthState by viewModel.ownerAuthenticationState.collectAsStateWithLifecycle()
    val credentials by viewModel.cashfreeCredentials.collectAsStateWithLifecycle()
    val verificationState by viewModel.cashfreeVerificationState.collectAsStateWithLifecycle()

    val screenBgBrush = if (darkTheme) {
        Brush.verticalGradient(listOf(OnboardingBgTopDark, OnboardingBgBottomDark))
    } else {
        Brush.verticalGradient(listOf(OnboardingBgTopLight, OnboardingBgBottomLight))
    }
    val cardBg = if (darkTheme) OnboardingCardDark else OnboardingCardLight
    val cardBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val textPrimary = if (darkTheme) OnboardingTextPrimaryDark else OnboardingTextPrimaryLight
    val textSecondary = if (darkTheme) OnboardingTextSecondaryDark else OnboardingTextSecondaryLight
    val eyebrowColor = if (darkTheme) OnboardingSlateAccentDark else OnboardingSlateAccentLight
    val inputBg = if (darkTheme) OnboardingSurfaceDark else OnboardingSurfaceLight
    val inputBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val saveBtnBg = if (darkTheme) OnboardingSlatePrimaryDark else OnboardingSlatePrimaryLight
    val saveBtnText = if (darkTheme) OnboardingBgTopDark else OnboardingCardLight
    val focusBorderColor = if (darkTheme) OnboardingSlatePrimaryDark else OnboardingSlateAccentLight

    val restaurantReady = settings.businessSlug.isNotBlank() &&
        settings.name.isNotBlank() &&
        settings.restaurantAddress.isNotBlank()
    val serverStatusChecked = settings.cashfreeKycStatus != "NOT_SUBMITTED"
    val bankComplete = settings.cashfreeLegalName.isNotBlank() &&
        settings.cashfreePanNumber.isNotBlank() &&
        settings.cashfreeBankAccountNumber.isNotBlank() &&
        settings.cashfreeIfscCode.isNotBlank()

    val initialStep = remember {
        if (!restaurantReady) 0 else 2
    }
    var currentStep by rememberSaveable { mutableStateOf(initialStep) }
    var currencyStepConfirmed by rememberSaveable { mutableStateOf(restaurantReady) }

    BackHandler(enabled = currentStep > 0 || isReopenedFromApp) {
        if (currentStep > 0) {
            currentStep -= 1
        } else if (isReopenedFromApp) {
            onSkipOrClose()
        }
    }

    // Step 1: Google Sign-In, restaurant info, fused location & venue type
    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var ownerName by remember(settings.ownerName, session.displayName, session.authProvider) {
        mutableStateOf(
            settings.ownerName.ifBlank {
                if (session.authProvider == "GOOGLE") session.displayName else ""
            }
        )
    }
    var restaurantName by remember(settings.name, settings.businessSlug) {
        mutableStateOf(
            if (settings.businessSlug.isBlank() && settings.name == "Tapzaika Bistro & Lounge") {
                ""
            } else {
                settings.name
            }
        )
    }
    var restaurantAddress by remember(settings.restaurantAddress) { mutableStateOf(settings.restaurantAddress) }
    var venueType by remember(settings.venueType) {
        mutableStateOf(
            EASY_VENUE_TYPES.firstOrNull { it.equals(settings.venueType, ignoreCase = true) }
                ?: "Restaurant"
        )
    }
    var ownerNameTouched by remember { mutableStateOf(false) }
    var restaurantNameTouched by remember { mutableStateOf(false) }
    var addressTouched by remember { mutableStateOf(false) }
    var step1Submitted by remember { mutableStateOf(false) }
    var googleShakeTrigger by remember { mutableIntStateOf(0) }
    var ownerNameShakeTrigger by remember { mutableIntStateOf(0) }
    var restaurantNameShakeTrigger by remember { mutableIntStateOf(0) }
    var addressShakeTrigger by remember { mutableIntStateOf(0) }
    var isEditingAddress by rememberSaveable { mutableStateOf(settings.restaurantAddress.isBlank()) }
    var showCompletionCelebration by rememberSaveable { mutableStateOf(false) }
    var pendingOpenTablesAfterCompletion by rememberSaveable { mutableStateOf(false) }

    val hasVerifiedOrRegisterableGoogle = session.isGoogleConnected ||
        ownerAuthState is com.acropin.owner.ui.OwnerAuthenticationState.RegistrationRequired
    val googleError = if (step1Submitted && !hasVerifiedOrRegisterableGoogle) {
        "Connect your Google account to continue"
    } else {
        null
    }
    val ownerNameError = EasySetupFieldValidator.validateOwnerName(
        raw = ownerName,
        active = ownerNameTouched || step1Submitted
    )
    val restaurantNameError = EasySetupFieldValidator.validateRestaurantName(
        raw = restaurantName,
        active = restaurantNameTouched || step1Submitted
    )
    val addressError = EasySetupFieldValidator.validateAddress(
        raw = restaurantAddress,
        active = addressTouched || step1Submitted
    )

    // Step 2: Currency selection (INR / USD only)
    var suggestedCurrency by rememberSaveable {
        mutableStateOf(if (Locale.getDefault().country.equals("US", ignoreCase = true)) "$" else "₹")
    }
    var currencyManuallyChosen by rememberSaveable { mutableStateOf(false) }
    var currencySymbol by remember(settings.currencySymbol) {
        mutableStateOf(if (settings.currencySymbol == "$") "$" else "₹")
    }

    // Step 3: QR Ready & Optional Cashfree + Bank KYC
    var cashfreeExpanded by rememberSaveable { mutableStateOf(true) }
    var env by remember(credentials.environment) { mutableStateOf(credentials.environment) }
    var accountType by remember(settings.cashfreeAccountType) {
        mutableStateOf(settings.cashfreeAccountType.ifBlank { "BUSINESS" })
    }
    var clientId by remember(credentials.clientId) { mutableStateOf(credentials.clientId) }
    var clientSecret by remember(credentials.clientSecret) { mutableStateOf(credentials.clientSecret) }
    var showClientSecret by remember { mutableStateOf(false) }

    var legalName by remember(settings.cashfreeLegalName, settings.ownerName) {
        mutableStateOf(settings.cashfreeLegalName.ifBlank { settings.ownerName })
    }
    var panNumber by remember(settings.cashfreePanNumber) { mutableStateOf(settings.cashfreePanNumber) }
    var gstin by remember(settings.cashfreeGstin) { mutableStateOf(settings.cashfreeGstin) }
    var bankAccount by remember(settings.cashfreeBankAccountNumber) { mutableStateOf(settings.cashfreeBankAccountNumber) }
    var confirmBankAccount by remember(settings.cashfreeBankAccountNumber) { mutableStateOf(settings.cashfreeBankAccountNumber) }
    var ifscCode by remember(settings.cashfreeIfscCode) { mutableStateOf(settings.cashfreeIfscCode) }
    var upiId by remember(settings.cashfreeUpiId) { mutableStateOf(settings.cashfreeUpiId) }
    var showOptionalTaxAndUpi by rememberSaveable {
        mutableStateOf(settings.cashfreeGstin.isNotBlank() || settings.cashfreeUpiId.isNotBlank())
    }

    var step3Submitted by remember { mutableStateOf(false) }
    var step3ShakeTrigger by remember { mutableIntStateOf(0) }
    var clientIdTouched by remember { mutableStateOf(false) }
    var clientSecretTouched by remember { mutableStateOf(false) }
    var legalNameTouched by remember { mutableStateOf(false) }
    var panTouched by remember { mutableStateOf(false) }
    var gstinTouched by remember { mutableStateOf(false) }
    var bankTouched by remember { mutableStateOf(false) }
    var confirmBankTouched by remember { mutableStateOf(false) }
    var ifscTouched by remember { mutableStateOf(false) }
    var upiTouched by remember { mutableStateOf(false) }

    val hasSavedSecret = credentials.clientSecret.isNotBlank()
    val clientIdError = EasySetupFieldValidator.validateCashfreeClientId(
        clientId = clientId,
        clientSecret = clientSecret,
        active = clientIdTouched || step3Submitted
    )
    val clientSecretError = EasySetupFieldValidator.validateCashfreeClientSecret(
        clientId = clientId,
        clientSecret = clientSecret,
        hasSavedSecret = hasSavedSecret,
        active = clientSecretTouched || step3Submitted
    )
    val legalNameError = EasySetupFieldValidator.validateLegalName(
        raw = legalName,
        active = legalNameTouched || step3Submitted
    )
    val panError = EasySetupFieldValidator.validatePan(
        raw = panNumber,
        active = panTouched || step3Submitted
    )
    val gstinError = EasySetupFieldValidator.validateGstin(
        raw = gstin,
        active = gstinTouched || step3Submitted
    )
    val bankError = EasySetupFieldValidator.validateBankAccount(
        raw = bankAccount,
        active = bankTouched || step3Submitted
    )
    val confirmBankError = EasySetupFieldValidator.validateConfirmBankAccount(
        bankAccount = bankAccount,
        confirmBankAccount = confirmBankAccount,
        active = confirmBankTouched || step3Submitted
    )
    val ifscError = EasySetupFieldValidator.validateIfsc(
        raw = ifscCode,
        active = ifscTouched || step3Submitted
    )
    val upiError = EasySetupFieldValidator.validateUpi(
        raw = upiId,
        active = upiTouched || step3Submitted
    )

    val listState = rememberLazyListState()
    LaunchedEffect(currentStep) {
        listState.scrollToItem(0)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedBorderColor = focusBorderColor,
        unfocusedBorderColor = inputBorder,
        focusedContainerColor = cardBg,
        unfocusedContainerColor = cardBg,
        focusedLabelColor = focusBorderColor,
        unfocusedLabelColor = textSecondary
    )

    val launchEasySetupGoogleSignIn = rememberDeviceGoogleSignInLauncher(
        onSuccess = { outcome ->
            viewModel.authenticateWithGoogle(
                displayName = outcome.displayName,
                photoUrl = outcome.photoUrl,
                idToken = outcome.idToken
            )
            // These values only prefill editable form fields; the server response controls Owner access.
            if (ownerName.isBlank() || ownerName == session.displayName) {
                ownerName = outcome.displayName
                if (EasySetupFieldValidator.isOwnerNameValid(outcome.displayName)) {
                    ownerNameTouched = true
                }
            }
            if (legalName.isBlank()) legalName = outcome.displayName
        },
        onCancelled = { viewModel.showMessage("Google Sign-In cancelled") },
        onError = { msg -> viewModel.showMessage(msg) },
        onLoadingChange = { isGoogleSigningIn = it }
    )

    fun triggerStep1ValidationAndShake() {
        step1Submitted = true
        if (!hasVerifiedOrRegisterableGoogle) {
            googleShakeTrigger += 1
        }
        if (!EasySetupFieldValidator.isOwnerNameValid(ownerName)) {
            ownerNameShakeTrigger += 1
        }
        if (!EasySetupFieldValidator.isRestaurantNameValid(restaurantName)) {
            restaurantNameShakeTrigger += 1
        }
        if (!EasySetupFieldValidator.isAddressValid(restaurantAddress)) {
            isEditingAddress = true
            addressShakeTrigger += 1
        }
    }

    fun finishRestaurantInfoSave(cleanOwner: String, cleanName: String, cleanAddress: String, tenantSlug: String) {
        val saved = viewModel.saveEasySetupVenue(
            businessSlug = tenantSlug,
            ownerName = cleanOwner,
            restaurantName = cleanName,
            restaurantAddress = cleanAddress,
            venueType = venueType,
            currencySymbol = currencySymbol,
            serverBaseUrl = viewModel.settings.value.serverBaseUrl
        )
        if (saved) {
            viewModel.syncVenueBranding(viewModel.settings.value, "Restaurant profile synchronized")
            if (legalName.isBlank() && cleanOwner.isNotBlank()) legalName = cleanOwner
            currentStep = 1
        }
    }

    var isRegisteringOwner by remember { mutableStateOf(false) }

    fun saveRestaurantInfoStep() {
        val cleanOwner = ownerName.trim()
        val cleanName = restaurantName.trim()
        val cleanAddress = restaurantAddress.trim()
        val ownerOk = EasySetupFieldValidator.isOwnerNameValid(cleanOwner)
        val nameOk = EasySetupFieldValidator.isRestaurantNameValid(cleanName)
        val addressOk = EasySetupFieldValidator.isAddressValid(cleanAddress)

        if (!hasVerifiedOrRegisterableGoogle || !ownerOk || !nameOk || !addressOk) {
            triggerStep1ValidationAndShake()
            val message = when {
                !hasVerifiedOrRegisterableGoogle -> "Connect your Google account first to continue."
                !ownerOk -> "Please enter your name"
                else -> "Please complete the highlighted restaurant details"
            }
            viewModel.showMessage(message)
            return
        }
        if (isRegisteringOwner) return

        when {
            ownerAuthState is com.acropin.owner.ui.OwnerAuthenticationState.RegistrationRequired -> {
                isRegisteringOwner = true
                viewModel.registerOwnerRestaurant(cleanName) { registered ->
                    isRegisteringOwner = false
                    if (registered) {
                        finishRestaurantInfoSave(cleanOwner, cleanName, cleanAddress, viewModel.settings.value.businessSlug)
                    }
                }
            }
            viewModel.hasVerifiedOwnerAccess() -> {
                // Preserve the server-authorized tenant slug; changing a name must not create or claim a tenant.
                finishRestaurantInfoSave(cleanOwner, cleanName, cleanAddress, viewModel.settings.value.businessSlug)
            }
            else -> viewModel.showMessage("Continue with Google first. A verified Owner restaurant session is required.")
        }
    }

    fun saveCurrencyStep() {
        val cleanOwner = ownerName.trim()
        val cleanName = restaurantName.trim().ifBlank { settings.name }
        val cleanAddress = restaurantAddress.trim().ifBlank { settings.restaurantAddress }
        val saved = viewModel.saveEasySetupVenue(
            businessSlug = settings.businessSlug,
            ownerName = cleanOwner,
            restaurantName = cleanName,
            restaurantAddress = cleanAddress,
            venueType = venueType,
            currencySymbol = currencySymbol,
            serverBaseUrl = settings.serverBaseUrl
        )
        if (saved) {
            currencyStepConfirmed = true
            currentStep = 2
        }
    }

    fun validateSaveAndVerifyPayments() {
        step3Submitted = true
        val cleanName = legalName.trim()
        val cleanPan = panNumber.trim().uppercase(Locale.US)
        val cleanGstin = gstin.trim().uppercase(Locale.US)
        val cleanBank = bankAccount.trim()
        val cleanConfirmBank = confirmBankAccount.trim()
        val cleanIfsc = ifscCode.trim().uppercase(Locale.US)
        val cleanUpi = upiId.trim()

        val valid = EasySetupFieldValidator.validateLegalName(cleanName, true) == null &&
            EasySetupFieldValidator.validatePan(cleanPan, true) == null &&
            EasySetupFieldValidator.validateGstin(cleanGstin, true) == null &&
            EasySetupFieldValidator.validateBankAccount(cleanBank, true) == null &&
            EasySetupFieldValidator.validateConfirmBankAccount(cleanBank, cleanConfirmBank, true) == null &&
            EasySetupFieldValidator.validateIfsc(cleanIfsc, true) == null &&
            EasySetupFieldValidator.validateUpi(cleanUpi, true) == null

        if (!valid) {
            step3ShakeTrigger += 1
            viewModel.showMessage("Please check the highlighted merchant KYC fields or skip for now")
            return
        }

        panNumber = cleanPan
        gstin = cleanGstin
        ifscCode = cleanIfsc
        viewModel.saveAndSyncCashfreeKyc(
            settings.copy(
                cashfreeAccountType = accountType,
                cashfreeLegalName = cleanName,
                cashfreePanNumber = cleanPan,
                cashfreeGstin = cleanGstin,
                cashfreeBankAccountNumber = cleanBank,
                cashfreeIfscCode = cleanIfsc,
                cashfreeUpiId = cleanUpi,
                cashfreeEnvironment = "SANDBOX",
                cashfreeClientIdMasked = "",
                cashfreeCredentialsConfigured = false,
                cashfreeKycStatus = "PENDING_VERIFICATION",
                cashfreeKycVerifiedAt = null
            ),
            verifyAfterSave = true
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBgBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("easy_setup_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .testTag("easy_setup_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "easy_setup_stepper") {
                EasySetupProgressTracker(
                    currentStep = currentStep,
                    step1Completed = restaurantReady || (
                        hasVerifiedOrRegisterableGoogle &&
                            EasySetupFieldValidator.isOwnerNameValid(ownerName) &&
                            EasySetupFieldValidator.isRestaurantNameValid(restaurantName) &&
                            EasySetupFieldValidator.isAddressValid(restaurantAddress) &&
                            currentStep > 0
                        ),
                    step2Completed = restaurantReady && currencyStepConfirmed,
                    step3Completed = restaurantReady && (serverStatusChecked || bankComplete || showCompletionCelebration),
                    isReopenedFromApp = isReopenedFromApp,
                    darkTheme = darkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    saveBtnBg = saveBtnBg,
                    saveBtnText = saveBtnText,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    onStepSelected = { targetStep ->
                        when (targetStep) {
                            0 -> currentStep = 0
                            1 -> if (restaurantReady) {
                                currentStep = 1
                            } else {
                                triggerStep1ValidationAndShake()
                                viewModel.showMessage("Add your restaurant details in Step 1 first")
                            }
                            else -> if (restaurantReady) {
                                currentStep = 2
                            } else {
                                triggerStep1ValidationAndShake()
                                viewModel.showMessage("Add your restaurant details in Step 1 first")
                            }
                        }
                    },
                    onSkipOrClose = onSkipOrClose
                )
            }

            item(key = "easy_setup_step_card") {
                Box(modifier = Modifier.fillMaxWidth()) {
                    AnimatedContent(
                        targetState = currentStep,
                        transitionSpec = {
                            val movingForward = targetState > initialState
                            ((slideInHorizontally(animationSpec = tween(260)) { fullWidth ->
                                if (movingForward) fullWidth / 5 else -fullWidth / 5
                            } + fadeIn(tween(240))) togetherWith (slideOutHorizontally(animationSpec = tween(200)) { fullWidth ->
                                if (movingForward) -fullWidth / 6 else fullWidth / 6
                            } + fadeOut(tween(160)))).using(SizeTransform(clip = false))
                        },
                        label = "easy_setup_step_content"
                    ) { step ->
                            when (step) {
                                0 -> EasySetupStoreStep(
                                    session = session,
                                    isGoogleSigningIn = isGoogleSigningIn,
                                    ownerName = ownerName,
                                    restaurantName = restaurantName,
                                    restaurantAddress = restaurantAddress,
                                    venueType = venueType,
                                    isEditingAddress = isEditingAddress,
                                    googleError = googleError,
                                    googleShakeTrigger = googleShakeTrigger,
                                    ownerNameError = ownerNameError,
                                    ownerNameShakeTrigger = ownerNameShakeTrigger,
                                    restaurantNameError = restaurantNameError,
                                    addressError = addressError,
                                    restaurantNameShakeTrigger = restaurantNameShakeTrigger,
                                    addressShakeTrigger = addressShakeTrigger,
                                    onContinueWithGoogle = { launchEasySetupGoogleSignIn() },
                                    onOwnerNameChange = {
                                        val deleted = it.length < ownerName.length
                                        ownerName = it
                                        if (EasySetupFieldValidator.isOwnerNameValid(it) || deleted) {
                                            ownerNameTouched = true
                                        }
                                    },
                                    onOwnerNameBlur = { ownerNameTouched = true },
                                    onRestaurantNameChange = {
                                        val deleted = it.length < restaurantName.length
                                        restaurantName = it
                                        if (EasySetupFieldValidator.isRestaurantNameValid(it) || deleted) {
                                            restaurantNameTouched = true
                                        }
                                    },
                                    onRestaurantNameBlur = { restaurantNameTouched = true },
                                    onAddressChange = {
                                        val deleted = it.length < restaurantAddress.length
                                        restaurantAddress = it
                                        if (EasySetupFieldValidator.isAddressValid(it) || deleted) {
                                            addressTouched = true
                                        }
                                    },
                                    onAddressBlur = { addressTouched = true },
                                    onLocationResolved = { resolvedAddress, countryCode ->
                                        restaurantAddress = resolvedAddress
                                        addressTouched = true
                                        isEditingAddress = false
                                        if (!currencyManuallyChosen) {
                                            if (countryCode.equals("US", ignoreCase = true)) {
                                                suggestedCurrency = "$"
                                                currencySymbol = "$"
                                            } else if (countryCode.equals("IN", ignoreCase = true)) {
                                                suggestedCurrency = "₹"
                                                currencySymbol = "₹"
                                            }
                                        }
                                    },
                                    onLocationMessage = { message -> viewModel.showMessage(message) },
                                    onLocationFetchFailed = { message ->
                                        isEditingAddress = true
                                        viewModel.showMessage(message)
                                    },
                                    onToggleManualAddressEdit = { isEditingAddress = !isEditingAddress },
                                    onVenueTypeSelected = { venueType = it },
                                    onSaveAndContinue = { saveRestaurantInfoStep() },
                                    darkTheme = darkTheme,
                                    inputBg = inputBg,
                                    inputBorder = inputBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    focusBorderColor = focusBorderColor,
                                    saveBtnBg = saveBtnBg,
                                    saveBtnText = saveBtnText,
                                    fieldColors = fieldColors
                                )

                                1 -> EasySetupCurrencyStep(
                                    currencySymbol = currencySymbol,
                                    suggestedCurrency = suggestedCurrency,
                                    onCurrencySelected = {
                                        currencyManuallyChosen = true
                                        currencySymbol = it
                                    },
                                    onBack = { currentStep = 0 },
                                    onNext = { saveCurrencyStep() },
                                    darkTheme = darkTheme,
                                    cardBorder = cardBorder,
                                    inputBg = inputBg,
                                    inputBorder = inputBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    focusBorderColor = focusBorderColor,
                                    saveBtnBg = saveBtnBg,
                                    saveBtnText = saveBtnText
                                )

                                else -> EasySetupPaymentsAndQrStep(
                                    settings = settings,
                                    hasSavedSecret = credentials.clientSecret.isNotBlank(),
                                    verificationState = verificationState,
                                    cashfreeExpanded = cashfreeExpanded,
                                    env = env,
                                    accountType = accountType,
                                    clientId = clientId,
                                    clientSecret = clientSecret,
                                    showClientSecret = showClientSecret,
                                    legalName = legalName,
                                    panNumber = panNumber,
                                    gstin = gstin,
                                    bankAccount = bankAccount,
                                    confirmBankAccount = confirmBankAccount,
                                    ifscCode = ifscCode,
                                    upiId = upiId,
                                    showOptionalTaxAndUpi = showOptionalTaxAndUpi,
                                    clientIdError = clientIdError,
                                    clientSecretError = clientSecretError,
                                    legalNameError = legalNameError,
                                    panError = panError,
                                    gstinError = gstinError,
                                    bankError = bankError,
                                    confirmBankError = confirmBankError,
                                    ifscError = ifscError,
                                    upiError = upiError,
                                    onToggleCashfreeExpanded = { cashfreeExpanded = !cashfreeExpanded },
                                    onEnvChange = { env = it },
                                    onAccountTypeChange = { accountType = it },
                                    onClientIdChange = {
                                        val deleted = it.length < clientId.length
                                        clientId = it
                                        if (it.trim().length >= 6 || deleted) clientIdTouched = true
                                    },
                                    onClientSecretChange = {
                                        val deleted = it.length < clientSecret.length
                                        clientSecret = it
                                        if (it.trim().length >= 8 || deleted) clientSecretTouched = true
                                    },
                                    onToggleShowClientSecret = { showClientSecret = !showClientSecret },
                                    onLegalNameChange = {
                                        val deleted = it.length < legalName.length
                                        legalName = it
                                        if (it.trim().isNotEmpty() || deleted) legalNameTouched = true
                                    },
                                    onPanChange = {
                                        if (it.length <= 10) {
                                            val deleted = it.length < panNumber.length
                                            panNumber = it.uppercase(Locale.US)
                                            if (it.length == 10 || deleted) panTouched = true
                                        }
                                    },
                                    onGstinChange = {
                                        if (it.length <= 15) {
                                            val deleted = it.length < gstin.length
                                            gstin = it.uppercase(Locale.US)
                                            if (it.length == 15 || deleted) gstinTouched = true
                                        }
                                    },
                                    onBankAccountChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        if (digits.length <= 18) {
                                            val deleted = digits.length < bankAccount.length
                                            bankAccount = digits
                                            if (digits.length >= 9 || deleted) bankTouched = true
                                        }
                                    },
                                    onConfirmBankAccountChange = { raw ->
                                        val digits = raw.filter { it.isDigit() }
                                        if (digits.length <= 18) {
                                            val deleted = digits.length < confirmBankAccount.length
                                            confirmBankAccount = digits
                                            if ((bankAccount.isNotEmpty() && digits.length >= bankAccount.length) || deleted) {
                                                confirmBankTouched = true
                                            }
                                        }
                                    },
                                    onIfscChange = {
                                        if (it.length <= 11) {
                                            ifscCode = it.uppercase(Locale.US)
                                            if (it.length == 11) ifscTouched = true
                                        }
                                    },
                                    onUpiChange = {
                                        upiId = it
                                        if (it.contains("@")) upiTouched = true
                                    },
                                    onToggleOptionalTaxAndUpi = { showOptionalTaxAndUpi = !showOptionalTaxAndUpi },
                                    onPaymentFieldBlur = { field ->
                                        when (field) {
                                            PaymentValidationField.CLIENT_ID -> clientIdTouched = true
                                            PaymentValidationField.CLIENT_SECRET -> clientSecretTouched = true
                                            PaymentValidationField.LEGAL_NAME -> legalNameTouched = true
                                            PaymentValidationField.PAN -> panTouched = true
                                            PaymentValidationField.BANK_ACCOUNT -> bankTouched = true
                                            PaymentValidationField.CONFIRM_BANK -> confirmBankTouched = true
                                            PaymentValidationField.IFSC -> ifscTouched = true
                                            PaymentValidationField.GSTIN -> gstinTouched = true
                                            PaymentValidationField.UPI -> upiTouched = true
                                        }
                                    },
                                    step3ShakeTrigger = step3ShakeTrigger,
                                    onBack = { currentStep = 1 },
                                    onVerifyAndSavePayments = { validateSaveAndVerifyPayments() },
                                    onPrintTableQrs = {
                                        if (restaurantReady) {
                                            pendingOpenTablesAfterCompletion = true
                                            showCompletionCelebration = true
                                        } else {
                                            currentStep = 0
                                            viewModel.showMessage("Add your restaurant details in Step 1 first")
                                        }
                                    },
                                    onOpenPortal = { viewModel.launchHostedOwnerPortal(context) },
                                    onEnterDashboard = {
                                        if (restaurantReady) {
                                            pendingOpenTablesAfterCompletion = false
                                            showCompletionCelebration = true
                                        } else {
                                            currentStep = 0
                                            viewModel.showMessage("Add your restaurant details in Step 1 first")
                                        }
                                    },
                                    darkTheme = darkTheme,
                                    cardBorder = cardBorder,
                                    inputBg = inputBg,
                                    inputBorder = inputBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    focusBorderColor = focusBorderColor,
                                    saveBtnBg = saveBtnBg,
                                    saveBtnText = saveBtnText,
                                    fieldColors = fieldColors
                                )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showCompletionCelebration,
            enter = fadeIn(tween(260)) + scaleIn(initialScale = 0.96f, animationSpec = tween(280)),
            exit = fadeOut(tween(300))
        ) {
            OnboardingCompletionCelebration(
                restaurantName = restaurantName.ifBlank { settings.name },
                openingTableQrs = pendingOpenTablesAfterCompletion,
                screenBgBrush = screenBgBrush,
                cardBg = cardBg,
                cardBorder = cardBorder,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                darkTheme = darkTheme,
                onAnimationFinished = {
                    if (pendingOpenTablesAfterCompletion) {
                        onPrintTableQrs()
                    } else {
                        onComplete()
                    }
                }
            )
        }
    }
}

@Composable
private fun OnboardingCompletionCelebration(
    restaurantName: String,
    openingTableQrs: Boolean,
    screenBgBrush: Brush,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    darkTheme: Boolean,
    onAnimationFinished: () -> Unit
) {
    val composition by rememberLottieComposition(
        LottieCompositionSpec.RawRes(R.raw.onboarding_complete_lottie)
    )
    val lottieProgress by animateLottieCompositionAsState(
        composition = composition,
        iterations = 1,
        isPlaying = true,
        speed = 1.15f
    )
    val animationCompleted = composition != null && lottieProgress >= 0.99f
    var dispatched by remember { mutableStateOf(false) }

    LaunchedEffect(animationCompleted) {
        if (animationCompleted && !dispatched) {
            delay(180L)
            if (!dispatched) {
                dispatched = true
                onAnimationFinished()
            }
        }
    }

    LaunchedEffect(Unit) {
        delay(1750L)
        if (!dispatched) {
            dispatched = true
            onAnimationFinished()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBgBrush)
            .padding(24.dp)
            .testTag("easy_setup_completion_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = if (darkTheme) 0.dp else 18.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = OnboardingShadowColor.copy(alpha = 0.09f),
                    spotColor = OnboardingShadowColor.copy(alpha = 0.09f)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LottieAnimation(
                    composition = composition,
                    progress = { lottieProgress },
                    modifier = Modifier
                        .size(172.dp)
                        .testTag("easy_setup_lottie_animation")
                )

                Text(
                    text = "You're all set!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (openingTableQrs) {
                        "Opening printable table QR codes for ${restaurantName.ifBlank { "your restaurant" }}..."
                    } else {
                        "Entering dashboard for ${restaurantName.ifBlank { "your restaurant" }}..."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
