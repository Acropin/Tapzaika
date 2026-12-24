package com.acropin.owner.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acropin.owner.data.model.Order
import com.acropin.owner.data.model.OrderStatus
import com.acropin.owner.data.model.PaymentState
import com.acropin.owner.data.model.StaffMember
import com.acropin.owner.data.model.DiningTable
import com.acropin.owner.ui.QrApprovalState
import com.acropin.owner.ui.components.AcropinFastSwitch
import com.acropin.owner.ui.theme.*

@Composable
internal fun ApproveQrDialog(
    pendingOrders: List<Order>,
    approvals: Map<String, QrApprovalState>,
    tables: List<DiningTable>,
    currencySymbol: String,
    darkTheme: Boolean,
    onApproveOrder: (Order) -> Unit,
    onApproveCashOrder: (Order) -> Unit = {},
    onInspectOrder: (Order) -> Unit,
    onDismiss: () -> Unit,
    approvalSlug: String? = null,
    payLaterSecret: String? = null,
    sessionExpiry: Long = 0
) {
    var showCode by remember(approvalSlug) { mutableStateOf(approvalSlug != null && payLaterSecret != null) }
    if (showCode && approvalSlug != null && payLaterSecret != null) {
        RotatingApprovalDialog(approvalSlug, payLaterSecret, sessionExpiry, tables.map { it.tableNumber }.distinct(), { showCode = false }, onDismiss)
        return
    }
    val cardSurface = if (darkTheme) AcropinDarkCard else Color(0xFFFDFBF7)
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val primaryActionColor = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val primaryActionBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val primaryActionContent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val primaryIconTint = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreySlatePrimary
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    AlertDialog(
        modifier = Modifier.testTag("approve_qr_dialog"),
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = null,
                        tint = primaryIconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column {
                    Text(
                        text = "Approve QR Orders",
                        fontFamily = ManropeFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = textPrimary
                    )
                    Text(
                        text = "${pendingOrders.size} awaiting check-in · 10s rotating QR",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (approvalSlug != null && payLaterSecret != null) {
                    OutlinedButton(
                        onClick = { showCode = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rotating_approval_qr_card")
                    ) { Text("Show 10-second checkout QR") }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rotating_approval_qr_signin_notice")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "10-second rotating approval QR",
                                fontFamily = ManropeFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = textPrimary
                            )
                            Text(
                                text = "Sign in with your Google owner account in Settings to show the 10-second rotating QR that lets customers approve an order.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                    }
                }
                if (pendingOrders.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = null,
                                tint = primaryIconTint,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "No pending orders awaiting approval",
                                fontFamily = ManropeFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = textPrimary
                            )
                            Text(
                                text = "Show the 10-second rotating QR so guests can approve an order at the counter.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                    }
                } else {
                    pendingOrders.forEach { order ->
                        val approval = approvals[order.id]
                        val submitting = approval == QrApprovalState.Submitting
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardSurface,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("approve_qr_item_${order.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${order.tableNumber} • ${order.id}",
                                            fontFamily = ManropeFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${order.customerName} · ${order.items.size} items · $currencySymbol%.0f".format(order.totalAmount),
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (approval is QrApprovalState.Failed) {
                                    Text(text = approval.message, color = MaterialTheme.colorScheme.error)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (order.status == OrderStatus.RECEIVED) {
                                        Button(
                                            onClick = { onApproveOrder(order) },
                                            enabled = !submitting,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = primaryActionColor,
                                                contentColor = primaryActionContent
                                            ),
                                            border = BorderStroke(1.dp, primaryActionBorder),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("approve_qr_confirm_${order.id}")
                                        ) {
                                            Text(
                                                text = if (submitting) "Approving…" else "Approve QR",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onApproveCashOrder(order) },
                                            enabled = !submitting,
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, AcropinChampagneBorder),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("approve_qr_cash_${order.id}")
                                        ) {
                                            Text(
                                                text = "Cash Due",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (darkTheme) AcropinChampagneGoldLight else Color(0xFF92400E),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onInspectOrder(order) },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, cardBorder),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (order.paymentState == PaymentState.PENDING_VERIFICATION) "Verify" else "Details",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = textSecondary)
            }
        }
    )
}

@Composable
internal fun ManageStaffDialog(
    staffMembers: List<StaffMember>,
    allowStaffManualCash: Boolean,
    darkTheme: Boolean,
    onToggleManualCash: (Boolean) -> Unit,
    onAddStaff: (name: String, role: String, pin: String) -> Result<StaffMember>,
    onToggleStaffActive: (String) -> Unit,
    onRemoveStaff: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cardSurface = if (darkTheme) AcropinDarkCard else Color(0xFFFDFBF7)
    val cardBorder = if (darkTheme) AcropinDarkBorder else AcropinWarmBorder
    val buttonBg = if (darkTheme) AcropinHazyGreyFillDark else AcropinHazyGreyFillLight
    val buttonBorder = if (darkTheme) AcropinHazyGreyBorderDark else AcropinHazyGreyBorderLight
    val buttonContent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreyInkLight
    val accent = if (darkTheme) AcropinHazyGreyInkDark else AcropinHazyGreySlatePrimary
    val textPrimary = MaterialTheme.colorScheme.onSurface
    val textSecondary = MaterialTheme.colorScheme.onSurfaceVariant

    var showAddForm by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("Cashier") }
    var newPin by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        modifier = Modifier.testTag("manage_staff_dialog"),
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(buttonBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Groups,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column {
                    Text(
                        text = "Manage Staff",
                        fontFamily = ManropeFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = textPrimary
                    )
                    val activeCount = staffMembers.count { it.isActive }
                    Text(
                        text = "$activeCount on duty • ${staffMembers.size} total",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        color = textSecondary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showAddForm) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newName,
                                onValueChange = {
                                    newName = it
                                    formError = null
                                },
                                label = { Text("Staff name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("staff_name_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newRole,
                                    onValueChange = { newRole = it },
                                    label = { Text("Role") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("staff_role_input")
                                )
                                OutlinedTextField(
                                    value = newPin,
                                    onValueChange = { input ->
                                        if (input.length <= 4 && input.all { it.isDigit() }) {
                                            newPin = input
                                            formError = null
                                        }
                                    },
                                    label = { Text("4-digit PIN") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("staff_pin_input")
                                )
                            }
                            formError?.let { message ->
                                Text(
                                    text = message,
                                    color = StatusRose,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cardSurface,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "Staff cash PIN clearance",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = textPrimary
                            )
                            Text(
                                text = "Allow active staff to settle cash bills",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }
                        AcropinFastSwitch(
                            checked = allowStaffManualCash,
                            onCheckedChange = onToggleManualCash,
                            darkTheme = darkTheme,
                            modifier = Modifier.testTag("manage_staff_cash_switch")
                        )
                    }
                }

                staffMembers.forEach { member ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = cardSurface,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_card_${member.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (member.isActive) {
                                            accent.copy(alpha = 0.16f)
                                        } else {
                                            textSecondary.copy(alpha = 0.14f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = if (member.isActive) accent else textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = member.role,
                                    fontSize = 11.5.sp,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            AcropinFastSwitch(
                                checked = member.isActive,
                                onCheckedChange = { onToggleStaffActive(member.id) },
                                darkTheme = darkTheme
                            )

                            IconButton(
                                onClick = { onRemoveStaff(member.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Remove ${member.name}",
                                    tint = StatusRose,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (showAddForm) {
                Button(
                    onClick = {
                        val res = onAddStaff(newName, newRole, newPin)
                        res.onSuccess {
                            newName = ""
                            newRole = "Cashier"
                            newPin = ""
                            showAddForm = false
                            formError = null
                        }.onFailure { err ->
                            formError = err.message
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonBg,
                        contentColor = buttonContent
                    ),
                    border = BorderStroke(1.dp, buttonBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_staff_member_btn")
                ) {
                    Text("Save Staff", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { showAddForm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = buttonBg,
                        contentColor = buttonContent
                    ),
                    border = BorderStroke(1.dp, buttonBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_staff_member_btn")
                ) {
                    Text("Add Staff", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (showAddForm) {
                TextButton(
                    onClick = {
                        showAddForm = false
                        formError = null
                    }
                ) {
                    Text("Cancel", color = textSecondary)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Done", color = textSecondary)
                }
            }
        }
    )
}
