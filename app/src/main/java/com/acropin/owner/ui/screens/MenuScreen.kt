package com.acropin.owner.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.importer.MenuJsonImporter
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.remote.LibraryPhoto
import com.acropin.owner.ui.AcropinOwnerViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.acropin.owner.ui.components.AcropinFastSwitch
import com.acropin.owner.ui.components.ClaymorphicSurface
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.components.VegIndicator
import com.acropin.owner.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val catalogState by viewModel.menuCatalogUiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val ownerSession by viewModel.session.collectAsStateWithLifecycle()
    val liveCategories by viewModel.liveMenuCategories.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.menuCategoryFilter.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val inStockOnly by viewModel.menuInStockOnly.collectAsStateWithLifecycle()
    val showEditDialog by viewModel.showMenuDialog.collectAsStateWithLifecycle()
    val itemToEdit by viewModel.isEditingMenu.collectAsStateWithLifecycle()
    val sharedMenuJson by viewModel.sharedMenuJson.collectAsStateWithLifecycle()
    val sharedMenuJsonUri by viewModel.sharedMenuJsonUri.collectAsStateWithLifecycle()

    val requestedImageDishNames by viewModel.requestedImageDishNames.collectAsStateWithLifecycle()
    val restaurantPlanState by viewModel.restaurantPlanState.collectAsStateWithLifecycle()
    val isPremiumPlanActive = (restaurantPlanState as? com.acropin.owner.data.model.RestaurantPlanState.Verified)
        ?.plan?.tier?.let { it != com.acropin.owner.data.model.RestaurantPlanTier.FREE } == true
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var selectedPane by rememberSaveable { mutableStateOf(MenuPane.MANUAL) }
    var itemToDelete by remember { mutableStateOf<MenuItem?>(null) }
    var pendingImport by remember(settings.restaurantId, settings.businessSlug) { mutableStateOf<List<MenuItem>?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    var showImageLibrary by remember(settings.restaurantId, settings.businessSlug) { mutableStateOf(false) }
    var newDishPhoto by remember(settings.restaurantId, settings.businessSlug) { mutableStateOf<LibraryPhoto?>(null) }
    var showMenuSetupModal by rememberSaveable { mutableStateOf(false) }
    var showFreeImportWizard by rememberSaveable { mutableStateOf(false) }
    var freeImportInitialStep by rememberSaveable { mutableStateOf(0) }
    var showPremiumDisclosure by rememberSaveable { mutableStateOf(false) }
    var quickPriceEditItem by remember { mutableStateOf<MenuItem?>(null) }
    var quickNameEditItem by remember { mutableStateOf<MenuItem?>(null) }
    var showBulkPriceDialog by remember { mutableStateOf(false) }
    var missingImagesOnly by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(showEditDialog) {
        if (!showEditDialog) newDishPhoto = null
    }

    LaunchedEffect(ownerSession, settings.restaurantId, settings.businessSlug, settings.serverBaseUrl) {
        viewModel.refreshLiveMenu().onFailure { viewModel.showMessage(it.message ?: "Could not load the live menu.") }
    }

    val categories = if (liveCategories.isEmpty()) viewModel.menuCatalogCategories
        else (listOf("All") + liveCategories).distinct()
    val stats = catalogState.stats
    val filteredRows = catalogState.rows
    val categoryCounts = stats.categoryCounts
    val outOfStockCount = stats.outOfStockCount
    val inStockCount = stats.inStockCount
    val activeCategoryCount = stats.activeCategoryCount

    fun parseAndReview(source: String?) {
        if (source.isNullOrBlank()) {
            importError = "No JSON was found. Choose a JSON file or copy the ChatGPT result first."
            return
        }
        try {
            pendingImport = MenuJsonImporter.parse(source)
            importError = null
        } catch (error: Exception) {
            importError = error.message ?: "Could not read this menu JSON."
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val shared = shareMenuPhoto(context, uri)
            if (!shared) viewModel.showMessage("No app could open the Android share menu.")
        }
    }
    LaunchedEffect(sharedMenuJson) {
        sharedMenuJson?.let { shared ->
            parseAndReview(shared)
            viewModel.clearSharedMenuJson()
        }
    }

    LaunchedEffect(sharedMenuJsonUri) {
        sharedMenuJsonUri?.let { uri ->
            try {
                parseAndReview(readJsonDocument(context, uri))
            } catch (error: Exception) {
                importError = error.message ?: "Could not open the shared JSON file."
            } finally {
                viewModel.clearSharedMenuJsonUri()
            }
        }
    }

    val jsonPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val source = readJsonDocument(context, uri)
                    parseAndReview(source)
                } catch (error: Exception) {
                    importError = error.message ?: "Could not open this JSON file."
                }
            }
        }
    }

    val isDark = darkTheme || (MaterialTheme.colorScheme.background.luminance() < 0.5f)
    val topClearance = LocalAcropinTopClearance.current
    val bottomClearance = LocalAcropinBottomClearance.current
    val menuScreenBg = if (isDark) MaterialTheme.colorScheme.background else Color(0xFFEDE8DF)
    var catalogItemsMounted by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        catalogItemsMounted = true
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(menuScreenBg)
            .testTag("menu_screen")
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag(if (selectedPane == MenuPane.QUICK_ADD) "menu_quick_add" else "menu_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                top = topClearance + 10.dp,
                end = 16.dp,
                bottom = bottomClearance + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Editorial Catalog Header + Primary Add Dish CTA (scrolls with content cleanly)
            if (viewModel.repository.hasActiveOwnerSession()) {
                item(key = "restaurant_photos") {
                    key(ownerSession.restaurantId, settings.serverBaseUrl) {
                        RestaurantPhotos(viewModel.repository, ownerSession.restaurantId)
                    }
                }
            }
            item(key = "staff_busy_notice") { StaffBusyNotice(viewModel) }
            item(key = "menu_header", contentType = "menu_header") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Menu Catalog",
                            fontFamily = ManropeFontFamily,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${settings.name} · Dishes, live pricing & stock control",
                            fontFamily = InterFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        onClick = { viewModel.openMenuEditor(null) },
                        shape = RoundedCornerShape(50),
                        color = if (isDark) Color(0xFF10B981) else Color(0xFF047857),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("header_add_dish_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF042419) else Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Add Dish",
                                fontFamily = ManropeFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF042419) else Color.White
                            )
                        }
                    }
                }
            }

            // Claymorphism 3-Tile Hospitality Catalog Health Strip
            item(key = "menu_stats", contentType = "menu_stats") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 900.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CatalogStatPillCard(
                        label = "Active Dishes",
                        value = "$inStockCount",
                        subtext = "of ${stats.totalCount} total",
                        accentColor = if (isDark) AcropinLuminousIndigo else Color(0xFF047857),
                        clayTopColor = if (isDark) Color(0xFF212C4D) else Color(0xFFF3FDF8),
                        clayBottomColor = if (isDark) Color(0xFF141B30) else Color(0xFFD5F5E5),
                        borderColor = if (isDark) Color(0xFF3E528A) else Color(0xFF40A67A),
                        darkTheme = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("catalog_stat_active_dishes")
                    )
                    CatalogStatPillCard(
                        label = "Categories",
                        value = "$activeCategoryCount",
                        subtext = if (outOfStockCount > 0) "$outOfStockCount sold out" else "All stocked",
                        accentColor = if (outOfStockCount > 0) {
                            if (isDark) Color(0xFFF87171) else Color(0xFFB91C1C)
                        } else {
                            if (isDark) TextPrimaryDark else AcropinDeepInk
                        },
                        clayTopColor = if (isDark) Color(0xFF23293A) else Color(0xFFFFFFFF),
                        clayBottomColor = if (isDark) Color(0xFF161A26) else Color(0xFFEAE5DB),
                        borderColor = if (isDark) Color(0xFF3B445C) else Color(0xFF8C8172),
                        darkTheme = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("catalog_stat_categories")
                    )
                    CatalogStatPillCard(
                        label = "Avg. Price",
                        value = stats.averagePriceFormatted,
                        subtext = "per item",
                        accentColor = if (isDark) AcropinChampagneGoldLight else Color(0xFF7A4E10),
                        clayTopColor = if (isDark) Color(0xFF2E2414) else Color(0xFFFFFCF5),
                        clayBottomColor = if (isDark) Color(0xFF1E170D) else Color(0xFFF6E3B6),
                        borderColor = if (isDark) Color(0xFF5C4726) else Color(0xFFC48B2C),
                        darkTheme = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("catalog_stat_avg_price")
                    )
                }
            }

            item(key = "menu_mode_switcher", contentType = "menu_mode_switcher") {
                MenuModeSwitcher(
                    selected = selectedPane,
                    onSelect = { selectedPane = it },
                    darkTheme = isDark,
                    modifier = Modifier.widthIn(max = 900.dp)
                )
            }

            if (selectedPane == MenuPane.MANUAL) {
                item(key = "menu_setup_entry_card", contentType = "menu_setup_entry") {
                    MenuSetupEntryBanner(
                        darkTheme = isDark,
                        onClick = { showMenuSetupModal = true },
                        modifier = Modifier.widthIn(max = 900.dp)
                    )
                }
                item(key = "menu_search_bar", contentType = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { viewModel.setSearchQuery(it) },
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                            .testTag("menu_search_input"),
                        placeholder = { Text("Search dishes, descriptions...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = if (isDark) AcropinDarkBorder else Color(0xFF9E9486),
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        )
                    )
                }

                item(key = "menu_category_chips", contentType = "category_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth()
                    ) {
                        items(categories, key = { it }) { category ->
                            val selected = selectedCategory == category
                            val countInCat = categoryCounts[category] ?: 0
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setMenuCategoryFilter(category) },
                                label = {
                                    Text(
                                        text = if (countInCat > 0) "$category ($countInCat)" else category,
                                        fontFamily = InterFontFamily,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                    selectedContainerColor = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309),
                                    selectedLabelColor = if (isDark) Color(0xFF1F1202) else Color.White
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = if (isDark) AcropinDarkBorder else Color(0xFF9E9486)
                                )
                            )
                        }
                    }
                }

                item(key = "menu_results_bar", contentType = "results_bar") {
                    val displayedRows = if (missingImagesOnly) filteredRows.filter { it.item.imageUrl.isBlank() } else filteredRows
                    val missingCount = filteredRows.count { it.item.imageUrl.isBlank() }
                    Column(
                        modifier = Modifier
                            .widthIn(max = 900.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${displayedRows.size} ${if (displayedRows.size == 1) "dish" else "dishes"} showing",
                                fontFamily = ManropeFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            TextButton(
                                onClick = { showBulkPriceDialog = true },
                                enabled = filteredRows.isNotEmpty(),
                                modifier = Modifier.testTag("bulk_price_update_btn")
                            ) {
                                Text("Bulk Prices", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                Surface(
                                    onClick = { viewModel.toggleMenuInStockOnly() },
                                    shape = RoundedCornerShape(50),
                                    color = when {
                                        inStockOnly && isDark -> StatusEmeraldBg
                                        inStockOnly -> StatusEmeraldLightWash
                                        else -> MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        1.2.dp,
                                        when {
                                            inStockOnly && isDark -> StatusEmerald
                                            inStockOnly -> Color(0xFF047857)
                                            isDark -> AcropinDarkBorder
                                            else -> Color(0xFFB8B0A0)
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (inStockOnly) Icons.Default.CheckCircle else Icons.Outlined.FilterList,
                                            contentDescription = null,
                                            tint = if (inStockOnly) {
                                                if (isDark) StatusEmerald else Color(0xFF047857)
                                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = if (inStockOnly) "In Stock Only" else "Filter In Stock",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (inStockOnly) {
                                                if (isDark) Color(0xFFA7F3D0) else Color(0xFF047857)
                                            } else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            item {
                                FilterChip(
                                    selected = missingImagesOnly,
                                    onClick = { missingImagesOnly = !missingImagesOnly },
                                    label = {
                                        Text(
                                            if (missingCount > 0) "Missing Images ($missingCount)" else "Missing Images",
                                            fontSize = 12.sp
                                        )
                                    },
                                    modifier = Modifier.testTag("filter_missing_images_chip")
                                )
                            }
                            if (missingCount > 0) {
                                item {
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val names = filteredRows.filter { it.item.imageUrl.isBlank() }.map { it.item.name }
                                            viewModel.submitMissingImageRequests(names)
                                        },
                                        label = { Text("Request Missing Photos", fontSize = 12.sp) },
                                        modifier = Modifier.testTag("request_missing_photos_chip")
                                    )
                                }
                            }
                        }
                    }
                }

                if (!catalogItemsMounted) {
                    item(key = "menu_lazy_spacer", contentType = "lazy_spacer") {
                        Spacer(modifier = Modifier.height(140.dp))
                    }
                } else if (filteredRows.isEmpty()) {
                    item(key = "menu_empty_state", contentType = "empty_state") {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 900.dp)
                                .fillMaxWidth()
                                .padding(vertical = 42.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.RestaurantMenu,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "No matching dishes",
                                    fontFamily = ManropeFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Adjust filters or tap Add Dish to create a new item.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    val displayedRows = if (missingImagesOnly) filteredRows.filter { it.item.imageUrl.isBlank() } else filteredRows
                    items(displayedRows, key = { it.item.id }, contentType = { "menu_item" }) { row ->
                        val item = row.item
                        val onToggle = remember(item.id) {
                            { available: Boolean -> viewModel.toggleMenuItemAvailability(item.id, available) }
                        }
                        val onEdit = remember(item) {
                            { viewModel.openMenuEditor(item) }
                        }
                        val onDelete = remember(item) {
                            { itemToDelete = item }
                        }
                        val isRequested = item.imageUrl.isBlank() &&
                            item.name.trim().lowercase() in requestedImageDishNames
                        MenuItemCard(
                            item = if (item.imageUrl.startsWith("/api/menu-photo/")) {
                                item.copy(imageUrl = settings.serverBaseUrl.trimEnd('/') + item.imageUrl)
                            } else item,
                            currency = settings.currencySymbol,
                            formattedPriceOverride = row.formattedPrice,
                            onToggleAvailability = onToggle,
                            onEdit = onEdit,
                            onDelete = onDelete,
                            onQuickEditPrice = { quickPriceEditItem = item },
                            onQuickEditName = { quickNameEditItem = item },
                            isImageRequested = isRequested,
                            darkPalette = isDark,
                            modifier = Modifier.widthIn(max = 900.dp)
                        )
                    }
                }
            } else {
                menuQuickAddItems(
                    onScanMenuPhoto = { photoPicker.launch("image/*") },
                    onUploadJson = { jsonPicker.launch(arrayOf("application/json", "text/*")) },
                    onPasteJson = { parseAndReview(clipboard.getText()?.text) },
                    onOpenImageLibrary = { showImageLibrary = true },
                    onOpenChatGpt = {
                        if (!shareMenuPrompt(context)) viewModel.showMessage("No app could open the Android share menu.")
                    },
                    darkTheme = isDark,
                    onStartFreeSetup = {
                        freeImportInitialStep = 0
                        showFreeImportWizard = true
                    },
                    onStartPremiumSetup = { showPremiumDisclosure = true },
                    onOpenCsvImport = {
                        freeImportInitialStep = 1
                        showFreeImportWizard = true
                    }
                )
            }
        }

        if (showEditDialog) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { viewModel.closeMenuEditor() },
                sheetState = sheetState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                MenuEditorContent(
                    initialItem = itemToEdit,
                    currency = settings.currencySymbol,
                    categories = categories.filter { it != "All" },
                    onSave = { viewModel.saveMenuItem(it) },
                    onCancel = { viewModel.closeMenuEditor() },
                    initialDishName = if (itemToEdit == null) newDishPhoto?.name.orEmpty() else "",
                    initialImageUrl = if (itemToEdit == null) newDishPhoto?.url.orEmpty() else ""
                )
            }
        }

        pendingImport?.let { dishes ->
            MenuImportReviewDialog(
                items = dishes,
                currency = settings.currencySymbol,
                onDismiss = { pendingImport = null },
                onConfirm = { reviewedDishes ->
                    viewModel.importMenuItems(reviewedDishes)
                    pendingImport = null
                    selectedPane = MenuPane.MANUAL
                }
            )
        }

        importError?.let { message ->
            AlertDialog(
                onDismissRequest = { importError = null },
                title = { Text("Menu JSON needs attention") },
                text = { Text(message) },
                confirmButton = { TextButton(onClick = { importError = null }) { Text("Got it") } }
            )
        }

        if (showImageLibrary) {
            FoodImagePicker(
                initialSearch = "",
                selectionLabel = "New dish",
                onSelect = { photo ->
                    newDishPhoto = photo
                    showImageLibrary = false
                    viewModel.openMenuEditor(null)
                },
                onDismiss = { showImageLibrary = false }
            )
        }

        itemToDelete?.let { item ->
            AlertDialog(
                onDismissRequest = { itemToDelete = null },
                title = { Text("Delete dish", fontWeight = FontWeight.Bold) },
                text = { Text("Remove '${item.name}' from the active menu? This cannot be undone.") },
                confirmButton = {
                    Button(
                        onClick = { viewModel.deleteMenuItem(item.id); itemToDelete = null },
                        colors = ButtonDefaults.buttonColors(containerColor = StatusRose)
                    ) { Text("Delete", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { itemToDelete = null }) { Text("Cancel") } }
            )
        }

        if (showMenuSetupModal) {
            MenuSetupPlanModal(
                darkTheme = isDark,
                restaurantSlug = settings.businessSlug.ifBlank { ownerSession.restaurantId },
                ownerEmail = ownerSession.ownerEmail,
                isPremiumActive = isPremiumPlanActive,
                onContinueFree = {
                    freeImportInitialStep = 0
                    showFreeImportWizard = true
                },
                onOpenPortalResult = { opened ->
                    if (!opened) viewModel.showMessage("Could not open Google sign-in for Signature Photo Studio.")
                },
                onDismiss = { showMenuSetupModal = false }
            )
        }

        if (showPremiumDisclosure) {
            val slug = settings.businessSlug.ifBlank { ownerSession.restaurantId }
            PremiumPhotoBillingDisclosureDialog(
                isSubscriptionActive = isPremiumPlanActive,
                restaurantSlug = slug,
                ownerEmail = ownerSession.ownerEmail,
                darkTheme = isDark,
                onDismiss = { showPremiumDisclosure = false },
                onProceedToPortal = {
                    showPremiumDisclosure = false
                    val opened = openFoodLibraryPortalSafely(context, slug, ownerSession.ownerEmail)
                    if (!opened) viewModel.showMessage("Could not open Google sign-in for Signature Photo Studio.")
                }
            )
        }

        if (showFreeImportWizard) {
            FreeMenuImportWizardSheet(
                currency = settings.currencySymbol,
                darkTheme = isDark,
                initialStep = freeImportInitialStep,
                onShowMessage = { viewModel.showMessage(it) },
                onPublishMenu = { items, missingNames ->
                    viewModel.publishImportedMenuItems(items, missingNames)
                    selectedPane = MenuPane.MANUAL
                },
                onDismiss = { showFreeImportWizard = false }
            )
        }

        quickPriceEditItem?.let { item ->
            QuickPriceEditDialog(
                item = item,
                currency = settings.currencySymbol,
                onDismiss = { quickPriceEditItem = null },
                onSave = { newPrice ->
                    viewModel.quickUpdateDishPrice(item, newPrice)
                    quickPriceEditItem = null
                }
            )
        }

        quickNameEditItem?.let { item ->
            QuickNameEditDialog(
                item = item,
                onDismiss = { quickNameEditItem = null },
                onSave = { newName ->
                    viewModel.quickRenameDish(item, newName)
                    quickNameEditItem = null
                }
            )
        }

        if (showBulkPriceDialog) {
            BulkPriceUpdateDialog(
                items = filteredRows.map { it.item },
                categories = categories,
                currency = settings.currencySymbol,
                darkTheme = isDark,
                onDismiss = { showBulkPriceDialog = false },
                onApply = { updates ->
                    viewModel.bulkUpdatePrices(updates)
                    showBulkPriceDialog = false
                }
            )
        }
    }
}

