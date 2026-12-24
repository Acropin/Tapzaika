package com.acropin.owner.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.StorefrontThemeCatalog
import com.acropin.owner.data.model.StorefrontThemeSpec
import com.acropin.owner.data.model.RestaurantPlanInfo
import com.acropin.owner.data.model.RestaurantPlanState
import com.acropin.owner.data.remote.ApiClient
import com.acropin.owner.data.remote.OwnerPlanApi
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.MenuThemeLoadState
import com.acropin.owner.ui.MenuThemeSaveState
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class ThemeGalleryFilter(val id: String, val label: String) {
    ALL("all", "All"),
    INCLUDED("included", "Included"),
    PREMIUM("premium", "Premium")
}

@SuppressLint("DiscouragedApi")
@Composable
fun MenuThemePreviewArtwork(
    theme: StorefrontThemeSpec,
    isActive: Boolean,
    onZoomClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = remember(theme) { StorefrontThemeCatalog.parseHexColor(theme.defaultAccentHex) }
    val drawableResId = remember(theme.previewDrawableName, context) {
        context.resources.getIdentifier(theme.previewDrawableName, "drawable", context.packageName)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(theme.backgroundColor, theme.secondarySurfaceColor)
                )
            )
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) AcropinHazyGreySlatePrimary else theme.borderColor.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        if (drawableResId != 0) {
            Image(
                painter = painterResource(id = drawableResId),
                contentDescription = "${theme.name} menu preview",
                contentScale = ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accent.copy(alpha = 0.25f), theme.backgroundColor)
                        )
                    )
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                    Text(
                        text = theme.name,
                        fontFamily = ManropeFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = theme.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (theme.sampleBrandName.isNotBlank()) {
                        Text(
                            text = theme.sampleBrandName,
                            fontFamily = InterFontFamily,
                            fontSize = 11.sp,
                            color = theme.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (theme.isPremium) {
            Surface(
                shape = RoundedCornerShape(50),
                color = AcropinChampagneCream.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, AcropinChampagneGold),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .testTag("premium_badge_${theme.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WorkspacePremium,
                        contentDescription = "Premium theme",
                        tint = AcropinChampagneText,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Pro",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6B4812)
                    )
                }
            }
        }

        if (isActive) {
            Surface(
                shape = CircleShape,
                color = AcropinIndigo,
                border = BorderStroke(1.5.dp, Color.White),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Current theme",
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        } else if (theme.isPremium) {
            Surface(
                shape = CircleShape,
                color = Color(0xCC181B24),
                border = BorderStroke(1.dp, AcropinChampagneGold.copy(alpha = 0.85f)),
                shadowElevation = 0.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(24.dp)
                    .testTag("premium_lock_icon_${theme.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Locked premium theme",
                        tint = AcropinChampagneGoldLight,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }

        if (onZoomClick != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onZoomClick)
                    .testTag("zoom_theme_preview_${theme.id}"),
                contentAlignment = Alignment.BottomEnd
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xCC171B26),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.ZoomIn,
                            contentDescription = "Preview ${theme.name} in full screen",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberIsDeviceOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    fun checkNow(): Boolean {
        val manager = cm ?: return true
        val active = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(active) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    var isOnline by remember { mutableStateOf(checkNow()) }

    DisposableEffect(cm) {
        if (cm == null) {
            onDispose { }
        } else {
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isOnline = true
                }

                override fun onLost(network: Network) {
                    isOnline = checkNow()
                }

                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    isOnline = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                }
            }
            val registered = runCatching {
                cm.registerDefaultNetworkCallback(callback)
                true
            }.getOrDefault(false)

            onDispose {
                if (registered) {
                    runCatching { cm.unregisterNetworkCallback(callback) }
                }
            }
        }
    }
    return isOnline
}

