package com.acropin.owner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.acropin.owner.data.model.MenuItem
import com.acropin.owner.data.remote.FoodImageLibrary
import com.acropin.owner.data.remote.LibraryPhoto
import coil.compose.AsyncImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun MenuImportReviewDialog(
    items: List<MenuItem>,
    currency: String,
    onDismiss: () -> Unit,
    onConfirm: (List<MenuItem>) -> Unit
) {
    val dir = androidx.compose.ui.platform.LocalContext.current.cacheDir
    val scope = rememberCoroutineScope()
    var suggestions by remember(items) { mutableStateOf<Map<Int, LibraryPhoto>>(emptyMap()) }
    var selected by remember(items) { mutableStateOf(emptySet<Int>()) }
    var isSearching by remember(items) { mutableStateOf(false) }
    var searchStatus by remember(items) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Review before adding", fontWeight = FontWeight.Bold)
                Text("${items.size} dishes · prices from your JSON", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (items.any { it.imageUrl.isBlank() }) {
                    OutlinedButton(
                        enabled = !isSearching,
                        onClick = {
                            isSearching = true
                            searchStatus = "Finding library photos…"
                            scope.launch {
                                try {
                                    val photos = loadLibraryPhotos(dir).getOrThrow()
                                    suggestions = FoodImageLibrary.suggestPhotos(items, photos)
                                    selected = selected.intersect(suggestions.keys)
                                    searchStatus = if (suggestions.isEmpty()) {
                                        "No approved reusable photos matched your dishes."
                                    } else {
                                        "Select any watermarked library photos you want to add."
                                    }
                                } catch (error: CancellationException) {
                                    throw error
                                } catch (_: Exception) {
                                    searchStatus = "The library is unavailable. You can still add your dishes."
                                } finally {
                                    isSearching = false
                                }
                            }
                        }
                    ) { Text("Find photos for dishes without one") }
                    searchStatus?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                items.forEachIndexed { index, item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                                Text(item.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                suggestions[index]?.let { photo ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Checkbox(
                                            checked = index in selected,
                                            onCheckedChange = { checked ->
                                                selected = if (checked) selected + index else selected - index
                                            },
                                            modifier = Modifier.semantics { contentDescription = "Use library photo for ${item.name}" }
                                        )
                                        AsyncImage(model = photo.url, contentDescription = photo.name, modifier = Modifier.size(42.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("$currency%.2f".format(item.price), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(items.mapIndexed { index, item ->
                    val photo = suggestions[index]?.takeIf { index in selected && item.imageUrl.isBlank() }
                    if (photo == null) item else item.copy(imageUrl = photo.url)
                })
            }) { Text("Add ${items.size} dishes") }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Go back") }
        }
    )
}
