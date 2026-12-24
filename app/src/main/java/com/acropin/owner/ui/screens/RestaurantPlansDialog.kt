package com.acropin.owner.ui.screens

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.R
import com.acropin.owner.data.model.PlanCheckoutState
import com.acropin.owner.data.model.PlanIds
import com.acropin.owner.data.model.RestaurantPlanInfo
import com.acropin.owner.data.model.RestaurantPlanOption
import com.acropin.owner.data.model.RestaurantPlanState
import com.acropin.owner.data.model.RestaurantPlanTier
import com.acropin.owner.data.model.UltraPlanControlsSaveState
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.theme.AcropinChampagneBorder
import com.acropin.owner.ui.theme.AcropinChampagneCream
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinChampagneText
import com.acropin.owner.ui.theme.AcropinDarkBorder
import com.acropin.owner.ui.theme.AcropinDarkCard
import com.acropin.owner.ui.theme.AcropinDarkCardElevated
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinHazyGreyFillDark
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinIndigoDarkBorder
import com.acropin.owner.ui.theme.AcropinIndigoDarkTint
import com.acropin.owner.ui.theme.AcropinIndigoDeep
import com.acropin.owner.ui.theme.AcropinIndigoWash
import com.acropin.owner.ui.theme.AcropinInkMuted
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.AcropinWarmBorder
import com.acropin.owner.ui.theme.BodyFontFamily
import com.acropin.owner.ui.theme.DisplayFontFamily
import com.acropin.owner.ui.theme.StatusAmber
import com.acropin.owner.ui.theme.StatusAmberBg
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import com.acropin.owner.ui.theme.StatusRoseBg
import com.acropin.owner.ui.theme.TextPrimaryDark
import com.acropin.owner.ui.theme.TextSecondaryDark
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

