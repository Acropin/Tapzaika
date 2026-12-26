package com.acropin.owner.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.ui.AcropinOwnerViewModel
import com.acropin.owner.ui.components.LocalAcropinBottomClearance
import com.acropin.owner.ui.components.LocalAcropinTopClearance
import com.acropin.owner.ui.components.QrCodeView
import com.acropin.owner.ui.theme.*

@Composable
fun TablesScreen(
    viewModel: AcropinOwnerViewModel,
    darkTheme: Boolean = false,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }
    val tables by viewModel.tables.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    LaunchedEffect(session, settings.restaurantId, settings.serverBaseUrl) { viewModel.refreshTables() }
    val showAddTableDialog by viewModel.showAddTableDialog.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedTableNumberForQr by remember(session.authToken, settings.restaurantId, settings.serverBaseUrl) { mutableStateOf<String?>(null) }
    val selectedTableForQr = remember(tables, selectedTableNumberForQr) {
        tables.firstOrNull { it.tableNumber == selectedTableNumberForQr }
    }

    // Dynamic Color Palette aligned with Acropin Design System
    val screenBg = MaterialTheme.colorScheme.background
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder

    // Hero banner colors
    val heroBorder = if (darkTheme) AcropinIndigoDarkBorder else AcropinIndigoBorder
    val heroGradient = if (darkTheme) {
        listOf(Color(0xFF141B2E), Color(0xFF19233D), Color(0xFF202D4F))
    } else {
        listOf(Color(0xFFFFFFFF), Color(0xFFF6F8FE), Color(0xFFE7EDFC))
    }
    val heroTitle = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val heroSubtitle = if (darkTheme) Color(0xFFC7D5FA) else AcropinInkMuted
    val heroSquircleBg = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo
    val heroSquircleIconTint = if (darkTheme) AcropinIndigoDeep else Color.White

    // Configured tables header
    val headerIconTint = if (darkTheme) AcropinElectricMint else AcropinForest
    val addBtnBg = if (darkTheme) AcropinElectricMint else AcropinForest
    val addBtnContent = if (darkTheme) AcropinForestDeep else Color.White

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(screenBg)
            .testTag("tables_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = LocalAcropinTopClearance.current + 10.dp,
                bottom = LocalAcropinBottomClearance.current
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (onBack != null) {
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
                                .testTag("tables_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Settings",
                                tint = textPrimary
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tables & QR Ordering",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "${tables.size} configured tables",
                                style = MaterialTheme.typography.bodySmall,
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // 1. Hero Banner: Tapzaika Table QR Ordering
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tables_hero_banner"),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, heroBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(heroGradient))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(heroSquircleBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = "QR Menu Ordering",
                                        tint = heroSquircleIconTint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "Tapzaika Table QR Ordering",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = heroTitle
                                    )
                                    Text(
                                        text = "Instant mobile QR ordering for your guests. No app download needed.",
                                        fontSize = 12.sp,
                                        color = heroSubtitle,
                                        lineHeight = 16.5.sp
                                    )
                                }
                            }

                            QrTableHeroIllustration(darkTheme = darkTheme)
                        }
                    }
                }
            }

            // 2. Section Header: Configured Tables (count) + Add Table Button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TableWithChairsIcon(
                            modifier = Modifier.size(24.dp),
                            tint = headerIconTint
                        )
                        Text(
                            text = "Configured Tables (${tables.size})",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }

                    Button(
                        onClick = { viewModel.openAddTableDialog() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = addBtnBg,
                            contentColor = addBtnContent
                        ),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_table_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = addBtnContent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Add Table",
                            color = addBtnContent,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // 3. Tables List
            items(tables, key = { it.tableNumber }) { table ->
                TableCard(
                    table = table,
                    onActiveChange = { viewModel.setTableActive(table, it) },
                    onViewQr = { selectedTableNumberForQr = table.tableNumber },
                    darkTheme = darkTheme
                )
            }
        }

        // Dialog: Add Dining Table & QR Link
        if (showAddTableDialog) {
            AddTableDialog(
                onConfirm = { tableNum, zone, cap ->
                    viewModel.saveTable(tableNum, zone, cap)
                },
                onDismiss = { viewModel.closeAddTableDialog() },
                darkTheme = darkTheme
            )
        }

        // Dialog: QR Ordering Link Viewer
        if (selectedTableForQr != null) {
            val table = selectedTableForQr
            AlertDialog(
                onDismissRequest = { selectedTableNumberForQr = null },
                title = {
                    Text(
                        text = "${table.tableNumber} QR Ordering Link",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = textPrimary
                    )
                },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            QrCodeView(
                                payload = table.qrPayload,
                                contentDescriptionText = "${table.tableNumber} QR ordering code",
                                modifier = Modifier
                                    .size(164.dp)
                                    .testTag("table_qr_code_view")
                            )
                        }
                        Text("Zone: ${table.zone} • Capacity: ${table.capacity} Guests",
                            fontSize = 12.sp, color = textSecondary)
                        key(table.serverId, table.qrPayload) {
                            TableQrActions(settings.name, table)
                        }
                        Text(
                            text = "Menu link",
                            fontSize = 12.sp,
                            color = textSecondary,
                            fontWeight = FontWeight.Medium
                        )
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (darkTheme) Color(0xFF111319) else Color(0xFFF8F7F4),
                            border = BorderStroke(1.dp, if (darkTheme) Color(0xFF2B3240) else Color(0xFFE5E1D8))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = table.qrPayload,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("table_qr_payload_text"),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    color = if (darkTheme) Color(0xFF34D399) else Color(0xFF059669)
                                )
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Ordering URL", table.qrPayload))
                                        viewModel.showMessage("Link copied to clipboard")
                                    },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Link",
                                        tint = textSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                    }
                },
                confirmButton = {
                    Button(
                        onClick = { selectedTableNumberForQr = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = addBtnBg,
                            contentColor = addBtnContent
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Done", color = addBtnContent, fontWeight = FontWeight.Bold)
                    }
                },
                containerColor = cardBg,
                shape = RoundedCornerShape(20.dp)
            )
        }
    }
}