@SuppressLint("DiscouragedApi")
@Composable
fun MenuThemeScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    planServiceFactory: (String) -> OwnerPlanApi? = { url -> runCatching { ApiClient.createPlanService(url) }.getOrNull() }
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val loadState by viewModel.menuThemeLoadState.collectAsStateWithLifecycle()
    val saveState by viewModel.menuThemeSaveState.collectAsStateWithLifecycle()
    val isDeviceOnline = rememberIsDeviceOnline()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val token = if (session.isLoggedIn && session.authToken.isNotBlank()) "Bearer ${session.authToken}" else ""
    val plansService = remember(settings.serverBaseUrl) { planServiceFactory(settings.serverBaseUrl) }

    val effectiveSlug = remember(settings.businessSlug) {
        settings.businessSlug.trim().ifEmpty { StorefrontThemeCatalog.seededVenues.first().slug }
    }
    var selectedFilter by remember { mutableStateOf(ThemeGalleryFilter.ALL) }
    var pendingConfirmTheme by remember { mutableStateOf<StorefrontThemeSpec?>(null) }
    var pendingUpgradeTheme by remember { mutableStateOf<StorefrontThemeSpec?>(null) }
    var fullScreenPreviewIndex by remember { mutableStateOf<Int?>(null) }
    var showTokenReentryDialog by remember { mutableStateOf(false) }

    val sharedPlanState by viewModel.restaurantPlanState.collectAsStateWithLifecycle()
    val currentPlanScope = viewModel.currentPlanScopeKey()
    var fetchedPlanInfo by remember(plansService, effectiveSlug, token) { mutableStateOf<RestaurantPlanInfo?>(null) }
    val activePlan = remember(sharedPlanState, currentPlanScope, fetchedPlanInfo) {
        (sharedPlanState as? RestaurantPlanState.Verified)
            ?.takeIf { it.scopeKey == currentPlanScope }
            ?.plan
            ?: fetchedPlanInfo
    }
    val hasCustomTheme = activePlan?.hasCustomThemeUnlock == true
    var showPlans by remember { mutableStateOf(false) }

    LaunchedEffect(plansService, effectiveSlug, token, isDeviceOnline) {
        if (plansService != null && token.isNotBlank() && isDeviceOnline) {
            try {
                val response = plansService.getPlan(token, effectiveSlug, effectiveSlug)
                val body = response.body()
                fetchedPlanInfo = if (response.isSuccessful && body != null) {
                    RestaurantPlanInfo.fromDto(effectiveSlug, body)
                } else {
                    null
                }
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                fetchedPlanInfo = null
            }
        }
    }

    val pickBackdropLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            viewModel.updateSettings(
                settings.copy(
                    customMenuBackgroundEnabled = true,
                    customMenuBackgroundImageUri = pickedUri.toString()
                ),
                "Custom backdrop saved locally. Upload endpoint is not configured on this server."
            )
        }
    }
    if (showPlans) {
        RestaurantPlansDialog(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onDismiss = { showPlans = false }
        )
    }

    LaunchedEffect(settings.businessSlug, isDeviceOnline) {
        if (settings.businessSlug.isNotBlank() && isDeviceOnline) {
            viewModel.loadCurrentMenuTheme(settings.businessSlug)
        }
    }

    LaunchedEffect(saveState) {
        val err = saveState as? MenuThemeSaveState.Error
        if (err?.requiresTokenReentry == true) {
            showTokenReentryDialog = true
        }
    }

    val isSaving = saveState is MenuThemeSaveState.Saving
    val isLoading = loadState is MenuThemeLoadState.Loading
    val activeThemeId = settings.themeId
    val activeTheme = remember(activeThemeId) { StorefrontThemeCatalog.findById(activeThemeId) }
    val pwaUrl = remember(settings.serverBaseUrl, effectiveSlug) {
        StorefrontThemeCatalog.buildCustomerMenuPwaUrl(settings.serverBaseUrl, effectiveSlug)
    }

    val screenBg = MaterialTheme.colorScheme.background
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val inputBg = if (darkTheme) AcropinDarkInput else AcropinWarmIvory
    val inputBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder

    val hazyBtnBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val hazyBtnBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val hazyBtnInk = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val primaryActionBg = if (darkTheme) AcropinHazyGreyTopDark else AcropinHazyGreySlatePrimary
    val primaryActionInk = Color.White
    val activeAccent = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo

    val allThemes = StorefrontThemeCatalog.themes
    val standardCount = remember { allThemes.count { !it.isPremium } }
    val premiumCount = remember { allThemes.count { it.isPremium } }
    val filteredThemes = remember(selectedFilter) {
        when (selectedFilter) {
            ThemeGalleryFilter.ALL -> allThemes
            ThemeGalleryFilter.INCLUDED -> allThemes.filter { !it.isPremium }
            ThemeGalleryFilter.PREMIUM -> allThemes.filter { it.isPremium }
        }
    }
    val themeRows = remember(filteredThemes) { filteredThemes.chunked(2) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("menu_theme_screen")
    ) {
        val galleryListState = rememberLazyListState()
        LazyColumn(
            state = galleryListState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("menu_theme_gallery_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 10.dp,
                bottom = LocalAcropinBottomClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_theme_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = textPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Theme Gallery",
                            fontFamily = ManropeFontFamily,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "Pick a live storefront look for your QR menu",
                            fontFamily = InterFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary
                        )
                    }
                    IconButton(
                        onClick = { viewModel.loadCurrentMenuTheme(effectiveSlug) },
                        enabled = !isLoading && !isSaving && isDeviceOnline,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("menu_theme_refresh_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sync,
                            contentDescription = "Reload current theme",
                            tint = if (isDeviceOnline) textPrimary else textSecondary.copy(alpha = 0.5f)
                        )
                    }
                }
            }

            // Offline Notice Banner
            if (!isDeviceOnline) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (darkTheme) Color(0xFF3A230C) else Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFD97706)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_theme_offline_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = Color(0xFFD97706)
                            )
                            Text(
                                text = "You are offline. Preview all 8 themes freely; saving updates requires an internet connection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (darkTheme) Color(0xFFFDE68A) else Color(0xFF78350F),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Active Theme Hero Showcase + Restaurant Link Controls
            item {
                val heroDrawableRes = remember(activeTheme.previewDrawableName, context) {
                    context.resources.getIdentifier(activeTheme.previewDrawableName, "drawable", context.packageName)
                }
                val activeIndex = remember(activeTheme.id) {
                    allThemes.indexOfFirst { it.id == activeTheme.id }.coerceAtLeast(0)
                }

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.2.dp, cardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (darkTheme) 0.dp else 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("active_theme_hero_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 84.dp, height = 122.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.5.dp, activeAccent.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                                    .clickable { fullScreenPreviewIndex = activeIndex }
                            ) {
                                if (heroDrawableRes != 0) {
                                    Image(
                                        painter = painterResource(id = heroDrawableRes),
                                        contentDescription = "${activeTheme.name} active menu preview",
                                        contentScale = ContentScale.Crop,
                                        alignment = Alignment.TopCenter,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(activeTheme.backgroundColor)
                                    )
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xCC171B26),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                        .size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.ZoomIn,
                                            contentDescription = "Inspect active theme",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash,
                                    border = BorderStroke(
                                        1.dp,
                                        if (darkTheme) AcropinIndigoDarkBorder else AcropinIndigoBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = activeAccent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "CURRENTLY LIVE",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.4.sp,
                                            color = activeAccent
                                        )
                                    }
                                }

                                Text(
                                    text = activeTheme.name,
                                    fontFamily = ManropeFontFamily,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = buildString {
                                        if (activeTheme.sampleBrandName.isNotBlank()) {
                                            append(activeTheme.sampleBrandName)
                                            append(" · ")
                                        }
                                        append(activeTheme.styleTag.ifBlank { activeTheme.defaultVenueType })
                                    },
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = primaryActionBg,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { fullScreenPreviewIndex = activeIndex }
                                            .testTag("hero_live_preview_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Smartphone,
                                                contentDescription = null,
                                                tint = primaryActionInk,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Live Preview",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryActionInk
                                            )
                                        }
                                    }

                                    if (pwaUrl != null) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = hazyBtnBg,
                                            border = BorderStroke(1.dp, hazyBtnBorder),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    runCatching {
                                                        CustomTabsIntent.Builder()
                                                            .setShowTitle(true)
                                                            .build()
                                                            .launchUrl(context, Uri.parse(pwaUrl))
                                                    }
                                                }
                                                .testTag("hero_open_live_menu_btn")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.OpenInBrowser,
                                                    contentDescription = "Open live customer menu",
                                                    tint = hazyBtnInk,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Open Web",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = hazyBtnInk
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showPlans = true }, modifier = Modifier.testTag("restaurant_plans_btn")) {
                                Text("Restaurant plans")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Storefront,
                                    contentDescription = null,
                                    tint = textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Restaurant: ${settings.name}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    enabled = isDeviceOnline,
                                    onClick = {
                                        if (hasCustomTheme) {
                                            pickBackdropLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        } else showPlans = true
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, hazyBtnBorder),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("pick_custom_backdrop_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PhotoCamera,
                                        contentDescription = null,
                                        tint = hazyBtnInk,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (settings.customMenuBackgroundImageUri.isNotBlank()) "Change Backdrop" else "Backdrop Photo",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = hazyBtnInk
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StorefrontThemeCatalog.seededVenues.forEach { venue ->
                                    val selected = settings.businessSlug.equals(venue.slug, ignoreCase = true)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { viewModel.selectSeededVenue(venue) },
                                        label = {
                                            Text(
                                                text = venue.displayName,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash,
                                            selectedLabelColor = activeAccent
                                        ),
                                        modifier = Modifier.testTag("theme_venue_chip_${venue.slug}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Loading / Saving Progress & Status Banners
            if (isLoading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Syncing active theme from server...",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth(),
                                color = activeAccent
                            )
                        }
                    }
                }
            } else if (loadState is MenuThemeLoadState.Error) {
                val err = loadState as MenuThemeLoadState.Error
                item {
                    ThemeStatusErrorCard(
                        message = err.message,
                        darkTheme = darkTheme,
                        onRetry = if (isDeviceOnline) {
                            { viewModel.loadCurrentMenuTheme(effectiveSlug) }
                        } else null,
                        retryLabel = "Retry Load"
                    )
                }
            }

            when (val currentSave = saveState) {
                is MenuThemeSaveState.Saving -> {
                    val targetName = StorefrontThemeCatalog.findById(currentSave.targetThemeId).name
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, activeAccent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("menu_theme_saving_progress")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Updating theme to $targetName...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = activeAccent
                                )
                                Text(
                                    text = "Pushing update to your live customer QR menu",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                }
                is MenuThemeSaveState.Success -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (darkTheme) StatusEmeraldBg else StatusEmeraldLightWash,
                            border = BorderStroke(1.dp, StatusEmerald),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("menu_theme_success_banner")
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
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = StatusEmerald
                                    )
                                    Text(
                                        text = currentSave.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pwaUrl != null) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                CustomTabsIntent.Builder()
                                                    .setShowTitle(true)
                                                    .build()
                                                    .launchUrl(context, Uri.parse(pwaUrl))
                                            }
                                        },
                                        border = BorderStroke(1.dp, StatusEmerald),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("open_customer_pwa_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.OpenInBrowser,
                                            contentDescription = null,
                                            tint = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Preview Live Customer Menu",
                                            color = if (darkTheme) Color(0xFFA7F3D0) else StatusEmeraldLightText,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                is MenuThemeSaveState.Error -> {
                    item {
                        ThemeStatusErrorCard(
                            message = currentSave.message,
                            darkTheme = darkTheme,
                            onRetry = when {
                                currentSave.requiresTokenReentry -> {
                                    { showTokenReentryDialog = true }
                                }
                                isDeviceOnline && currentSave.failedThemeId != null -> {
                                    { viewModel.applyMenuTheme(effectiveSlug, currentSave.failedThemeId) }
                                }
                                else -> null
                            },
                            retryLabel = if (currentSave.requiresTokenReentry) "Re-enter Token" else "Retry Save"
                        )
                    }
                }
                MenuThemeSaveState.Idle -> Unit
            }

            // Gallery Section Header + Filter Pills
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "All Storefront Themes (${allThemes.size})",
                            fontFamily = ManropeFontFamily,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = "Tap Live Preview on any theme",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = textSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemeGalleryFilter.entries.forEach { filter ->
                            val count = when (filter) {
                                ThemeGalleryFilter.ALL -> allThemes.size
                                ThemeGalleryFilter.INCLUDED -> standardCount
                                ThemeGalleryFilter.PREMIUM -> premiumCount
                            }
                            val isSelected = selectedFilter == filter
                            val chipBg by animateColorAsState(
                                targetValue = when {
                                    isSelected && darkTheme -> AcropinHazyGreyTopDark
                                    isSelected -> AcropinHazyGreySlatePrimary
                                    darkTheme -> AcropinDarkCard
                                    else -> Color.White
                                },
                                animationSpec = tween(180),
                                label = "filter_chip_bg"
                            )
                            val chipBorder = when {
                                isSelected && darkTheme -> AcropinHazyGreyBorderDark
                                isSelected -> AcropinHazyGreySlatePrimary
                                else -> cardBorder
                            }
                            val chipText = when {
                                isSelected -> Color.White
                                else -> textSecondary
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = chipBg,
                                border = BorderStroke(1.dp, chipBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable { selectedFilter = filter }
                                    .testTag("theme_filter_${filter.id}")
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${filter.label} ($count)",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = chipText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2-Column Gallery Grid: Real Storefront Screenshots
            items(
                count = themeRows.size,
                key = { rowIndex -> themeRows[rowIndex].joinToString("-") { it.id } },
                contentType = { "theme_gallery_row" }
            ) { rowIndex ->
                val pair = themeRows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { theme ->
                        val isCurrent = theme.id.equals(activeThemeId, ignoreCase = true)
                        MenuThemeGalleryCard(
                            theme = if (hasCustomTheme) theme.copy(isPremium = false) else theme,
                            isCurrent = isCurrent,
                            enabled = !isSaving,
                            darkTheme = darkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            activeAccent = activeAccent,
                            hazyBtnBg = hazyBtnBg,
                            hazyBtnBorder = hazyBtnBorder,
                            hazyBtnInk = hazyBtnInk,
                            onZoomClick = {
                                val index = allThemes.indexOfFirst { it.id == theme.id }
                                if (index >= 0) {
                                    fullScreenPreviewIndex = index
                                }
                            },
                            onClick = {
                                if (!isSaving) {
                                    if (theme.isPremium && !isCurrent && !hasCustomTheme) {
                                        pendingUpgradeTheme = theme
                                    } else {
                                        pendingConfirmTheme = theme
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    // Confirmation Dialog before PUT
    pendingConfirmTheme?.let { chosen ->
        val canSubmit = isDeviceOnline && !isSaving
        AlertDialog(
            onDismissRequest = { if (!isSaving) pendingConfirmTheme = null },
            title = {
                Text(
                    text = "Apply ${chosen.name} theme?",
                    fontFamily = ManropeFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = textPrimary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Your live customer QR menu for ${settings.name} will switch to the ${chosen.name} layout right away.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = textSecondary
                    )
                    if (!isDeviceOnline) {
                        Text(
                            text = "You are offline. Reconnect before saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingConfirmTheme = null
                        viewModel.applyMenuTheme(effectiveSlug, chosen.id)
                    },
                    enabled = canSubmit,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryActionBg,
                        contentColor = primaryActionInk
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_change_theme_btn")
                ) {
                    Text("Apply Theme", color = primaryActionInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmTheme = null }) {
                    Text("Cancel", color = textSecondary)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // Premium Specialized Layout Upgrade Dialog
    pendingUpgradeTheme?.let { lockedTheme ->
        AlertDialog(
            onDismissRequest = { pendingUpgradeTheme = null },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (darkTheme) Color(0xFF382A0D) else AcropinChampagneCream),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${lockedTheme.name} Theme",
                            fontFamily = ManropeFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = textPrimary
                        )
                        Text(
                            text = "Premium Storefront Add-On",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = lockedTheme.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (darkTheme) Color(0xFF282013) else AcropinChampagneCream,
                        border = BorderStroke(
                            1.dp,
                            if (darkTheme) Color(0xFF473720) else AcropinChampagneBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Specialized layout upgrade",
                                    fontFamily = InterFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF6B4812)
                                )
                                Text(
                                    text = "Activate the custom theme in Restaurant plans.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "₹${lockedTheme.premiumPriceInr}",
                                fontFamily = ManropeFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF6B4812)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingUpgradeTheme = null
                        showPlans = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primaryActionBg,
                        contentColor = primaryActionInk
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("unlock_premium_theme_portal_btn")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInBrowser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "View Restaurant Plans",
                        fontWeight = FontWeight.Bold,
                        color = primaryActionInk
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUpgradeTheme = null }) {
                    Text("Close", color = textSecondary)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // An expired/revoked Owner session must be renewed through Google, never pasted into the app.
    if (showTokenReentryDialog) {
        AlertDialog(
            onDismissRequest = { showTokenReentryDialog = false },
            title = {
                Text("Reconnect Owner access", fontWeight = FontWeight.Bold, color = textPrimary)
            },
            text = {
                Text(
                    "The server rejected this Owner session. Access tokens are issued and renewed by verified Google sign-in; manual token entry is disabled. Reconnect the Google account that owns this restaurant.",
                    style = MaterialTheme.typography.bodySmall,
                    color = textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTokenReentryDialog = false
                        viewModel.switchTab(com.acropin.owner.ui.OwnerTab.SETTINGS)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = primaryActionBg),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("reconnect_owner_google_btn")
                ) {
                    Text("Open Settings", color = primaryActionInk, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTokenReentryDialog = false }) {
                    Text("Not now", color = textSecondary)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // Live Preview Modal Overlay (Realistic Smartphone Frame)
    fullScreenPreviewIndex?.let { activeIdx ->
        val safeIndex = activeIdx.coerceIn(0, allThemes.lastIndex)
        FullScreenThemePreviewViewer(
            theme = allThemes[safeIndex],
            onDismiss = { fullScreenPreviewIndex = null }
        )
    }
}

@Composable
private fun MenuThemeGalleryCard(
    theme: StorefrontThemeSpec,
    isCurrent: Boolean,
    enabled: Boolean,
    darkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    activeAccent: Color,
    hazyBtnBg: Color,
    hazyBtnBorder: Color,
    hazyBtnInk: Color,
    onZoomClick: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentSwatch = remember(theme.defaultAccentHex) {
        StorefrontThemeCatalog.parseHexColor(theme.defaultAccentHex)
    }
    val activeBorder = when {
        isCurrent -> activeAccent
        theme.isPremium -> AcropinChampagneGold.copy(alpha = if (darkTheme) 0.45f else 0.55f)
        else -> cardBorder
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isCurrent) 2.dp else 1.dp,
            color = activeBorder
        ),
        shadowElevation = 0.dp,
        modifier = modifier
            .graphicsLayer { }
            .clip(RoundedCornerShape(20.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("menu_theme_option_${theme.id}")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MenuThemePreviewArtwork(
                theme = theme,
                isActive = isCurrent,
                onZoomClick = onZoomClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accentSwatch)
                            .border(0.75.dp, cardBorder, CircleShape)
                    )
                    Text(
                        text = theme.name,
                        fontFamily = ManropeFontFamily,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCurrent) activeAccent else textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = buildString {
                        if (theme.sampleBrandName.isNotBlank()) {
                            append(theme.sampleBrandName)
                        }
                        if (theme.styleTag.isNotBlank()) {
                            if (isNotEmpty()) append(" · ")
                            append(theme.styleTag)
                        }
                    }.ifBlank { theme.defaultVenueType },
                    fontFamily = InterFontFamily,
                    fontSize = 11.5.sp,
                    color = textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = hazyBtnBg,
                    border = BorderStroke(1.dp, hazyBtnBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .clickable(enabled = enabled, onClick = onZoomClick)
                        .testTag("live_preview_theme_btn_${theme.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Smartphone,
                            contentDescription = "Live Preview ${theme.name}",
                            tint = hazyBtnInk,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Live Preview",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = hazyBtnInk
                        )
                    }
                }

                when {
                    isCurrent -> {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash,
                            border = BorderStroke(
                                1.dp,
                                if (darkTheme) AcropinIndigoDarkBorder else AcropinIndigoBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Current",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = activeAccent
                                )
                            }
                        }
                    }
                    theme.isPremium -> {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (darkTheme) Color(0xFF282013) else AcropinChampagneCream,
                            border = BorderStroke(
                                1.dp,
                                if (darkTheme) Color(0xFF473720) else AcropinChampagneBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LockOpen,
                                    contentDescription = null,
                                    tint = if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneText,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Unlock · ₹${theme.premiumPriceInr}",
                                    fontFamily = ManropeFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF6B4812)
                                )
                            }
                        }
                    }
                    else -> {
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (darkTheme) AcropinHazyGreyTopDark else AcropinHazyGreySlatePrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Use Theme",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeStatusErrorCard(
    message: String,
    darkTheme: Boolean,
    onRetry: (() -> Unit)?,
    retryLabel: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (darkTheme) Color(0xFF3B1518) else Color(0xFFFEF2F2),
        border = BorderStroke(1.dp, Color(0xFFDC2626)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("menu_theme_error_banner")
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
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = Color(0xFFDC2626)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (darkTheme) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                    modifier = Modifier.weight(1f)
                )
            }
            if (onRetry != null) {
                OutlinedButton(
                    onClick = onRetry,
                    border = BorderStroke(1.dp, Color(0xFFDC2626)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("menu_theme_retry_btn")
                ) {
                    Text(
                        text = retryLabel,
                        color = if (darkTheme) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@SuppressLint("DiscouragedApi")
@Composable
private fun FullScreenThemePreviewViewer(
    theme: StorefrontThemeSpec,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val themeAccent = remember(theme.defaultAccentHex) {
        StorefrontThemeCatalog.parseHexColor(theme.defaultAccentHex)
    }
    val screenDrawableId = remember(theme.previewDrawableName, context) {
        context.resources.getIdentifier(
            theme.previewDrawableName,
            "drawable",
            context.packageName
        )
    }

    var zoomScale by remember(theme.id) { mutableFloatStateOf(1f) }
    var panOffset by remember(theme.id) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(enabled = true, onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF0A0D16),
                            Color(0xFF101524),
                            Color(0xFF080A10)
                        )
                    )
                )
                .windowInsetsPadding(WindowInsets.systemBars)
                .testTag("fullscreen_theme_preview_dialog")
        ) {
            // Subtle studio ambient spotlight tinted by the selected theme's accent color
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                themeAccent.copy(alpha = 0.22f),
                                themeAccent.copy(alpha = 0.06f),
                                Color.Transparent
                            ),
                            radius = 950f
                        )
                    )
            )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Clean Minimal Header: Theme Title & Close Button (no Live Device Preview or Active chips)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${theme.name}${if (theme.sampleBrandName.isNotBlank()) " · ${theme.sampleBrandName}" else ""}",
                            fontFamily = ManropeFontFamily,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = theme.subtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = Color(0xFFA7B0BF),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (zoomScale > 1.05f) {
                        OutlinedButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("fullscreen_reset_zoom_btn")
                        ) {
                            Text(
                                text = "${(zoomScale * 100).toInt()}%",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = Color(0xFF1A2030),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("close_fullscreen_preview_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close live preview",
                                tint = Color.White
                            )
                        }
                    }
                }

                // Large Realistic Smartphone Device Frame in Full View
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val maxDeviceHeight = maxHeight
                    val maxDeviceWidth = (maxWidth - 12.dp).coerceAtMost(380.dp)
                    val targetWidth = (maxDeviceHeight * (9f / 19.3f)).coerceAtMost(maxDeviceWidth)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.testTag("realistic_device_frame_preview")
                    ) {
                        // Left Side Hardware Buttons (Silent switch + Volume rocker)
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(bottom = 170.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
                                    .background(Color(0xFF565E73))
                            )
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
                                    .background(Color(0xFF666F85))
                            )
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(topStart = 2.dp, bottomStart = 2.dp))
                                    .background(Color(0xFF666F85))
                            )
                        }

                        // Metallic Titanium Outer Chassis + Deep Obsidian Inner Bezel
                        Surface(
                            shape = RoundedCornerShape(44.dp),
                            color = Color(0xFF0A0C12),
                            border = BorderStroke(
                                width = 2.5.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF8C95AB),
                                        Color(0xFF3E4557),
                                        Color(0xFF232836),
                                        Color(0xFF677087)
                                    )
                                )
                            ),
                            shadowElevation = 24.dp,
                            modifier = Modifier
                                .width(targetWidth)
                                .fillMaxHeight()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(38.dp))
                                    .background(if (theme.isDarkTheme) Color(0xFF141210) else Color(0xFFFDFCFB))
                                    .border(
                                        width = 0.75.dp,
                                        color = Color.White.copy(alpha = 0.1f),
                                        shape = RoundedCornerShape(38.dp)
                                    )
                            ) {
                                val statusStripBg = if (theme.isDarkTheme) {
                                    Color(0xFF14110E)
                                } else {
                                    Color(0xFFFFFFFF)
                                }
                                val statusInk = if (theme.isDarkTheme) Color.White else Color(0xFF18181B)

                                Column(modifier = Modifier.fillMaxSize()) {
                                    // Realistic Phone Status Bar + Dynamic Island Cutout
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(28.dp)
                                            .background(statusStripBg)
                                            .padding(horizontal = 18.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "9:41",
                                                fontFamily = ManropeFontFamily,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = statusInk
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.SignalCellularAlt,
                                                    contentDescription = null,
                                                    tint = statusInk,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.Wifi,
                                                    contentDescription = null,
                                                    tint = statusInk,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Icon(
                                                    imageVector = Icons.Outlined.BatteryFull,
                                                    contentDescription = null,
                                                    tint = statusInk,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                        // Dynamic Island / Front Camera Housing
                                        Box(
                                            modifier = Modifier
                                                .width(70.dp)
                                                .height(18.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFF06070A))
                                                .border(0.5.dp, Color.White.copy(alpha = 0.08f), CircleShape),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .padding(end = 5.dp)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF162742))
                                            )
                                        }
                                    }

                                    // Interactive Pinch / Double-Tap Storefront Viewport
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .pointerInput(theme.id) {
                                                detectTapGestures(
                                                    onDoubleTap = {
                                                        if (zoomScale > 1.1f) {
                                                            zoomScale = 1f
                                                            panOffset = Offset.Zero
                                                        } else {
                                                            zoomScale = 2.15f
                                                        }
                                                    }
                                                )
                                            }
                                            .pointerInput(theme.id) {
                                                detectTransformGestures { _, pan, zoom, _ ->
                                                    val nextScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                                                    zoomScale = nextScale
                                                    panOffset = if (nextScale > 1.01f) {
                                                        val maxOffsetX = (size.width * (nextScale - 1f)) / 2f
                                                        val maxOffsetY = (size.height * (nextScale - 1f)) / 2f
                                                        Offset(
                                                            x = (panOffset.x + pan.x).coerceIn(-maxOffsetX, maxOffsetX),
                                                            y = (panOffset.y + pan.y).coerceIn(-maxOffsetY, maxOffsetY)
                                                        )
                                                    } else {
                                                        Offset.Zero
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (screenDrawableId != 0) {
                                            Image(
                                                painter = painterResource(id = screenDrawableId),
                                                contentDescription = "${theme.name} live device preview",
                                                contentScale = ContentScale.Crop,
                                                alignment = Alignment.TopCenter,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer {
                                                        scaleX = zoomScale
                                                        scaleY = zoomScale
                                                        translationX = panOffset.x
                                                        translationY = panOffset.y
                                                    }
                                            )
                                        } else {
                                            Text(
                                                text = "${theme.name} · ${theme.sampleBrandName}",
                                                fontFamily = ManropeFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = theme.textPrimary
                                            )
                                        }
                                    }

                                    // Bottom Home Gesture Indicator Bar
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(16.dp)
                                            .background(statusStripBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(86.dp)
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(statusInk.copy(alpha = 0.28f))
                                        )
                                    }
                                }
                            }
                        }

                        // Right Side Power Button
                        Box(
                            modifier = Modifier
                                .padding(bottom = 130.dp)
                                .width(3.dp)
                                .height(50.dp)
                                .clip(RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp))
                                .background(Color(0xFF666F85))
                        )
                    }
                }
            }
        }
    }
}
