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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.R
import com.acropin.owner.data.model.OfferDiscountType
import com.acropin.owner.data.model.OfferDraft
import com.acropin.owner.data.model.OfferValidationHelper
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
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmCard
import com.acropin.owner.ui.theme.AcropinWarmIvory
import com.acropin.owner.ui.theme.BodyFontFamily
import com.acropin.owner.ui.theme.DisplayFontFamily
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark
import java.util.Locale
import java.util.UUID

@Composable
internal fun OfferEditorPage(
    initialDraft: OfferDraft?,
    otherDrafts: List<OfferDraft>,
    currencySymbol: String,
    darkTheme: Boolean,
    onDismiss: () -> Unit,
    onApplyToDraft: (OfferDraft) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onDismiss() }

    val targetId = remember(initialDraft) {
        initialDraft?.id ?: "offer_${UUID.randomUUID().toString().take(8)}"
    }
    var title by remember(initialDraft) { mutableStateOf(initialDraft?.title.orEmpty()) }
    var code by remember(initialDraft) { mutableStateOf(initialDraft?.code.orEmpty()) }
    var discountType by remember(initialDraft) {
        mutableStateOf(initialDraft?.discountType ?: OfferDiscountType.PERCENTAGE)
    }
    var discountValueText by remember(initialDraft) {
        mutableStateOf(initialDraft?.discountValueText ?: "10")
    }
    var minSubtotalText by remember(initialDraft) {
        mutableStateOf(initialDraft?.minSubtotalText.orEmpty())
    }
    var memberOnly by remember(initialDraft) { mutableStateOf(initialDraft?.memberOnly ?: false) }
    var description by remember(initialDraft) { mutableStateOf(initialDraft?.description.orEmpty()) }
    var enabled by remember(initialDraft) { mutableStateOf(initialDraft?.enabled ?: true) }
    var showErrors by remember { mutableStateOf(false) }

    val currentDraft = remember(
        targetId,
        title,
        code,
        discountType,
        discountValueText,
        minSubtotalText,
        memberOnly,
        description,
        enabled,
        initialDraft
    ) {
        OfferDraft(
            id = targetId,
            title = title,
            code = code,
            discountType = discountType,
            discountValueText = discountValueText,
            minSubtotalText = minSubtotalText,
            memberOnly = memberOnly,
            description = description,
            enabled = enabled,
            autoApply = initialDraft?.autoApply ?: false,
            maxDiscountCap = initialDraft?.maxDiscountCap ?: 0.0
        )
    }

    val fieldValidation = remember(currentDraft, otherDrafts, currencySymbol) {
        OfferValidationHelper.validateSingleDraft(
            draft = currentDraft,
            otherDrafts = otherDrafts,
            currencySymbol = currencySymbol
        )
    }
    val previewLine = remember(currentDraft, currencySymbol) {
        OfferValidationHelper.formatGuestPreview(currentDraft, currencySymbol)
    }

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (darkTheme) AcropinDarkCard else AcropinWarmCard
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val inputBg = if (darkTheme) AcropinDarkInput else AcropinWarmIvory
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val accentBg = if (darkTheme) AcropinElectricMint else AcropinForest
    val accentContent = if (darkTheme) AcropinForestDeep else Color.White
    val previewBg = if (darkTheme) Color(0xFF282015) else AcropinChampagneCream
    val previewBorder = if (darkTheme) Color(0xFF473720) else Color(0xFFF0DCBA)
    val previewText = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF6B4812)
    val errorText = if (darkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)

    val topClearance = LocalAcropinTopClearance.current
    val bottomClearance = LocalAcropinBottomClearance.current
    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    val effectiveBottomInset = maxOf(imeBottom, bottomClearance)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = textPrimary,
        unfocusedTextColor = textPrimary,
        focusedBorderColor = accentBg,
        unfocusedBorderColor = cardBorder,
        errorBorderColor = StatusRose,
        focusedContainerColor = inputBg,
        unfocusedContainerColor = inputBg,
        errorContainerColor = inputBg,
        focusedLabelColor = accentBg,
        unfocusedLabelColor = textSecondary,
        cursorColor = accentBg
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .padding(bottom = effectiveBottomInset)
            .testTag("offer_editor_page")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = topClearance + 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("offer_editor_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.offers_back_cd),
                    tint = textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (initialDraft == null) R.string.offers_editor_title_new else R.string.offers_editor_title_edit
                    ),
                    fontFamily = DisplayFontFamily,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
                Text(
                    text = stringResource(R.string.offers_editor_draft_note),
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Offer Active toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.offers_editor_active_label),
                                fontFamily = DisplayFontFamily,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(R.string.offers_editor_active_hint),
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }
                        AcropinFastSwitch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            darkTheme = darkTheme,
                            modifier = Modifier.testTag("offer_editor_active_switch")
                        )
                    }

                    // Title (Optional)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.offers_editor_name_label)) },
                        placeholder = { Text(stringResource(R.string.offers_editor_name_placeholder)) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offer_editor_title_input")
                    )

                    // Promo Code (uppercase only, NEVER strips invalid chars)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = code,
                            onValueChange = { raw ->
                                code = raw.uppercase(Locale.US)
                            },
                            label = { Text(stringResource(R.string.offers_editor_code_label)) },
                            placeholder = { Text(stringResource(R.string.offers_editor_code_placeholder)) },
                            singleLine = true,
                            isError = (showErrors || code.isNotEmpty()) && fieldValidation.codeError != null,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters
                            ),
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offer_editor_code_input")
                        )
                        if ((showErrors || code.isNotEmpty()) && fieldValidation.codeError != null) {
                            Text(
                                text = fieldValidation.codeError,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = errorText,
                                modifier = Modifier.testTag("offer_editor_code_error")
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.offers_editor_code_helper),
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }
                    }

                    // Discount Type + Value
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DiscountTypeChip(
                            label = stringResource(R.string.offers_editor_type_percent),
                            selected = discountType == OfferDiscountType.PERCENTAGE,
                            accentBg = accentBg,
                            accentContent = accentContent,
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            onClick = { discountType = OfferDiscountType.PERCENTAGE },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("offer_editor_type_percent")
                        )
                        DiscountTypeChip(
                            label = stringResource(R.string.offers_editor_type_flat, currencySymbol),
                            selected = discountType == OfferDiscountType.FLAT_AMOUNT,
                            accentBg = accentBg,
                            accentContent = accentContent,
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            onClick = { discountType = OfferDiscountType.FLAT_AMOUNT },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("offer_editor_type_flat")
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = discountValueText,
                            onValueChange = { discountValueText = it },
                            label = {
                                Text(
                                    if (discountType == OfferDiscountType.PERCENTAGE) {
                                        stringResource(R.string.offers_editor_value_percent_label)
                                    } else {
                                        stringResource(R.string.offers_editor_value_flat_label, currencySymbol)
                                    }
                                )
                            },
                            singleLine = true,
                            isError = (showErrors || discountValueText.isNotEmpty()) && fieldValidation.valueError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offer_editor_value_input")
                        )
                        if ((showErrors || discountValueText.isNotEmpty()) && fieldValidation.valueError != null) {
                            Text(
                                text = fieldValidation.valueError,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = errorText,
                                modifier = Modifier.testTag("offer_editor_value_error")
                            )
                        }
                    }

                    // Minimum bill amount
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedTextField(
                            value = minSubtotalText,
                            onValueChange = { minSubtotalText = it },
                            label = { Text(stringResource(R.string.offers_editor_min_bill_label, currencySymbol)) },
                            placeholder = { Text(stringResource(R.string.offers_editor_min_bill_placeholder)) },
                            singleLine = true,
                            isError = (showErrors || minSubtotalText.isNotEmpty()) && fieldValidation.minSubtotalError != null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offer_editor_min_order_input")
                        )
                        if ((showErrors || minSubtotalText.isNotEmpty()) && fieldValidation.minSubtotalError != null) {
                            Text(
                                text = fieldValidation.minSubtotalError,
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                color = errorText,
                                modifier = Modifier.testTag("offer_editor_min_order_error")
                            )
                        }
                    }

                    // Who can use this? (memberOnly)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = inputBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = null,
                                tint = previewText,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.offers_audience_label),
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = stringResource(
                                        if (memberOnly) R.string.offers_audience_google else R.string.offers_audience_all
                                    ),
                                    fontFamily = BodyFontFamily,
                                    fontSize = 11.5.sp,
                                    color = textSecondary
                                )
                            }
                            AcropinFastSwitch(
                                checked = memberOnly,
                                onCheckedChange = { memberOnly = it },
                                darkTheme = darkTheme,
                                modifier = Modifier.testTag("offer_editor_member_only_switch")
                            )
                        }
                    }

                    // Short description guests will see
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(stringResource(R.string.offers_description_label)) },
                        placeholder = { Text(stringResource(R.string.offers_description_placeholder)) },
                        minLines = 2,
                        maxLines = 3,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offer_editor_description_input")
                    )
                }
            }

            // Live guest preview card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = previewBg,
                border = BorderStroke(1.dp, previewBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offer_editor_preview")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = previewLine,
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = previewText
                    )
                    if (description.trim().isNotEmpty()) {
                        Text(
                            text = description.trim(),
                            fontFamily = BodyFontFamily,
                            fontSize = 12.sp,
                            color = previewText.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = {
                    showErrors = true
                    if (!fieldValidation.hasError) {
                        onApplyToDraft(currentDraft)
                    }
                },
                enabled = !fieldValidation.hasError,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentBg,
                    contentColor = accentContent,
                    disabledContainerColor = if (darkTheme) Color(0xFF283044) else Color(0xFFDCD8CE),
                    disabledContentColor = if (darkTheme) Color(0xFF7B8599) else Color(0xFF6B7280)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("offer_editor_done_btn")
            ) {
                Text(
                    text = stringResource(
                        if (initialDraft == null) R.string.offers_editor_add_to_draft else R.string.offers_editor_update_draft
                    ),
                    fontFamily = DisplayFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DiscountTypeChip(
    label: String,
    selected: Boolean,
    accentBg: Color,
    accentContent: Color,
    inputBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accentBg else inputBg,
        border = BorderStroke(1.dp, if (selected) accentBg else cardBorder),
        modifier = modifier.defaultMinSize(minHeight = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) accentContent else textPrimary
            )
        }
    }
}
