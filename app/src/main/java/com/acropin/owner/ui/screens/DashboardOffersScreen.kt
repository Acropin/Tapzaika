package com.acropin.owner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.OfferDiscountType
import com.acropin.owner.data.model.OfferDraft
import com.acropin.owner.data.model.OfferFieldValidation
import com.acropin.owner.data.model.OfferValidationHelper
import com.acropin.owner.data.model.OffersDiscountSettings
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.BusinessDiscountsLoadState
import com.acropin.owner.ui.BusinessDiscountsSaveState
import com.acropin.owner.ui.components.AcropinFastSwitch
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkCard
import com.acropin.owner.ui.theme.AcropinDarkInput
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinElectricMint
import com.acropin.owner.ui.theme.AcropinForest
import com.acropin.owner.ui.theme.AcropinForestDeep
import com.acropin.owner.ui.theme.AcropinHazyGreyBorderDark
import com.acropin.owner.ui.theme.AcropinHazyGreyBorderLight
import com.acropin.owner.ui.theme.AcropinHazyGreyFillDark
import com.acropin.owner.ui.theme.AcropinHazyGreyFillLight
import com.acropin.owner.ui.theme.AcropinHazyGreyInkDark
import com.acropin.owner.ui.theme.AcropinHazyGreyInkLight
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmCard
import com.acropin.owner.ui.theme.AcropinWarmIvory
import com.acropin.owner.ui.theme.BodyFontFamily
import com.acropin.owner.ui.theme.DisplayFontFamily
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.StatusRoseBg
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark
import java.util.Locale
import java.util.UUID

private data class OffersBaselineSnapshot(
    val drafts: List<OfferDraft>,
    val welcomePointsText: String,
    val googleReviewUrl: String
)

private fun OffersDiscountSettings.toSnapshot(): OffersBaselineSnapshot {
    return OffersBaselineSnapshot(
        drafts = offers.map { OfferDraft.fromRestaurantOffer(it) },
        welcomePointsText = if (welcomeLoyaltyPoints == 0) "0" else welcomeLoyaltyPoints.toString(),
        googleReviewUrl = googleReviewUrl.trim()
    )
}