private val MENU_CHATGPT_PROMPT = com.acropin.owner.data.model.MENU_EXTRACTION_CSV_PROMPT

private fun shareMenuPhoto(context: Context, uri: Uri): Boolean = runCatching {
    val contentType = context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/*"
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = contentType
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, MENU_CHATGPT_PROMPT)
        clipData = ClipData.newUri(context.contentResolver, "Menu photo", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, "Send menu photo with extraction prompt").apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
}.isSuccess

private fun shareMenuPrompt(context: Context): Boolean = runCatching {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, MENU_CHATGPT_PROMPT)
    }
    context.startActivity(Intent.createChooser(sendIntent, "Open prompt in ChatGPT or another app"))
}.isSuccess

private suspend fun readJsonDocument(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IllegalArgumentException("The selected file could not be opened.")
    input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (output.size() + count > MenuJsonImporter.MAX_JSON_CHARS) {
                throw IllegalArgumentException("Choose a JSON file under 1 MB.")
            }
            output.write(buffer, 0, count)
        }
        String(output.toByteArray(), StandardCharsets.UTF_8)
    }
}

@Composable
private fun CatalogStatPillCard(
    label: String,
    value: String,
    subtext: String,
    accentColor: Color,
    clayTopColor: Color,
    clayBottomColor: Color,
    borderColor: Color,
    darkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    ClaymorphicSurface(
        clayTopColor = clayTopColor,
        clayBottomColor = clayBottomColor,
        borderColor = borderColor,
        borderWidth = if (darkTheme) 1.1.dp else 1.5.dp,
        cornerRadius = 18.dp,
        darkTheme = darkTheme,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    fontFamily = InterFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (darkTheme) TextSecondaryDark else AcropinInkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = if (darkTheme) 0.85f else 0.78f))
                )
            }
            Text(
                text = value,
                fontFamily = ManropeFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accentColor,
                maxLines = 1
            )
            Text(
                text = subtext,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = if (darkTheme) TextSecondaryDark else AcropinInkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class MenuCategoryVisuals(
    val icon: ImageVector,
    val bgLight: Color,
    val borderLight: Color,
    val tintLight: Color,
    val bgDark: Color,
    val borderDark: Color,
    val tintDark: Color
)

private fun categoryVisualsFor(category: String): MenuCategoryVisuals = when {
    category.contains("Beverage", ignoreCase = true) -> MenuCategoryVisuals(
        icon = Icons.Outlined.LocalCafe,
        bgLight = Color(0xFFE0F2FE),
        borderLight = Color(0xFF7DD3FC),
        tintLight = Color(0xFF0369A1),
        bgDark = Color(0xFF102A3A),
        borderDark = Color(0xFF1D4E6E),
        tintDark = Color(0xFF38BDF8)
    )
    category.contains("Dessert", ignoreCase = true) -> MenuCategoryVisuals(
        icon = Icons.Outlined.Cake,
        bgLight = Color(0xFFFFE4E6),
        borderLight = Color(0xFFFDA4AF),
        tintLight = Color(0xFFBE123C),
        bgDark = Color(0xFF331620),
        borderDark = Color(0xFF5C2437),
        tintDark = Color(0xFFFB7185)
    )
    category.contains("Bread", ignoreCase = true) -> MenuCategoryVisuals(
        icon = Icons.Outlined.BakeryDining,
        bgLight = Color(0xFFFEF3C7),
        borderLight = Color(0xFFFCD34D),
        tintLight = Color(0xFFB45309),
        bgDark = Color(0xFF2B2110),
        borderDark = Color(0xFF523C19),
        tintDark = Color(0xFFFBBF24)
    )
    category.contains("Special", ignoreCase = true) -> MenuCategoryVisuals(
        icon = Icons.Outlined.AutoAwesome,
        bgLight = Color(0xFFF3E8FF),
        borderLight = Color(0xFFD8B4FE),
        tintLight = Color(0xFF7E22CE),
        bgDark = Color(0xFF241638),
        borderDark = Color(0xFF472A6E),
        tintDark = Color(0xFFC084FC)
    )
    category.contains("Starter", ignoreCase = true) -> MenuCategoryVisuals(
        icon = Icons.Outlined.Tapas,
        bgLight = Color(0xFFDCFCE7),
        borderLight = Color(0xFF86EFAC),
        tintLight = Color(0xFF047857),
        bgDark = Color(0xFF112A20),
        borderDark = Color(0xFF1F4D3B),
        tintDark = Color(0xFF34D399)
    )
    else -> MenuCategoryVisuals(
        icon = Icons.Outlined.RestaurantMenu,
        bgLight = AcropinIndigoWash,
        borderLight = AcropinIndigoBorder,
        tintLight = AcropinIndigo,
        bgDark = Color(0xFF1A2238),
        borderDark = AcropinIndigoDarkBorder,
        tintDark = AcropinLuminousIndigo
    )
}

@Composable
fun MenuItemCard(
    item: MenuItem,
    currency: String,
    onToggleAvailability: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    darkPalette: Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f,
    formattedPriceOverride: String? = null,
    onQuickEditPrice: (() -> Unit)? = null,
    onQuickEditName: (() -> Unit)? = null,
    isImageRequested: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appContext = LocalContext.current.applicationContext
    val imageRequest = remember(item.imageUrl, appContext) {
        if (item.imageUrl.isNotBlank()) {
            ImageRequest.Builder(appContext)
                .data(item.imageUrl)
                .size(160)
                .allowRgb565(true)
                .crossfade(false)
                .memoryCacheKey("menu-image-${item.imageUrl}")
                .diskCacheKey("menu-image-${item.imageUrl}")
                .build()
        } else null
    }
    val formattedPrice = formattedPriceOverride ?: remember(currency, item.price) { "$currency%.0f".format(item.price) }
    val borderColor = if (!item.isAvailable) {
        StatusRose.copy(alpha = 0.65f)
    } else if (darkPalette) {
        AcropinDarkBorder
    } else {
        Color(0xFF8C8274)
    }
    val cardBorderWidth = if (darkPalette) 1.dp else 1.4.dp
    val visuals = remember(item.category) { categoryVisualsFor(item.category) }
    val thumbBg = if (darkPalette) visuals.bgDark else visuals.bgLight
    val thumbBorder = if (darkPalette) visuals.borderDark else visuals.borderLight
    val thumbTint = if (darkPalette) visuals.tintDark else visuals.tintLight

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("menu_card_${item.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = if (darkPalette) AcropinDarkCard else Color.White),
        border = BorderStroke(cardBorderWidth, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Crisp 72.dp Dish Thumbnail with category-authentic tint + Veg badge
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(thumbBg)
                        .border(1.dp, thumbBorder, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageRequest != null) {
                        AsyncImage(
                            model = imageRequest,
                            contentDescription = item.name,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Icon(
                            imageVector = visuals.icon,
                            contentDescription = null,
                            tint = thumbTint,
                            modifier = Modifier.size(26.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background((if (darkPalette) AcropinDarkCard else Color.White).copy(alpha = 0.94f))
                            .padding(2.5.dp)
                    ) {
                        VegIndicator(isVeg = item.isVeg)
                    }

                    if (!item.isAvailable) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(StatusRose.copy(alpha = 0.92f))
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "SOLD OUT",
                                fontFamily = InterFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Primary Dish Metadata (Title + Price prominent, metadata secondary)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.name,
                            fontFamily = ManropeFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .then(if (onQuickEditName != null) Modifier.clickable { onQuickEditName() } else Modifier)
                                .padding(end = 8.dp)
                        )

                        val priceBg = if (darkPalette) AcropinIndigoDarkTint else AcropinChampagneCream
                        val priceBorder = if (darkPalette) AcropinIndigoDarkBorder else AcropinChampagneBorder
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(priceBg)
                                .border(1.dp, priceBorder, RoundedCornerShape(9.dp))
                                .then(if (onQuickEditPrice != null) Modifier.clickable { onQuickEditPrice() } else Modifier)
                        ) {
                            Text(
                                text = if (onQuickEditPrice != null) "$formattedPrice ✎" else formattedPrice,
                                fontFamily = ManropeFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (darkPalette) AcropinLuminousIndigo else Color(0xFF7A4E10),
                                fontSize = 13.5.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (isImageRequested && item.imageUrl.isBlank()) {
                        Text(
                            text = "Image requested",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (darkPalette) AcropinChampagneGoldLight else AcropinChampagneText
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (darkPalette) AcropinDarkInput else AcropinWarmSurface)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = item.category,
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${item.prepTimeMinutes}m",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            fontFamily = InterFontFamily,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                thickness = 1.dp
            )

            // Compact Operational Control Bar (48dp touch targets preserved)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (item.isAvailable) {
                                        if (darkPalette) StatusEmerald else Color(0xFF047857)
                                    } else StatusRose
                                )
                        )
                        Text(
                            text = if (item.isAvailable) "In Stock" else "Sold Out",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.isAvailable) {
                                if (darkPalette) Color(0xFF34D399) else Color(0xFF047857)
                            } else StatusRose
                        )
                    }
                    AcropinFastSwitch(
                        checked = item.isAvailable,
                        onCheckedChange = onToggleAvailability,
                        darkTheme = darkPalette,
                        checkedTrackColor = if (darkPalette) StatusEmerald else Color(0xFF047857),
                        modifier = Modifier.testTag("toggle_avail_${item.id}")
                    )
                }

                // Semantic action-matched colors without Light-mode blue: Edit = Warm Amber, Delete = Rose Red
                val editBg = if (darkPalette) Color(0xFF1E3A5F) else Color(0xFFFEF3C7)
                val editBorder = if (darkPalette) Color(0xFF3B82F6).copy(alpha = 0.5f) else Color(0xFFF59E0B)
                val editTint = if (darkPalette) Color(0xFF93C5FD) else Color(0xFF92400E)
                val deleteBg = if (darkPalette) StatusRoseBg else Color(0xFFFEE2E2)
                val deleteBorder = if (darkPalette) StatusRose.copy(alpha = 0.5f) else Color(0xFFFCA5A5)
                val deleteTint = if (darkPalette) Color(0xFFFCA5A5) else Color(0xFFDC2626)

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("edit_dish_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(editBg)
                                .border(1.dp, editBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit dish",
                                tint = editTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .testTag("delete_dish_${item.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(deleteBg)
                                .border(1.dp, deleteBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete dish",
                                tint = deleteTint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuEditorContent(
    initialItem: MenuItem?,
    currency: String,
    categories: List<String>,
    onSave: (MenuItem) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    initialDishName: String = "",
    initialImageUrl: String = ""
) {
    var name by remember { mutableStateOf(initialItem?.name ?: initialDishName) }
    var description by remember { mutableStateOf(initialItem?.description ?: "") }
    var priceText by remember { mutableStateOf(initialItem?.price?.let { "%.2f".format(it) } ?: "") }
    var selectedCategory by remember { mutableStateOf(initialItem?.category ?: categories.firstOrNull() ?: "Starters") }
    var isVeg by remember { mutableStateOf(initialItem?.isVeg ?: true) }
    var imageUrl by remember { mutableStateOf(initialItem?.imageUrl ?: initialImageUrl) }
    var findDishPhoto by remember { mutableStateOf(false) }
    var prepTime by remember { mutableStateOf((initialItem?.prepTimeMinutes ?: 15).toString()) }

    var errorText by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = if (initialItem == null) "Add New Dish" else "Edit Dish: ${initialItem.name}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Dish Name
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorText = null },
            label = { Text("Dish Title *") },
            placeholder = { Text("e.g. Saffron Pistachio Kulfi") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("dish_name_input")
        )

        // Price & Category Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it; errorText = null },
                label = { Text("Price ($currency) *") },
                placeholder = { Text("240.00") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("dish_price_input")
            )

            OutlinedTextField(
                value = prepTime,
                onValueChange = { prepTime = it },
                label = { Text("Prep Time (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Category Picker
        Column {
            Text("Category *", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(categories) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        // Description
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            placeholder = { Text("Ingredients, taste notes, allergens...") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        // Veg / Non-Veg Selector
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Dietary Flag:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { isVeg = true }
            ) {
                RadioButton(selected = isVeg, onClick = { isVeg = true })
                Text("Vegetarian", fontSize = 13.sp)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.clickable { isVeg = false }
            ) {
                RadioButton(selected = !isVeg, onClick = { isVeg = false })
                Text("Non-Veg", fontSize = 13.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = imageUrl,
                onValueChange = {},
                readOnly = true,
                label = { Text("Menu photo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(onClick = { findDishPhoto = true }) { Text("Find a photo in the library") }
            if (findDishPhoto) {
                FoodImagePicker(
                    initialSearch = name,
                    selectionLabel = "Use photo",
                    onSelect = { photo ->
                        imageUrl = photo.url
                        findDishPhoto = false
                    },
                    onDismiss = { findDishPhoto = false }
                )
            }

            // Image Preview Card
            if (imageUrl.isNotBlank()) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    AsyncImage(
                        model = imageUrl,
                        contentDescription = "Dish preview",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        errorText?.let { message ->
            Text(message, color = StatusRose, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f)
            ) {
                Text("Cancel")
            }

                val isDarkBtn = MaterialTheme.colorScheme.background.luminance() < 0.5f
                Button(
                    onClick = {
                        val price = priceText.toDoubleOrNull()
                        if (name.isBlank()) {
                            errorText = "Dish title cannot be empty"
                            return@Button
                        }
                        if (price == null || price <= 0.0) {
                            errorText = "Please enter a valid price greater than zero"
                            return@Button
                        }

                        val dish = MenuItem(
                            id = initialItem?.id ?: "",
                            name = name.trim(),
                            description = description.trim(),
                            price = price,
                            category = selectedCategory,
                            isAvailable = initialItem?.isAvailable ?: true,
                            imageUrl = imageUrl.trim(),
                            isVeg = isVeg,
                            prepTimeMinutes = prepTime.toIntOrNull() ?: 15
                        )
                        onSave(dish)
                    },
                    modifier = Modifier.weight(1f).testTag("save_dish_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkBtn) Color(0xFF10B981) else Color(0xFF047857),
                        contentColor = if (isDarkBtn) Color(0xFF042419) else Color.White
                    )
                ) {
                    Text(
                        "Save Dish",
                        color = if (isDarkBtn) Color(0xFF042419) else Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
        }
    }
}
