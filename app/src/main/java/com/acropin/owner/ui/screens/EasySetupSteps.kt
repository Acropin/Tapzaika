package com.acropin.owner.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import com.acropin.owner.data.local.LocationServicesDisabledException
import com.acropin.owner.data.local.RestaurantLocationHelper
import com.acropin.owner.data.model.CashfreeVerificationState
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.RestaurantSettings
import kotlinx.coroutines.launch
import com.acropin.owner.ui.theme.OnboardingBorderDark
import com.acropin.owner.ui.theme.OnboardingBorderLight
import com.acropin.owner.ui.theme.OnboardingCardDark
import com.acropin.owner.ui.theme.OnboardingCardLight
import com.acropin.owner.ui.theme.OnboardingSelectedDark
import com.acropin.owner.ui.theme.OnboardingSelectedLight
import com.acropin.owner.ui.theme.OnboardingShadowColor
import com.acropin.owner.ui.theme.OnboardingSlateAccentDark
import com.acropin.owner.ui.theme.OnboardingSlateAccentLight
import com.acropin.owner.ui.theme.OnboardingSurfaceDark
import com.acropin.owner.ui.theme.OnboardingSurfaceLight
import com.acropin.owner.ui.theme.StatusAmber
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash

internal data class EasyCurrencyOption(
    val symbol: String,
    val code: String,
    val title: String,
    val subtitle: String
)

internal val EASY_CURRENCIES = listOf(
    EasyCurrencyOption(
        symbol = "₹",
        code = "INR",
        title = "Indian Rupee (₹)",
        subtitle = "INR · Standard across India"
    ),
    EasyCurrencyOption(
        symbol = "$",
        code = "USD",
        title = "US Dollar ($)",
        subtitle = "USD · Standard in the United States"
    )
)

internal val EASY_VENUE_TYPES = listOf(
    "Restaurant",
    "Café",
    "Bakery",
    "QSR",
    "Pizzeria",
    "Cloud Kitchen"
)

