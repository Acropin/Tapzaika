package com.acropin.owner.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.R
import com.acropin.owner.data.model.OfferValidationHelper
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.BusinessDiscountsLoadState
import com.acropin.owner.ui.BusinessDiscountsSaveState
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

@Composable
fun LoyaltySettingsScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val offersSettings by viewModel.offersSettings.collectAsStateWithLifecycle()
    val loadState by viewModel.discountsLoadState.collectAsStateWithLifecycle()
    val saveState by viewModel.discountsSaveState.collectAsStateWithLifecycle()

    var baseline by remember { mutableStateOf(offersSettings.welcomeLoyaltyPoints.toString()) }
    var draftText by remember { mutableStateOf(baseline) }
    var initialized by remember { mutableStateOf(false) }

    val hasUnsaved = remember(draftText, baseline) {
        draftText.trim().ifEmpty { "0" } != baseline.trim().ifEmpty { "0" }
    }
    val errorText = remember(draftText) { OfferValidationHelper.validateWelcomePoints(draftText) }

    LaunchedEffect(loadState) {
        val loadedState = loadState as? BusinessDiscountsLoadState.Loaded ?: return@LaunchedEffect
        if (!initialized || !hasUnsaved) {
            val loaded = loadedState.settings.welcomeLoyaltyPoints.toString()
            baseline = loaded
            draftText = loaded
            initialized = true
        }
    }
    LaunchedEffect(saveState) {
        val successState = saveState as? BusinessDiscountsSaveState.Success ?: return@LaunchedEffect
        val saved = successState.settings.welcomeLoyaltyPoints.toString()
        baseline = saved
        draftText = saved
        initialized = true
    }

    SingleFieldSyncedSettingsScreen(
        title = stringResource(R.string.settings_loyalty_title),
        subtitle = stringResource(R.string.settings_loyalty_subtitle),
        fieldIcon = Icons.Outlined.CardGiftcard,
        fieldLabel = stringResource(R.string.settings_loyalty_points_label),
        fieldHint = stringResource(R.string.settings_loyalty_points_hint),
        placeholder = "0",
        keyboardType = KeyboardType.Number,
        value = draftText,
        cachedReadOnlyValue = offersSettings.welcomeLoyaltyPoints.toString(),
        validationError = errorText,
        hasUnsavedChanges = hasUnsaved,
        loadState = loadState,
        saveState = saveState,
        darkTheme = darkTheme,
        screenTestTag = "loyalty_settings_screen",
        inputTestTag = "loyalty_points_input",
        errorTestTag = "loyalty_points_error",
        saveTestTag = "loyalty_save_btn",
        onValueChange = { raw ->
            if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                viewModel.clearDiscountsSaveState()
            }
            draftText = raw
        },
        onLoad = { force -> viewModel.loadBusinessDiscounts(forceRefresh = force) },
        onClearSaveState = { viewModel.clearDiscountsSaveState() },
        onSave = {
            val points = draftText.trim().ifEmpty { "0" }.toIntOrNull() ?: 0
            viewModel.saveWelcomeLoyaltyPoints(points)
        },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun BusinessProfileReviewLinkScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val offersSettings by viewModel.offersSettings.collectAsStateWithLifecycle()
    val loadState by viewModel.discountsLoadState.collectAsStateWithLifecycle()
    val saveState by viewModel.discountsSaveState.collectAsStateWithLifecycle()

    var baseline by remember { mutableStateOf(offersSettings.googleReviewUrl.trim()) }
    var draftText by remember { mutableStateOf(baseline) }
    var initialized by remember { mutableStateOf(false) }

    val hasUnsaved = remember(draftText, baseline) {
        draftText.trim() != baseline.trim()
    }
    val errorText = remember(draftText) { OfferValidationHelper.validateGoogleReviewUrl(draftText) }

    LaunchedEffect(loadState) {
        val loadedState = loadState as? BusinessDiscountsLoadState.Loaded ?: return@LaunchedEffect
        if (!initialized || !hasUnsaved) {
            val loaded = loadedState.settings.googleReviewUrl.trim()
            baseline = loaded
            draftText = loaded
            initialized = true
        }
    }
    LaunchedEffect(saveState) {
        val successState = saveState as? BusinessDiscountsSaveState.Success ?: return@LaunchedEffect
        val saved = successState.settings.googleReviewUrl.trim()
        baseline = saved
        draftText = saved
        initialized = true
    }

    SingleFieldSyncedSettingsScreen(
        title = stringResource(R.string.settings_review_link_title),
        subtitle = stringResource(R.string.settings_review_link_subtitle),
        fieldIcon = Icons.Outlined.Link,
        fieldLabel = stringResource(R.string.settings_review_link_field_label),
        fieldHint = stringResource(R.string.settings_review_link_field_hint),
        placeholder = stringResource(R.string.settings_review_link_placeholder),
        keyboardType = KeyboardType.Uri,
        value = draftText,
        cachedReadOnlyValue = offersSettings.googleReviewUrl.ifBlank { "—" },
        validationError = errorText,
        hasUnsavedChanges = hasUnsaved,
        loadState = loadState,
        saveState = saveState,
        darkTheme = darkTheme,
        screenTestTag = "business_profile_review_screen",
        inputTestTag = "review_link_input",
        errorTestTag = "review_link_error",
        saveTestTag = "review_link_save_btn",
        onValueChange = { raw ->
            if (saveState is BusinessDiscountsSaveState.Success || saveState is BusinessDiscountsSaveState.Error) {
                viewModel.clearDiscountsSaveState()
            }
            draftText = raw
        },
        onLoad = { force -> viewModel.loadBusinessDiscounts(forceRefresh = force) },
        onClearSaveState = { viewModel.clearDiscountsSaveState() },
        onSave = { viewModel.saveGoogleReviewUrl(draftText.trim()) },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
private fun SingleFieldSyncedSettingsScreen(
    title: String,
    subtitle: String,
    fieldIcon: ImageVector,
    fieldLabel: String,
    fieldHint: String,
    placeholder: String,
    keyboardType: KeyboardType,
    value: String,
    cachedReadOnlyValue: String,
    validationError: String?,
    hasUnsavedChanges: Boolean,
    loadState: BusinessDiscountsLoadState,
    saveState: BusinessDiscountsSaveState,
    darkTheme: Boolean,
    screenTestTag: String,
    inputTestTag: String,
    errorTestTag: String,
    saveTestTag: String,
    onValueChange: (String) -> Unit,
    onLoad: (Boolean) -> Unit,
    onClearSaveState: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = darkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    var showUnsavedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { onLoad(false) }
    DisposableEffect(Unit) { onDispose { onClearSaveState() } }

    val isLoaded = loadState is BusinessDiscountsLoadState.Loaded
    val isSignedOut = loadState is BusinessDiscountsLoadState.SignedOut
    val isLoading = loadState is BusinessDiscountsLoadState.Loading || loadState is BusinessDiscountsLoadState.Idle
    val isLoadError = loadState is BusinessDiscountsLoadState.Error
    val isSaving = saveState is BusinessDiscountsSaveState.Saving

    val attemptLeave: () -> Unit = {
        if (isLoaded && hasUnsavedChanges) showUnsavedDialog = true else onBack()
    }
    BackHandler(onBack = attemptLeave)

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (isDark) AcropinDarkCard else AcropinWarmCard
    val cardBorder = if (isDark) AcropinDarkBorder else AcropinWarmBorder
    val inputBg = if (isDark) AcropinDarkInput else AcropinWarmIvory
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

    val topClearance = LocalAcropinTopClearance.current
    val bottomClearance = LocalAcropinBottomClearance.current
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val effectiveBottomInset = maxOf(imeBottom, bottomClearance)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .padding(bottom = effectiveBottomInset)
            .testTag(screenTestTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = topClearance + 10.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = attemptLeave,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.offers_back_cd),
                        tint = textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontFamily = DisplayFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Text(
                        text = subtitle,
                        fontFamily = BodyFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
            }

            when {
                isSignedOut -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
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
                isLoading -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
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
                isLoadError -> {
                    val errMsg = (loadState as? BusinessDiscountsLoadState.Error)?.message.orEmpty()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = errorBg,
                        border = BorderStroke(1.dp, errorBorder),
                        modifier = Modifier.fillMaxWidth()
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
                                Text(
                                    text = errMsg,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    color = errorText
                                )
                            }
                            Text(
                                text = stringResource(R.string.settings_sync_load_first),
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                            OutlinedButton(
                                onClick = { onLoad(true) },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, errorText),
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = fieldLabel,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary
                            )
                            Text(
                                text = cachedReadOnlyValue,
                                fontFamily = BodyFontFamily,
                                fontSize = 15.sp,
                                color = textPrimary
                            )
                        }
                    }
                }
                isLoaded -> {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(iconBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = fieldIcon,
                                        contentDescription = null,
                                        tint = iconTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = fieldLabel,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = fieldHint,
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.sp,
                                        color = textSecondary
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = value,
                                onValueChange = onValueChange,
                                singleLine = true,
                                isError = validationError != null,
                                placeholder = { Text(placeholder) },
                                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = textPrimary,
                                    unfocusedTextColor = textPrimary,
                                    focusedBorderColor = accentBg,
                                    unfocusedBorderColor = cardBorder,
                                    errorBorderColor = StatusRose,
                                    focusedContainerColor = inputBg,
                                    unfocusedContainerColor = inputBg,
                                    errorContainerColor = inputBg,
                                    cursorColor = accentBg
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(inputTestTag)
                            )

                            if (validationError != null) {
                                Text(
                                    text = validationError,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.sp,
                                    color = errorText,
                                    modifier = Modifier.testTag(errorTestTag)
                                )
                            }
                        }
                    }

                    if (saveState is BusinessDiscountsSaveState.Success) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = successBg,
                            border = BorderStroke(1.dp, successText.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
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
                                    text = saveState.message,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = successText
                                )
                            }
                        }
                    } else if (saveState is BusinessDiscountsSaveState.Error) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = errorBg,
                            border = BorderStroke(1.dp, errorBorder),
                            modifier = Modifier.fillMaxWidth()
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
                                    text = saveState.message,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = errorText
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = onSave,
                        enabled = hasUnsavedChanges && validationError == null && !isSaving,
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
                            .testTag(saveTestTag)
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
            title = { Text(stringResource(R.string.offers_unsaved_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.offers_unsaved_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsavedDialog = false
                        onBack()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.offers_discard_changes), color = StatusRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnsavedDialog = false },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(stringResource(R.string.offers_keep_editing), fontWeight = FontWeight.SemiBold)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }
}
