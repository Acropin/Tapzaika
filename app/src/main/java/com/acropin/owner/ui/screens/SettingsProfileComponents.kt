package com.acropin.owner.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import com.acropin.owner.R
import com.acropin.owner.data.model.OwnerSession
import com.acropin.owner.data.model.RestaurantSettings
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.ui.components.AcropinFastSwitch
import com.acropin.owner.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

internal data class CurrencyOption(val symbol: String, val code: String, val label: String)

internal val CURRENCY_OPTIONS = listOf(
    CurrencyOption("₹", "INR", "Indian Rupee"),
    CurrencyOption("$", "USD", "US Dollar")
)

internal data class LanguageOption(
    val tag: String,
    val label: String,
    val nativeLabel: String,
    val shortCode: String
)

internal val SUPPORTED_LANGUAGES = listOf(
    LanguageOption("en", "English", "English", "EN"),
    LanguageOption("hi", "Hindi", "हिन्दी", "HI")
)

internal val VENUE_TYPE_PRESETS = listOf(
    "Bistro & Bar",
    "Cafe & Bakery",
    "Fine Dining",
    "Quick Service",
    "Cloud Kitchen",
    "Lounge"
)

internal fun isValidHttpsUrl(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    return uri.scheme?.equals("https", ignoreCase = true) == true && !uri.host.isNullOrBlank()
}

internal fun isValidImageSource(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
    return when (uri.scheme?.lowercase(Locale.US)) {
        "https" -> !uri.host.isNullOrBlank()
        "file", "content" -> !uri.path.isNullOrBlank()
        else -> false
    }
}

internal suspend fun copyPickedImageToInternalStorage(
    context: Context,
    sourceUri: Uri,
    filePrefix: String = "restaurant_logo_"
): String? = withContext(Dispatchers.IO) {
    runCatching {
        context.filesDir.listFiles { _, name -> name.startsWith(filePrefix) }
            ?.forEach { it.delete() }
        val targetFile = File(context.filesDir, "${filePrefix}${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return@runCatching null
        Uri.fromFile(targetFile).toString()
    }.getOrNull()
}

internal tailrec fun Context.findSettingsActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findSettingsActivity()
    else -> null
}

private fun initialsFrom(label: String): String {
    val parts = label.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "A"
    return if (parts.size == 1) {
        parts[0].take(2).uppercase(Locale.US)
    } else {
        "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
    }
}

/**
 * Compact, modern Owner Profile claymorphic card with a true circular cutout notch that
 * cleanly separates the round profile avatar from the card silhouette.
 */