@Composable
fun TableCard(
    table: DiningTable,
    onViewQr: () -> Unit,
    onActiveChange: (Boolean) -> Unit = {},
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cardBg = if (darkTheme) AcropinDarkCard else Color.White
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val textPrimary = if (darkTheme) TextPrimaryDark else AcropinDeepInk
    val textSecondary = if (darkTheme) TextSecondaryDark else AcropinInkMuted

    val iconBg = if (darkTheme) AcropinDarkInput else Color(0xFFF3F0E8)
    val iconTint = if (darkTheme) TextPrimaryDark else AcropinDeepInk

    val zoneBadgeBg = if (darkTheme) AcropinIndigoDarkTint else AcropinIndigoWash
    val zoneBadgeText = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo

    val seatsBadgeBg = if (darkTheme) AcropinDarkInput else AcropinWarmSurface
    val seatsBadgeContent = if (darkTheme) TextPrimaryDark else AcropinDeepInk

    val payloadBtnBg = if (darkTheme) AcropinDarkInput else Color.White
    val payloadBtnBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val payloadBtnIcon = if (darkTheme) AcropinElectricMint else AcropinForest
    val payloadBtnText = if (darkTheme) TextPrimaryDark else AcropinDeepInk

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("table_card_${table.tableNumber.replace(" ", "_")}"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    TableWithChairsIcon(
                        modifier = Modifier.size(32.dp),
                        tint = iconTint
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (table.active) Color(0xFF22C55E) else Color.Gray)
                        )
                        Text(
                            text = table.tableNumber,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = textPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = zoneBadgeBg
                        ) {
                            Text(
                                text = table.zone,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = zoneBadgeText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = if (table.active) "QR ordering active" else "QR ordering paused",
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = seatsBadgeBg
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = seatsBadgeContent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${table.capacity} Seats",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = seatsBadgeContent
                        )
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Allow QR orders", color = textPrimary)
                Switch(checked = table.active, onCheckedChange = onActiveChange)
            }
            Button(
                onClick = onViewQr,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("payload_qr_btn_${table.tableNumber.replace(" ", "_")}"),
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(containerColor = payloadBtnBg),
                border = BorderStroke(1.dp, payloadBtnBorder),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = null,
                        tint = payloadBtnIcon,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "QR Ordering Link",
                        color = payloadBtnText,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun TableWithChairsIcon(
    modifier: Modifier = Modifier,
    tint: Color = Color(0xFF0D6832)
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 2.dp.toPx()
        val w = size.width
        val h = size.height

        val tableTopY = h * 0.48f
        val tableLeft = w * 0.22f
        val tableRight = w * 0.78f

        val legLeftX = w * 0.35f
        val legRightX = w * 0.65f
        val legBottomY = h * 0.82f

        drawLine(
            color = tint,
            start = Offset(tableLeft, tableTopY),
            end = Offset(tableRight, tableTopY),
            strokeWidth = strokeWidth * 1.25f,
            cap = StrokeCap.Round
        )

        drawLine(
            color = tint,
            start = Offset(legLeftX, tableTopY),
            end = Offset(legLeftX, legBottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(legRightX, tableTopY),
            end = Offset(legRightX, legBottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val chairLBackX = w * 0.12f
        val chairLSeatX = w * 0.24f
        val chairSeatY = h * 0.58f
        val chairBackTopY = h * 0.32f
        val chairLegBottomY = h * 0.82f

        drawLine(
            color = tint,
            start = Offset(chairLBackX, chairBackTopY),
            end = Offset(chairLBackX, chairLegBottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(chairLBackX, chairSeatY),
            end = Offset(chairLSeatX, chairSeatY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val chairRBackX = w * 0.88f
        val chairRSeatX = w * 0.76f

        drawLine(
            color = tint,
            start = Offset(chairRBackX, chairBackTopY),
            end = Offset(chairRBackX, chairLegBottomY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
        drawLine(
            color = tint,
            start = Offset(chairRBackX, chairSeatY),
            end = Offset(chairRSeatX, chairSeatY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun QrTableHeroIllustration(
    darkTheme: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ambientGlowColor = if (darkTheme) Color(0xFF1E2B50).copy(alpha = 0.65f) else Color(0xFFD6E0FA).copy(alpha = 0.8f)
    val rayColor = if (darkTheme) AcropinLuminousIndigo else AcropinIndigo

    Box(
        modifier = modifier.size(92.dp, 82.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(ambientGlowColor)
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeW = 2.dp.toPx()
            drawLine(
                color = rayColor,
                start = Offset(size.width * 0.38f, size.height * 0.16f),
                end = Offset(size.width * 0.38f, size.height * 0.25f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            drawLine(
                color = rayColor,
                start = Offset(size.width * 0.26f, size.height * 0.24f),
                end = Offset(size.width * 0.33f, size.height * 0.29f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        Surface(
            modifier = Modifier
                .size(46.dp, 54.dp)
                .graphicsLayer {
                    rotationZ = 12f
                }
                .shadow(if (darkTheme) 6.dp else 4.dp, RoundedCornerShape(10.dp)),
            shape = RoundedCornerShape(10.dp),
            color = if (darkTheme) Color(0xFFF8FAFC) else Color.White,
            border = BorderStroke(1.dp, if (darkTheme) Color(0xFF334155) else Color(0xFFE2E8F0))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCode2,
                    contentDescription = null,
                    tint = Color(0xFF0F172A),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "QR",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A),
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun AddTableDialog(
    onConfirm: (tableNum: String, zone: String, capacity: Int) -> Unit,
    onDismiss: () -> Unit,
    darkTheme: Boolean = false
) {
    var tableNumber by remember { mutableStateOf("") }
    var zone by remember { mutableStateOf("Indoor Dining") }
    var capacityText by remember { mutableStateOf("4") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val zones = listOf("Indoor Dining", "Outdoor Patio", "VIP Lounge", "Bar Counter")

    val cardBg = if (darkTheme) Color(0xFF171A21) else Color.White
    val textPrimary = if (darkTheme) Color(0xFFF9FAFB) else AcropinHazyGreyInkLight
    val textSecondary = if (darkTheme) Color(0xFF9CA3AF) else Color(0xFF78716C)
    val inputBg = if (darkTheme) Color(0xFF111319) else Color(0xFFF8F7F4)
    val inputBorder = if (darkTheme) Color(0xFF2B3240) else Color(0xFFE5E1D8)
    val btnBg = if (darkTheme) AcropinBrandGreenDark else AcropinBrandGreen

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Add Table",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = tableNumber,
                    onValueChange = { tableNumber = it; errorText = null },
                    label = { Text("Table Identifier *") },
                    placeholder = { Text("e.g. Table 15 or Booth 3") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = if (darkTheme) Color(0xFF4ADE80) else Color(0xFF0B5D39),
                        unfocusedBorderColor = inputBorder,
                        focusedContainerColor = inputBg,
                        unfocusedContainerColor = inputBg,
                        focusedLabelColor = if (darkTheme) Color(0xFF4ADE80) else Color(0xFF0B5D39),
                        unfocusedLabelColor = textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("table_num_input")
                )

                OutlinedTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it },
                    label = { Text("Seating Capacity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = textPrimary,
                        unfocusedTextColor = textPrimary,
                        focusedBorderColor = if (darkTheme) Color(0xFF4ADE80) else Color(0xFF0B5D39),
                        unfocusedBorderColor = inputBorder,
                        focusedContainerColor = inputBg,
                        unfocusedContainerColor = inputBg,
                        focusedLabelColor = if (darkTheme) Color(0xFF4ADE80) else Color(0xFF0B5D39),
                        unfocusedLabelColor = textSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Dining Zone",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        zones.take(2).forEach { z ->
                            val selected = zone == z
                            FilterChip(
                                selected = selected,
                                onClick = { zone = z },
                                label = { Text(z, fontSize = 11.sp) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (darkTheme) AcropinBrandGreenDark else AcropinBrandGreen,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        zones.drop(2).forEach { z ->
                            val selected = zone == z
                            FilterChip(
                                selected = selected,
                                onClick = { zone = z },
                                label = { Text(z, fontSize = 11.sp) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = if (darkTheme) AcropinBrandGreenDark else AcropinBrandGreen,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                errorText?.let { message ->
                    Text(message, color = Color(0xFFDC2626), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (tableNumber.isBlank()) {
                        errorText = "Please enter a table identifier"
                        return@Button
                    }
                    val cap = capacityText.toIntOrNull() ?: 4
                    onConfirm(tableNumber.trim(), zone, cap)
                },
                colors = ButtonDefaults.buttonColors(containerColor = btnBg),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("save_table_btn")
            ) {
                Text("Save Table", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = textSecondary)
            }
        },
        containerColor = cardBg,
        shape = RoundedCornerShape(20.dp)
    )
}
