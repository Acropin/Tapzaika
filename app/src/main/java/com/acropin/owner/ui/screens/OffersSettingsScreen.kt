package com.acropin.owner.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.R
import com.acropin.owner.data.model.OfferDraft
import com.acropin.owner.data.model.OfferFieldValidation
import com.acropin.owner.data.model.OfferValidationHelper
import com.acropin.owner.data.model.OffersDiscountSettings
import com.acropin.owner.data.model.RestaurantOffer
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
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinElectricMint
import com.acropin.owner.ui.theme.AcropinForest
import com.acropin.owner.ui.theme.AcropinForestDeep
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmCard
import com.acropin.owner.ui.theme.BodyFontFamily
import com.acropin.owner.ui.theme.DisplayFontFamily
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.StatusRoseBg
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark

private data class OffersDraftSnapshot(
    val drafts: List<OfferDraft>,
    val phoneOnlyOffers: List<RestaurantOffer>
)

private fun OffersDiscountSettings.toDraftSnapshot(): OffersDraftSnapshot = OffersDraftSnapshot(
    drafts = offers.map { OfferDraft.fromRestaurantOffer(it) },
    phoneOnlyOffers = phoneOnlyOffers
)

@Composable
fun OffersSettingsScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = darkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f

    val offersSettings by viewModel.offersSettings.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val loadState by viewModel.discountsLoadState.collectAsStateWithLifecycle()
    val saveState by viewModel.discountsSaveState.collectAsStateWithLifecycle()

    var baseline by remember { mutableStateOf(offersSettings.toDraftSnapshot()) }
    var draftOffers by remember { mutableStateOf(baseline.drafts) }
    var draftPhoneOnly by remember { mutableStateOf(baseline.phoneOnlyOffers) }
    var hasInitializedFromServer by remember { mutableStateOf(false) }

    var showEditorPage by remember { mutableStateOf(false) }
    var editingDraft by remember { mutableStateOf<OfferDraft?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    val hasUnsavedChanges = remember(draftOffers, draftPhoneOnly, baseline) {
        draftOffers != baseline.drafts || draftPhoneOnly != baseline.phoneOnlyOffers
    }

    LaunchedEffect(Unit) {
        viewModel.loadBusinessDiscounts()
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.clearDiscountsSaveState()
        }
    }

    // Apply server data once loaded if the owner hasn't started editing unsaved drafts
    LaunchedEffect(loadState) {
        val loadedState = loadState as? BusinessDiscountsLoadState.Loaded ?: return@LaunchedEffect
        if (!hasInitializedFromServer || !hasUnsavedChanges) {
            val loaded = loadedState.settings.toDraftSnapshot()
            baseline = loaded
            draftOffers = loaded.drafts
            draftPhoneOnly = loaded.phoneOnlyOffers
            hasInitializedFromServer = true
        }
    }

    // Sync baseline after confirmed server save
    LaunchedEffect(saveState) {
        val successState = saveState as? BusinessDiscountsSaveState.Success ?: return@LaunchedEffect
        val saved = successState.settings.toDraftSnapshot()
        baseline = saved
        draftOffers = saved.drafts
        draftPhoneOnly = saved.phoneOnlyOffers
        hasInitializedFromServer = true
    }

    val attemptLeave: () -> Unit = {
        if (loadState is BusinessDiscountsLoadState.Loaded && hasUnsavedChanges) {
            showUnsavedDialog = true
        } else {
            onBack()
        }
    }

    if (showEditorPage) {
        OfferEditorPage(
            initialDraft = editingDraft,
            otherDrafts = draftOffers.filterNot { it.id == editingDraft?.id },
            currencySymbol = settings.currencySymbol,
            darkTheme = isDark,
            onDismiss = {
                showEditorPage = false
                editingDraft = null
            },
            onApplyToDraft = { updatedDraft ->
                if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                    viewModel.clearDiscountsSaveState()
                }
                val exists = draftOffers.any { it.id == updatedDraft.id }
                draftOffers = if (exists) {
                    draftOffers.map { if (it.id == updatedDraft.id) updatedDraft else it }
                } else {
                    listOf(updatedDraft) + draftOffers
                }
                showEditorPage = false
                editingDraft = null
            },
            modifier = modifier
        )
        return
    }

    BackHandler(onBack = attemptLeave)

    val validation = remember(draftOffers, settings.currencySymbol) {
        OfferValidationHelper.validateDrafts(
            drafts = draftOffers,
            welcomeLoyaltyPointsText = "0",
            googleReviewUrl = "",
            currencySymbol = settings.currencySymbol
        )
    }

    val loadErrorState = loadState as? BusinessDiscountsLoadState.Error
    val saveSuccessState = saveState as? BusinessDiscountsSaveState.Success
    val saveErrorState = saveState as? BusinessDiscountsSaveState.Error
    val isLoaded = loadState is BusinessDiscountsLoadState.Loaded
    val isSignedOut = loadState is BusinessDiscountsLoadState.SignedOut
    val isLoading = loadState is BusinessDiscountsLoadState.Loading || loadState is BusinessDiscountsLoadState.Idle
    val isLoadError = loadErrorState != null
    val isSaving = saveState is BusinessDiscountsSaveState.Saving

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (isDark) AcropinDarkCard else AcropinWarmCard
    val cardBorder = if (isDark) AcropinDarkBorder else AcropinWarmBorder
    val textPrimary = if (isDark) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (isDark) TextSecondaryDark else AcropinInkMuted
    val iconBg = if (isDark) Color(0xFF282015) else AcropinChampagneCream
    val iconTint = if (isDark) AcropinChampagneGoldLight else Color(0xFF7A4E10)
    val accentBg = if (isDark) AcropinElectricMint else AcropinForest
    val accentContent = if (isDark) AcropinForestDeep else Color.White
    val errorBg = if (isDark) StatusRoseBg else Color(0xFFFEF2F2)
    val errorBorder = if (isDark) StatusRose.copy(alpha = 0.55f) else Color(0xFFFECACA)
    val errorText = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
    val successBg = if (isDark) StatusEmeraldBg else StatusEmeraldLightWash
    val successText = if (isDark) Color(0xFF6EE7B7) else StatusEmeraldLightText

    val activeOffersCount = remember(draftOffers) { draftOffers.count { it.enabled } }
    val bottomClearance = LocalAcropinBottomClearance.current
    val listBottomPadding = if (isLoaded) bottomClearance + 108.dp else bottomClearance + 28.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("offers_settings_screen")
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("offers_settings_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 10.dp,
                bottom = listBottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top bar
            item(key = "offers_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = attemptLeave,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("offers_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.offers_back_cd),
                            tint = textPrimary
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_offers_title),
                            fontFamily = DisplayFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isLoaded) {
                            Text(
                                text = stringResource(
                                    if (hasUnsavedChanges) R.string.offers_unsaved_subtitle else R.string.offers_screen_subtitle
                                ),
                                fontFamily = BodyFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (hasUnsavedChanges) iconTint else textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // State 1: Signed out — sign-in prompt only (no editor, Save, or empty message)
            if (isSignedOut) {
                item(key = "offers_signed_out") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_signed_out_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(iconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.offers_signed_out_title),
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(R.string.offers_signed_out_body),
                                fontFamily = BodyFontFamily,
                                fontSize = 13.sp,
                                color = textSecondary
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            // State 2: Loading
            if (isLoading) {
                item(key = "offers_loading") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_loading_card")
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp,
                                color = accentBg
                            )
                            Text(
                                text = stringResource(R.string.offers_loading),
                                fontFamily = BodyFontFamily,
                                fontSize = 13.5.sp,
                                color = textPrimary
                            )
                        }
                    }
                }
                return@LazyColumn
            }

            // State 3: Load failed — error + Retry + cached read-only list
            if (loadErrorState != null) {
                val errMsg = loadErrorState.message
                item(key = "offers_load_error") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = errorBg,
                        border = BorderStroke(1.dp, errorBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_load_error_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudOff,
                                    contentDescription = null,
                                    tint = errorText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.offers_load_failed_title),
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = errorText
                                    )
                                    Text(
                                        text = errMsg,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.sp,
                                        color = errorText
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.offers_load_failed_hint),
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                            OutlinedButton(
                                onClick = { viewModel.loadBusinessDiscounts(forceRefresh = true) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, errorText),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("offers_load_retry_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    tint = errorText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.offers_retry),
                                    color = errorText,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                if (offersSettings.offers.isNotEmpty()) {
                    items(offersSettings.offers, key = { "cached_${it.id}" }) { offer ->
                        CachedOfferReadOnlyCard(
                            offer = offer,
                            currencySymbol = settings.currencySymbol,
                            darkTheme = isDark,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            iconBg = iconBg,
                            iconTint = iconTint
                        )
                    }
                }

                if (offersSettings.phoneOnlyOffers.isNotEmpty()) {
                    item(key = "cached_phone_only_header") {
                        PhoneOnlySectionHeader(
                            count = offersSettings.phoneOnlyOffers.size,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary
                        )
                    }
                    items(offersSettings.phoneOnlyOffers, key = { "cached_phone_${it.id}" }) { offer ->
                        CachedOfferReadOnlyCard(
                            offer = offer,
                            currencySymbol = settings.currencySymbol,
                            darkTheme = isDark,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            iconBg = iconBg,
                            iconTint = iconTint,
                            badgeText = stringResource(R.string.offers_phone_only_badge)
                        )
                    }
                }
                return@LazyColumn
            }

            // State 4: Loaded — draft editing
            if (draftPhoneOnly.isNotEmpty()) {
                item(key = "phone_only_migration_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = iconBg,
                        border = BorderStroke(1.dp, iconTint.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_phone_only_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhoneAndroid,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.offers_phone_only_title),
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = stringResource(R.string.offers_phone_only_body),
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.sp,
                                        color = textSecondary
                                    )
                                }
                            }

                            draftPhoneOnly.forEach { localOffer ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = OfferValidationHelper.formatAtAGlanceSummary(
                                                    code = localOffer.promoCode,
                                                    discountType = localOffer.discountType,
                                                    discountValueText = OfferValidationHelper.formatNumber(localOffer.discountValue),
                                                    currencySymbol = settings.currencySymbol
                                                ),
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = textPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = errorBg
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.offers_phone_only_badge),
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = errorText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                                                        viewModel.clearDiscountsSaveState()
                                                    }
                                                    val migrated = OfferDraft.fromRestaurantOffer(localOffer)
                                                    draftPhoneOnly = draftPhoneOnly.filterNot { it.id == localOffer.id }
                                                    if (draftOffers.none { it.id == migrated.id }) {
                                                        draftOffers = listOf(migrated) + draftOffers
                                                    }
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = accentBg,
                                                    contentColor = accentContent
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("offers_phone_only_add_${localOffer.id}")
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.offers_phone_only_add),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    viewModel.discardPhoneOnlyOffer(localOffer.id)
                                                    draftPhoneOnly = draftPhoneOnly.filterNot { it.id == localOffer.id }
                                                    baseline = baseline.copy(
                                                        phoneOnlyOffers = baseline.phoneOnlyOffers.filterNot { it.id == localOffer.id }
                                                    )
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, errorBorder),
                                                modifier = Modifier
                                                    .defaultMinSize(minHeight = 48.dp)
                                                    .testTag("offers_phone_only_discard_${localOffer.id}")
                                            ) {
                                                Text(
                                                    text = stringResource(R.string.offers_phone_only_discard),
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = errorText
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section header
            item(key = "offers_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.offers_section_title, draftOffers.size),
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    if (draftOffers.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = successBg
                        ) {
                            Text(
                                text = stringResource(R.string.offers_active_count, activeOffersCount),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = successText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Save feedback banners
            if (saveSuccessState != null) {
                val msg = saveSuccessState.message
                item(key = "save_success_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = successBg,
                        border = BorderStroke(1.dp, successText.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_save_success")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = successText,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = msg,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = successText
                            )
                        }
                    }
                }
            } else if (saveErrorState != null) {
                val msg = saveErrorState.message
                item(key = "save_error_banner") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = errorBg,
                        border = BorderStroke(1.dp, errorBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_save_error")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = null,
                                tint = errorText,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = msg,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = errorText
                            )
                        }
                    }
                }
            }

            if (draftOffers.isEmpty()) {
                item(key = "offers_empty_card") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offers_empty_card"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        border = BorderStroke(1.dp, cardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(iconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocalOffer,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.offers_empty_title),
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(R.string.offers_empty_body),
                                fontFamily = BodyFontFamily,
                                fontSize = 12.5.sp,
                                color = textSecondary
                            )
                            OutlinedButton(
                                onClick = {
                                    editingDraft = null
                                    showEditorPage = true
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, accentBg),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("offers_empty_create_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = accentBg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.offers_new_btn),
                                    fontWeight = FontWeight.Bold,
                                    color = accentBg
                                )
                            }
                        }
                    }
                }
            } else {
                items(draftOffers, key = { it.id }) { draft ->
                    DraftOfferCard(
                        draft = draft,
                        fieldError = validation.offerErrors[draft.id] ?: OfferFieldValidation(),
                        currencySymbol = settings.currencySymbol,
                        darkTheme = isDark,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        iconBg = iconBg,
                        iconTint = iconTint,
                        errorText = errorText,
                        successBg = successBg,
                        successText = successText,
                        onToggleActive = {
                            if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                                viewModel.clearDiscountsSaveState()
                            }
                            draftOffers = draftOffers.map {
                                if (it.id == draft.id) it.copy(enabled = !it.enabled) else it
                            }
                        },
                        onEdit = {
                            editingDraft = draft
                            showEditorPage = true
                        },
                        onDelete = {
                            if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                                viewModel.clearDiscountsSaveState()
                            }
                            draftOffers = draftOffers.filterNot { it.id == draft.id }
                        }
                    )
                }

                item(key = "offers_add_another") {
                    OutlinedButton(
                        onClick = {
                            editingDraft = null
                            showEditorPage = true
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.2.dp, accentBg),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("offers_create_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = accentBg,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.offers_new_btn),
                            fontWeight = FontWeight.Bold,
                            color = accentBg
                        )
                    }
                }
            }
        }

        // Pinned single Save bar clear of the floating bottom nav bar
        if (isLoaded) {
            Surface(
                color = screenBg.copy(alpha = 0.96f),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomClearance + 20.dp
                    )
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val blockingMessage = validation.firstErrorMessage
                    if (!validation.isValid && blockingMessage != null) {
                        Text(
                            text = blockingMessage,
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = errorText,
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .testTag("offers_validation_summary")
                        )
                    }

                    Button(
                        onClick = {
                            val offersToSave = draftOffers.mapNotNull { it.toRestaurantOfferOrNull() }
                            viewModel.saveOffersDraft(
                                offers = offersToSave,
                                phoneOnlyOffers = draftPhoneOnly
                            )
                        },
                        enabled = hasUnsavedChanges && validation.isValid && !isSaving,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentBg,
                            contentColor = accentContent,
                            disabledContainerColor = if (isDark) Color(0xFF283044) else Color(0xFFDCD8CE),
                            disabledContentColor = if (isDark) Color(0xFF7B8599) else Color(0xFF6B7280)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("offers_save_btn")
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(19.dp),
                                strokeWidth = 2.4.dp,
                                color = accentContent
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.offers_saving),
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.offers_save_btn),
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.5.sp,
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
                    text = stringResource(R.string.offers_unsaved_title),
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.offers_unsaved_body),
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
                        .testTag("offers_discard_changes_btn")
                ) {
                    Text(
                        text = stringResource(R.string.offers_discard_changes),
                        color = StatusRose,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnsavedDialog = false },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("offers_keep_editing_btn")
                ) {
                    Text(
                        text = stringResource(R.string.offers_keep_editing),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.testTag("offers_unsaved_dialog")
        )
    }
}

