package com.acropin.owner.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.R
import com.acropin.owner.data.model.MenuBillingCalculator
import com.acropin.owner.data.model.MenuSetupPlanChoice
import com.acropin.owner.data.remote.MenuPortalLinks
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinChampagneText
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkCard
import com.acropin.owner.ui.theme.AcropinDarkCardElevated
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinIndigoDarkTint
import com.acropin.owner.ui.theme.AcropinIndigoDeep
import com.acropin.owner.ui.theme.AcropinIndigoMid
import com.acropin.owner.ui.theme.AcropinIndigoWash
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.InterFontFamily
import com.acropin.owner.ui.theme.ManropeFontFamily
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark

@Composable
internal fun MenuSetupEntryBanner(
    darkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash
    val border = if (darkTheme) AcropinLuminousIndigo.copy(alpha = 0.4f) else AcropinIndigo.copy(alpha = 0.24f)
    val accent = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
    val titleColor = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val subtitleColor = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.2.dp, border),
        modifier = modifier
            .fillMaxWidth()
            .testTag("menu_setup_entry_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (darkTheme) 0.2f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Set up your restaurant menu",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor
                )
                Text(
                    text = "Start free with library photos or upgrade to Studio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = subtitleColor
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = accent
            ) {
                Text(
                    text = "Start",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (darkTheme) AcropinDeepInk else Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
internal fun MenuPlanChoiceCards(
    darkTheme: Boolean,
    selectedPlan: MenuSetupPlanChoice?,
    onSelectFree: () -> Unit,
    onSelectPremium: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MenuPlanCard(
            title = "Start for Free",
            priceLabel = "₹0 / month",
            subNote = "Tapzaika's approved food library",
            badgeText = "FREE MENU",
            icon = Icons.Rounded.RestaurantMenu,
            features = listOf(
                "Approved food library photos",
                "Bulk menu import & auto-matching",
                "Live names, prices & availability",
                "Syncs to your QR menu theme"
            ),
            buttonLabel = "Continue for Free",
            accentColor = if (darkTheme) StatusEmerald else StatusEmeraldLightText,
            badgeBg = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
            darkTheme = darkTheme,
            selected = selectedPlan == MenuSetupPlanChoice.FREE,
            testTag = "menu_plan_free_card",
            buttonTestTag = "menu_plan_free_btn",
            onClick = onSelectFree
        )

        MenuPlanCard(
            title = "Signature Photo Studio",
            priceLabel = "₹99 / month",
            subNote = "+ ₹1 per polished photo · one-time",
            badgeText = "STUDIO PRO",
            icon = Icons.Rounded.PhotoLibrary,
            features = listOf(
                "Your real dishes, AI-enhanced",
                "Auto crop & fast menu loading",
                "Private storage for your brand",
                "Failed uploads never billed"
            ),
            buttonLabel = "Explore Studio Pro",
            accentColor = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneGold,
            badgeBg = if (darkTheme) AcropinDarkCardElevated else AcropinChampagneCream,
            darkTheme = darkTheme,
            selected = selectedPlan == MenuSetupPlanChoice.PREMIUM,
            testTag = "menu_plan_premium_card",
            buttonTestTag = "menu_plan_premium_btn",
            onClick = onSelectPremium
        )
    }
}

@Composable
private fun MenuPlanCard(
    title: String,
    priceLabel: String,
    subNote: String,
    badgeText: String,
    icon: ImageVector,
    features: List<String>,
    buttonLabel: String,
    accentColor: Color,
    badgeBg: Color,
    darkTheme: Boolean,
    selected: Boolean,
    testTag: String,
    buttonTestTag: String,
    onClick: () -> Unit
) {
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val borderColor = if (selected) accentColor else if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val titleColor = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val bodyColor = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(if (selected) 2.dp else 1.1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeBg,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = if (darkTheme) accentColor else if (badgeText.startsWith("FREE")) StatusEmeraldLightText else AcropinChampagneText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeBg)
                        .border(1.dp, accentColor.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontFamily = ManropeFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = titleColor
                )
                Text(
                    text = priceLabel,
                    fontFamily = ManropeFontFamily,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accentColor
                )
                Text(
                    text = subNote,
                    fontFamily = InterFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = bodyColor
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                features.forEach { feature ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = feature,
                            fontFamily = InterFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = bodyColor
                        )
                    }
                }
            }

            Spacer(Modifier.height(2.dp))

            Button(
                onClick = onClick,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = if (darkTheme) AcropinDeepInk else Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(buttonTestTag)
            ) {
                Text(
                    text = buttonLabel,
                    fontFamily = ManropeFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MenuSetupPlanModal(
    darkTheme: Boolean,
    restaurantSlug: String,
    ownerEmail: String = "",
    isPremiumActive: Boolean,
    onContinueFree: () -> Unit,
    onOpenPortalResult: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showPremiumStudio by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Set up your restaurant menu",
                        fontFamily = ManropeFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pick how you want to showcase your dishes.",
                        fontFamily = InterFontFamily,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close setup sheet")
                }
            }

            MenuPlanChoiceCards(
                darkTheme = darkTheme,
                selectedPlan = if (isPremiumActive) MenuSetupPlanChoice.PREMIUM else MenuSetupPlanChoice.FREE,
                onSelectFree = {
                    onDismiss()
                    onContinueFree()
                },
                onSelectPremium = {
                    showPremiumStudio = true
                }
            )
        }
    }

    if (showPremiumStudio) {
        PremiumPhotoBillingDisclosureDialog(
            isSubscriptionActive = isPremiumActive,
            restaurantSlug = restaurantSlug,
            ownerEmail = ownerEmail,
            darkTheme = darkTheme,
            onDismiss = { showPremiumStudio = false },
            onProceedToPortal = {
                showPremiumStudio = false
                val opened = openFoodLibraryPortalSafely(context, restaurantSlug, ownerEmail)
                onOpenPortalResult(opened)
                onDismiss()
            }
        )
    }
}

