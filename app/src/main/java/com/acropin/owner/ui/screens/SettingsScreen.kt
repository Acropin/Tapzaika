package com.acropin.owner.ui.screens

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.BuildConfig
import com.acropin.owner.R
import com.acropin.owner.data.local.GoogleSignInHelper
import com.acropin.owner.data.local.rememberDeviceGoogleSignInLauncher
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.OwnerTab
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.components.StorefrontThemeSection
import com.acropin.owner.ui.theme.*
import kotlinx.coroutines.launch
import java.util.Locale

private fun applyAppLanguage(context: Context, languageTag: String) {
    val cleanTag = languageTag.trim().ifEmpty { "en" }
    runCatching {
        Locale.setDefault(Locale.forLanguageTag(cleanTag))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java)
            localeManager?.applicationLocales = LocaleList.forLanguageTags(cleanTag)
        }
    }
}

@Composable
fun SettingsScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onDarkThemeChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val offersSettings by viewModel.offersSettings.collectAsStateWithLifecycle()
    val openTablesInSettings by viewModel.openTablesInSettings.collectAsStateWithLifecycle()

    var showMenuThemeScreen by rememberSaveable { mutableStateOf(false) }
    var showTablesScreen by rememberSaveable { mutableStateOf(false) }
    var showOffersSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showLoyaltySettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showReviewLinkScreen by rememberSaveable { mutableStateOf(false) }
    var showEditProfileSheet by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }
    var isLanguageDropdownOpen by remember { mutableStateOf(false) }
    var isGoogleSigningIn by remember { mutableStateOf(false) }
    val tenantScopeKey = remember(
        settings.serverBaseUrl,
        settings.restaurantId,
        settings.businessSlug,
        session.authToken,
        session.ownerEmail
    ) {
        listOf(
            settings.serverBaseUrl.trim(),
            settings.restaurantId.trim(),
            settings.businessSlug.trim(),
            session.authToken.hashCode().toString(),
            session.ownerEmail.trim()
        ).joinToString("|")
    }
    var lastTenantScopeKey by remember { mutableStateOf(tenantScopeKey) }

    LaunchedEffect(tenantScopeKey) {
        if (tenantScopeKey != lastTenantScopeKey) {
            lastTenantScopeKey = tenantScopeKey
            showMenuThemeScreen = false
            showTablesScreen = false
            showOffersSettingsScreen = false
            showLoyaltySettingsScreen = false
            showReviewLinkScreen = false
            showEditProfileSheet = false
            showSignOutConfirmDialog = false
        }
    }

    LaunchedEffect(openTablesInSettings) {
        if (openTablesInSettings) {
            showMenuThemeScreen = false
            showOffersSettingsScreen = false
            showLoyaltySettingsScreen = false
            showReviewLinkScreen = false
            showTablesScreen = true
            viewModel.consumeOpenTablesInSettings()
        }
    }

    if (showMenuThemeScreen) {
        MenuThemeScreen(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onBack = { showMenuThemeScreen = false },
            modifier = modifier
        )
        return
    }

    if (showTablesScreen) {
        TablesScreen(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onBack = { showTablesScreen = false },
            modifier = modifier
        )
        return
    }

    if (showOffersSettingsScreen) {
        OffersSettingsScreen(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onBack = { showOffersSettingsScreen = false },
            modifier = modifier
        )
        return
    }

    if (showLoyaltySettingsScreen) {
        LoyaltySettingsScreen(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onBack = { showLoyaltySettingsScreen = false },
            modifier = modifier
        )
        return
    }

    if (showReviewLinkScreen) {
        BusinessProfileReviewLinkScreen(
            viewModel = viewModel,
            darkTheme = darkTheme,
            onBack = { showReviewLinkScreen = false },
            modifier = modifier
        )
        return
    }

    val screenBg = if (darkTheme) MaterialTheme.colorScheme.background else Color(0xFFF2EFE8)
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val cardBorder = if (darkTheme) AcropinDarkBorder else Color(0xFFC2B9AA)
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val iconBg = if (darkTheme) Color(0xFF282015) else AcropinChampagneCream
    val iconTint = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF7A4E10)
    val inputBg = if (darkTheme) AcropinDarkInput else AcropinWarmIvory
    val inputBorder = if (darkTheme) AcropinDarkBorder else Color(0xFFC8C0B4)
    val chevronTint = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    val pickRestaurantImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                val savedLocalUri = copyPickedImageToInternalStorage(context, pickedUri)
                if (savedLocalUri != null) {
                    viewModel.syncVenueBranding(
                        settings.copy(logoUrl = savedLocalUri),
                        confirmationMessage = "Restaurant image updated"
                    )
                } else {
                    viewModel.showMessage("Could not load selected image")
                }
            }
        }
    }

    val launchGoogleSignIn = rememberDeviceGoogleSignInLauncher(
        onSuccess = { outcome ->
            viewModel.authenticateWithGoogle(
                displayName = outcome.displayName,
                photoUrl = outcome.photoUrl,
                idToken = outcome.idToken,
            )
        },
        onCancelled = {
            viewModel.showMessage("Google Sign-In cancelled")
        },
        onError = { message ->
            viewModel.showMessage(message)
        },
        onLoadingChange = { loading ->
            isGoogleSigningIn = loading
        }
    )

    val listState = rememberLazyListState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("settings_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .widthIn(max = 720.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 10.dp,
                bottom = LocalAcropinBottomClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Title + Light/Dark Segmented Control
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = stringResource(R.string.settings_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = textSecondary
                        )
                    }

                    ThemeSegmentedControl(
                        darkTheme = darkTheme,
                        onDarkThemeChange = onDarkThemeChange
                    )
                }
            }

            // Card 1 (Very Top, Circular Cutout Claymorphic Card): Owner User Profile
            item {
                OwnerGoogleProfileClayCard(
                    session = session,
                    venueName = settings.name,
                    darkTheme = darkTheme,
                    isSigningIn = isGoogleSigningIn,
                    onContinueWithGoogle = { launchGoogleSignIn() },
                    onSignOutClick = { showSignOutConfirmDialog = true }
                )
            }

            // Card 2: Compact Restaurant & Menu Card (Camera photo + Name + Currency + Update Menu)
            item {
                VenueProfileSummaryCard(
                    settings = settings,
                    darkTheme = darkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    inputBg = inputBg,
                    inputBorder = inputBorder,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    iconBg = iconBg,
                    iconTint = iconTint,
                    onPickRestaurantImage = {
                        pickRestaurantImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onCurrencySelected = { opt ->
                        viewModel.updateSettings(
                            settings.copy(currencySymbol = opt.symbol),
                            confirmationMessage = "Currency updated to ${opt.symbol} ${opt.code}"
                        )
                    },
                    onEditProfileClick = { showEditProfileSheet = true },
                    onOpenMenuCatalogClick = { viewModel.switchTab(OwnerTab.MENU) }
                )
            }

            // Card 3: Compact App Language Row Card
            item {
                SettingsCardContainer(
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    darkTheme = darkTheme,
                    modifier = Modifier.testTag("language_settings_card")
                ) {
                    val selectedLang = SUPPORTED_LANGUAGES.find {
                        it.tag.equals(settings.appLanguageTag, ignoreCase = true)
                    } ?: SUPPORTED_LANGUAGES.first()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Translate,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_language_title),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(R.string.settings_language_subtitle),
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(inputBg)
                                .border(1.dp, inputBorder, RoundedCornerShape(10.dp))
                                .clickable { isLanguageDropdownOpen = true }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("language_selector"),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = selectedLang.nativeLabel,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary,
                                    maxLines = 1
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.settings_select_language_cd),
                                    tint = chevronTint,
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = isLanguageDropdownOpen,
                                onDismissRequest = { isLanguageDropdownOpen = false },
                                modifier = Modifier.background(cardBg)
                            ) {
                                SUPPORTED_LANGUAGES.forEach { opt ->
                                    val isCurrent = opt.tag.equals(selectedLang.tag, ignoreCase = true)
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = opt.shortCode,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = if (isCurrent) iconTint else textSecondary,
                                                    modifier = Modifier.width(28.dp)
                                                )
                                                Text(
                                                    text = "${opt.nativeLabel} · ${opt.label}",
                                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isCurrent) textPrimary else textSecondary,
                                                    fontSize = 14.sp
                                                )
                                            }
                                        },
                                        onClick = {
                                            isLanguageDropdownOpen = false
                                            applyAppLanguage(context, opt.tag)
                                            viewModel.updateLanguage(opt.tag, opt.label)
                                        },
                                        modifier = Modifier.testTag("language_option_${opt.tag}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Card 4: Menu Theme (Single Theme Gallery Entry)
            item {
                StorefrontThemeSection(
                    businessSlug = settings.businessSlug,
                    selectedThemeId = settings.themeId,
                    onOpenMenuThemeScreen = { showMenuThemeScreen = true },
                    darkTheme = darkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    inputBg = inputBg,
                    inputBorder = inputBorder,
                    textPrimary = textPrimary,
                    textSecondary = textSecondary,
                    iconBg = iconBg,
                    iconTint = iconTint
                )
            }

            // Card 5: Offers & Discounts settings entry
            item {
                val activePromoCount = remember(offersSettings.offers) {
                    offersSettings.offers.count { it.isActive }
                }
                val unpublishedCount = offersSettings.phoneOnlyOffers.size
                val offersSummaryText = when {
                    activePromoCount > 0 && unpublishedCount > 0 ->
                        "${stringResource(R.string.settings_offers_summary_active, activePromoCount)} · ${stringResource(R.string.settings_offers_summary_unpublished, unpublishedCount)}"
                    activePromoCount > 0 ->
                        stringResource(R.string.settings_offers_summary_active, activePromoCount)
                    unpublishedCount > 0 ->
                        stringResource(R.string.settings_offers_summary_unpublished, unpublishedCount)
                    else -> stringResource(R.string.settings_offers_subtitle_empty)
                }

                SettingsCardContainer(
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    darkTheme = darkTheme,
                    modifier = Modifier.testTag("offers_settings_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showOffersSettingsScreen = true }
                            .padding(vertical = 4.dp)
                            .testTag("open_offers_settings_btn"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalOffer,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_offers_title),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = offersSummaryText,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.settings_offers_open_cd),
                            tint = chevronTint
                        )
                    }
                }
            }

            // Card 6: Loyalty settings entry (moved from Dashboard Offers)
            item {
                SettingsCardContainer(
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    darkTheme = darkTheme,
                    modifier = Modifier.testTag("settings_loyalty_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showLoyaltySettingsScreen = true }
                            .padding(vertical = 4.dp)
                            .testTag("open_loyalty_settings_btn"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CardGiftcard,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_loyalty_title),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_loyalty_summary_value,
                                    offersSettings.welcomeLoyaltyPoints
                                ),
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.settings_loyalty_open_cd),
                            tint = chevronTint
                        )
                    }
                }
            }

            // Card 7: Business Profile — Google review link (moved from Dashboard Offers)
            item {
                val reviewSummary = if (offersSettings.googleReviewUrl.isNotBlank()) {
                    stringResource(R.string.settings_review_link_summary_set)
                } else {
                    stringResource(R.string.settings_review_link_summary_empty)
                }
                SettingsCardContainer(
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    darkTheme = darkTheme,
                    modifier = Modifier.testTag("settings_review_link_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showReviewLinkScreen = true }
                            .padding(vertical = 4.dp)
                            .testTag("open_review_link_settings_btn"),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(iconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = iconTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.settings_review_link_title),
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = reviewSummary,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = stringResource(R.string.settings_review_link_open_cd),
                            tint = chevronTint
                        )
                    }
                }
            }

            // Compact Version & Powered by Acropin.studio Footer
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.settings_build_version_footer,
                            BuildConfig.VERSION_NAME
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = textSecondary.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("settings_version_footer")
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://acropin.com"))
                                    )
                                }
                            }
                            .heightIn(min = 40.dp)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("settings_powered_by_acropin"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_powered_by),
                            style = MaterialTheme.typography.labelSmall,
                            color = textSecondary.copy(alpha = 0.78f)
                        )
                        Image(
                            painter = painterResource(id = R.drawable.acropin_studio_wordmark),
                            contentDescription = "Acropin.studio",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(15.dp)
                        )
                    }
                }
            }
        }
    }

    if (showEditProfileSheet) {
        EditVenueProfileSheet(
            settings = settings,
            darkTheme = darkTheme,
            onPickImageClick = {
                pickRestaurantImageLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onDismiss = { showEditProfileSheet = false },
            onSave = { updatedSettings ->
                viewModel.syncVenueBranding(
                    updatedSettings,
                    confirmationMessage = "Restaurant & menu settings updated"
                )
                showEditProfileSheet = false
            }
        )
    }

    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Logout,
                    contentDescription = null,
                    tint = Color(0xFFDC2626),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = {
                Text(
                    text = stringResource(R.string.settings_sign_out_dialog_title),
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = textPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.settings_sign_out_dialog_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        scope.launch {
                            GoogleSignInHelper.clearCredentialState(context)
                            viewModel.logout()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("confirm_sign_out_btn")
                ) {
                    Text(
                        stringResource(R.string.settings_sign_out),
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text(stringResource(R.string.settings_cancel), color = textSecondary)
                }
            },
            containerColor = cardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
private fun ThemeSegmentedControl(
    darkTheme: Boolean,
    onDarkThemeChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (darkTheme) Color(0xFF1C202B) else Color(0xFFE3DDD1),
        border = BorderStroke(
            1.dp,
            if (darkTheme) Color(0xFF2D3442) else Color(0xFFB5ACA0)
        ),
        modifier = Modifier
            .heightIn(min = 44.dp)
            .testTag("theme_toggle_segmented")
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ThemeOptionChip(
                label = stringResource(R.string.settings_theme_light),
                icon = Icons.Outlined.LightMode,
                selected = !darkTheme,
                darkTheme = darkTheme,
                onClick = { onDarkThemeChange(false) }
            )
            ThemeOptionChip(
                label = stringResource(R.string.settings_theme_dark),
                icon = Icons.Filled.DarkMode,
                selected = darkTheme,
                darkTheme = darkTheme,
                onClick = { onDarkThemeChange(true) }
            )
        }
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    darkTheme: Boolean,
    onClick: () -> Unit
) {
    val activeBg = if (darkTheme) Color(0xFF2D3340) else Color.White
    val chipBg by animateColorAsState(
        targetValue = if (selected) activeBg else Color.Transparent,
        animationSpec = tween(durationMillis = 85),
        label = "theme_chip_bg"
    )
    val activeContent = if (darkTheme) Color(0xFFF9FAFB) else AcropinHazyGreyInkLight
    val inactiveContent = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val tintColor by animateColorAsState(
        targetValue = if (selected) activeContent else inactiveContent,
        animationSpec = tween(durationMillis = 85),
        label = "theme_chip_fg"
    )

    Box(
        modifier = Modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(50))
            .background(chipBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "$label theme",
                tint = tintColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tintColor
            )
        }
    }
}

@Composable
private fun SettingsCardContainer(
    cardBg: Color,
    cardBorder: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(if (darkTheme) 1.dp else 1.2.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}