@Composable
fun RestaurantPlansDialog(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    initialPlanId: String? = null,
    onOpenMenuTheme: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val planState by viewModel.restaurantPlanState.collectAsStateWithLifecycle()
    val checkoutState by viewModel.planCheckoutState.collectAsStateWithLifecycle()
    val ultraSaveState by viewModel.ultraPlanControlsSaveState.collectAsStateWithLifecycle()

    val currentScopeKey = viewModel.currentPlanScopeKey()
    val verifiedPlan = (planState as? RestaurantPlanState.Verified)
        ?.takeIf { it.scopeKey == currentScopeKey }
        ?.plan

    val surfaceBg = if (darkTheme) AcropinDarkCard else Color.White
    val elevatedCardBg = if (darkTheme) AcropinDarkCardElevated else Color(0xFFFDFCFA)
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val accentPrimary = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
    val accentOnPrimary = if (darkTheme) AcropinIndigoDeep else Color.White
    val accentGold = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText
    val goldBg = if (darkTheme) Color(0xFF282013) else AcropinChampagneCream
    val goldBorder = if (darkTheme) Color(0xFF5A4322) else AcropinChampagneBorder

    val isCheckoutBusy = checkoutState is PlanCheckoutState.CreatingCheckout ||
        checkoutState is PlanCheckoutState.VerifyingPayment
    val scrollState = rememberScrollState()

    val displayedOptions = remember(verifiedPlan) {
        (verifiedPlan?.options
            ?: RestaurantPlanInfo.defaultOptionsFor(
                activeTier = RestaurantPlanTier.FREE,
                hasCustomThemeUnlock = false
            ).map { it.copy(owned = false, active = false) })
            .take(4)
    }

    val defaultPageIndex = remember(initialPlanId, verifiedPlan?.tier, displayedOptions) {
        val targetId = initialPlanId ?: verifiedPlan?.tier?.id
        displayedOptions.indexOfFirst { it.id == targetId }.takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(
        initialPage = defaultPageIndex,
        pageCount = { displayedOptions.size }
    )

    LaunchedEffect(checkoutState) {
        if (checkoutState !is PlanCheckoutState.Idle) {
            scrollState.animateScrollTo(0)
        }
    }

    Dialog(
        onDismissRequest = {
            if (!isCheckoutBusy) {
                viewModel.clearPlanCheckoutFeedback()
                viewModel.clearUltraPlanControlsFeedback()
                onDismiss()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            tonalElevation = 6.dp,
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .testTag("restaurant_plans_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 14.dp)
            ) {
                // Pinned Modal Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.restaurant_plan_dialog_title),
                            fontFamily = DisplayFontFamily,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = settings.name.ifBlank { "Your restaurant" },
                            fontFamily = BodyFontFamily,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            viewModel.clearPlanCheckoutFeedback()
                            viewModel.clearUltraPlanControlsFeedback()
                            onDismiss()
                        },
                        enabled = !isCheckoutBusy,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_restaurant_plans_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.settings_close_cd),
                            tint = textPrimary
                        )
                    }
                }

                HorizontalDivider(color = cardBorder)

                // Slim loading progress bar cleanly tucked under header without eating card space
                if (planState is RestaurantPlanState.Loading && (planState as RestaurantPlanState.Loading).scopeKey == currentScopeKey) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = accentPrimary
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp)
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Compact Verified Summary or Error Strip
                    when {
                        verifiedPlan != null -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (verifiedPlan.tier == RestaurantPlanTier.FREE) elevatedCardBg else goldBg,
                                border = BorderStroke(
                                    1.dp,
                                    if (verifiedPlan.tier == RestaurantPlanTier.FREE) cardBorder else goldBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("plan_dialog_summary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Current: ${verifiedPlan.planLabel}",
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                        if (verifiedPlan.hasCustomThemeUnlock) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                                                border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = "Custom theme owned",
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (verifiedPlan.expiryLabel != null || verifiedPlan.supportsManualRenewal) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            if (verifiedPlan.expiryLabel != null) {
                                                Text(
                                                    text = "Expires ${verifiedPlan.expiryLabel}",
                                                    fontFamily = BodyFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (verifiedPlan.tier == RestaurantPlanTier.FREE) textSecondary else accentGold,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("plan_dialog_expiry_text")
                                                )
                                            } else {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                            if (verifiedPlan.supportsManualRenewal) {
                                                OutlinedButton(
                                                    onClick = {
                                                        viewModel.startPlanCheckout(verifiedPlan.tier.id, renew = true)
                                                    },
                                                    enabled = !isCheckoutBusy,
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, goldBorder),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .heightIn(min = 40.dp)
                                                        .testTag("plan_dialog_renew_btn")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Refresh,
                                                        contentDescription = null,
                                                        tint = accentGold,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = "Renew",
                                                        fontFamily = BodyFontFamily,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = accentGold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        planState is RestaurantPlanState.Error &&
                            (planState as RestaurantPlanState.Error).scopeKey == currentScopeKey -> {
                            val err = planState as RestaurantPlanState.Error
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (darkTheme) StatusRoseBg else Color(0xFFFEF2F2),
                                border = BorderStroke(1.dp, StatusRose.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("plan_dialog_error_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.restaurant_plan_billing_unavailable),
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                        Text(
                                            text = err.message,
                                            fontFamily = BodyFontFamily,
                                            fontSize = 11.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    TextButton(
                                        onClick = { viewModel.retryRestaurantPlanLoad() },
                                        modifier = Modifier
                                            .heightIn(min = 44.dp)
                                            .testTag("plan_dialog_retry_btn")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.restaurant_plan_retry),
                                            fontWeight = FontWeight.Bold,
                                            color = accentPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Cashfree Checkout & Verify Payment Panel (Shown right above showcase when active)
                    CashfreeCheckoutSection(
                        checkoutState = checkoutState,
                        darkTheme = darkTheme,
                        cardBorder = cardBorder,
                        textPrimary = textPrimary,
                        textSecondary = textSecondary,
                        accentPrimary = accentPrimary,
                        accentOnPrimary = accentOnPrimary,
                        onOpenCashfreeBrowser = { url ->
                            runCatching {
                                CustomTabsIntent.Builder()
                                    .setShowTitle(true)
                                    .build()
                                    .launchUrl(context, Uri.parse(url))
                            }.onFailure {
                                viewModel.showMessage("Could not open Cashfree checkout link.")
                            }
                        },
                        onVerifyPayment = { orderId, planId ->
                            viewModel.verifyPlanPayment(orderId = orderId, planId = planId)
                        }
                    )

                    // Quick Tier Switcher Strip (tap any tier pill OR swipe horizontally)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        displayedOptions.forEachIndexed { index, option ->
                            val isSelected = pagerState.currentPage == index
                            val isGoldTier = option.id == PlanIds.CUSTOM_THEME || option.id == PlanIds.ULTRA_PREMIUM
                            val pillBg = when {
                                isSelected && isGoldTier -> {
                                    if (darkTheme) AcropinChampagneGoldLight else Color(0xFF9A6814)
                                }
                                isSelected -> accentPrimary
                                darkTheme -> Color(0xFF1A2233)
                                else -> Color(0xFFF3F1EC)
                            }
                            val pillInk = when {
                                isSelected && isGoldTier -> if (darkTheme) Color(0xFF1F1605) else Color.White
                                isSelected -> accentOnPrimary
                                else -> textPrimary
                            }
                            val pillBorder = when {
                                isSelected -> Color.Transparent
                                else -> cardBorder
                            }
                            val shortTabLabel = when (option.id) {
                                PlanIds.FREE -> "Free"
                                PlanIds.PREMIUM -> "Premium"
                                PlanIds.CUSTOM_THEME -> "Custom Theme"
                                PlanIds.ULTRA_PREMIUM -> "Ultra"
                                else -> option.title
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = pillBg,
                                border = BorderStroke(1.dp, pillBorder),
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    }
                                    .testTag("plan_pager_tab_${option.id}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = shortTabLabel,
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = pillInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // 4-Card Swipeable Single-Card Showcase (One card visible at a time)
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 3,
                        pageSpacing = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_cards_pager")
                    ) { page ->
                        val option = displayedOptions[page]
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val cardScale = lerp(0.96f, 1f, 1f - pageOffset)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                        ) {
                            PremiumShowcasePlanCard(
                                option = option,
                                canPurchase = !isCheckoutBusy,
                                isCreatingThisPlan = (checkoutState as? PlanCheckoutState.CreatingCheckout)?.planId == option.id,
                                darkTheme = darkTheme,
                                elevatedCardBg = elevatedCardBg,
                                cardBorder = cardBorder,
                                textPrimary = textPrimary,
                                textSecondary = textSecondary,
                                accentPrimary = accentPrimary,
                                accentOnPrimary = accentOnPrimary,
                                accentGold = accentGold,
                                goldBorder = goldBorder,
                                onSelectPurchase = {
                                    viewModel.startPlanCheckout(planId = option.id, renew = option.active)
                                },
                                onOpenMenuTheme = onOpenMenuTheme
                            )
                        }
                    }

                    // Pager Dots & Swipe Hint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("plan_cards_pager_dots")
                        ) {
                            displayedOptions.forEachIndexed { index, option ->
                                val isCurrent = pagerState.currentPage == index
                                val dotWidth by animateDpAsState(
                                    targetValue = if (isCurrent) 22.dp else 7.dp,
                                    animationSpec = spring(),
                                    label = "plan_dot_width"
                                )
                                val dotColor = when {
                                    isCurrent && (option.id == PlanIds.CUSTOM_THEME || option.id == PlanIds.ULTRA_PREMIUM) -> accentGold
                                    isCurrent -> accentPrimary
                                    else -> textSecondary.copy(alpha = 0.35f)
                                }
                                Box(
                                    modifier = Modifier
                                        .height(7.dp)
                                        .width(dotWidth)
                                        .clip(CircleShape)
                                        .background(dotColor)
                                        .clickable {
                                            coroutineScope.launch {
                                                pagerState.animateScrollToPage(index)
                                            }
                                        }
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Swipe,
                                contentDescription = null,
                                tint = textSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Swipe · ${pagerState.currentPage + 1} / ${displayedOptions.size}",
                                fontFamily = BodyFontFamily,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary
                            )
                        }
                    }

                    // Prepaid billing clarity note
                    Text(
                        text = stringResource(R.string.restaurant_plan_prepaid_note),
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        color = textSecondary
                    )

                    // Ultra Premium Offer Strip & WhatsApp Opt-In Controls
                    if (verifiedPlan?.tier == RestaurantPlanTier.ULTRA_PREMIUM) {
                        HorizontalDivider(color = cardBorder)
                        UltraPremiumControlsCard(
                            plan = verifiedPlan,
                            saveState = ultraSaveState,
                            darkTheme = darkTheme,
                            cardBg = elevatedCardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            accentPrimary = accentPrimary,
                            accentOnPrimary = accentOnPrimary,
                            onSaveControls = { stripEnabled, stripText, whatsappEnabled ->
                                viewModel.saveUltraPremiumControls(
                                    offerStripEnabled = stripEnabled,
                                    offerStripText = stripText,
                                    whatsappOffersEnabled = whatsappEnabled
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

private data class PlanCardVisualSpec(
    val eyebrow: String,
    val headerIcon: ImageVector,
    val headerGradient: List<Color>,
    val cardGradient: List<Color>,
    val borderColor: Color,
    val eyebrowInk: Color,
    val priceDisplay: String,
    val priceUnit: String,
    val checkTint: Color
)

@Composable
private fun PremiumShowcasePlanCard(
    option: RestaurantPlanOption,
    canPurchase: Boolean,
    isCreatingThisPlan: Boolean,
    darkTheme: Boolean,
    elevatedCardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accentPrimary: Color,
    accentOnPrimary: Color,
    accentGold: Color,
    goldBorder: Color,
    onSelectPurchase: () -> Unit,
    onOpenMenuTheme: (() -> Unit)?
) {
    val visual = remember(option.id, option.active, option.owned, darkTheme) {
        when (option.id) {
            PlanIds.PREMIUM -> PlanCardVisualSpec(
                eyebrow = "SIGNATURE · AD-FREE",
                headerIcon = Icons.Outlined.StarOutline,
                headerGradient = if (darkTheme) {
                    listOf(Color(0xFF1A284E), Color(0xFF141D36))
                } else {
                    listOf(Color(0xFFEEF2FF), Color(0xFFE0E7FF))
                },
                cardGradient = if (darkTheme) {
                    listOf(Color(0xFF141B2D), Color(0xFF101522))
                } else {
                    listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FF))
                },
                borderColor = if (option.active) accentPrimary else if (darkTheme) AcropinIndigoDarkBorder else Color(0xFFC7D2FE),
                eyebrowInk = if (darkTheme) Color(0xFFA5B4FC) else Color(0xFF3730A3),
                priceDisplay = "₹${option.priceInr}",
                priceUnit = "/${option.billingPeriodLabel.ifBlank { "month" }}",
                checkTint = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
            )

            PlanIds.CUSTOM_THEME -> PlanCardVisualSpec(
                eyebrow = "BESPOKE · ONE-TIME ADD-ON",
                headerIcon = Icons.Outlined.Wallpaper,
                headerGradient = if (darkTheme) {
                    listOf(Color(0xFF342414), Color(0xFF23180E))
                } else {
                    listOf(Color(0xFFFEF3C7), Color(0xFFFDE68A).copy(alpha = 0.65f))
                },
                cardGradient = if (darkTheme) {
                    listOf(Color(0xFF1D1712), Color(0xFF16120F))
                } else {
                    listOf(Color(0xFFFFFFFF), Color(0xFFFFFBF2))
                },
                borderColor = if (option.owned) StatusEmerald.copy(alpha = 0.7f) else goldBorder,
                eyebrowInk = accentGold,
                priceDisplay = "₹${option.priceInr}",
                priceUnit = "one time",
                checkTint = accentGold
            )

            PlanIds.ULTRA_PREMIUM -> PlanCardVisualSpec(
                eyebrow = "FLAGSHIP · ALL-IN-ONE",
                headerIcon = Icons.Outlined.WorkspacePremium,
                headerGradient = if (darkTheme) {
                    listOf(Color(0xFF3A2B12), Color(0xFF261C0D))
                } else {
                    listOf(Color(0xFF231C14), Color(0xFF352819))
                },
                cardGradient = if (darkTheme) {
                    listOf(Color(0xFF1D1810), Color(0xFF14110C))
                } else {
                    listOf(Color(0xFFFFFEFA), Color(0xFFFAF3E3))
                },
                borderColor = if (option.active) accentGold else if (darkTheme) AcropinChampagneGold.copy(alpha = 0.7f) else Color(0xFFC99B3B),
                eyebrowInk = if (darkTheme) AcropinChampagneGoldLight else Color(0xFFFCE7B2),
                priceDisplay = "₹${option.priceInr}",
                priceUnit = "/${option.billingPeriodLabel.ifBlank { "month" }}",
                checkTint = accentGold
            )

            else -> PlanCardVisualSpec(
                eyebrow = "STARTER · ESSENTIAL",
                headerIcon = Icons.Outlined.Verified,
                headerGradient = if (darkTheme) {
                    listOf(Color(0xFF1A2233), Color(0xFF141B29))
                } else {
                    listOf(Color(0xFFF4F2ED), Color(0xFFECE8DF))
                },
                cardGradient = listOf(elevatedCardBg, elevatedCardBg),
                borderColor = if (option.active) accentPrimary else cardBorder,
                eyebrowInk = textSecondary,
                priceDisplay = "₹${option.priceInr}",
                priceUnit = "forever free",
                checkTint = textSecondary
            )
        }
    }

    val isUltraBannerDark = option.id == PlanIds.ULTRA_PREMIUM
    val headerTitleColor = if (isUltraBannerDark) Color.White else textPrimary
    val headerPriceColor = if (isUltraBannerDark) AcropinChampagneGoldLight else textPrimary
    val headerSubColor = if (isUltraBannerDark) Color(0xFFE5D7BC) else textSecondary

    val badgeText = when {
        option.active && option.id != PlanIds.CUSTOM_THEME -> "Current"
        option.id == PlanIds.CUSTOM_THEME && option.owned -> "Owned"
        !option.available -> "Unavailable"
        option.id == PlanIds.PREMIUM -> "Popular"
        option.id == PlanIds.ULTRA_PREMIUM -> "Best Value"
        else -> "Available"
    }
    val badgeBg = when {
        option.active || option.owned -> if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash
        !option.available -> if (darkTheme) AcropinHazyGreyFillDark else Color(0xFFF3F4F6)
        isUltraBannerDark -> Color(0xFF47361B)
        option.id == PlanIds.CUSTOM_THEME -> if (darkTheme) Color(0xFF3E2D14) else Color(0xFFFFFBEB)
        else -> if (darkTheme) AcropinIndigoDarkTint else Color.White.copy(alpha = 0.85f)
    }
    val badgeInk = when {
        option.active || option.owned -> if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
        !option.available -> textSecondary
        isUltraBannerDark -> AcropinChampagneGoldLight
        option.id == PlanIds.CUSTOM_THEME -> accentGold
        else -> accentPrimary
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(
            width = if (option.active || option.owned || option.id == PlanIds.ULTRA_PREMIUM) 1.6.dp else 1.dp,
            color = visual.borderColor
        ),
        shadowElevation = if (darkTheme) 0.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_option_card_${option.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(visual.cardGradient))
        ) {
            // Editorial Tier Hero Header Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(visual.headerGradient))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = visual.headerIcon,
                            contentDescription = null,
                            tint = visual.eyebrowInk,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = visual.eyebrow,
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.7.sp,
                            color = visual.eyebrowInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = badgeBg,
                        border = BorderStroke(0.8.dp, badgeInk.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = badgeText,
                            fontFamily = BodyFontFamily,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = option.title,
                    fontFamily = DisplayFontFamily,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = headerTitleColor
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = visual.priceDisplay,
                        fontFamily = DisplayFontFamily,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = headerPriceColor
                    )
                    Text(
                        text = visual.priceUnit,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = headerSubColor,
                        modifier = Modifier.padding(bottom = 3.dp)
                    )
                }
            }

            // Entitlements & Summary Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (option.summary.isNotBlank()) {
                    Text(
                        text = option.summary,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (option.entitlements.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        option.entitlements.forEach { entitlement ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Verified,
                                    contentDescription = null,
                                    tint = visual.checkTint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = entitlement,
                                    fontFamily = BodyFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Action Button / Status Footer
                when {
                    option.id == PlanIds.FREE -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (darkTheme) Color(0xFF1A2233) else Color(0xFFF3F1EC),
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (option.active) {
                                    "Active starter plan · Swipe right to explore upgrades"
                                } else {
                                    "Included baseline plan"
                                },
                                fontFamily = BodyFontFamily,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }

                    option.id == PlanIds.CUSTOM_THEME && option.owned -> {
                        if (onOpenMenuTheme != null) {
                            OutlinedButton(
                                onClick = onOpenMenuTheme,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, goldBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("plan_open_custom_theme_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Wallpaper,
                                    contentDescription = null,
                                    tint = accentGold,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Upload & Apply Backdrop",
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = accentGold
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                                border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Unlocked forever · Ready in Menu Theme Gallery",
                                        fontFamily = BodyFontFamily,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
                                    )
                                }
                            }
                        }
                    }

                    option.available -> {
                        val actionLabel = when {
                            option.active -> "Renew · ${option.formattedPriceTag}"
                            option.id == PlanIds.CUSTOM_THEME -> "Unlock · ${option.formattedPriceTag}"
                            else -> "Select ${option.title}"
                        }
                        val isGoldAction = option.id == PlanIds.ULTRA_PREMIUM || option.id == PlanIds.CUSTOM_THEME
                        val btnContainer = if (isGoldAction) {
                            if (darkTheme) AcropinChampagneGoldLight else Color(0xFF9A6814)
                        } else {
                            accentPrimary
                        }
                        val btnContent = if (isGoldAction) {
                            if (darkTheme) Color(0xFF1F1605) else Color.White
                        } else {
                            accentOnPrimary
                        }
                        Button(
                            onClick = onSelectPurchase,
                            enabled = canPurchase && !isCreatingThisPlan,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = btnContainer,
                                contentColor = btnContent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("plan_select_btn_${option.id}")
                        ) {
                            if (isCreatingThisPlan) {
                                CircularProgressIndicator(
                                    color = btnContent,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = actionLabel,
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CashfreeCheckoutSection(
    checkoutState: PlanCheckoutState,
    darkTheme: Boolean,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accentPrimary: Color,
    accentOnPrimary: Color,
    onOpenCashfreeBrowser: (String) -> Unit,
    onVerifyPayment: (orderId: String, planId: String) -> Unit
) {
    when (checkoutState) {
        PlanCheckoutState.Idle -> Unit

        is PlanCheckoutState.CreatingCheckout -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash,
                border = BorderStroke(1.dp, if (darkTheme) AcropinIndigoDarkBorder else cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_checkout_creating")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Preparing Cashfree checkout…",
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                }
            }
        }

        is PlanCheckoutState.ReadyForPayment -> {
            val session = checkoutState.session
            var orderIdInput by remember(session.orderId) { mutableStateOf(session.orderId) }
            val hasValidCheckoutUrl = session.checkoutUrl.startsWith("https://", ignoreCase = true)

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (darkTheme) StatusAmberBg else AcropinChampagneCream,
                border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_checkout_ready_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = null,
                            tint = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF92400E),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Cashfree checkout · ${session.planTitle} (₹${session.amountInr})",
                            fontFamily = DisplayFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }

                    Text(
                        text = "Order reference: ${session.orderId}",
                        fontFamily = BodyFontFamily,
                        fontSize = 12.sp,
                        color = textSecondary
                    )

                    OutlinedTextField(
                        value = orderIdInput,
                        onValueChange = { orderIdInput = it },
                        label = { Text("Cashfree Order ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_checkout_order_id_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasValidCheckoutUrl) {
                            OutlinedButton(
                                onClick = { onOpenCashfreeBrowser(session.checkoutUrl) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("plan_open_cashfree_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pay on Cashfree", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }

                        Button(
                            onClick = { onVerifyPayment(orderIdInput, session.planId) },
                            enabled = orderIdInput.trim().isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentPrimary,
                                contentColor = accentOnPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("plan_verify_payment_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.restaurant_plan_verify_payment),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }

        is PlanCheckoutState.VerifyingPayment -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash,
                border = BorderStroke(1.dp, cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_checkout_verifying")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Confirming Cashfree payment with backend…",
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                }
            }
        }

        is PlanCheckoutState.VerifiedSuccess -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                border = BorderStroke(1.dp, StatusEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_checkout_verified_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = StatusEmerald
                    )
                    Text(
                        text = checkoutState.message,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
                    )
                }
            }
        }

        is PlanCheckoutState.Error -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (darkTheme) StatusRoseBg else Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, StatusRose.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_checkout_error_banner")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = checkoutState.message,
                        fontFamily = BodyFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (darkTheme) Color(0xFFFCA5A5) else Color(0xFF991B1B)
                    )
                    checkoutState.session?.let { retrySession ->
                        Button(
                            onClick = { onVerifyPayment(retrySession.orderId, retrySession.planId) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("plan_verify_payment_btn")
                        ) {
                            Text(
                                text = stringResource(R.string.restaurant_plan_verify_payment),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UltraPremiumControlsCard(
    plan: RestaurantPlanInfo,
    saveState: UltraPlanControlsSaveState,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    accentPrimary: Color,
    accentOnPrimary: Color,
    onSaveControls: (offerStripEnabled: Boolean, offerStripText: String, whatsappOffersEnabled: Boolean) -> Unit
) {
    var offerStripEnabled by remember(plan.customOfferStripEnabled, plan.restaurantKey) {
        mutableStateOf(plan.customOfferStripEnabled)
    }
    var offerStripText by remember(plan.customOfferStripText, plan.restaurantKey) {
        mutableStateOf(plan.customOfferStripText)
    }
    var whatsappEnabled by remember(plan.whatsappOffersEnabled, plan.restaurantKey) {
        mutableStateOf(plan.whatsappOffersEnabled)
    }
    val isSaving = saveState is UltraPlanControlsSaveState.Saving

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ultra_premium_controls_card")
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
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = AcropinChampagneGold,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Ultra Premium Controls",
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom offer strip",
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                    Text(
                        text = "Show an announcement banner at the top of your QR menu",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        color = textSecondary
                    )
                }
                Switch(
                    checked = offerStripEnabled,
                    onCheckedChange = { offerStripEnabled = it },
                    modifier = Modifier.testTag("ultra_offer_strip_switch")
                )
            }

            if (offerStripEnabled) {
                OutlinedTextField(
                    value = offerStripText,
                    onValueChange = { offerStripText = it },
                    label = { Text("Offer strip message") },
                    placeholder = { Text("e.g. Free dessert on table orders above ₹799") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ultra_offer_strip_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WhatsApp offers (opt-in)",
                        fontFamily = BodyFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textPrimary
                    )
                    Text(
                        text = "Send dining offers on WhatsApp to customers who opt in",
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        color = textSecondary
                    )
                }
                Switch(
                    checked = whatsappEnabled,
                    onCheckedChange = { whatsappEnabled = it },
                    modifier = Modifier.testTag("ultra_whatsapp_switch")
                )
            }

            if (saveState is UltraPlanControlsSaveState.Error) {
                Text(
                    text = saveState.message,
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    color = StatusRose
                )
            } else if (saveState is UltraPlanControlsSaveState.Success) {
                Text(
                    text = saveState.message,
                    fontFamily = BodyFontFamily,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText
                )
            }

            Button(
                onClick = { onSaveControls(offerStripEnabled, offerStripText, whatsappEnabled) },
                enabled = !isSaving,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPrimary,
                    contentColor = accentOnPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("ultra_controls_save_btn")
            ) {
                Text(
                    text = if (isSaving) "Saving controls…" else "Save Ultra Controls",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