@Composable
internal fun OwnerGoogleProfileClayCard(
    session: OwnerSession,
    venueName: String,
    darkTheme: Boolean,
    isSigningIn: Boolean,
    onContinueWithGoogle: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isGoogleConnected = session.isGoogleConnected
    val hasGoogleProfile = session.authProvider == "GOOGLE" && session.ownerEmail.isNotBlank()
    val clayTop = if (darkTheme) Color(0xFF1F2433) else Color(0xFFFFFFFF)
    val clayBottom = if (darkTheme) Color(0xFF141824) else Color(0xFFEEE9DF)
    val clayBorder = if (darkTheme) Color(0xFF39425B) else Color(0xFFC2B9AA)
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val pillBg = if (darkTheme) Color(0xFF283045) else Color(0xFFF3EFE6)
    val pillText = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF7A4E10)
    val buttonBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val buttonBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val buttonContent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight

    val avatarLabel = when {
        hasGoogleProfile && session.displayName.isNotBlank() -> session.displayName
        hasGoogleProfile -> session.ownerEmail
        else -> venueName
    }

    val cardBrush = remember(clayTop, clayBottom) {
        Brush.linearGradient(colors = listOf(clayTop, clayBottom))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("owner_profile_clay_card")
    ) {
        // Card with circular concave pocket carved out cleanly along the left-top edge
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Circular cutout centered where the floating round avatar sits (left edge center, y = 44dp)
                    val cutoutCenter = Offset(0f, 44.dp.toPx())
                    val cutoutRadius = 35.dp.toPx()
                    drawCircle(
                        color = Color.Transparent,
                        radius = cutoutRadius,
                        center = cutoutCenter,
                        blendMode = BlendMode.Clear
                    )
                    // Subtle rim along the carved circular arc for crisp 3D depth
                    drawArc(
                        color = clayBorder,
                        startAngle = -90f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(cutoutCenter.x - cutoutRadius, cutoutCenter.y - cutoutRadius),
                        size = androidx.compose.ui.geometry.Size(cutoutRadius * 2f, cutoutRadius * 2f),
                        style = Stroke(width = 1.25.dp.toPx())
                    )
                },
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            border = BorderStroke(1.2.dp, clayBorder),
            shadowElevation = if (darkTheme) 6.dp else 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardBrush)
                    .padding(start = 42.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pillBg
                        ) {
                            Text(
                                text = when {
                                    hasGoogleProfile -> stringResource(R.string.settings_profile_badge_google)
                                    session.isLoggedIn -> stringResource(R.string.settings_profile_badge_owner)
                                    else -> stringResource(R.string.settings_profile_badge_signed_out)
                                },
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = pillText,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        if (isGoogleConnected) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
                            ) {
                                Text(
                                    text = session.role.uppercase(Locale.US),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        } else if (hasGoogleProfile) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (darkTheme) StatusAmberBg else Color(0xFFFEF3C7)
                            ) {
                                Text(
                                    text = "SETUP NEEDED",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = when {
                            hasGoogleProfile -> session.displayName.ifBlank { venueName }
                            session.isLoggedIn -> stringResource(R.string.settings_profile_manager_title)
                            else -> stringResource(R.string.settings_profile_connect_title)
                        },
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Text(
                        text = when {
                            hasGoogleProfile -> session.ownerEmail
                            session.isLoggedIn -> stringResource(R.string.settings_profile_connect_hint)
                            else -> stringResource(R.string.settings_profile_signed_out_hint)
                        },
                        fontSize = 12.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onContinueWithGoogle,
                        enabled = !isSigningIn,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonBg,
                            contentColor = buttonContent
                        ),
                        border = BorderStroke(1.dp, buttonBorder),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("google_sign_in_btn")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = buttonContent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.GMobiledata,
                                contentDescription = null,
                                tint = buttonContent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (hasGoogleProfile) {
                                stringResource(R.string.settings_switch_google_account)
                            } else {
                                stringResource(R.string.settings_continue_with_google)
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (session.isLoggedIn) {
                        OutlinedButton(
                            onClick = onSignOutClick,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (darkTheme) Color(0xFF2B1720) else Color.White.copy(alpha = 0.85f),
                                contentColor = if (darkTheme) Color(0xFFFCA5A5) else Color(0xFFDC2626)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("sign_out_row")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = stringResource(R.string.settings_sign_out),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.settings_sign_out),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // Separated Round Profile Avatar nestled inside the circular cutout zone
        Box(
            modifier = Modifier
                .padding(top = 15.dp)
                .size(58.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                shape = CircleShape,
                color = if (darkTheme) Color(0xFF232B3D) else Color.White,
                border = BorderStroke(
                    1.5.dp,
                    if (darkTheme) Color(0xFF475577) else Color(0xFFC2B9AA)
                ),
                shadowElevation = if (darkTheme) 6.dp else 4.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (hasGoogleProfile && isValidImageSource(session.photoUrl)) {
                        SubcomposeAsyncImage(
                            model = session.photoUrl,
                            contentDescription = stringResource(R.string.settings_profile_avatar_cd),
                            contentScale = ContentScale.Crop,
                            loading = {
                                Text(
                                    text = initialsFrom(avatarLabel),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pillText
                                )
                            },
                            error = {
                                Text(
                                    text = initialsFrom(avatarLabel),
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = pillText
                                )
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else if (!session.isLoggedIn && !hasGoogleProfile) {
                        Icon(
                            imageVector = Icons.Outlined.AccountCircle,
                            contentDescription = stringResource(R.string.settings_profile_avatar_cd),
                            tint = pillText,
                            modifier = Modifier.size(30.dp)
                        )
                    } else {
                        Text(
                            text = initialsFrom(avatarLabel),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = pillText
                        )
                    }
                }
            }

            if (isGoogleConnected || hasGoogleProfile) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(StatusEmerald)
                        .border(2.dp, if (darkTheme) AcropinDarkBgMid else Color(0xFFF2EFE8), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }
        }
    }
}

/**
 * Compact Restaurant & Menu Update Card with Camera photo picker on the restaurant image,
 * live Currency selector, Restaurant Name display (syncs to Menu), and Update Menu sheet trigger.
 */
@Composable
internal fun VenueProfileSummaryCard(
    settings: RestaurantSettings,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    inputBg: Color,
    inputBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    iconBg: Color,
    iconTint: Color,
    onPickRestaurantImage: () -> Unit,
    onCurrencySelected: (CurrencyOption) -> Unit,
    onEditProfileClick: () -> Unit,
    onOpenMenuCatalogClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currencyMenuExpanded by remember { mutableStateOf(false) }
    val selectedCurrency = remember(settings.currencySymbol) {
        CURRENCY_OPTIONS.find { it.symbol == settings.currencySymbol }
    }
    val currencyLabel = if (selectedCurrency != null) {
        "${selectedCurrency.symbol} ${selectedCurrency.code}"
    } else {
        settings.currencySymbol
    }
    val primaryBtnBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val primaryBtnBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val primaryBtnContent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("restaurant_details_card"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (darkTheme) 1.dp else 1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = if (darkTheme) 0.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Restaurant Thumbnail + Clear Camera Icon Badge for picking restaurant image
                Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .clickable(onClick = onPickRestaurantImage)
                        .testTag("pick_restaurant_image_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(iconBg)
                            .border(1.dp, inputBorder, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidImageSource(settings.logoUrl)) {
                            AsyncImage(
                                model = settings.logoUrl,
                                contentDescription = settings.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Text(
                                text = initialsFrom(settings.name),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = iconTint
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight)
                            .border(1.5.dp, cardBg, CircleShape)
                            .testTag("restaurant_camera_icon"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = stringResource(R.string.settings_pick_restaurant_photo_cd),
                            tint = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.settings_venue_profile_eyebrow),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = textSecondary
                    )
                    Text(
                        text = settings.name,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = settings.tagline.ifBlank { stringResource(R.string.settings_restaurant_identity_subtitle) },
                        fontSize = 11.5.sp,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Inline Quick Currency Selector Chip
                Box {
                    Surface(
                        onClick = { currencyMenuExpanded = true },
                        shape = RoundedCornerShape(10.dp),
                        color = inputBg,
                        border = BorderStroke(1.dp, inputBorder),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("card_currency_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = currencyLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.settings_select_currency_cd),
                                tint = textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = currencyMenuExpanded,
                        onDismissRequest = { currencyMenuExpanded = false },
                        modifier = Modifier.background(cardBg)
                    ) {
                        CURRENCY_OPTIONS.forEach { opt ->
                            val isCurrent = opt.symbol == settings.currencySymbol
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = opt.symbol,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCurrent) iconTint else textPrimary,
                                            modifier = Modifier.width(28.dp)
                                        )
                                        Text(
                                            text = "${opt.code} · ${opt.label}",
                                            color = if (isCurrent) textPrimary else textSecondary,
                                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                            fontSize = 13.sp
                                        )
                                    }
                                },
                                onClick = {
                                    currencyMenuExpanded = false
                                    onCurrencySelected(opt)
                                },
                                modifier = Modifier.testTag("card_currency_option_${opt.code}")
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onEditProfileClick,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryBtnBg,
                        contentColor = primaryBtnContent
                    ),
                    border = BorderStroke(1.dp, primaryBtnBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("edit_venue_profile_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.settings_edit_profile_btn),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenMenuCatalogClick,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, inputBorder),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = inputBg,
                        contentColor = textPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("open_menu_from_settings_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestaurantMenu,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Dishes",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditVenueProfileSheet(
    settings: RestaurantSettings,
    darkTheme: Boolean,
    onPickImageClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (RestaurantSettings) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(settings.name) { mutableStateOf(settings.name) }
    var tagline by remember(settings.tagline) { mutableStateOf(settings.tagline) }
    var showTagline by remember(settings.showTagline) { mutableStateOf(settings.showTagline) }
    var venueType by remember(settings.venueType) { mutableStateOf(settings.venueType) }
    var selectedVenueSlug by remember(settings.businessSlug) { mutableStateOf(settings.businessSlug) }
    var currencySymbol by remember(settings.currencySymbol) { mutableStateOf(settings.currencySymbol) }

    var nameError by remember { mutableStateOf<String?>(null) }
    var isCurrencyExpanded by remember { mutableStateOf(false) }

    val sheetBg = if (darkTheme) AcropinDarkCard else Color.White
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val inputBg = if (darkTheme) AcropinDarkInput else AcropinWarmIvory
    val inputBorder = if (darkTheme) AcropinDarkBorder else Color(0xFFB5ACA0)
    val accentBg = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreySlatePrimary
    val saveBtnBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val saveBtnBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val accentContent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg,
        modifier = Modifier.testTag("edit_profile_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        text = stringResource(R.string.settings_edit_profile_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_restaurant_identity_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = textSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.settings_close_cd),
                        tint = textSecondary
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError != null) nameError = null
                },
                label = { Text(stringResource(R.string.settings_restaurant_name_label)) },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { err -> { Text(err) } },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = accentBg,
                    unfocusedBorderColor = inputBorder,
                    focusedContainerColor = inputBg,
                    unfocusedContainerColor = inputBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_name_input")
            )

            // Restaurant Photo Picker Row with Camera Icon
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = inputBg,
                border = BorderStroke(1.dp, inputBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (darkTheme) Color(0xFF282015) else AcropinChampagneCream)
                            .border(1.dp, inputBorder, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isValidImageSource(settings.logoUrl)) {
                            AsyncImage(
                                model = settings.logoUrl,
                                contentDescription = name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF855812),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Restaurant Image",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = "Displayed on storefront & receipts",
                            fontSize = 11.5.sp,
                            color = textSecondary
                        )
                    }

                    OutlinedButton(
                        onClick = onPickImageClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, inputBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Photo",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }
            }

            // Display Currency selector inside Update Menu sheet
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_display_currency_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                val selectedCurrency = CURRENCY_OPTIONS.find { it.symbol == currencySymbol }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(inputBg)
                        .border(1.dp, inputBorder, RoundedCornerShape(14.dp))
                        .clickable { isCurrencyExpanded = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("currency_selector"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (selectedCurrency != null) {
                                "${selectedCurrency.symbol}  ${selectedCurrency.code} · ${selectedCurrency.label}"
                            } else {
                                currencySymbol
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.settings_select_currency_cd),
                            tint = textSecondary
                        )
                    }
                    DropdownMenu(
                        expanded = isCurrencyExpanded,
                        onDismissRequest = { isCurrencyExpanded = false },
                        modifier = Modifier.background(sheetBg)
                    ) {
                        CURRENCY_OPTIONS.forEach { opt ->
                            val isCurrent = opt.symbol == currencySymbol
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = opt.symbol,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isCurrent) accentBg else textPrimary,
                                            modifier = Modifier.width(30.dp)
                                        )
                                        Text(
                                            text = "${opt.code} · ${opt.label}",
                                            color = if (isCurrent) textPrimary else textSecondary,
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                                        )
                                    }
                                },
                                onClick = {
                                    currencySymbol = opt.symbol
                                    isCurrencyExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_venue_type_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VENUE_TYPE_PRESETS.forEach { preset ->
                        val selected = venueType.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { venueType = preset },
                            label = {
                                Text(
                                    text = preset,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (darkTheme) Color(0xFF332914) else AcropinChampagneCream,
                                selectedLabelColor = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF7A4E10)
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = tagline,
                onValueChange = { tagline = it },
                label = { Text(stringResource(R.string.settings_tagline_label)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = textPrimary,
                    unfocusedTextColor = textPrimary,
                    focusedBorderColor = accentBg,
                    unfocusedBorderColor = inputBorder,
                    focusedContainerColor = inputBg,
                    unfocusedContainerColor = inputBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_tagline_input")
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = inputBg,
                border = BorderStroke(1.dp, inputBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { showTagline = !showTagline }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_show_tagline_label),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_show_tagline_subtitle),
                            fontSize = 11.5.sp,
                            color = textSecondary
                        )
                    }
                    AcropinFastSwitch(
                        checked = showTagline,
                        onCheckedChange = { showTagline = it },
                        modifier = Modifier.testTag("show_tagline_switch")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.settings_active_venue_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = textPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StorefrontThemeCatalog.seededVenues.forEach { venue ->
                        val selected = selectedVenueSlug.equals(venue.slug, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedVenueSlug = venue.slug
                                if (name.isBlank() || StorefrontThemeCatalog.seededVenues.any { it.displayName == name }) {
                                    name = venue.displayName
                                }
                                venueType = venue.venueType
                            },
                            label = {
                                Text(
                                    text = venue.displayName,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = if (darkTheme) Color(0xFF332914) else AcropinChampagneCream,
                                selectedLabelColor = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF7A4E10)
                            ),
                            modifier = Modifier.testTag("venue_preset_chip_${venue.slug}")
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isEmpty()) {
                        nameError = "Restaurant name cannot be empty"
                        return@Button
                    }
                    onSave(
                        settings.copy(
                            name = cleanName,
                            tagline = tagline.trim(),
                            showTagline = showTagline,
                            venueType = venueType.trim().ifEmpty { "Bistro & Bar" },
                            businessSlug = selectedVenueSlug.trim(),
                            currencySymbol = currencySymbol
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = saveBtnBg,
                    contentColor = accentContent
                ),
                border = BorderStroke(1.dp, saveBtnBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_sheet_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.settings_save_profile_btn),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }
        }
    }
}
