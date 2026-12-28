package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DownloadItem
import com.example.data.model.DownloadStatus
import com.example.ui.components.DownloadHistoryCard
import com.example.ui.components.EmptyHistoryPlaceholder
import com.example.ui.theme.EmeraldColors
import com.example.ui.viewmodel.ClipGrabUiState
import com.example.ui.viewmodel.DownloadFilter

@Composable
fun DownloadsScreen(
    uiState: ClipGrabUiState,
    onSelectFilter: (DownloadFilter) -> Unit,
    onClearCompleted: () -> Unit,
    onOpenItem: (DownloadItem) -> Unit,
    onRetryItem: (DownloadItem) -> Unit,
    onCancelItem: (DownloadItem) -> Unit,
    onDeleteItem: (DownloadItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasCompleted = uiState.downloads.any { it.status == DownloadStatus.COMPLETED }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.nav_downloads),
                    style = MaterialTheme.typography.headlineMedium,
                    color = EmeraldColors.TextPrimary
                )
                if (hasCompleted) {
                    TextButton(
                        onClick = onClearCompleted,
                        modifier = Modifier.testTag("clear_completed_button")
                    ) {
                        Text(
                            text = stringResource(R.string.clear_completed_btn),
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldColors.MintPrimary
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            val filterItems = listOf(
                DownloadFilter.ALL to stringResource(R.string.filter_all),
                DownloadFilter.ACTIVE to stringResource(R.string.filter_active),
                DownloadFilter.COMPLETED to stringResource(R.string.filter_completed),
                DownloadFilter.FAILED to stringResource(R.string.filter_failed)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filterItems) { (filter, label) ->
                    val selected = uiState.activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldColors.MintPrimary,
                            selectedLabelColor = EmeraldColors.OnMint,
                            containerColor = EmeraldColors.SurfaceCard,
                            labelColor = EmeraldColors.TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = EmeraldColors.OutlineSoft,
                            selectedBorderColor = EmeraldColors.MintPrimary
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            if (uiState.filteredDownloads.isEmpty()) {
                EmptyHistoryPlaceholder()
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 20.dp)
                ) {
                    items(
                        items = uiState.filteredDownloads,
                        key = { it.id }
                    ) { item ->
                        DownloadHistoryCard(
                            item = item,
                            onOpen = { onOpenItem(item) },
                            onRetry = { onRetryItem(item) },
                            onCancel = { onCancelItem(item) },
                            onDelete = { onDeleteItem(item) }
                        )
                    }
                }
            }
        }
    }
}
