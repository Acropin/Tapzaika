package com.acropin.owner.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.acropin.owner.data.remote.FoodImageLibrary
import com.acropin.owner.data.remote.LibraryPhoto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

@Composable
internal fun FoodImagePicker(
    initialSearch: String,
    selectionLabel: String,
    onSelect: (LibraryPhoto) -> Unit,
    onDismiss: () -> Unit
) {
    val dir = androidx.compose.ui.platform.LocalContext.current.cacheDir
    var search by remember { mutableStateOf(initialSearch.take(120)) }
    val query = search.trim()
    var result by remember { mutableStateOf<Result<List<LibraryPhoto>>?>(null) }
    var loading by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        result = null
        if (query.length < 2) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        delay(350)
        try {
            result = loadLibraryPhotos(dir, query)
        } finally {
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tapzaika food image library") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it.take(120) },
                    label = { Text("Dish name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Approved public CC0 library photos are shown. Your existing custom photo is never overwritten.", style = MaterialTheme.typography.bodySmall)
                val photos = result?.getOrNull()
                when {
                    query.length < 2 -> Text("Enter at least two letters to find a dish photo.")
                    loading -> Text("Searching for photos…")
                    photos == null -> Text("The library is unavailable. Try again later or use your own photo.")
                    photos.isEmpty() -> Text("No approved reusable photos found for this dish.")
                    else -> LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                        items(photos.take(20), key = { it.url }) { photo ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = photo.url,
                                    contentDescription = photo.name,
                                    modifier = Modifier.size(48.dp),
                                    contentScale = ContentScale.Crop
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(photo.name)
                                    Text(
                                        photo.license,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { onSelect(photo) }) { Text(selectionLabel) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

internal suspend fun loadLibraryPhotos(dir: java.io.File, query: String = ""): Result<List<LibraryPhoto>> =
    try {
        Result.success(FoodImageLibrary.findPhotos(dir, query))
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error)
    }
