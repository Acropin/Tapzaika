package com.acropin.owner.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalSavedStateRegistryOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.acropin.owner.R
import com.acropin.owner.data.model.ThemeApiFailure
import com.acropin.owner.data.model.ThemePreset
import com.acropin.owner.data.repository.ThemeRepository
import com.acropin.owner.ui.CustomerMenuThemeUiState
import com.acropin.owner.ui.CustomerMenuThemeViewModel

@Composable
fun CustomerMenuThemeScreen(
    repository: ThemeRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val owner = LocalSavedStateRegistryOwner.current
    val themeViewModel: CustomerMenuThemeViewModel = viewModel(
        factory = CustomerMenuThemeViewModel.provideFactory(repository, owner)
    )
    val uiState by themeViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    CustomerMenuThemeScreenContent(
        uiState = uiState,
        onSelectTheme = { themeViewModel.selectTheme(it) },
        onSave = { themeViewModel.saveSelectedTheme() },
        onRefresh = { themeViewModel.loadThemes() },
        onOpenLiveMenu = {
            val url = uiState.liveMenuUrl ?: return@CustomerMenuThemeScreenContent
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        },
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun CustomerMenuThemeScreenContent(
    uiState: CustomerMenuThemeUiState,
    onSelectTheme: (String) -> Unit,
    onSave: () -> Unit,
    onRefresh: () -> Unit,
    onOpenLiveMenu: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDiscardDialog by remember { mutableStateOf(false) }

    val handleBack = {
        if (uiState.hasUnsavedChanges) {
            showDiscardDialog = true
        } else {
            onBack()
        }
    }

    BackHandler(onBack = handleBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("customer_menu_theme_screen")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = handleBack,
                modifier = Modifier.testTag("customer_menu_theme_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.customer_menu_theme_back_cd)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_customer_menu_theme_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.customer_menu_theme_screen_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onRefresh,
                modifier = Modifier.testTag("customer_menu_theme_refresh_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = stringResource(R.string.customer_menu_theme_refresh_cd)
                )
            }
        }

        val err = uiState.error
        if (err != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = resolveThemeErrorText(err),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefresh) {
                        Text(stringResource(R.string.customer_menu_theme_retry))
                    }
                }
            }
        }

        if (uiState.saveSuccessMessage) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = stringResource(R.string.customer_menu_theme_updated),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (uiState.isLoading && uiState.presets.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val previewId = uiState.selectedThemeId
                com.acropin.owner.data.model.StorefrontThemeCatalog.themes
                    .firstOrNull { it.id == previewId && uiState.presets.any { preset -> preset.id == it.id } }
                    ?.let { theme ->
                        item {
                            MenuThemePreviewArtwork(
                                theme = theme,
                                isActive = theme.id == uiState.currentThemeId,
                                modifier = Modifier.fillMaxWidth().height(180.dp)
                            )
                        }
                    }
                items(uiState.presets, key = { it.id }) { preset ->
                    ThemePresetRowCard(
                        preset = preset,
                        isCurrent = preset.id == uiState.currentThemeId,
                        isSelected = preset.id == uiState.selectedThemeId,
                        onClick = { onSelectTheme(preset.id) }
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!uiState.liveMenuUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onOpenLiveMenu,
                        modifier = Modifier.testTag("customer_menu_theme_open_live_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInBrowser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(stringResource(R.string.customer_menu_theme_open_live_menu))
                    }
                }
                Button(
                    onClick = onSave,
                    enabled = !uiState.isSaving && uiState.hasUnsavedChanges,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("customer_menu_theme_save_btn")
                ) {
                    Text(
                        text = if (uiState.isSaving) {
                            stringResource(R.string.customer_menu_theme_saving)
                        } else {
                            stringResource(R.string.customer_menu_theme_save)
                        }
                    )
                }
            }
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(stringResource(R.string.customer_menu_theme_discard_title)) },
            text = { Text(stringResource(R.string.customer_menu_theme_discard_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onBack()
                    }
                ) {
                    Text(stringResource(R.string.customer_menu_theme_discard_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text(stringResource(R.string.customer_menu_theme_keep_editing))
                }
            }
        )
    }
}

@Composable
private fun ThemePresetRowCard(
    preset: ThemePreset,
    isCurrent: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("customer_theme_preset_${preset.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = preset.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (preset.subtitle.isNotBlank()) {
                    Text(
                        text = preset.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isCurrent) {
                Text(
                    text = stringResource(R.string.customer_menu_theme_current_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            } else if (isSelected) {
                Text(
                    text = stringResource(R.string.customer_menu_theme_selected_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun resolveThemeErrorText(failure: ThemeApiFailure): String {
    return when (failure) {
        is ThemeApiFailure.NetworkError -> stringResource(R.string.customer_menu_theme_err_network)
        is ThemeApiFailure.Unauthorized -> stringResource(R.string.customer_menu_theme_err_unauthorized)
        is ThemeApiFailure.Forbidden -> stringResource(R.string.customer_menu_theme_err_forbidden)
        is ThemeApiFailure.UnknownPreset -> stringResource(R.string.customer_menu_theme_err_unknown_preset)
        is ThemeApiFailure.RateLimited -> {
            val seconds = failure.retryAfterSeconds
            if (seconds != null && seconds > 0) {
                stringResource(R.string.customer_menu_theme_err_rate_limited_seconds, seconds)
            } else {
                stringResource(R.string.customer_menu_theme_err_rate_limited)
            }
        }
        is ThemeApiFailure.ServerError -> stringResource(R.string.customer_menu_theme_err_generic)
    }
}
