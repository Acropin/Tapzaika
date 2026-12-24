package com.acropin.owner.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.acropin.owner.R
import com.acropin.owner.ui.AcropinOwnerViewModel

@Composable
internal fun StaffBusyNotice(viewModel: AcropinOwnerViewModel) {
    val rate by viewModel.busyRateLimited.collectAsStateWithLifecycle()
    val retrying by viewModel.isRetrying.collectAsStateWithLifecycle()
    val exhausted by viewModel.busyExhausted.collectAsStateWithLifecycle()
    val current = rate ?: return
    val message = stringResource(
        if (exhausted) R.string.busy_exhausted else if (current) R.string.busy_rate else R.string.busy_overload
    )
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = message }) {
        Text(message, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (retrying) Text(stringResource(R.string.busy_retrying), style = MaterialTheme.typography.labelSmall)
    }
}