@Composable
private fun DraftOfferCard(
    draft: OfferDraft,
    fieldError: OfferFieldValidation,
    currencySymbol: String,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconBg: Color,
    iconTint: Color,
    errorText: Color,
    successBg: Color,
    successText: Color,
    onToggleActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val parsedValue = draft.discountValueText.trim().toDoubleOrNull() ?: 0.0
    val valueText = remember(draft.discountType, parsedValue, currencySymbol) {
        OfferValidationHelper.formatDiscountPhrase(draft.discountType, parsedValue, currencySymbol).uppercase()
    }
    val parsedMin = draft.minSubtotalText.trim().toDoubleOrNull() ?: 0.0
    val contentAlpha = if (draft.enabled) 1f else 0.58f
    val border = if (fieldError.hasError) StatusRose.copy(alpha = 0.7f) else cardBorder

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offer_card_${draft.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = draft.title.trim().ifEmpty {
                            OfferValidationHelper.normalizeCode(draft.code).ifEmpty {
                                stringResource(R.string.offers_unnamed_offer)
                            }
                        },
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = iconBg,
                            border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = OfferValidationHelper.normalizeCode(draft.code).ifEmpty { "—" },
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = iconTint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = successBg
                        ) {
                            Text(
                                text = valueText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = successText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (draft.memberOnly) {
                        Text(
                            text = stringResource(R.string.offers_audience_google),
                            fontFamily = BodyFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = iconTint
                        )
                    }

                    if (draft.description.trim().isNotEmpty()) {
                        Text(
                            text = draft.description.trim(),
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            color = textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                AcropinFastSwitch(
                    checked = draft.enabled,
                    onCheckedChange = { onToggleActive() },
                    darkTheme = darkTheme,
                    modifier = Modifier.testTag("offer_toggle_${draft.id}")
                )
            }

            if (fieldError.hasError) {
                Text(
                    text = fieldError.codeError ?: fieldError.valueError ?: fieldError.minSubtotalError.orEmpty(),
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = errorText
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (parsedMin > 0.0) {
                        stringResource(
                            R.string.offers_min_order_status,
                            currencySymbol,
                            OfferValidationHelper.formatNumber(parsedMin),
                            stringResource(if (draft.enabled) R.string.offers_status_active else R.string.offers_status_paused)
                        )
                    } else {
                        stringResource(
                            R.string.offers_no_min_status,
                            stringResource(if (draft.enabled) R.string.offers_status_active else R.string.offers_status_paused)
                        )
                    },
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = textSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .alpha(contentAlpha)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("offer_edit_${draft.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit ${draft.code.ifEmpty { "offer" }}",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("offer_delete_${draft.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ${draft.code.ifEmpty { "offer" }}",
                            tint = StatusRose,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CachedOfferReadOnlyCard(
    offer: RestaurantOffer,
    currencySymbol: String,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconBg: Color,
    iconTint: Color,
    badgeText: String? = null
) {
    val phrase = OfferValidationHelper.formatDiscountPhrase(
        discountType = offer.discountType,
        discountValue = offer.discountValue,
        currencySymbol = currencySymbol
    ).uppercase()
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(0.75f)
            .testTag("offers_readonly_card_${offer.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${offer.promoCode.ifEmpty { "—" }} · $phrase",
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                if (badgeText != null) {
                    Surface(shape = RoundedCornerShape(6.dp), color = iconBg) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = iconTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            if (offer.title.isNotBlank()) {
                Text(
                    text = offer.title,
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }
        }
    }
}

@Composable
private fun PhoneOnlySectionHeader(
    count: Int,
    textPrimary: Color,
    textSecondary: Color
) {
    Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text(
            text = "${stringResource(R.string.offers_phone_only_title)} ($count)",
            fontFamily = DisplayFontFamily,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = textPrimary
        )
        Text(
            text = stringResource(R.string.offers_phone_only_badge),
            fontFamily = BodyFontFamily,
            fontSize = 11.5.sp,
            color = textSecondary
        )
    }
}