@Composable
fun DashboardOffersScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val darkPalette = darkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f

    val offersSettings by viewModel.offersSettings.collectAsStateWithLifecycle()
    val loadState by viewModel.discountsLoadState.collectAsStateWithLifecycle()
    val saveState by viewModel.discountsSaveState.collectAsStateWithLifecycle()

    var baseline by remember { mutableStateOf(offersSettings.toSnapshot()) }
    var drafts by remember { mutableStateOf(baseline.drafts) }
    var welcomePointsText by rememberSaveable { mutableStateOf(baseline.welcomePointsText) }
    var googleReviewUrl by rememberSaveable { mutableStateOf(baseline.googleReviewUrl) }
    var expandedOfferId by rememberSaveable { mutableStateOf<String?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = remember(drafts, welcomePointsText, googleReviewUrl, baseline) {
        val normalizedCurrentPoints = welcomePointsText.trim().ifEmpty { "0" }
        val normalizedBaselinePoints = baseline.welcomePointsText.trim().ifEmpty { "0" }
        drafts != baseline.drafts ||
            normalizedCurrentPoints != normalizedBaselinePoints ||
            googleReviewUrl.trim() != baseline.googleReviewUrl.trim()
    }

    LaunchedEffect(Unit) {
        viewModel.loadBusinessDiscounts()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearDiscountsSaveState()
        }
    }

    // Apply server load if owner hasn't started editing locally
    LaunchedEffect(loadState) {
        if (loadState is BusinessDiscountsLoadState.Loaded && !hasUnsavedChanges) {
            val loaded = (loadState as BusinessDiscountsLoadState.Loaded).settings.toSnapshot()
            baseline = loaded
            drafts = loaded.drafts
            welcomePointsText = loaded.welcomePointsText
            googleReviewUrl = loaded.googleReviewUrl
        }
    }

    // Also update saved baseline once a Save succeeds
    LaunchedEffect(saveState) {
        if (saveState is BusinessDiscountsSaveState.Success) {
            val savedSnap = (saveState as BusinessDiscountsSaveState.Success).settings.toSnapshot()
            baseline = savedSnap
            drafts = savedSnap.drafts
            welcomePointsText = savedSnap.welcomePointsText
            googleReviewUrl = savedSnap.googleReviewUrl
        }
    }

    val attemptLeave: () -> Unit = {
        if (hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(onBack = attemptLeave)

    val validation = remember(drafts, welcomePointsText, googleReviewUrl) {
        OfferValidationHelper.validateDrafts(
            drafts = drafts,
            welcomeLoyaltyPointsText = welcomePointsText,
            googleReviewUrl = googleReviewUrl
        )
    }

    val isLoading = loadState is BusinessDiscountsLoadState.Loading
    val isSaving = saveState is BusinessDiscountsSaveState.Saving

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (darkPalette) AcropinDarkCard else AcropinWarmCard
    val cardBorder = if (darkPalette) AcropinDarkBorder else AcropinWarmBorder
    val inputBg = if (darkPalette) AcropinDarkInput else AcropinWarmIvory
    val textPrimary = if (darkPalette) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkPalette) TextSecondaryDark else AcropinInkMuted
    val accentBg = if (darkPalette) AcropinElectricMint else AcropinForest
    val accentContent = if (darkPalette) AcropinForestDeep else Color.White
    val previewBg = if (darkPalette) AcropinHazyGreyFillDark else AcropinChampagneCream
    val previewBorder = if (darkPalette) AcropinHazyGreyBorderDark else Color(0xFFF0DCBA)
    val previewText = if (darkPalette) AcropinChampagneGoldLight else Color(0xFF6B4812)
    val errorBg = if (darkPalette) StatusRoseBg else Color(0xFFFEF2F2)
    val errorBorder = if (darkPalette) StatusRose.copy(alpha = 0.55f) else Color(0xFFFECACA)
    val errorText = if (darkPalette) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    val successBg = if (darkPalette) StatusEmeraldBg else StatusEmeraldLightWash
    val successText = if (darkPalette) Color(0xFF6EE7B7) else StatusEmeraldLightText

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("dashboard_offers_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("dashboard_offers_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 12.dp,
                bottom = LocalAcropinBottomClearance.current + 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Back + "Your Offers" heading
            item(key = "offers_header") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = attemptLeave,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dashboard_offers_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Dashboard",
                            tint = textPrimary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Your Offers",
                            fontFamily = DisplayFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            color = textPrimary,
                            modifier = Modifier.testTag("dashboard_offers_heading")
                        )
                        Text(
                            text = if (hasUnsavedChanges) {
                                "You have unsaved changes"
                            } else {
                                "Changes go live on the guest menu after you tap Save"
                            },
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            color = if (hasUnsavedChanges) {
                                if (darkPalette) AcropinChampagneGoldLight else Color(0xFF92400E)
                            } else {
                                textSecondary
                            }
                        )
                    }
                }
            }

            // Large "Add New Offer" button right under heading
            item(key = "add_new_offer_cta") {
                Button(
                    onClick = {
                        if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                            viewModel.clearDiscountsSaveState()
                        }
                        val newId = "offer_${UUID.randomUUID().toString().take(8)}"
                        val newDraft = OfferDraft(
                            id = newId,
                            title = "",
                            code = "",
                            discountType = OfferDiscountType.PERCENTAGE,
                            discountValueText = "10",
                            minSubtotalText = "",
                            memberOnly = false,
                            description = "",
                            enabled = true
                        )
                        drafts = listOf(newDraft) + drafts
                        expandedOfferId = newId
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentBg,
                        contentColor = accentContent
                    ),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("dashboard_offers_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Add New Offer",
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Loading / Load Error Banners (top of list)
            if (isLoading) {
                item(key = "offers_loading_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_offers_loading")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = accentBg
                            )
                            Text(
                                text = "Loading your latest offers from the server...",
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = textPrimary
                            )
                        }
                    }
                }
            }

            if (loadState is BusinessDiscountsLoadState.Error) {
                val errMsg = (loadState as BusinessDiscountsLoadState.Error).message
                item(key = "offers_load_error_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = errorBg,
                        border = BorderStroke(1.dp, errorBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_offers_load_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = errorText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = errMsg,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = errorText,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = { viewModel.loadBusinessDiscounts(forceRefresh = true) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Retry loading offers",
                                    tint = errorText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry", color = errorText, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Empty offers helper card
            if (drafts.isEmpty()) {
                item(key = "empty_offers_card") {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_offers_empty_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(if (darkPalette) AcropinHazyGreyFillDark else AcropinChampagneCream),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalOffer,
                                    contentDescription = null,
                                    tint = previewText,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = "No offers created yet",
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "Tap \"Add New Offer\" above to create a discount code your guests can type at checkout.",
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // One card per offer + guest preview directly under each card
            items(drafts, key = { it.id }) { draft ->
                val isExpanded = expandedOfferId == draft.id
                val fieldErrors = validation.offerErrors[draft.id] ?: OfferFieldValidation()

                OfferEditableCard(
                    draft = draft,
                    isExpanded = isExpanded,
                    fieldErrors = fieldErrors,
                    darkPalette = darkPalette,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    inputBg = inputBg,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    accentBg = accentBg,
                    accentContent = accentContent,
                    previewBg = previewBg,
                    previewBorder = previewBorder,
                    previewText = previewText,
                    errorText = errorText,
                    onToggleExpand = {
                        expandedOfferId = if (isExpanded) null else draft.id
                    },
                    onUpdateDraft = { updated ->
                        if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                            viewModel.clearDiscountsSaveState()
                        }
                        drafts = drafts.map { if (it.id == draft.id) updated else it }
                    },
                    onDelete = {
                        if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                            viewModel.clearDiscountsSaveState()
                        }
                        drafts = drafts.filterNot { it.id == draft.id }
                        if (expandedOfferId == draft.id) expandedOfferId = null
                    }
                )
            }

            // Box: Welcome points for new members (0 to 5000)
            item(key = "welcome_points_box") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_offers_welcome_points_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (darkPalette) AcropinHazyGreyFillDark else AcropinChampagneCream),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = null,
                                    tint = previewText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome points for new members",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "Enter a number from 0 to 5000",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = welcomePointsText,
                            onValueChange = { raw ->
                                if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                                    viewModel.clearDiscountsSaveState()
                                }
                                welcomePointsText = raw.filter { it.isDigit() || it == '-' }.take(6)
                            },
                            singleLine = true,
                            isError = validation.welcomePointsError != null,
                            placeholder = { Text("0") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = offerInputColors(inputBg, cardBorder, textPrimary, textSecondary, errorText),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_offers_welcome_points_input")
                        )

                        if (validation.welcomePointsError != null) {
                            Text(
                                text = validation.welcomePointsError,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = errorText,
                                modifier = Modifier.testTag("dashboard_offers_welcome_points_error")
                            )
                        }
                    }
                }
            }

            // Optional field: Your Google review link
            item(key = "google_review_link_box") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_offers_google_review_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (darkPalette) AcropinHazyGreyFillDark else Color(0xFFEEF2FD)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = if (darkPalette) AcropinElectricMint else AcropinForest,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Your Google review link",
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "Optional · Used by the guest Review tab",
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = googleReviewUrl,
                            onValueChange = { raw ->
                                if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                                    viewModel.clearDiscountsSaveState()
                                }
                                googleReviewUrl = raw
                            },
                            singleLine = true,
                            isError = validation.googleReviewUrlError != null,
                            placeholder = { Text("https://g.page/r/your-restaurant/review") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            colors = offerInputColors(inputBg, cardBorder, textPrimary, textSecondary, errorText),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_offers_google_review_input")
                        )

                        if (validation.googleReviewUrlError != null) {
                            Text(
                                text = validation.googleReviewUrlError,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = errorText,
                                modifier = Modifier.testTag("dashboard_offers_google_review_error")
                            )
                        }
                    }
                }
            }

            // Save Button + inline validation summary + save success/error feedback
            item(key = "offers_save_section") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (saveState is BusinessDiscountsSaveState.Success) {
                        val successMsg = (saveState as BusinessDiscountsSaveState.Success).message
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = successBg,
                            border = BorderStroke(1.dp, successText.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_offers_save_success")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = successText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = successMsg,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = successText
                                )
                            }
                        }
                    } else if (saveState is BusinessDiscountsSaveState.Error) {
                        val errMsg = (saveState as BusinessDiscountsSaveState.Error).message
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = errorBg,
                            border = BorderStroke(1.dp, errorBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_offers_server_error")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = errorText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = errMsg,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = errorText
                                )
                            }
                        }
                    }

                    val blockingMessage = validation.firstErrorMessage
                    if (!validation.isValid && blockingMessage != null) {
                        Text(
                            text = blockingMessage,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = errorText,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("dashboard_offers_validation_summary")
                        )
                    }

                    Button(
                        onClick = {
                            val offers = drafts.mapNotNull { it.toRestaurantOfferOrNull() }
                            val points = welcomePointsText.trim().toIntOrNull() ?: 0
                            viewModel.saveBusinessDiscounts(
                                offers = offers,
                                welcomeLoyaltyPoints = points,
                                googleReviewUrl = googleReviewUrl.trim()
                            )
                        },
                        enabled = validation.isValid && !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentBg,
                            contentColor = accentContent,
                            disabledContainerColor = if (darkPalette) Color(0xFF283044) else Color(0xFFDCD8CE),
                            disabledContentColor = if (darkPalette) Color(0xFF7B8599) else Color(0xFF6B7280)
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("dashboard_offers_save_btn")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.4.dp,
                                color = accentContent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Saving...",
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "Save",
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = {
                Text(
                    text = "Leave without saving?",
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "You made changes to your offers that haven't been saved yet. Leaving now will discard those edits.",
                    fontFamily = BodyFontFamily
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onBack()
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("dashboard_offers_discard_btn")
                ) {
                    Text("Discard Changes", color = StatusRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnsavedDialog = false },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("dashboard_offers_keep_editing_btn")
                ) {
                    Text("Keep Editing", fontWeight = FontWeight.SemiBold)
                }
            },
            modifier = Modifier.testTag("dashboard_offers_unsaved_dialog")
        )
    }
}

