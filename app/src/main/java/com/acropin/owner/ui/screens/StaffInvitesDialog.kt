package com.acropin.owner.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Switch
import com.acropin.owner.data.remote.ApiClient
import com.acropin.owner.data.remote.StaffInviteApi
import com.acropin.owner.data.remote.StaffInviteRequest
import com.acropin.owner.data.remote.StaffRosterEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import retrofit2.HttpException

@Composable
internal fun StaffInvitesDialog(baseUrl: String, slug: String, auth: String, onDismiss: () -> Unit) {
    val api = remember(baseUrl) { runCatching { ApiClient.createStaffInviteService(baseUrl) }.getOrNull() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var entries by remember { mutableStateOf<List<StaffRosterEntry>>(emptyList()) }
    var link by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("kitchen") }
    var canManageStock by remember { mutableStateOf(false) }
    var canCancelCooked by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var removal by remember { mutableStateOf<StaffRosterEntry?>(null) }

    fun run(action: suspend (StaffInviteApi) -> Unit) {
        if (busy) return
        if (api == null || slug.isBlank() || auth.isBlank()) {
            error = "Connect a restaurant and sign in as its owner."
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                action(api)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: HttpException) {
                error = if (failure.code() == 403) "This restaurant requires owner access."
                    else "Could not complete that action. Refresh the staff list and try again."
            } catch (_: Exception) {
                error = "The staff service is unavailable. Try again."
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(Unit) { run { entries = it.list(auth, slug).entries } }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Staff invitations") }, text = {
        Column(
            modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(name, { name = it.take(80) }, label = { Text("Staff name") }, singleLine = true)
            OutlinedTextField(email, { email = it.take(254) }, label = { Text("Invited Google email") }, singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(role == "kitchen", {
                    role = "kitchen"
                    canManageStock = false
                    canCancelCooked = false
                }, { Text("Kitchen") })
                FilterChip(role == "waiter", { role = "waiter" }, { Text("Waiter") })
            }
            if (role == "waiter") {
                Text("Waiter permissions")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Manage menu stock", modifier = Modifier.weight(1f))
                    Switch(checked = canManageStock, onCheckedChange = { canManageStock = it }, enabled = !busy)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Cancel cooking/ready dishes", modifier = Modifier.weight(1f))
                    Switch(checked = canCancelCooked, onCheckedChange = { canCancelCooked = it }, enabled = !busy)
                }
            }
            Button(enabled = !busy && name.isNotBlank() && email.contains('@'), onClick = {
                val request = StaffInviteRequest(
                    name = name.trim(),
                    email = email.trim(),
                    role = role,
                    canManageStock = role == "waiter" && canManageStock,
                    canCancelCooked = role == "waiter" && canCancelCooked
                )
                run {
                    link = it.invite(auth, slug, request).url
                    name = ""
                    email = ""
                    canManageStock = false
                    canCancelCooked = false
                    entries = it.list(auth, slug).entries
                }
            }) { Text("Create invite") }
            link?.let { url ->
                TextButton(onClick = {
                    val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                    context.startActivity(Intent.createChooser(share, "Share staff invite"))
                }) { Text("Share private invite") }
            }
            TextButton(enabled = !busy, onClick = { run { entries = it.list(auth, slug).entries } }) {
                Text("Refresh staff list")
            }
            entries.forEach { entry ->
                Text("${entry.name} · ${entry.role} · ${entry.status}")
                if (entry.status == "active" && entry.role == "waiter") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Manage menu stock")
                        Switch(
                            checked = entry.canManageStock,
                            enabled = !busy,
                            onCheckedChange = { enabled ->
                                run {
                                    it.updatePermissions(
                                        auth, slug, entry.id,
                                        com.acropin.owner.data.remote.StaffPermissionUpdateRequest(
                                            canManageStock = enabled,
                                            canCancelCooked = entry.canCancelCooked
                                        )
                                    )
                                    entries = it.list(auth, slug).entries
                                }
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cancel cooking/ready dishes")
                        Switch(
                            checked = entry.canCancelCooked,
                            enabled = !busy,
                            onCheckedChange = { enabled ->
                                run {
                                    it.updatePermissions(
                                        auth, slug, entry.id,
                                        com.acropin.owner.data.remote.StaffPermissionUpdateRequest(
                                            canManageStock = entry.canManageStock,
                                            canCancelCooked = enabled
                                        )
                                    )
                                    entries = it.list(auth, slug).entries
                                }
                            }
                        )
                    }
                }
                if (entry.status == "pending" || entry.status == "active") {
                    TextButton(enabled = !busy, onClick = { removal = entry }) {
                        Text(if (entry.status == "pending") "Revoke invite" else "Remove access")
                    }
                }
            }
            error?.let { Text(it) }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } })
    removal?.let { entry ->
        AlertDialog(onDismissRequest = { removal = null },
            title = { Text("Remove access for ${entry.name}?") },
            confirmButton = { TextButton(onClick = {
                removal = null
                val kind = if (entry.status == "pending") "invites" else "memberships"
                run {
                    it.revoke(auth, slug, kind, entry.id)
                    link = null
                    entries = it.list(auth, slug).entries
                }
            }) { Text("Confirm") } },
            dismissButton = { TextButton(onClick = { removal = null }) { Text("Cancel") } })
    }
}


