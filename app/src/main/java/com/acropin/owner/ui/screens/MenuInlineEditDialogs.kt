package com.acropin.owner.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.importer.StructuredMenuImporter
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkCard
import com.acropin.owner.ui.theme.AcropinDarkCardElevated
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.AcropinWarmIvory
import com.acropin.owner.ui.theme.AcropinWarmSurface
import com.acropin.owner.ui.theme.InterFontFamily
import com.acropin.owner.ui.theme.ManropeFontFamily
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.StatusRoseBg
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark
import kotlin.math.roundToInt

@Composable
internal fun QuickPriceEditDialog(
    item: MenuItem,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var priceText by remember(item.id) {
        mutableStateOf(
            if (item.price % 1.0 == 0.0) item.price.toInt().toString()
            else "%.2f".format(item.price)
        )
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update price", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("Selling price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_price_input")
                )
                Text(
                    "Saves straight to your live QR menu without removing the dish photo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { Text(it, color = StatusRose, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = StructuredMenuImporter.parsePrice(priceText)
                    if (parsed == null) {
                        error = "Enter a valid price greater than 0."
                        return@Button
                    }
                    onSave(parsed)
                },
                modifier = Modifier.testTag("quick_price_save_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
internal fun QuickNameEditDialog(
    item: MenuItem,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var nameText by remember(item.id) { mutableStateOf(item.name) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename dish", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it; error = null },
                    label = { Text("Dish name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_name_input")
                )
                Text(
                    "Existing manually selected images are preserved when renaming.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                error?.let { Text(it, color = StatusRose, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = nameText.trim()
                    if (clean.isEmpty()) {
                        error = "Dish name cannot be empty."
                        return@Button
                    }
                    onSave(clean)
                },
                modifier = Modifier.testTag("quick_name_save_btn")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BulkPriceUpdateDialog(
    items: List<MenuItem>,
    categories: List<String>,
    currency: String,
    darkTheme: Boolean = false,
    onDismiss: () -> Unit,
    onApply: (List<Pair<MenuItem, Double>>) -> Unit
) {
    var selectedCategory by remember { mutableStateOf("All") }
    var isPercentage by remember { mutableStateOf(true) }
    var amountText by remember { mutableStateOf("10") }
    var isIncrease by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val allCategories = remember(categories) {
        (listOf("All") + categories.filter { it != "All" }).distinct()
    }
    val targetItems = remember(items, selectedCategory) {
        if (selectedCategory == "All") items
        else items.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }
    val delta = amountText.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    val previewUpdates = remember(targetItems, delta, isPercentage, isIncrease) {
        if (delta == null) emptyList()
        else targetItems.mapNotNull { item ->
            val rawNew = when {
                isPercentage && isIncrease -> item.price * (1.0 + delta / 100.0)
                isPercentage && !isIncrease -> item.price * (1.0 - delta / 100.0)
                !isPercentage && isIncrease -> item.price + delta
                else -> item.price - delta
            }
            val rounded = rawNew.roundToInt().toDouble()
            if (rounded > 0.0 && rounded != item.price) item to rounded else null
        }
    }

    val sheetBg = if (darkTheme) AcropinDarkCard else AcropinWarmIvory
    val cardBg = if (darkTheme) AcropinDarkCardElevated else Color.White
    val borderColor = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val primaryText = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val secondaryText = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val segmentBg = if (darkTheme) AcropinDarkCard else AcropinWarmSurface
    val goldAccent = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneGold

    val trendTint = if (isIncrease) {
        if (darkTheme) StatusEmerald else StatusEmeraldLightText
    } else {
        StatusRose
    }
    val trendWash = if (isIncrease) {
        if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
    } else {
        if (darkTheme) StatusRoseBg else Color(0xFFFEE2E2)
    }

    val presets = if (isPercentage) listOf("5", "10", "15", "20") else listOf("10", "20", "50", "100")

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetBg,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Clean editorial header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(if (darkTheme) AcropinDarkCardElevated else Color.White)
                        .padding(1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = goldAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bulk Price Update",
                        fontFamily = ManropeFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Text(
                        text = "Adjust multiple dishes in one tap · photos kept safe.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("bulk_price_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close bulk price update",
                        tint = secondaryText
                    )
                }
            }

            // Single clean horizontally scrollable Category strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Category",
                        fontFamily = ManropeFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryText
                    )
                    Text(
                        text = "${targetItems.size} dish${if (targetItems.size == 1) "" else "es"}",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 0.dp)
                ) {
                    items(allCategories, key = { it }) { cat ->
                        val selected = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat; error = null },
                            shape = RoundedCornerShape(50),
                            color = if (selected) {
                                if (darkTheme) AcropinChampagneGoldLight else AcropinIndigo
                            } else {
                                cardBg
                            },
                            border = BorderStroke(
                                1.dp,
                                if (selected) Color.Transparent else borderColor
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("bulk_category_${cat.lowercase().replace(" ", "_")}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = cat,
                                    fontFamily = ManropeFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) {
                                        if (darkTheme) AcropinDeepInk else Color.White
                                    } else {
                                        primaryText
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Adjustment Control Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Increase / Decrease segmented pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = segmentBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            DirectionSegmentButton(
                                label = "Increase",
                                icon = Icons.AutoMirrored.Rounded.TrendingUp,
                                selected = isIncrease,
                                activeBg = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                                activeTint = if (darkTheme) StatusEmerald else StatusEmeraldLightText,
                                inactiveTint = secondaryText,
                                testTag = "bulk_dir_increase",
                                onClick = { isIncrease = true; error = null },
                                modifier = Modifier.weight(1f)
                            )
                            DirectionSegmentButton(
                                label = "Decrease",
                                icon = Icons.AutoMirrored.Rounded.TrendingDown,
                                selected = !isIncrease,
                                activeBg = if (darkTheme) StatusRoseBg else Color(0xFFFEE2E2),
                                activeTint = StatusRose,
                                inactiveTint = secondaryText,
                                testTag = "bulk_dir_decrease",
                                onClick = { isIncrease = false; error = null },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Amount input paired with % / currency toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it; error = null },
                            label = {
                                Text(if (isPercentage) "Percentage" else "Amount ($currency)")
                            },
                            prefix = if (!isPercentage) {
                                { Text(currency, fontWeight = FontWeight.Bold, color = primaryText) }
                            } else null,
                            suffix = if (isPercentage) {
                                { Text("%", fontWeight = FontWeight.Bold, color = primaryText) }
                            } else null,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = if (darkTheme) AcropinChampagneGoldLight else AcropinIndigo,
                                unfocusedBorderColor = borderColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("bulk_price_amount_input")
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = segmentBg,
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Row(modifier = Modifier.padding(3.dp)) {
                                UnitTogglePill(
                                    label = "%",
                                    selected = isPercentage,
                                    darkTheme = darkTheme,
                                    testTag = "bulk_unit_percent",
                                    onClick = { isPercentage = true; error = null }
                                )
                                UnitTogglePill(
                                    label = currency,
                                    selected = !isPercentage,
                                    darkTheme = darkTheme,
                                    testTag = "bulk_unit_currency",
                                    onClick = { isPercentage = false; error = null }
                                )
                            }
                        }
                    }

                    // Quick 1-tap preset chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { preset ->
                            val selected = amountText.trim() == preset
                            Surface(
                                onClick = { amountText = preset; error = null },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) trendWash else segmentBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) trendTint.copy(alpha = 0.5f) else Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("bulk_preset_$preset")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isPercentage) "$preset%" else "$currency$preset",
                                        fontFamily = ManropeFontFamily,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) trendTint else secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Clean Before -> After Preview Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Live preview",
                            fontFamily = ManropeFontFamily,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (previewUpdates.isNotEmpty()) trendWash else segmentBg
                        ) {
                            Text(
                                text = "${previewUpdates.size} of ${targetItems.size} updating",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (previewUpdates.isNotEmpty()) trendTint else secondaryText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    AnimatedContent(
                        targetState = previewUpdates.take(4),
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "bulk_price_preview"
                    ) { shown ->
                        if (shown.isEmpty()) {
                            Text(
                                text = "Enter a valid number above to preview updated dish prices.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.5.sp,
                                color = secondaryText,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                shown.forEachIndexed { index, (item, newPrice) ->
                                    if (index > 0) {
                                        HorizontalDivider(color = borderColor.copy(alpha = 0.55f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                fontFamily = ManropeFontFamily,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = primaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = item.category,
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.sp,
                                                color = secondaryText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "$currency${item.price.roundToInt()}",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                color = secondaryText,
                                                textDecoration = TextDecoration.LineThrough
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                tint = secondaryText,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = trendWash
                                            ) {
                                                Text(
                                                    text = "$currency${newPrice.roundToInt()}",
                                                    fontFamily = ManropeFontFamily,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = trendTint,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                                val remaining = previewUpdates.size - shown.size
                                if (remaining > 0) {
                                    Text(
                                        text = "+ $remaining more dish${if (remaining == 1) "" else "es"} · rounded to nearest $currency",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = secondaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            error?.let {
                Text(
                    text = it,
                    fontFamily = InterFontFamily,
                    color = StatusRose,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Primary full-width CTA + quiet Cancel
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Button(
                    onClick = {
                        if (previewUpdates.isEmpty()) {
                            error = "Enter a valid adjustment that changes at least one dish price."
                            return@Button
                        }
                        onApply(previewUpdates)
                    },
                    enabled = previewUpdates.isNotEmpty(),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (darkTheme) AcropinChampagneGoldLight else AcropinIndigo,
                        contentColor = if (darkTheme) AcropinDeepInk else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("bulk_price_apply_btn")
                ) {
                    Text(
                        text = if (previewUpdates.isEmpty()) "Update prices" else "Update ${previewUpdates.size} dish${if (previewUpdates.size == 1) "" else "es"}",
                        fontFamily = ManropeFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Cancel",
                        fontFamily = ManropeFontFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectionSegmentButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    activeBg: Color,
    activeTint: Color,
    inactiveTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) activeBg else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, activeTint.copy(alpha = 0.35f)) else null,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) activeTint else inactiveTint,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontFamily = ManropeFontFamily,
                fontSize = 13.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) activeTint else inactiveTint
            )
        }
    }
}

@Composable
private fun UnitTogglePill(
    label: String,
    selected: Boolean,
    darkTheme: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) {
            if (darkTheme) AcropinChampagneGoldLight else AcropinIndigo
        } else {
            Color.Transparent
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                fontFamily = ManropeFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    if (darkTheme) AcropinDeepInk else Color.White
                } else {
                    if (darkTheme) TextSecondaryDark else AcropinInkMuted
                }
            )
        }
    }
}