@Composable
private fun OfferEditableCard(
    draft: OfferDraft,
    isExpanded: Boolean,
    fieldErrors: OfferFieldValidation,
    darkPalette: Boolean,
    cardBg: Color,
    cardBorder: Color,
    inputBg: Color,
    textPrimary: Color,
    textSecondary: Color,
    accentBg: Color,
    accentContent: Color,
    previewBg: Color,
    previewBorder: Color,
    previewText: Color,
    errorText: Color,
    onToggleExpand: () -> Unit,
    onUpdateDraft: (OfferDraft) -> Unit,
    onDelete: () -> Unit
) {
    val summaryText = remember(draft.code, draft.discountType, draft.discountValueText) {
        OfferValidationHelper.formatAtAGlanceSummary(
            code = draft.code,
            discountType = draft.discountType,
            discountValueText = draft.discountValueText
        )
    }
    val previewLine = remember(
        draft.code,
        draft.discountType,
        draft.discountValueText,
        draft.minSubtotalText,
        draft.memberOnly
    ) {
        OfferValidationHelper.formatGuestPreview(draft)
    }

    val effectiveCardBorder = if (fieldErrors.hasError) {
        StatusRose.copy(alpha = 0.7f)
    } else {
        cardBorder
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.2.dp, effectiveCardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("dashboard_offer_card_${draft.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Collapsed / Card Header row: at-a-glance code + discount, delete & On/Off switch in corner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 72.dp)
                        .clickable(onClick = onToggleExpand)
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                        .testTag("dashboard_offer_header_${draft.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = summaryText,
                            fontFamily = DisplayFontFamily,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dashboard_offer_summary_${draft.id}")
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = draft.title.trim().ifEmpty {
                                    if (isExpanded) "Editing offer" else "Tap to edit offer details"
                                },
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = if (fieldErrors.hasError) errorText else textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse offer details" else "Expand offer details",
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("dashboard_offer_delete_${draft.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete offer ${draft.code.ifEmpty { "draft" }}",
                            tint = StatusRose,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    AcropinFastSwitch(
                        checked = draft.enabled,
                        onCheckedChange = { checked ->
                            onUpdateDraft(draft.copy(enabled = checked))
                        },
                        darkTheme = darkPalette,
                        modifier = Modifier.testTag("dashboard_offer_switch_${draft.id}")
                    )
                }

                // Expandable plain-language questionnaire
                AnimatedVisibility(
                    visible = isExpanded,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        HorizontalDivider(color = cardBorder, thickness = 1.dp)

                        // Question 1: Title
                        PlainQuestionField(
                            question = "What should this offer be called?",
                            value = draft.title,
                            onValueChange = { onUpdateDraft(draft.copy(title = it)) },
                            placeholder = "e.g., Welcome Treat",
                            errorMessage = null,
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            errorText = errorText,
                            testTag = "dashboard_offer_title_${draft.id}"
                        )

                        // Question 2: Code (auto-uppercase)
                        PlainQuestionField(
                            question = "Offer code guests will type",
                            value = draft.code,
                            onValueChange = { raw ->
                                val upper = raw
                                    .uppercase(Locale.US)
                                    .replace(" ", "")
                                    .take(24)
                                onUpdateDraft(draft.copy(code = upper))
                            },
                            placeholder = "WELCOME10",
                            helperText = "2–24 characters using A–Z, 0–9, _ or -",
                            errorMessage = fieldErrors.codeError,
                            errorTestTag = "dashboard_offer_code_error_${draft.id}",
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                autoCorrectEnabled = false
                            ),
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            errorText = errorText,
                            testTag = "dashboard_offer_code_${draft.id}"
                        )

                        // Question 3: Discount type (Percent or Fixed amount in rupees) + number box
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "How much discount?",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChoicePillButton(
                                    label = "Percent",
                                    selected = draft.discountType == OfferDiscountType.PERCENTAGE,
                                    darkPalette = darkPalette,
                                    accentBg = accentBg,
                                    accentContent = accentContent,
                                    cardBorder = cardBorder,
                                    textPrimary = textPrimary,
                                    onClick = {
                                        onUpdateDraft(draft.copy(discountType = OfferDiscountType.PERCENTAGE))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_offer_type_percent_${draft.id}")
                                )
                                ChoicePillButton(
                                    label = "Fixed amount in rupees",
                                    selected = draft.discountType == OfferDiscountType.FLAT_AMOUNT,
                                    darkPalette = darkPalette,
                                    accentBg = accentBg,
                                    accentContent = accentContent,
                                    cardBorder = cardBorder,
                                    textPrimary = textPrimary,
                                    onClick = {
                                        onUpdateDraft(draft.copy(discountType = OfferDiscountType.FLAT_AMOUNT))
                                    },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .testTag("dashboard_offer_type_fixed_${draft.id}")
                                )
                            }

                            OutlinedTextField(
                                value = draft.discountValueText,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '.' }
                                    onUpdateDraft(draft.copy(discountValueText = filtered))
                                },
                                singleLine = true,
                                isError = fieldErrors.valueError != null,
                                prefix = if (draft.discountType == OfferDiscountType.FLAT_AMOUNT) {
                                    { Text("₹", fontWeight = FontWeight.Bold, color = textPrimary) }
                                } else {
                                    null
                                },
                                suffix = if (draft.discountType == OfferDiscountType.PERCENTAGE) {
                                    { Text("%", fontWeight = FontWeight.Bold, color = textPrimary) }
                                } else {
                                    null
                                },
                                placeholder = {
                                    Text(
                                        if (draft.discountType == OfferDiscountType.PERCENTAGE) "10" else "100"
                                    )
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                colors = offerInputColors(inputBg, cardBorder, textPrimary, textSecondary, errorText),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_offer_value_${draft.id}")
                            )

                            if (fieldErrors.valueError != null) {
                                Text(
                                    text = fieldErrors.valueError,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.sp,
                                    color = errorText,
                                    modifier = Modifier.testTag("dashboard_offer_value_error_${draft.id}")
                                )
                            }
                        }

                        // Question 4: Minimum bill amount
                        PlainQuestionField(
                            question = "Minimum bill amount to get this discount",
                            value = draft.minSubtotalText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                onUpdateDraft(draft.copy(minSubtotalText = filtered))
                            },
                            placeholder = "0",
                            helperText = "Leave empty to give it on every order",
                            errorMessage = fieldErrors.minSubtotalError,
                            errorTestTag = "dashboard_offer_min_subtotal_error_${draft.id}",
                            prefixText = "₹",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            errorText = errorText,
                            testTag = "dashboard_offer_min_subtotal_${draft.id}"
                        )

                        // Question 5: Who can use this?
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Who can use this?",
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChoicePillButton(
                                    label = "Everyone",
                                    selected = !draft.memberOnly,
                                    darkPalette = darkPalette,
                                    accentBg = accentBg,
                                    accentContent = accentContent,
                                    cardBorder = cardBorder,
                                    textPrimary = textPrimary,
                                    onClick = {
                                        onUpdateDraft(draft.copy(memberOnly = false))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dashboard_offer_audience_all_${draft.id}")
                                )
                                ChoicePillButton(
                                    label = "Only guests signed in with Google",
                                    selected = draft.memberOnly,
                                    darkPalette = darkPalette,
                                    accentBg = accentBg,
                                    accentContent = accentContent,
                                    cardBorder = cardBorder,
                                    textPrimary = textPrimary,
                                    onClick = {
                                        onUpdateDraft(draft.copy(memberOnly = true))
                                    },
                                    modifier = Modifier
                                        .weight(1.45f)
                                        .testTag("dashboard_offer_audience_google_${draft.id}")
                                )
                            }
                        }

                        // Question 6: Short description
                        PlainQuestionField(
                            question = "Short description guests will see",
                            value = draft.description,
                            onValueChange = { onUpdateDraft(draft.copy(description = it)) },
                            placeholder = "e.g., Valid on dine-in orders today",
                            errorMessage = null,
                            singleLine = false,
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            errorText = errorText,
                            testTag = "dashboard_offer_description_${draft.id}"
                        )
                    }
                }
            }
        }

        // Preview strip under each offer card
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = previewBg,
            border = BorderStroke(1.dp, previewBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("dashboard_offer_preview_${draft.id}")
        ) {
            Text(
                text = previewLine,
                fontFamily = BodyFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = previewText,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun PlainQuestionField(
    question: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    errorMessage: String?,
    inputBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    errorText: Color,
    testTag: String,
    helperText: String? = null,
    errorTestTag: String? = null,
    prefixText: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = question,
            fontFamily = DisplayFontFamily,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 2,
            isError = errorMessage != null,
            prefix = prefixText?.let { prefix ->
                { Text(prefix, fontWeight = FontWeight.Bold, color = textPrimary) }
            },
            placeholder = { Text(placeholder) },
            keyboardOptions = keyboardOptions,
            colors = offerInputColors(inputBg, cardBorder, textPrimary, textSecondary, errorText),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                fontFamily = BodyFontFamily,
                fontSize = 12.sp,
                color = errorText,
                modifier = if (errorTestTag != null) Modifier.testTag(errorTestTag) else Modifier
            )
        } else if (helperText != null) {
            Text(
                text = helperText,
                fontFamily = BodyFontFamily,
                fontSize = 12.sp,
                color = textSecondary
            )
        }
    }
}

@Composable
private fun ChoicePillButton(
    label: String,
    selected: Boolean,
    darkPalette: Boolean,
    accentBg: Color,
    accentContent: Color,
    cardBorder: Color,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unselectedBg = if (darkPalette) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val unselectedInk = if (darkPalette) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val unselectedBorder = if (darkPalette) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight

    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) accentBg else unselectedBorder.copy(alpha = 0.85f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) accentBg else unselectedBg,
            contentColor = if (selected) accentContent else unselectedInk
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = label,
            fontFamily = BodyFontFamily,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun offerInputColors(
    inputBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    errorText: Color
) = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = inputBg,
    unfocusedContainerColor = inputBg,
    errorContainerColor = inputBg,
    focusedBorderColor = AcropinForest,
    unfocusedBorderColor = cardBorder,
    errorBorderColor = errorText,
    focusedTextColor = textPrimary,
    unfocusedTextColor = textPrimary,
    focusedPlaceholderColor = textSecondary.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = textSecondary.copy(alpha = 0.7f)
)
