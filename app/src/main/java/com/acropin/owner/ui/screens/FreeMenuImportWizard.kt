package com.acropin.owner.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.importer.StructuredMenuImporter
import com.acropin.owner.data.model.ImageMatchStatus
import com.acropin.owner.data.model.ImportedMenuRow
import com.acropin.owner.data.model.MENU_EXTRACTION_CSV_PROMPT
import com.acropin.owner.data.model.MenuDietaryType
import com.acropin.owner.data.model.MenuImportReport
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.remote.FoodImageLibrary
import com.acropin.owner.ui.theme.AcropinChampagneGold
import com.acropin.owner.ui.theme.AcropinChampagneGoldLight
import com.acropin.owner.ui.theme.AcropinDeepInk
import com.acropin.owner.ui.theme.AcropinIndigo
import com.acropin.owner.ui.theme.AcropinLuminousIndigo
import com.acropin.owner.ui.theme.StatusEmerald
import com.acropin.owner.ui.theme.StatusEmeraldBg
import com.acropin.owner.ui.theme.StatusEmeraldLightText
import com.acropin.owner.ui.theme.StatusEmeraldLightWash
import com.acropin.owner.ui.theme.StatusRose
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun FreeMenuImportWizardSheet(
    currency: String,
    darkTheme: Boolean,
    initialStep: Int = 0,
    onShowMessage: (String) -> Unit,
    existingIds: List<String>,
    onReplace: (List<String>, List<MenuItem>) -> Unit,
    onPublishMenu: (items: List<MenuItem>, missingImageDishNames: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var currentStep by remember { mutableIntStateOf(initialStep.coerceIn(0, 2)) }
    var promptExpanded by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteBuffer by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<MenuImportReport?>(null) }
    var isReadingFile by remember { mutableStateOf(false) }
    var isMatchingImages by remember { mutableStateOf(false) }
    var imageMatchNote by remember { mutableStateOf<String?>(null) }
    var editingRow by remember { mutableStateOf<ImportedMenuRow?>(null) }
    var replacing by remember { mutableStateOf<List<String>?>(null) }
    var showPublishConfirm by remember { mutableStateOf(false) }

    fun runImageMatching(parsed: MenuImportReport, refresh: Boolean = false) {
        scope.launch {
            isMatchingImages = true
            imageMatchNote = "Matching approved Tapzaika food library photos…"
            try {
                val photos = FoodImageLibrary.findPhotos(context.cacheDir, refresh = refresh)
                val matchedRows = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    FoodImageLibrary.matchMenuImportRows(parsed.rows, photos)
                }
                val updatedRows = matchedRows.map { row ->
                    if (row.imageUrl.isBlank()) row.copy(imageMatchStatus = ImageMatchStatus.IMAGE_REQUESTED)
                    else row
                }
                report = parsed.copy(rows = updatedRows)
                val matchedCount = updatedRows.count { it.imageUrl.isNotBlank() }
                val missingCount = updatedRows.count { it.imageUrl.isBlank() }
                imageMatchNote = when {
                    photos.isEmpty() -> "The approved library is empty. Dishes can still be published."
                    matchedCount == 0 -> "No exact library photos matched yet. Unmatched dish names will be queued for photo requests."
                    else -> "$matchedCount matched safely · $missingCount marked as image requested."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                imageMatchNote = "Couldn't reach the food library right now. You can still review and publish."
            } finally {
                isMatchingImages = false
            }
        }
    }

    fun handleParsedReport(parsed: MenuImportReport) {
        report = parsed
        importError = null
        currentStep = 2
        runImageMatching(parsed)
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isReadingFile = true
                importError = null
                try {
                    val (parsed, safeName) = withContext(Dispatchers.IO) {
                        val (bytes, fileName, mime) = readDocumentBytesBounded(context, uri)
                        val reportParsed = StructuredMenuImporter.parseBytes(bytes, fileName, mime)
                        reportParsed to (fileName?.takeIf { it.isNotBlank() } ?: "menu file")
                    }
                    if (parsed.rows.isEmpty()) {
                        val emptyMsg = "No menu dishes found in $safeName. Export as CSV or XLSX with dish name and price columns."
                        importError = emptyMsg
                        onShowMessage(emptyMsg)
                    } else {
                        handleParsedReport(parsed)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    val friendly = e.message?.takeIf {
                        it.isNotBlank() && !it.contains("failed to fetch", ignoreCase = true)
                    } ?: "Could not read this file. Please upload a valid CSV, TSV, JSON, or XLSX menu."
                    importError = friendly
                    onShowMessage(friendly)
                } finally {
                    isReadingFile = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 18.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (currentStep > 0) {
                        IconButton(onClick = { currentStep -= 1 }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Previous step")
                        }
                    }
                    Column {
                        Text(
                            text = "Free Menu Setup",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Step ${currentStep + 1} of 3 · ${stepSubtitle(currentStep)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close import wizard")
                }
            }

            // Compact 3-Step Indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("1. Extract", "2. Import", "3. Review").forEachIndexed { idx, label ->
                    val active = idx == currentStep
                    val done = idx < currentStep
                    val accent = if (darkTheme) StatusEmerald else StatusEmeraldLightText
                    Surface(
                        onClick = { if (idx <= 1 || report != null) currentStep = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            active -> accent.copy(alpha = 0.16f)
                            done -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = if (active) BorderStroke(1.2.dp, accent) else null,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (active || done) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AnimatedContent(targetState = currentStep, label = "free_menu_step") { step ->
                    when (step) {
                        0 -> Step1ExtractWithChatGpt(
                            darkTheme = darkTheme,
                            promptExpanded = promptExpanded,
                            onTogglePrompt = { promptExpanded = !promptExpanded },
                            onCopyPrompt = {
                                clipboard.setText(AnnotatedString(MENU_EXTRACTION_CSV_PROMPT))
                                onShowMessage("Menu extraction prompt copied")
                            },
                            onOpenChatGpt = {
                                clipboard.setText(AnnotatedString(MENU_EXTRACTION_CSV_PROMPT))
                                val opened = openChatGptExternal(context)
                                onShowMessage(
                                    if (opened) "Prompt copied. Paste it into ChatGPT with your menu photos."
                                    else "Prompt copied. Open ChatGPT manually and paste it."
                                )
                            },
                            onNextStep = { currentStep = 1 }
                        )

                        1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (isReadingFile) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Reading and validating your menu file…",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                            Step2ImportMenu(
                            importError = importError,
                            onPasteClick = {
                                pasteBuffer = clipboard.getText()?.text.orEmpty()
                                showPasteDialog = true
                            },
                            onUploadFileClick = {
                                filePicker.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/tab-separated-values",
                                        "text/plain",
                                        "application/json",
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "application/vnd.ms-excel",
                                        "*/*"
                                    )
                                )
                            },
                            onBackToPrompt = { currentStep = 0 }
                        )
                        }

                        else -> {
                            val currentReport = report
                            if (currentReport != null) {
                                Step3ReviewAndPublish(
                                    report = currentReport,
                                    currency = currency,
                                    darkTheme = darkTheme,
                                    isMatchingImages = isMatchingImages,
                                    imageMatchNote = imageMatchNote,
                                    onEditRow = { editingRow = it },
                                    onToggleRowAvailable = { target ->
                                        report = currentReport.copy(
                                            rows = currentReport.rows.map {
                                                if (it.localId == target.localId) it.copy(isAvailable = !it.isAvailable) else it
                                            }
                                        )
                                    },
                                    onRetryImageMatch = { runImageMatching(currentReport, true) },
                                    onConfirmPublish = { replace ->
                                        replacing = if (replace) existingIds else null
                                        if (currentReport.pricesRequiringReview > 0) {
                                            onShowMessage("Fix ${currentReport.pricesRequiringReview} missing price(s) before publishing.")
                                        } else {
                                            showPublishConfirm = true
                                        }
                                    }
                                )
                            } else {
                                Text("Import a CSV, Excel file, or pasted rows first.", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            title = { Text("Paste menu data", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste CSV, TSV, spreadsheet rows, or legacy JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pasteBuffer,
                        onValueChange = { pasteBuffer = it },
                        placeholder = { Text("category,item_name,variant,price,dietary_type\nStarter,Paneer Tikka,Regular,220,veg") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("free_import_paste_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        try {
                            val parsed = StructuredMenuImporter.parseTextOrJson(pasteBuffer, "Pasted data")
                            showPasteDialog = false
                            handleParsedReport(parsed)
                        } catch (e: Exception) {
                            importError = e.message ?: "Could not parse pasted menu data."
                            showPasteDialog = false
                        }
                    },
                    modifier = Modifier.testTag("free_import_paste_submit")
                ) { Text("Review Menu") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingRow?.let { row ->
        EditImportedRowDialog(
            row = row,
            currency = currency,
            onDismiss = { editingRow = null },
            onSave = { updated ->
                report = report?.let { current ->
                    current.copy(rows = current.rows.map { if (it.localId == updated.localId) updated else it })
                }
                editingRow = null
            },
            onRemove = {
                report = report?.let { current ->
                    current.copy(rows = current.rows.map { if (it.localId == row.localId) it.copy(includeOnPublish = false) else it })
                }
                editingRow = null
            }
        )
    }

    if (showPublishConfirm) {
        val currentReport = report
        if (currentReport != null) {
            AlertDialog(
                onDismissRequest = { showPublishConfirm = false },
                title = { Text(if (replacing != null) "Replace whole menu?" else "Confirm & publish menu?", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (replacing != null) "This deletes all ${replacing?.size} existing dishes and imports the reviewed dishes. Tables and orders stay unchanged. This cannot be undone."
                            else "This adds ${currentReport.totalMenuItems} dish(es) across ${currentReport.categoriesDetected} categories to your restaurant menu without overwriting existing dishes."
                        )
                        val missing = currentReport.missingImageDishNames.size
                        if (missing > 0 && replacing == null) {
                            Text(
                                "$missing unmatched dish name(s) (names only, never prices) will be queued for the Tapzaika food image library.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showPublishConfirm = false
                            val itemsToSave = currentReport.activeRows.map { it.toMenuItem() }
                            val ids = replacing
                            if (ids != null) onReplace(ids, itemsToSave)
                            else onPublishMenu(itemsToSave, currentReport.missingImageDishNames)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("confirm_publish_menu_final_btn")
                    ) { Text(if (replacing != null) "Delete and replace" else "Publish Now") }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showPublishConfirm = false }) { Text("Go back") }
                }
            )
        }
    }
}

private fun stepSubtitle(step: Int): String = when (step) {
    0 -> "Extract menu using ChatGPT"
    1 -> "Import CSV, Excel, or pasted rows"
    else -> "Review, fix prices & publish"
}

@Composable
private fun Step1ExtractWithChatGpt(
    darkTheme: Boolean,
    promptExpanded: Boolean,
    onTogglePrompt: () -> Unit,
    onCopyPrompt: () -> Unit,
    onOpenChatGpt: () -> Unit,
    onNextStep: () -> Unit
) {
    val steps = listOf(
        "Take clear photographs of your existing restaurant menu.",
        "Copy the extraction prompt below.",
        "Open ChatGPT.",
        "Upload your menu photographs or PDF.",
        "Paste the copied prompt.",
        "Copy the generated menu data or download the CSV.",
        "Return to Tapzaika and import it."
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "Extract your menu in under 2 minutes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                steps.forEachIndexed { i, text ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "${i + 1}.",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
                        )
                        Text(
                            text,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Compact collapsible prompt summary (never a huge wall of text by default)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onTogglePrompt() }
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "CSV extraction prompt ready (category, item_name, variant, price, dietary_type)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (promptExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (promptExpanded) "Hide prompt preview" else "Show prompt preview"
                    )
                }
                AnimatedVisibility(visible = promptExpanded) {
                    Text(
                        text = MENU_EXTRACTION_CSV_PROMPT.take(360) + "…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCopyPrompt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("copy_menu_extraction_prompt_btn")
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy Prompt", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onOpenChatGpt,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("open_chatgpt_btn")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open ChatGPT", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        Text(
            "Your menu photos stay on your device until you choose to share them in ChatGPT.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
            onClick = onNextStep,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("go_to_step2_import_btn")
        ) {
            Text("I already have my menu CSV / spreadsheet")
        }
    }
}

@Composable
private fun Step2ImportMenu(
    importError: String?,
    onPasteClick: () -> Unit,
    onUploadFileClick: () -> Unit,
    onBackToPrompt: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!importError.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusRose.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, StatusRose.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = StatusRose, modifier = Modifier.size(18.dp))
                    Text(importError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        Button(
            onClick = onPasteClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("import_paste_menu_btn")
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Paste Menu Data", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = onUploadFileClick,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("import_upload_file_btn")
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Upload Menu File", fontWeight = FontWeight.Bold)
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Supported formats", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(
                    "CSV, TSV, XLSX, XML XLS, spreadsheet clipboard data, structured text, or JSON.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Existing dishes are never silently overwritten. Duplicate rows are skipped while preserving Half / Full variants.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        TextButton(onClick = onBackToPrompt) {
            Text("Need the ChatGPT extraction prompt?")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Step3ReviewAndPublish(
    report: MenuImportReport,
    currency: String,
    darkTheme: Boolean,
    isMatchingImages: Boolean,
    imageMatchNote: String?,
    onEditRow: (ImportedMenuRow) -> Unit,
    onToggleRowAvailable: (ImportedMenuRow) -> Unit,
    onRetryImageMatch: () -> Unit,
    onConfirmPublish: (Boolean) -> Unit
) {
    val activeRows = report.activeRows
    val groupedByDish = remember(activeRows) {
        activeRows.groupBy { "${it.category.lowercase()}|${it.itemName.lowercase()}" }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Summary metrics strip
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SummaryMetricChip("Items", "${report.totalMenuItems}")
            SummaryMetricChip("Categories", "${report.categoriesDetected}")
            SummaryMetricChip("Price review", "${report.pricesRequiringReview}", alert = report.pricesRequiringReview > 0)
            SummaryMetricChip("Dupes skipped", "${report.duplicatesSkipped}")
            SummaryMetricChip("Matched", "${report.imagesMatched}", good = report.imagesMatched > 0)
            SummaryMetricChip("Missing imgs", "${report.imagesUnavailable}")
        }

        if (isMatchingImages || !imageMatchNote.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isMatchingImages) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        imageMatchNote.orEmpty() + if (report.missingImageDishNames.isEmpty() || isMatchingImages) ""
                        else report.missingImageDishNames.joinToString(", ", prefix = "\nMissing photos: "),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (!isMatchingImages) {
                        TextButton(onClick = onRetryImageMatch) { Text("Refresh photos") }
                    }
                }
            }
        }

        groupedByDish.values.forEach { variants ->
            val first = variants.first()
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (variants.any { it.needsPriceReview }) StatusRose.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            DishImage(first.imageUrl, first.itemName)
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                first.itemName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${first.category} · ${first.dietaryType.displayLabel} · ${first.imageMatchStatus.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (first.imageUrl.isNotBlank()) {
                                    if (darkTheme) StatusEmerald else StatusEmeraldLightText
                                } else {
                                    if (darkTheme) AcropinChampagneGoldLight else AcropinChampagneGold
                                }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                    variants.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (row.variant.equals("Regular", ignoreCase = true) && variants.size == 1) {
                                    if (row.isAvailable) "Available" else "Sold out"
                                } else {
                                    row.variant
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (row.needsPriceReview) "Add price" else "$currency%.0f".format(row.price),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (row.needsPriceReview) StatusRose else MaterialTheme.colorScheme.onSurface
                                )
                                IconButton(
                                    onClick = { onEditRow(row) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit ${row.displayName}", modifier = Modifier.size(16.dp))
                                }
                                FilterChip(
                                    selected = row.isAvailable,
                                    onClick = { onToggleRowAvailable(row) },
                                    label = { Text(if (row.isAvailable) "On" else "Off", fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onConfirmPublish(false) },
            enabled = !isMatchingImages && report.totalMenuItems > 0 && report.pricesRequiringReview == 0,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (darkTheme) StatusEmerald else StatusEmeraldLightText,
                contentColor = if (darkTheme) AcropinDeepInk else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("confirm_publish_menu_btn")
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Confirm & Publish Menu", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = { onConfirmPublish(true) }, modifier = Modifier.fillMaxWidth(),
            enabled = !isMatchingImages && report.totalMenuItems > 0 && report.pricesRequiringReview == 0) {
            Text("Replace whole menu")
        }
    }
}

@Composable
private fun SummaryMetricChip(
    label: String,
    value: String,
    alert: Boolean = false,
    good: Boolean = false
) {
    val bg = when {
        alert -> StatusRose.copy(alpha = 0.14f)
        good -> StatusEmerald.copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        alert -> StatusRose
        good -> StatusEmeraldLightText
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(shape = RoundedCornerShape(50), color = bg) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditImportedRowDialog(
    row: ImportedMenuRow,
    currency: String,
    onDismiss: () -> Unit,
    onSave: (ImportedMenuRow) -> Unit,
    onRemove: () -> Unit
) {
    var name by remember { mutableStateOf(row.itemName) }
    var category by remember { mutableStateOf(row.category) }
    var variant by remember { mutableStateOf(row.variant) }
    var priceText by remember { mutableStateOf(row.price?.let { if (it % 1.0 == 0.0) it.toInt().toString() else "%.2f".format(it) }.orEmpty()) }
    var dietary by remember { mutableStateOf(row.dietaryType) }
    var available by remember { mutableStateOf(row.isAvailable) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit imported dish", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(name, { name = it; error = null }, label = { Text("Dish name") }, singleLine = true)
                OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true)
                OutlinedTextField(variant, { variant = it }, label = { Text("Variant (e.g. Regular, Half, Full)") }, singleLine = true)
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("Price ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MenuDietaryType.entries.forEach { d ->
                        FilterChip(
                            selected = dietary == d,
                            onClick = { dietary = d },
                            label = { Text(d.displayLabel, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Available", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = available, onCheckedChange = { available = it })
                }
                error?.let { Text(it, color = StatusRose, style = MaterialTheme.typography.labelSmall) }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedPrice = StructuredMenuImporter.parsePrice(priceText)
                if (name.isBlank()) { error = "Dish name is required"; return@Button }
                if (parsedPrice == null) { error = "Enter a valid price greater than 0"; return@Button }
                onSave(
                    row.copy(
                        itemName = name.trim(),
                        category = category.trim().ifBlank { "Other" },
                        variant = variant.trim().ifBlank { "Regular" },
                        price = parsedPrice,
                        dietaryType = dietary,
                        isAvailable = available,
                        validationIssue = null
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onRemove) { Text("Remove", color = StatusRose) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

private fun openChatGptExternal(context: Context): Boolean = runCatching {
    val chatGptIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chatGptIntent)
}.isSuccess

private suspend fun readDocumentBytesBounded(
    context: Context,
    uri: Uri
): Triple<ByteArray, String?, String?> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri)
    val fileName = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()
    val stream = resolver.openInputStream(uri) ?: throw IllegalArgumentException("Could not open selected file.")
    val bytes = stream.use { input ->
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            if (out.size() + n > StructuredMenuImporter.MAX_FILE_BYTES) {
                throw IllegalArgumentException("Choose a file under 2 MB.")
            }
            out.write(buf, 0, n)
        }
        out.toByteArray()
    }
    Triple(bytes, fileName, mime)
}
