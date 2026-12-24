package com.acropin.owner.ui.screens

import android.content.ClipData
import android.content.Intent
import android.print.PrintAttributes
import android.print.PrintManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.acropin.owner.data.model.DiningTable
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

@Composable
internal fun TableQrActions(restaurant: String, table: DiningTable) {
    if (table.serverId.isNullOrBlank() || table.qrPayload.isBlank()) {
        Text("Connect to a saved restaurant table to download or print its QR code.")
        return
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val card = remember(restaurant, table) { TableQrPdf(restaurant, table) }
    var busy by remember { mutableStateOf(false) }
    fun message(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message("Could not export this table QR. Please try again.")
            } finally {
                busy = false
            }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) perform {
            withContext(Dispatchers.IO) {
                checkNotNull(context.contentResolver.openOutputStream(uri, "w")).use { card.write(it) }
            }
            message("Menu PDF saved")
        }
    }
    Text(
        text = "Static QR — print once and reuse anytime for this table.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("static_table_qr_notice")
    )
    Button(
        onClick = {
            try {
                save.launch(card.filename)
            } catch (_: android.content.ActivityNotFoundException) {
                message("No file picker available. Try Share PDF.")
            }
        },
        enabled = !busy,
        modifier = Modifier.fillMaxWidth().testTag("download_table_pdf")
    ) {
        Icon(Icons.Outlined.Download, null)
        Spacer(Modifier.width(8.dp))
        Text("Download PDF")
    }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        TextButton(enabled = !busy, onClick = {
            perform {
                val uri = withContext(Dispatchers.IO) {
                    val root = File(context.cacheDir, "table-pdfs")
                    val cutoff = System.currentTimeMillis() - 86_400_000L
                    root.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.deleteRecursively() }
                    val dir = File(root, UUID.randomUUID().toString())
                    check(dir.mkdirs())
                    val file = File(dir, card.filename)
                    file.outputStream().use { card.write(it) }
                    FileProvider.getUriForFile(context, "${context.packageName}.tablepdf", file)
                }
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newUri(context.contentResolver, card.filename, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share menu PDF"))
            }
        }) {
            Icon(Icons.Outlined.Share, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Share PDF")
        }
        TextButton(enabled = !busy, onClick = {
            perform {
                val manager = checkNotNull(context.getSystemService(PrintManager::class.java))
                manager.print(card.filename, TablePrintAdapter(card),
                    PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A6).build())
            }
        }) {
            Icon(Icons.Outlined.Print, null, Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Print")
        }
    }
}