internal fun normalizeAsciiSlugPart(raw: String): String =
    java.text.Normalizer.normalize(raw.trim(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .lowercase()

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EasySetupStoreStep(
    session: OwnerSession,
    isGoogleSigningIn: Boolean,
    ownerName: String,
    restaurantName: String,
    restaurantAddress: String,
    venueType: String,
    isEditingAddress: Boolean,
    googleError: String? = null,
    googleShakeTrigger: Int = 0,
    ownerNameError: String? = null,
    ownerNameShakeTrigger: Int = 0,
    restaurantNameError: String?,
    addressError: String?,
    restaurantNameShakeTrigger: Int = 0,
    addressShakeTrigger: Int = 0,
    onContinueWithGoogle: () -> Unit,
    onOwnerNameChange: (String) -> Unit,
    onOwnerNameBlur: () -> Unit = {},
    onRestaurantNameChange: (String) -> Unit,
    onRestaurantNameBlur: () -> Unit = {},
    onAddressChange: (String) -> Unit,
    onAddressBlur: () -> Unit = {},
    onLocationResolved: (formattedAddress: String, countryCode: String?) -> Unit,
    onLocationMessage: (String) -> Unit,
    onLocationFetchFailed: (String) -> Unit,
    onToggleManualAddressEdit: () -> Unit,
    onVenueTypeSelected: (String) -> Unit,
    onSaveAndContinue: () -> Unit,
    darkTheme: Boolean,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color,
    saveBtnBg: Color,
    saveBtnText: Color,
    fieldColors: TextFieldColors
) {
    val isNameValid = EasySetupFieldValidator.isRestaurantNameValid(restaurantName)
    val isOwnerNameValid = EasySetupFieldValidator.isOwnerNameValid(ownerName)
    val isAddressValid = EasySetupFieldValidator.isAddressValid(restaurantAddress)
    var nameHasBeenFocused by remember { mutableStateOf(false) }
    var ownerNameHasBeenFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("easy_setup_step_venue"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Tell us about your place",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = textPrimary
            )
            Text(
                text = "Takes under a minute to get your menu and QR codes ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary
            )
        }

        EasySetupGoogleCard(
            session = session,
            isSigningIn = isGoogleSigningIn,
            errorMessage = googleError,
            shakeTrigger = googleShakeTrigger,
            onContinueWithGoogle = onContinueWithGoogle,
            darkTheme = darkTheme,
            textPrimary = textPrimary,
            textSecondary = textSecondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProgressiveSectionLabel(
                stepLabel = "1",
                title = "Restaurant & owner",
                completed = isNameValid && isOwnerNameValid,
                darkTheme = darkTheme,
                textPrimary = textPrimary,
                textSecondary = textSecondary
            )
            OutlinedTextField(
                value = restaurantName,
                onValueChange = onRestaurantNameChange,
                label = { Text("Restaurant name *") },
                placeholder = { Text("e.g. Spice Courtyard") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = if (restaurantNameError != null) MaterialTheme.colorScheme.error else textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (isNameValid && restaurantNameError == null) {
                    {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Restaurant name valid",
                            tint = StatusEmerald,
                            modifier = Modifier
                                .size(18.dp)
                                .testTag("easy_setup_name_valid_icon")
                        )
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                isError = restaurantNameError != null,
                supportingText = restaurantNameError?.let { err ->
                    {
                        Text(
                            text = err,
                            modifier = Modifier.testTag("easy_setup_name_error_text")
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .subtleValidationShake(
                        if (restaurantNameError != null) restaurantNameShakeTrigger else 0
                    )
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            nameHasBeenFocused = true
                        } else if (nameHasBeenFocused) {
                            onRestaurantNameBlur()
                        }
                    }
                    .testTag("easy_setup_name_input")
            )

            OutlinedTextField(
                value = ownerName,
                onValueChange = onOwnerNameChange,
                label = { Text("Your name *") },
                placeholder = { Text("e.g. Aarav Sharma") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = if (ownerNameError != null) MaterialTheme.colorScheme.error else textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (isOwnerNameValid && ownerNameError == null) {
                    {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Owner name valid",
                            tint = StatusEmerald,
                            modifier = Modifier
                                .size(18.dp)
                                .testTag("easy_setup_owner_name_valid_icon")
                        )
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                isError = ownerNameError != null,
                supportingText = ownerNameError?.let { err ->
                    {
                        Text(
                            text = err,
                            modifier = Modifier.testTag("easy_setup_owner_name_error_text")
                        )
                    }
                },
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .subtleValidationShake(
                        if (ownerNameError != null) ownerNameShakeTrigger else 0
                    )
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            ownerNameHasBeenFocused = true
                        } else if (ownerNameHasBeenFocused) {
                            onOwnerNameBlur()
                        }
                    }
                    .testTag("easy_setup_owner_name_input")
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressiveSectionLabel(
                stepLabel = "2",
                title = "Location",
                completed = isAddressValid,
                darkTheme = darkTheme,
                textPrimary = textPrimary,
                textSecondary = textSecondary
            )
            LocationSelectionRow(
                address = restaurantAddress,
                isEditingManually = isEditingAddress || restaurantAddress.isBlank() || addressError != null,
                addressError = addressError,
                shakeTrigger = addressShakeTrigger,
                onLocationResolved = onLocationResolved,
                onLocationMessage = onLocationMessage,
                onLocationFetchFailed = onLocationFetchFailed,
                onToggleManualEdit = onToggleManualAddressEdit,
                onAddressChange = onAddressChange,
                onAddressBlur = onAddressBlur,
                darkTheme = darkTheme,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                focusBorderColor = focusBorderColor,
                fieldColors = fieldColors
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressiveSectionLabel(
                stepLabel = "3",
                title = "Type of place",
                completed = venueType.isNotBlank(),
                darkTheme = darkTheme,
                textPrimary = textPrimary,
                textSecondary = textSecondary
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EASY_VENUE_TYPES.forEach { type ->
                    val selected = venueType.equals(type, ignoreCase = true)
                    val chipTag = normalizeAsciiSlugPart(type)
                        .replace(Regex("[^a-z0-9]+"), "_")
                        .trim('_')
                    NeutralSelectionPill(
                        label = type,
                        selected = selected,
                        darkTheme = darkTheme,
                        focusBorderColor = focusBorderColor,
                        inputBg = if (darkTheme) inputBg else OnboardingCardLight,
                        inputBorder = inputBorder,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        onClick = { onVenueTypeSelected(type) },
                        modifier = Modifier.testTag("easy_setup_venue_type_$chipTag")
                    )
                }
            }
        }

        Button(
            onClick = onSaveAndContinue,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg, contentColor = saveBtnText),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("easy_setup_save_venue_btn")
        ) {
            Text(
                text = "Continue",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = saveBtnText,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
internal fun LocationSelectionRow(
    address: String,
    isEditingManually: Boolean,
    addressError: String?,
    shakeTrigger: Int = 0,
    onLocationResolved: (formattedAddress: String, countryCode: String?) -> Unit,
    onLocationMessage: (String) -> Unit,
    onLocationFetchFailed: (String) -> Unit,
    onToggleManualEdit: () -> Unit,
    onAddressChange: (String) -> Unit,
    onAddressBlur: () -> Unit = {},
    darkTheme: Boolean,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color,
    fieldColors: TextFieldColors,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isFetchingLocation by remember { mutableStateOf(false) }
    var locationStatusError by remember { mutableStateOf<String?>(null) }
    var showOpenLocationSettings by remember { mutableStateOf(false) }
    var addressHasBeenFocused by remember { mutableStateOf(false) }

    suspend fun fetchFromPlayServices(showFeedback: Boolean) {
        isFetchingLocation = true
        locationStatusError = null
        showOpenLocationSettings = false
        val result = RestaurantLocationHelper.fetchCurrentAddress(context)
        isFetchingLocation = false
        result.onSuccess { resolved ->
            if (resolved.formattedAddress.isNotBlank()) {
                locationStatusError = null
                showOpenLocationSettings = false
                onLocationResolved(resolved.formattedAddress, resolved.countryCode)
                if (showFeedback) {
                    onLocationMessage("Location filled from your device")
                }
            } else {
                val msg = "Could not resolve street address. Please type it below."
                locationStatusError = msg
                onLocationFetchFailed(msg)
            }
        }.onFailure { err ->
            val msg = err.message ?: "Could not detect location. Please type your address."
            locationStatusError = msg
            showOpenLocationSettings = err is LocationServicesDisabledException
            if (showFeedback) {
                onLocationFetchFailed(msg)
            }
        }
    }

    val preciseLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val preciseGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (preciseGranted || coarseGranted) {
            coroutineScope.launch {
                fetchFromPlayServices(showFeedback = true)
            }
        } else {
            val msg = "Location permission declined. You can type your address below."
            locationStatusError = msg
            onLocationFetchFailed(msg)
        }
    }

    LaunchedEffect(Unit) {
        if (address.isBlank() && RestaurantLocationHelper.hasLocationPermission(context)) {
            fetchFromPlayServices(showFeedback = false)
        }
    }

    fun onDetectLocationClicked() {
        if (isFetchingLocation) return
        if (RestaurantLocationHelper.hasLocationPermission(context)) {
            coroutineScope.launch {
                fetchFromPlayServices(showFeedback = true)
            }
        } else {
            preciseLocationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val containerBg = if (darkTheme) OnboardingSurfaceDark else OnboardingCardLight
    val containerBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val badgeBg = if (darkTheme) OnboardingCardDark else OnboardingSurfaceLight
    val pillBg = if (darkTheme) OnboardingSelectedDark else OnboardingSurfaceLight
    val pillBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val hasAddress = address.isNotBlank()
    val isAddressValid = EasySetupFieldValidator.isAddressValid(address)
    val animatedContainerBorder by animateColorAsState(
        targetValue = when {
            addressError != null -> MaterialTheme.colorScheme.error
            isAddressValid -> StatusEmerald.copy(alpha = 0.6f)
            else -> containerBorder
        },
        animationSpec = tween(durationMillis = 220),
        label = "location_row_border"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerBg,
        border = BorderStroke(if (addressError != null) 1.5.dp else 1.dp, animatedContainerBorder),
        modifier = modifier
            .fillMaxWidth()
            .subtleValidationShake(if (addressError != null) shakeTrigger else 0)
            .testTag("easy_setup_location_row")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg)
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isFetchingLocation) {
                        CircularProgressIndicator(
                            color = focusBorderColor,
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .size(18.dp)
                                .testTag("easy_setup_location_loading")
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.MyLocation,
                            contentDescription = "Restaurant location",
                            tint = textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Restaurant location",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                    Text(
                        text = when {
                            isFetchingLocation -> "Detecting your precise address..."
                            hasAddress -> address
                            else -> "Auto-detect via GPS or enter address below"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("easy_setup_detected_address_text")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onDetectLocationClicked() },
                    enabled = !isFetchingLocation,
                    shape = RoundedCornerShape(12.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("easy_setup_use_location_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isFetchingLocation) {
                            CircularProgressIndicator(
                                color = textPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.MyLocation,
                                contentDescription = "Use current location",
                                tint = textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isFetchingLocation) "Detecting..." else "Use Current Location",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (hasAddress && addressError == null) {
                    Surface(
                        onClick = onToggleManualEdit,
                        shape = RoundedCornerShape(12.dp),
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("easy_setup_edit_address_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isEditingManually) Icons.Default.Check else Icons.Outlined.Edit,
                                contentDescription = if (isEditingManually) "Done editing address" else "Edit address manually",
                                tint = textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isEditingManually) "Done" else "Edit",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            if (locationStatusError != null && !isFetchingLocation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = locationStatusError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("easy_setup_location_status_error")
                    )
                    if (showOpenLocationSettings) {
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = "Turn on GPS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isEditingManually) {
                OutlinedTextField(
                    value = address,
                    onValueChange = onAddressChange,
                    label = { Text("Street, neighborhood & city *") },
                    placeholder = { Text("e.g. 12 MG Road, Bengaluru") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (addressError != null) MaterialTheme.colorScheme.error else textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = if (isAddressValid && addressError == null) {
                        {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Address valid",
                                tint = StatusEmerald,
                                modifier = Modifier
                                    .size(18.dp)
                                    .testTag("easy_setup_address_valid_icon")
                            )
                        }
                    } else {
                        null
                    },
                    minLines = 2,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    isError = addressError != null,
                    supportingText = addressError?.let { err ->
                        {
                            Text(
                                text = err,
                                modifier = Modifier.testTag("easy_setup_address_error_text")
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                addressHasBeenFocused = true
                            } else if (addressHasBeenFocused) {
                                onAddressBlur()
                            }
                        }
                        .testTag("easy_setup_address_input")
                )
            }
        }
    }
}

@Composable
internal fun EasySetupCurrencyStep(
    currencySymbol: String,
    suggestedCurrency: String,
    onCurrencySelected: (String) -> Unit,
    onBack: () -> Unit,
    onNext: () -> Unit,
    darkTheme: Boolean,
    cardBorder: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color,
    saveBtnBg: Color,
    saveBtnText: Color
) {
    val selectedCardBg = if (darkTheme) OnboardingSelectedDark else OnboardingSelectedLight
    val unselectedCardBg = if (darkTheme) OnboardingCardDark else OnboardingCardLight
    val badgeBg = if (darkTheme) OnboardingCardDark else OnboardingSelectedLight
    val badgeBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val badgeText = if (darkTheme) OnboardingSlateAccentDark else OnboardingSlateAccentLight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("easy_setup_step_currency"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Choose your menu currency",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = textPrimary
            )
            Text(
                text = "Pick the currency your guests will see on your digital menu.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            EASY_CURRENCIES.forEach { opt ->
                val selected = currencySymbol == opt.symbol
                val isSuggested = suggestedCurrency == opt.symbol
                val cardFill = if (selected) selectedCardBg else unselectedCardBg
                val strokeColor = if (selected) focusBorderColor else inputBorder

                Surface(
                    onClick = { onCurrencySelected(opt.symbol) },
                    shape = RoundedCornerShape(18.dp),
                    color = cardFill,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, strokeColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 80.dp)
                        .shadow(
                            elevation = if (darkTheme || !selected) 0.dp else 4.dp,
                            shape = RoundedCornerShape(18.dp),
                            ambientColor = OnboardingShadowColor.copy(alpha = 0.06f),
                            spotColor = OnboardingShadowColor.copy(alpha = 0.06f)
                        )
                        .testTag("easy_setup_currency_${opt.code}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) focusBorderColor.copy(alpha = 0.12f)
                                    else inputBg
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = opt.symbol,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = opt.title,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                if (isSuggested) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = badgeBg,
                                        border = BorderStroke(1.dp, badgeBorder)
                                    ) {
                                        Text(
                                            text = "Suggested",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = badgeText,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = opt.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (selected) saveBtnBg else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Selected ${opt.code}",
                                    tint = saveBtnText,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                border = BorderStroke(1.dp, cardBorder),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("easy_setup_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Back", color = textPrimary, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onNext,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = saveBtnBg, contentColor = saveBtnText),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("easy_setup_currency_next_btn")
            ) {
                Text(
                    text = "Next",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = saveBtnText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
internal fun EasySetupPaymentsAndQrStep(
    settings: RestaurantSettings,
    hasSavedSecret: Boolean,
    verificationState: CashfreeVerificationState,
    cashfreeExpanded: Boolean,
    env: String,
    accountType: String,
    clientId: String,
    clientSecret: String,
    showClientSecret: Boolean,
    legalName: String,
    panNumber: String,
    gstin: String,
    bankAccount: String,
    confirmBankAccount: String,
    ifscCode: String,
    upiId: String,
    showOptionalTaxAndUpi: Boolean,
    clientIdError: String?,
    clientSecretError: String?,
    legalNameError: String?,
    panError: String?,
    gstinError: String?,
    bankError: String?,
    confirmBankError: String?,
    ifscError: String?,
    upiError: String?,
    onToggleCashfreeExpanded: () -> Unit,
    onEnvChange: (String) -> Unit,
    onAccountTypeChange: (String) -> Unit,
    onClientIdChange: (String) -> Unit,
    onClientSecretChange: (String) -> Unit,
    onToggleShowClientSecret: () -> Unit,
    onLegalNameChange: (String) -> Unit,
    onPanChange: (String) -> Unit,
    onGstinChange: (String) -> Unit,
    onBankAccountChange: (String) -> Unit,
    onConfirmBankAccountChange: (String) -> Unit,
    onIfscChange: (String) -> Unit,
    onUpiChange: (String) -> Unit,
    onToggleOptionalTaxAndUpi: () -> Unit,
    onPaymentFieldBlur: (PaymentValidationField) -> Unit = {},
    step3ShakeTrigger: Int = 0,
    onBack: () -> Unit,
    onVerifyAndSavePayments: () -> Unit,
    onPrintTableQrs: () -> Unit,
    onOpenPortal: () -> Unit,
    onEnterDashboard: () -> Unit,
    darkTheme: Boolean,
    cardBorder: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    focusBorderColor: Color,
    saveBtnBg: Color,
    saveBtnText: Color,
    fieldColors: TextFieldColors
) {
    val isVerified = settings.cashfreeKycStatus == "VERIFIED"
    val isVerifyingNow = verificationState is CashfreeVerificationState.Verifying
    val bankSavedInSettings = settings.cashfreeLegalName.isNotBlank() &&
        settings.cashfreePanNumber.isNotBlank() &&
        settings.cashfreeBankAccountNumber.isNotBlank() &&
        settings.cashfreeIfscCode.isNotBlank()

    val qrCardBg = if (darkTheme) OnboardingSurfaceDark else OnboardingCardLight
    val qrCardBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val qrIconBg = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
    val badgeBg = if (darkTheme) OnboardingCardDark else OnboardingSurfaceLight
    val badgeBorder = if (darkTheme) OnboardingBorderDark else OnboardingBorderLight
    val badgeText = if (darkTheme) OnboardingSlateAccentDark else OnboardingSlateAccentLight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("easy_setup_step_payments"),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "You're ready to launch",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = textPrimary
            )
            Text(
                text = "Print your table QR codes now, or connect online payments below.",
                style = MaterialTheme.typography.bodyMedium,
                color = textSecondary
            )
        }

        // Highlight Card: Printable Table QR Ready
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = qrCardBg,
            border = BorderStroke(1.dp, qrCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("easy_setup_qr_ready_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(qrIconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCode2,
                            contentDescription = "QR Menu Ready",
                            tint = textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Your table QR menu is ready",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.5.sp,
                            color = textPrimary
                        )
                        val venueLine = listOfNotNull(
                            settings.name.takeIf { it.isNotBlank() },
                            settings.restaurantAddress.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        Text(
                            text = venueLine.ifBlank { "Print your table QR codes so guests can scan and order." },
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPrintTableQrs,
                    border = BorderStroke(1.dp, cardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("easy_setup_print_qr_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = null,
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Print Table QR Codes",
                        color = textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }
        }

        // Optional Online Payments & Bank KYC Card (Collapsed by default for uncluttered space)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = if (darkTheme) OnboardingSurfaceDark else OnboardingCardLight,
            border = BorderStroke(1.dp, inputBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("easy_setup_optional_payments_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    onClick = onToggleCashfreeExpanded,
                    color = Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("easy_setup_expand_cashfree_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeBg,
                                border = BorderStroke(1.dp, badgeBorder)
                            ) {
                                Text(
                                    text = "OPTIONAL",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    color = badgeText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = "Accept online payments",
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = textPrimary
                            )
                            Text(
                                text = "Connect Cashfree & your bank account now, or skip and set it up later in the Payment tab.",
                                style = MaterialTheme.typography.bodySmall,
                                color = textSecondary
                            )
                        }

                        Icon(
                            imageVector = if (cashfreeExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = if (cashfreeExpanded) "Hide online payment setup" else "Show online payment setup",
                            tint = textPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = cashfreeExpanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("easy_setup_cashfree_form"),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HorizontalDivider(color = cardBorder.copy(alpha = 0.65f))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = inputBg,
                            border = BorderStroke(1.dp, inputBorder)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "Cashfree credentials are server-managed",
                                    color = textPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    "Client ID, Client Secret and webhook secrets belong in Cloudflare Worker secrets. The Owner app never collects or stores gateway credentials. Submit only the merchant KYC profile below.",
                                    color = textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Account type",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isBusiness = !accountType.equals("INDIVIDUAL", ignoreCase = true)
                                OnboardingOptionPill(
                                    title = "Business Entity",
                                    selected = isBusiness,
                                    focusBorderColor = focusBorderColor,
                                    inputBg = inputBg,
                                    inputBorder = inputBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    darkTheme = darkTheme,
                                    onClick = { onAccountTypeChange("BUSINESS") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("easy_setup_account_business")
                                )
                                OnboardingOptionPill(
                                    title = "Individual",
                                    selected = !isBusiness,
                                    focusBorderColor = focusBorderColor,
                                    inputBg = inputBg,
                                    inputBorder = inputBorder,
                                    textPrimary = textPrimary,
                                    textSecondary = textSecondary,
                                    darkTheme = darkTheme,
                                    onClick = { onAccountTypeChange("INDIVIDUAL") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("easy_setup_account_individual")
                                )
                            }
                        }

                        HorizontalDivider(color = cardBorder.copy(alpha = 0.65f))

                        Text(
                            text = "Bank payout & KYC",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )

                        var legalNameFocused by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = legalName,
                            onValueChange = onLegalNameChange,
                            label = { Text("Account holder / Business name") },
                            placeholder = { Text("Matches PAN & bank record") },
                            trailingIcon = if (legalName.trim().isNotEmpty() && legalNameError == null) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Account holder name valid",
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            isError = legalNameError != null,
                            supportingText = legalNameError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .subtleValidationShake(if (legalNameError != null) step3ShakeTrigger else 0)
                                .onFocusChanged {
                                    if (it.isFocused) legalNameFocused = true
                                    else if (legalNameFocused) onPaymentFieldBlur(PaymentValidationField.LEGAL_NAME)
                                }
                                .testTag("easy_setup_legal_name_input")
                        )

                        var panFocused by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = panNumber,
                            onValueChange = onPanChange,
                            label = { Text("PAN number") },
                            placeholder = { Text("ABCDE1234F") },
                            trailingIcon = if (EasySetupFieldValidator.isPanValid(panNumber) && panError == null) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "PAN valid",
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                            isError = panError != null,
                            supportingText = panError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .subtleValidationShake(if (panError != null) step3ShakeTrigger else 0)
                                .onFocusChanged {
                                    if (it.isFocused) panFocused = true
                                    else if (panFocused) onPaymentFieldBlur(PaymentValidationField.PAN)
                                }
                                .testTag("easy_setup_pan_input")
                        )

                        var bankFocused by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = bankAccount,
                            onValueChange = onBankAccountChange,
                            label = { Text("Bank account number") },
                            placeholder = { Text("9 to 18 digits") },
                            trailingIcon = if (EasySetupFieldValidator.isBankAccountValid(bankAccount) && bankError == null) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Bank account valid",
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                            isError = bankError != null,
                            supportingText = bankError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .subtleValidationShake(if (bankError != null) step3ShakeTrigger else 0)
                                .onFocusChanged {
                                    if (it.isFocused) bankFocused = true
                                    else if (bankFocused) onPaymentFieldBlur(PaymentValidationField.BANK_ACCOUNT)
                                }
                                .testTag("easy_setup_bank_account_input")
                        )

                        var confirmBankFocused by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = confirmBankAccount,
                            onValueChange = onConfirmBankAccountChange,
                            label = { Text("Confirm bank account number") },
                            placeholder = { Text("Re-enter account number") },
                            trailingIcon = if (
                                EasySetupFieldValidator.isBankAccountValid(bankAccount) &&
                                confirmBankAccount == bankAccount &&
                                confirmBankError == null
                            ) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Bank account confirmed",
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                            isError = confirmBankError != null,
                            supportingText = confirmBankError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .subtleValidationShake(if (confirmBankError != null) step3ShakeTrigger else 0)
                                .onFocusChanged {
                                    if (it.isFocused) confirmBankFocused = true
                                    else if (confirmBankFocused) onPaymentFieldBlur(PaymentValidationField.CONFIRM_BANK)
                                }
                                .testTag("easy_setup_confirm_bank_account_input")
                        )

                        var ifscFocused by remember { mutableStateOf(false) }
                        OutlinedTextField(
                            value = ifscCode,
                            onValueChange = onIfscChange,
                            label = { Text("Bank IFSC code") },
                            placeholder = { Text("HDFC0001234") },
                            trailingIcon = if (EasySetupFieldValidator.isIfscValid(ifscCode) && ifscError == null) {
                                {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "IFSC valid",
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                            isError = ifscError != null,
                            supportingText = ifscError?.let { err -> { Text(err) } },
                            shape = RoundedCornerShape(14.dp),
                            colors = fieldColors,
                            modifier = Modifier
                                .fillMaxWidth()
                                .subtleValidationShake(if (ifscError != null) step3ShakeTrigger else 0)
                                .onFocusChanged {
                                    if (it.isFocused) ifscFocused = true
                                    else if (ifscFocused) onPaymentFieldBlur(PaymentValidationField.IFSC)
                                }
                                .testTag("easy_setup_ifsc_input")
                        )

                        Surface(
                            onClick = onToggleOptionalTaxAndUpi,
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, inputBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("easy_setup_optional_kyc_toggle")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Tax (GSTIN) & Settlement UPI",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "Optional — add now or later",
                                        fontSize = 11.5.sp,
                                        color = textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = if (showOptionalTaxAndUpi) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = if (showOptionalTaxAndUpi) "Collapse optional tax and UPI" else "Expand optional tax and UPI",
                                    tint = textSecondary
                                )
                            }
                        }

                        AnimatedVisibility(visible = showOptionalTaxAndUpi || gstinError != null || upiError != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedTextField(
                                    value = gstin,
                                    onValueChange = onGstinChange,
                                    label = { Text("GSTIN (optional)") },
                                    placeholder = { Text("22ABCDE1234F1Z5") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                                    textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                                    isError = gstinError != null,
                                    supportingText = gstinError?.let { err -> { Text(err) } },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .subtleValidationShake(if (gstinError != null) step3ShakeTrigger else 0)
                                        .onFocusChanged { if (!it.isFocused && gstin.isNotEmpty()) onPaymentFieldBlur(PaymentValidationField.GSTIN) }
                                        .testTag("easy_setup_gstin_input")
                                )

                                OutlinedTextField(
                                    value = upiId,
                                    onValueChange = onUpiChange,
                                    label = { Text("Settlement UPI ID (optional)") },
                                    placeholder = { Text("merchant@okaxis") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    isError = upiError != null,
                                    supportingText = upiError?.let { err -> { Text(err) } },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .subtleValidationShake(if (upiError != null) step3ShakeTrigger else 0)
                                        .onFocusChanged { if (!it.isFocused && upiId.isNotEmpty()) onPaymentFieldBlur(PaymentValidationField.UPI) }
                                        .testTag("easy_setup_upi_input")
                                )
                            }
                        }

                        val statusCardBg = when {
                            isVerified && darkTheme -> StatusEmeraldBg
                            isVerified -> StatusEmeraldLightWash
                            verificationState is CashfreeVerificationState.ResultStatus && verificationState.isOfflineOrError ->
                                if (darkTheme) OnboardingCardDark else OnboardingSelectedLight
                            else -> Color.Transparent
                        }
                        val statusCardBorder = when {
                            isVerified -> StatusEmerald
                            verificationState is CashfreeVerificationState.ResultStatus && verificationState.isOfflineOrError ->
                                StatusAmber
                            else -> inputBorder
                        }
                        val statusTitle = when {
                            isVerifyingNow -> "Verifying payment details..."
                            isVerified -> "Payments Verified & Ready"
                            verificationState is CashfreeVerificationState.ResultStatus && verificationState.isOfflineOrError ->
                                "Saved on Device · Pending Verification"
                            bankSavedInSettings -> "Bank Details Saved"
                            else -> "Ready when you are"
                        }
                        val statusBody = when {
                            isVerifyingNow -> "Checking your Cashfree and bank details."
                            verificationState is CashfreeVerificationState.ResultStatus -> verificationState.message
                            settings.cashfreeKycMessage.isNotBlank() -> settings.cashfreeKycMessage
                            else -> "Save and verify your details whenever you're ready."
                        }
                        val verifiedTint = if (darkTheme) StatusEmerald else StatusEmeraldLightText

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = statusCardBg,
                            border = BorderStroke(1.dp, statusCardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("easy_setup_verification_status_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                if (isVerifyingNow) {
                                    CircularProgressIndicator(
                                        color = focusBorderColor,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isVerified) Icons.Default.CheckCircle else Icons.Outlined.AccountBalance,
                                        contentDescription = null,
                                        tint = if (isVerified) verifiedTint else textPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(statusTitle, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = textPrimary)
                                    Text(statusBody, style = MaterialTheme.typography.bodySmall, color = textSecondary)
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = onVerifyAndSavePayments,
                            enabled = !isVerifyingNow,
                            border = BorderStroke(1.dp, focusBorderColor.copy(alpha = 0.65f)),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("easy_setup_verify_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = textPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isVerifyingNow -> "Verifying..."
                                    isVerified -> "Re-verify Payments"
                                    else -> "Save & Verify Payments"
                                },
                                color = textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        TextButton(
                            onClick = onOpenPortal,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("easy_setup_portal_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.OpenInBrowser,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Open Cashfree Merchant Portal",
                                color = textSecondary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onBack,
                border = BorderStroke(1.dp, cardBorder),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("easy_setup_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Back", color = textPrimary, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = onEnterDashboard,
                enabled = !isVerifyingNow,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = saveBtnBg,
                    contentColor = saveBtnText
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("easy_setup_finish_btn")
            ) {
                Text(
                    text = if (isVerified || bankSavedInSettings) {
                        "Go to Dashboard"
                    } else {
                        "Skip & Go to Dashboard"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ProgressiveSectionLabel(
    stepLabel: String,
    title: String,
    completed: Boolean,
    darkTheme: Boolean,
    textPrimary: Color,
    textSecondary: Color
) {
    val badgeBg by animateColorAsState(
        targetValue = when {
            completed -> if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
            darkTheme -> OnboardingSurfaceDark
            else -> OnboardingSurfaceLight
        },
        animationSpec = tween(durationMillis = 220),
        label = "section_badge_bg_$stepLabel"
    )
    val badgeBorder by animateColorAsState(
        targetValue = if (completed) StatusEmerald.copy(alpha = 0.5f) else if (darkTheme) OnboardingBorderDark else OnboardingBorderLight,
        animationSpec = tween(durationMillis = 220),
        label = "section_badge_border_$stepLabel"
    )
    val badgeText by animateColorAsState(
        targetValue = if (completed) {
            if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
        } else {
            textSecondary
        },
        animationSpec = tween(durationMillis = 220),
        label = "section_badge_text_$stepLabel"
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(badgeBg)
                .border(1.dp, badgeBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = badgeText,
                    modifier = Modifier.size(12.dp)
                )
            } else {
                Text(
                    text = stepLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeText
                )
            }
        }
        Text(
            text = title,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (completed) textPrimary else textSecondary
        )
    }
}

@Composable
private fun NeutralSelectionPill(
    label: String,
    selected: Boolean,
    darkTheme: Boolean,
    focusBorderColor: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when {
        selected && darkTheme -> OnboardingSelectedDark
        selected -> OnboardingSelectedLight
        else -> inputBg
    }
    val borderColor = if (selected) focusBorderColor else inputBorder

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = textPrimary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) textPrimary else textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun OnboardingOptionPill(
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
    val bgColor = when {
        selected && darkTheme -> OnboardingSelectedDark
        selected -> OnboardingSelectedLight
        else -> inputBg
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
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