/**
 * Refined Signature Photo Studio sheet with crystal-clear ₹99/mo + ₹1/photo pricing,
 * interactive pack estimate, concise value points, and direct Google owner sign-in CTA.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PremiumPhotoBillingDisclosureDialog(
    isSubscriptionActive: Boolean,
    restaurantSlug: String,
    ownerEmail: String = "",
    darkTheme: Boolean,
    onDismiss: () -> Unit,
    onProceedToPortal: () -> Unit
) {
    val packSizes = listOf(10, 25, 50)
    var selectedPhotos by remember { mutableIntStateOf(10) }

    val goldAccent = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneGold
    val goldSoft = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneCream
    val heroGradient = Brush.linearGradient(
        colors = listOf(AcropinIndigoDeep, AcropinIndigoMid)
    )
    val cardSurface = if (darkTheme) AcropinDarkCardElevated else Color.White
    val borderStroke = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val primaryText = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val secondaryText = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    val totalTodayPaise = MenuBillingCalculator.initialTotalPaise(
        successfulPhotoCount = selectedPhotos,
        isSubscriptionActive = isSubscriptionActive
    )
    val photoCostPaise = selectedPhotos * MenuBillingCalculator.PHOTO_PROCESSING_PAISE_PER_SUCCESS
    val formattedTotal = MenuBillingCalculator.formatInrFromPaise(totalTodayPaise)
    val formattedPhotoCost = MenuBillingCalculator.formatInrFromPaise(photoCostPaise)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (darkTheme) AcropinDarkCard else Color(0xFFFAF8F4),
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
            // Luxury Hero Card with Badge, Name & Crisp Pricing
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(heroGradient)
                    .border(1.dp, AcropinChampagneGoldLight.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AcropinChampagneGoldLight.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, AcropinChampagneGoldLight.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AcropinChampagneGoldLight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "STUDIO PRO",
                                    fontFamily = ManropeFontFamily,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp,
                                    color = AcropinChampagneGoldLight
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("signature_studio_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Signature Photo Studio",
                                tint = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Signature Photo Studio",
                            fontFamily = ManropeFontFamily,
                            fontSize = 23.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Turn phone shots into studio-quality menu photos.",
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.78f),
                            lineHeight = 18.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StudioPriceMetric(
                            label = if (isSubscriptionActive) "Active plan" else "Monthly",
                            value = if (isSubscriptionActive) "₹0" else "₹99",
                            caption = if (isSubscriptionActive) "Paid this month" else "Private cloud & sync",
                            accent = if (isSubscriptionActive) StatusEmerald else AcropinChampagneGoldLight,
                            modifier = Modifier.weight(1f)
                        )
                        StudioPriceMetric(
                            label = "Per photo",
                            value = "₹1",
                            caption = "One-time AI polish",
                            accent = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3 concise value rows — simple, zero jargon
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardSurface,
                border = BorderStroke(1.dp, borderStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioValueRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = "AI Studio Polish",
                        subtitle = "Brighter light, clean crop & fast loading.",
                        tint = goldAccent,
                        titleColor = primaryText,
                        subtitleColor = secondaryText
                    )
                    HorizontalDivider(color = borderStroke.copy(alpha = 0.6f))
                    StudioValueRow(
                        icon = Icons.Rounded.Lock,
                        title = "Private to Your Brand",
                        subtitle = "Stored only for your restaurant menu.",
                        tint = goldAccent,
                        titleColor = primaryText,
                        subtitleColor = secondaryText
                    )
                    HorizontalDivider(color = borderStroke.copy(alpha = 0.6f))
                    StudioValueRow(
                        icon = Icons.Rounded.VerifiedUser,
                        title = "Only Pay on Success",
                        subtitle = "Failed uploads and retries cost ₹0.",
                        tint = if (darkTheme) StatusEmerald else StatusEmeraldLightText,
                        titleColor = primaryText,
                        subtitleColor = secondaryText
                    )
                }
            }

            // Compact Interactive Estimator — makes pricing click instantly
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (darkTheme) AcropinDarkCardElevated else goldSoft.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, goldAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick estimate",
                            fontFamily = ManropeFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        AnimatedContent(
                            targetState = formattedTotal,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "studio_total"
                        ) { total ->
                            Text(
                                text = "$total today",
                                fontFamily = ManropeFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        packSizes.forEach { count ->
                            val selected = selectedPhotos == count
                            Surface(
                                onClick = { selectedPhotos = count },
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    if (darkTheme) AcropinChampagneGoldLight else AcropinIndigo
                                } else {
                                    if (darkTheme) AcropinDarkCard else Color.White
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) Color.Transparent else borderStroke
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("signature_studio_pack_$count")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "$count photos",
                                        fontFamily = ManropeFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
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

                    val breakdown = if (isSubscriptionActive) {
                        "$selectedPhotos × ₹1 = $formattedPhotoCost · no monthly charge today."
                    } else {
                        "₹99 plan + $formattedPhotoCost photos · ₹99/mo after unless you add more."
                    }
                    Text(
                        text = breakdown,
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        color = secondaryText,
                        lineHeight = 16.sp
                    )
                }
            }

            // Direct Continue with Google Owner CTA
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    onClick = onProceedToPortal,
                    shape = RoundedCornerShape(16.dp),
                    color = if (darkTheme) Color.White else AcropinDeepInk,
                    border = BorderStroke(1.dp, if (darkTheme) Color.White else AcropinDeepInk),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("signature_studio_google_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_google_g),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Continue with Google",
                            fontFamily = ManropeFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (darkTheme) AcropinDeepInk else Color.White
                        )
                    }
                }

                val cleanEmail = ownerEmail.trim()
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    if (cleanEmail.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(StatusEmerald)
                        )
                    }
                    Text(
                        text = if (cleanEmail.isNotBlank()) {
                            "Owner sign-in · $cleanEmail"
                        } else if (restaurantSlug.isNotBlank()) {
                            "Google owner sign-in for $restaurantSlug"
                        } else {
                            "Signs you in as restaurant owner via Google"
                        },
                        fontFamily = InterFontFamily,
                        fontSize = 11.5.sp,
                        color = secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("signature_studio_not_now_btn")
                ) {
                    Text(
                        text = "Not now",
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
private fun StudioPriceMetric(
    label: String,
    value: String,
    caption: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontSize = 11.sp,
                color = Color.White.copy(alpha = 0.72f),
                fontWeight = FontWeight.Medium
            )
            Text(
                text = value,
                fontFamily = ManropeFontFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = caption,
                fontFamily = InterFontFamily,
                fontSize = 10.5.sp,
                color = Color.White.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioValueRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    titleColor: Color,
    subtitleColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                fontFamily = ManropeFontFamily,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                color = subtitleColor
            )
        }
    }
}

internal fun openFoodLibraryPortalSafely(
    context: Context,
    restaurantSlug: String?,
    ownerEmail: String? = null
): Boolean = runCatching {
    val safeUrl = MenuPortalLinks.buildGoogleSignInUrl(
        restaurantSlug = restaurantSlug,
        ownerEmail = ownerEmail
    )
    require(MenuPortalLinks.isSafePortalUrl(safeUrl)) { "Blocked unsafe portal URL" }
    val uri = Uri.parse(safeUrl)
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
    } catch (_: Exception) {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
}.isSuccess
