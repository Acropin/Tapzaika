package com.acropin.owner.ui.screens

import android.graphics.Bitmap
import com.acropin.owner.data.model.QrCodeGenerator
import com.acropin.owner.data.model.QrErrorCorrectionLevel
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.acropin.owner.data.qr.PayLater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun RotatingApprovalDialog(businessSlug: String, secret: String, expiresAt: Long, tables: List<String>, onManageOrders: () -> Unit, onDismiss: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var selected by remember(businessSlug, tables) { mutableStateOf(tables.singleOrNull()) }
    var expanded by remember { mutableStateOf(false) }
    val table = selected
    var qr by remember(businessSlug, table, secret) { mutableStateOf<Bitmap?>(null) }
    var seconds by remember(businessSlug) { mutableIntStateOf(0) }
    var error by remember(businessSlug) { mutableStateOf<String?>(null) }
    var retry by remember(businessSlug) { mutableIntStateOf(0) }

    LaunchedEffect(businessSlug, lifecycle, retry, secret, table, expiresAt) {
        if (table == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            error = null
            try {
                while (true) {
                    val now = System.currentTimeMillis()
                    check(now < expiresAt)
                    val end = minOf(expiresAt, (now / PayLater.STEP + 1) * PayLater.STEP)
                    val image = withContext(Dispatchers.Default) {
                        approvalBitmap(PayLater.payload(secret, businessSlug, table, now))
                    }
                    while (true) {
                        val remaining = end - System.currentTimeMillis()
                        if (remaining !in 1L..PayLater.STEP) break
                        seconds = ((remaining + 999) / 1000).toInt()
                        qr = image
                        delay(minOf(1000L, remaining))
                    }
                    qr = null
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (problem: Exception) {
                error = "Sign in again to enable Pay Later or approve manually."
            } finally {
                qr = null
            }
        }
    }

    AlertDialog(
        modifier = Modifier.testTag("approve_qr_dialog"),
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Approve QR") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("One scan approves one new order. Cash is still due.")
                Box {
                    OutlinedButton(onClick = { expanded = true }, enabled = tables.isNotEmpty()) {
                        Text(table ?: if (tables.isEmpty()) "No tables configured" else "Choose table")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = MaterialTheme.colorScheme.surface) {
                        tables.forEach { number ->
                            DropdownMenuItem(text = { Text(number) }, onClick = { selected = number; expanded = false })
                        }
                    }
                }
                val image = qr
                if (image != null) {
                    Text("New code in ${seconds}s")
                    Image(
                        painter = remember(image) {
                            BitmapPainter(image.asImageBitmap(), filterQuality = FilterQuality.None)
                        },
                        contentDescription = "Customer order approval QR",
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).testTag("rotating_approval_qr")
                    )
                } else if (error != null) {
                    Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { retry++ }) { Text("Try again") }
                } else if (table != null) {
                    CircularProgressIndicator()
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = onManageOrders, modifier = Modifier.testTag("manage_pending_orders")) { Text("Manage pending orders") } }
    )
}


private fun approvalBitmap(token: String): Bitmap {
    val matrix = QrCodeGenerator.encode(token, QrErrorCorrectionLevel.M)
    val margin = 4
    val width = matrix.size + 2 * margin
    val pixels = IntArray(width * width) { android.graphics.Color.WHITE }
    for (y in 0 until matrix.size) for (x in 0 until matrix.size) {
        if (matrix[x, y]) pixels[(y + margin) * width + x + margin] = android.graphics.Color.BLACK
    }
    return Bitmap.createBitmap(pixels, width, width, Bitmap.Config.ARGB_8888)
}