@Composable
internal fun LiveStaffDialog(
    baseUrl: String, slug: String, ownerToken: String?, cashAllowed: Boolean,
    onCashAllowed: (Boolean) -> Unit, onInvite: () -> Unit, onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // Never persist a PIN in saved state, preferences or the staff directory.
    var pin by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        modifier = Modifier.testTag("manage_staff_dialog"),
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Manage Staff") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ownerToken == null) {
                    Text("Connect your restaurant and enter its owner token to manage staff and cash access.")
                } else {
                    TextButton(onClick = onInvite, enabled = !busy, modifier = Modifier.testTag("staff_invites_open")) {
                        Text("Staff invitations")
                    }
                    Text("Allow cash collection on this device")
                    Switch(checked = cashAllowed, onCheckedChange = onCashAllowed, enabled = !busy)
                    Text("Set or replace the restaurant cash PIN for $slug.")
                    OutlinedTextField(
                        value = pin, enabled = !busy, singleLine = true,
                        onValueChange = { if (it.matches(Regex("[0-9]{0,6}"))) { pin = it; notice = null } },
                        label = { Text("New PIN (4 to 6 digits)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    OutlinedTextField(
                        value = confirmation, enabled = !busy, singleLine = true,
                        onValueChange = { if (it.matches(Regex("[0-9]{0,6}"))) { confirmation = it; notice = null } },
                        label = { Text("Confirm new PIN") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation()
                    )
                    if (confirmation.isNotEmpty() && confirmation != pin) Text("PINs do not match.")
                    notice?.let { Text(it) }
                }
            }
        },
        confirmButton = {
            if (ownerToken != null) Button(
                enabled = !busy && pin.length in 4..6 && pin == confirmation,
                onClick = {
                    if (busy) return@Button
                    busy = true
                    scope.launch {
                        try {
                            val response = ApiClient.createCatalogService(baseUrl)
                                .setCashPin("Bearer $ownerToken", slug, mapOf("pin" to pin))
                            val result = response.body()
                            notice = when {
                                response.isSuccessful && result?.updated == true && result.businessSlug == slug ->
                                    "Restaurant cash PIN updated."
                                response.code() == 403 -> "Owner access required for this restaurant."
                                response.code() == 503 -> "Cash collection is not configured on the server."
                                else -> "PIN update not confirmed. Try again."
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            notice = "PIN update not confirmed. Check your connection."
                        } finally {
                            pin = ""
                            confirmation = ""
                            busy = false
                        }
                    }
                }
            ) { Text("Save PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Close") } }
    )
}
