package com.acropin.owner.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.acropin.owner.data.remote.PhotoBoard
import com.acropin.owner.data.repository.AcropinRepository
import java.util.UUID
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody

private data class Selection(val uri: Uri, val id: String = UUID.randomUUID().toString())

@Composable
internal fun RestaurantPhotos(repo: AcropinRepository, slug: String) {
    var open by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }) { Text("Restaurant photos & charges") }
    if (!open) return
    val scope = rememberCoroutineScope()
    val launcher = androidx.compose.ui.platform.LocalUriHandler.current
    var phone by remember { mutableStateOf("") }
    val resolver = LocalContext.current.contentResolver
    var board by remember { mutableStateOf<PhotoBoard?>(null) }
    var name by remember { mutableStateOf("") }
    var dish by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf<String?>(null) }
    var files by remember { mutableStateOf(emptyList<Selection>()) }
    var message by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val retryTarget = retry
        files = if (retryTarget == null) uris.map { Selection(it) }
                else uris.take(1).map { Selection(it, retryTarget) }
        retry = null
    }
    fun choose() = picker.launch(arrayOf("image/jpeg", "image/png", "image/webp"))
    suspend fun reload() {
        board = repo.withPhotoApi(slug) { api, token -> api.photos(token, slug) }
    }
    fun runAction(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        scope.launch {
            try {
                block()
                reload()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = if (e is java.io.IOException) e.message ?: "Please retry." else "Check your selection and retry."
            } finally { busy = false }
        }
    }
    LaunchedEffect(Unit) { runAction {} }
    LaunchedEffect(board?.pending, busy) {
        if (!busy && (board?.pending ?: 0) > 0) {
            delay(5000)
            runAction {}
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) open = false },
        title = { Text("Restaurant photos") },
        confirmButton = { TextButton(enabled = !busy, onClick = { open = false }) { Text("Close") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { runAction {} }) { Text("Refresh") } },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text(message.ifEmpty { if (busy) "Updating…" else slug }) }
                val state = board ?: return@LazyColumn
                item {
                    OutlinedTextField(name, { name = it.take(100) }, label = { Text("Dish name") }, singleLine = true)
                    TextButton(enabled = name.isNotBlank() && !busy, onClick = {
                        runAction {
                            repo.withPhotoApi(slug) { api, token -> api.requestDish(token, slug, mapOf("name" to name.trim())) }
                            name = ""
                            message = "Dish name submitted."
                        }
                    }) { Text("Request a dish photo") }
                    if (state.requests.isNotEmpty()) Text("Recent requests · " + state.requests.joinToString())
                    Text("For free CC0 photos, use Find a photo in the library in the dish editor.")
                }
                if (state.paid) item {
                    Text("Private photos · ₹1 per successful upload, including AI enhancement, crop, resize and compression. New uploads are billed again. Max 2.2 MB each.")
                    Box {
                        TextButton(enabled = !busy, onClick = { expanded = true }) {
                            Text(state.dishes.find { it.id == dish }?.name ?: "Select a dish")
                        }
                        DropdownMenu(expanded, { expanded = false }) {
                            state.dishes.forEach { d ->
                                DropdownMenuItem(text = { Text(d.name) }, onClick = {
                                    dish = d.id; files = emptyList(); expanded = false
                                })
                            }
                        }
                    }
                    OutlinedButton(enabled = dish.isNotBlank() && !busy, onClick = { choose() }) { Text("Choose photos") }
                    Text("${files.size} selected · ₹${files.size} if successful · Estimated ${state.estimate(files.size)}s")
                    Button(enabled = files.isNotEmpty() && !busy, onClick = {
                        runAction {
                            for (file in files) {
                                val body = withContext(Dispatchers.IO) {
                                    val type = requireNotNull(resolver.getType(file.uri))
                                    val out = ByteArrayOutputStream()
                                    requireNotNull(resolver.openInputStream(file.uri)).use { stream ->
                                        val buffer = ByteArray(8192)
                                        while (true) {
                                            val n = stream.read(buffer)
                                            if (n < 0) break
                                            if (out.size() + n > 2200000) throw java.io.IOException("Maximum 2.2 MB per photo.")
                                            out.write(buffer, 0, n)
                                        }
                                    }
                                    out.toByteArray().toRequestBody(type.toMediaType())
                                }
                                repo.withPhotoApi(slug) { api, token -> api.uploadPhoto(token, slug, file.id, dish, body) }
                                files = files.drop(1)
                            }
                        }
                    }) { Text("Process photos") }
                }
                item {
                    val queueEntries = state.jobs.map { job ->
                        com.acropin.owner.data.model.PhotoJobBillingEntry(
                            jobId = job.id,
                            dishId = job.dish,
                            status = com.acropin.owner.data.model.PhotoProcessingStatus.fromRaw(job.status),
                            isPaid = job.paidAt != null
                        )
                    }
                    val queueSummary = com.acropin.owner.data.model.PhotoQueueSummary.fromJobs(
                        jobs = queueEntries,
                        observedSecondsPerJob = state.seconds.coerceAtLeast(5)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (queueSummary.total > 0) {
                            Text(
                                "Processing restaurant photos",
                                style = MaterialTheme.typography.titleSmall
                            )
                            LinearProgressIndicator(
                                progress = { queueSummary.progressFraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "Completed: ${queueSummary.completed}/${queueSummary.total} · Processing: ${queueSummary.processing} · Failed: ${queueSummary.failed} · Remaining: ${queueSummary.remaining}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (queueSummary.remaining > 0) {
                                Text(
                                    "Estimated remaining time: ${queueSummary.estimatedMinMinutes}–${queueSummary.estimatedMaxMinutes} min (depends on queue load)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                "Current unpaid successful cost: ${com.acropin.owner.data.model.MenuBillingCalculator.formatInrFromPaise(queueSummary.currentCostPaise)}",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Text("Total billed: ${com.acropin.owner.data.model.MenuBillingCalculator.formatInrFromPaise(state.totalPaise)}")
                    }
                }
                if (state.jobs.any { it.status == "Completed" && it.paidAt == null }) item {
                    OutlinedTextField(phone, { phone = it.filter(Char::isDigit).take(10) },
                        label = { Text("Mobile number for verification") }, singleLine = true)
                    Text("After payment, return here and tap Verify. Restaurant subscription billing is separate from customer order Cashfree payments.")
                }
                items(state.jobs, key = { it.id }) { job ->
                    val d = state.dishes.find { it.id == job.dish }
                    Text("${d?.name ?: job.dish} · ${job.id.take(8)} · ${job.status} · ₹${job.paise / 100}")
                    if (job.status == "Completed" && job.paidAt == null) {
                        Row {
                            TextButton(enabled = !busy && phone.matches(Regex("[6-9][0-9]{9}")), onClick = {
                                runAction {
                                    val checkout = repo.withPhotoApi(slug) { api, token ->
                                        api.photoPayment(token, slug, "checkout", mapOf("jobId" to job.id, "phone" to phone))
                                    }
                                    checkout.checkoutUrl?.let {
                                        val url = Uri.parse(it)
                                        require(url.scheme == "https" && url.host in setOf("payments.cashfree.com","payments-test.cashfree.com"))
                                        launcher.openUri(it)
                                    }
                                }
                            }) { Text("Pay ₹1") }
                            TextButton(enabled = !busy, onClick = {
                                runAction {
                                    val result = repo.withPhotoApi(slug) { api, token ->
                                        api.photoPayment(token, slug, "verify", mapOf("jobId" to job.id))
                                    }
                                    message = if (result.paid) "Paid" else "Payment pending."
                                }
                            }) { Text("Verify") }
                        }
                    } else if (job.status == "Completed" && d != null) {
                        val assigned = d.image.endsWith("/${job.id}.webp")
                        TextButton(enabled = !busy && !assigned, onClick = {
                            runAction {
                                repo.withPhotoApi(slug) { api, token ->
                                    api.assignPhoto(token, slug, mapOf("dishId" to job.dish, "jobId" to job.id))
                                }
                                repo.refreshLiveMenu().getOrThrow()
                            }
                        }) { Text(if (assigned) "On menu" else "Show on QR menu") }
                    }
                    if (job.status == "Failed" && state.paid && d != null) {
                        TextButton(enabled = !busy, onClick = { dish = job.dish; retry = job.id; files = emptyList(); choose() }) {
                            Text("Retry with the same photo")
                        }
                    }
                }
            }
        }
    )
}
