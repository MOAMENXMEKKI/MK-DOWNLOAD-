package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DownloadItem
import com.example.data.model.DownloadStatus
import com.example.data.model.FormatOption
import com.example.data.model.PendingClipLink
import com.example.data.model.RootProbeResult
import com.example.data.network.LinkInspector
import com.example.ui.theme.EmeraldColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AsyncDrawableArtwork(
    @DrawableRes resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, resId) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier.background(
            Brush.linearGradient(
                listOf(EmeraldColors.SurfaceElevated, EmeraldColors.MintSoftContainer)
            )
        )
    ) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun RootBadgeButton(
    rootProbe: RootProbeResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        rootProbe.isRooted -> EmeraldColors.MintPrimary
        else -> EmeraldColors.OutlineStrong
    }
    val tintColor = when {
        rootProbe.isRooted -> EmeraldColors.MintPrimary
        else -> EmeraldColors.TextSecondary
    }
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (rootProbe.isRooted) EmeraldColors.MintSoftContainer else EmeraldColors.SurfaceChipIdle,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(52.dp)
            .testTag("root_badge_button")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Android,
                contentDescription = if (rootProbe.isRooted) {
                    stringResource(R.string.root_status_active)
                } else {
                    stringResource(R.string.root_status_unavailable)
                },
                tint = tintColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.root_badge_short),
                style = MaterialTheme.typography.labelSmall,
                color = tintColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickActionLinkSheet(
    pendingLink: PendingClipLink,
    rootProbe: RootProbeResult,
    onSelectFormat: (String) -> Unit,
    onStartDownload: () -> Unit,
    onDismiss: () -> Unit,
    onOpenRootSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = EmeraldColors.SurfaceSheet,
        border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
        tonalElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_action_sheet")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Subtle bottom-sheet grab handle matching Design #2
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(EmeraldColors.OutlineStrong)
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AsyncDrawableArtwork(
                        resId = R.drawable.img_emerald_video_art_1798469501719,
                        contentDescription = stringResource(R.string.play_preview_cd),
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(EmeraldColors.ActionCreamPill.copy(alpha = 0.92f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = EmeraldColors.OnActionCreamPill,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (pendingLink.isAnalyzing) {
                                "جاري فحص الرابط…"
                            } else {
                                pendingLink.host
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldColors.MintPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("dismiss_sheet_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.dismiss_cd),
                                tint = EmeraldColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = pendingLink.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val selectedSize = pendingLink.selectedFormat?.sizeBytes ?: -1L
                    if (selectedSize > 0L) {
                        Text(
                            text = LinkInspector.formatBytes(selectedSize),
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldColors.TextSecondary
                        )
                    }
                }
            }

            if (pendingLink.isAnalyzing) {
                Spacer(Modifier.height(18.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = EmeraldColors.MintPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "قراءة الصيغ والجودات المتاحة…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldColors.TextSecondary
                    )
                }
            } else {
                Spacer(Modifier.height(18.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    pendingLink.detectedFormats.forEach { format ->
                        QualityFormatPill(
                            format = format,
                            selected = format.id == pendingLink.selectedFormat?.id,
                            onClick = { onSelectFormat(format.id) }
                        )
                    }
                }

                if (!pendingLink.errorHint.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldColors.Warning.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, EmeraldColors.Warning.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = pendingLink.errorHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldColors.Warning,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RootBadgeButton(
                        rootProbe = rootProbe,
                        onClick = onOpenRootSettings
                    )

                    Button(
                        onClick = onStartDownload,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldColors.ActionCreamPill,
                            contentColor = EmeraldColors.OnActionCreamPill
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("start_download_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.start_download_btn),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun QualityFormatPill(
    format: FormatOption,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) EmeraldColors.MintPrimary else Color.Transparent,
        label = "chipBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) EmeraldColors.OnMint else EmeraldColors.TextPrimary,
        label = "chipText"
    )
    val borderColor = if (selected) EmeraldColors.MintPrimary else EmeraldColors.OutlineStrong

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
            .testTag("quality_chip_${format.id}"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = format.label,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1
            )
            if (!format.isAudioOnly && format.extension.isNotBlank()) {
                Text(
                    text = format.extension,
                    style = MaterialTheme.typography.labelSmall,
                    color = contentColor.copy(alpha = 0.78f),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun IdleQuickCaptureCard(
    rootProbe: RootProbeResult,
    onPasteClick: () -> Unit,
    onOpenRootSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = EmeraldColors.SurfaceSheet,
        border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
        modifier = modifier
            .fillMaxWidth()
            .testTag("idle_capture_card")
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(EmeraldColors.OutlineStrong)
            )
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(18.dp))
                ) {
                    AsyncDrawableArtwork(
                        resId = R.drawable.img_emerald_video_art_1798469501719,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        tint = EmeraldColors.ActionCreamPill,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.quick_sheet_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldColors.TextPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.quick_sheet_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldColors.TextSecondary,
                        maxLines = 2
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RootBadgeButton(
                    rootProbe = rootProbe,
                    onClick = onOpenRootSettings
                )
                Button(
                    onClick = onPasteClick,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldColors.ActionCreamPill,
                        contentColor = EmeraldColors.OnActionCreamPill
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("paste_clipboard_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.paste_link_btn),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
fun DownloadHistoryCard(
    item: DownloadItem,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = item.progressFraction,
        animationSpec = spring(stiffness = 280f),
        label = "dlProgress"
    )
    val barColor = when (item.status) {
        DownloadStatus.FAILED, DownloadStatus.CANCELLED -> EmeraldColors.Danger
        DownloadStatus.COMPLETED -> EmeraldColors.MintPrimary
        else -> EmeraldColors.MintPrimary
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = EmeraldColors.SurfaceCard,
        border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = {
                if (item.status == DownloadStatus.COMPLETED) onOpen()
                else if (item.status == DownloadStatus.FAILED || item.status == DownloadStatus.CANCELLED) onRetry()
            })
            .testTag("download_item_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = item.qualityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldColors.MintPrimary
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Smooth horizontal linear bar faithful to Design #2
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(EmeraldColors.TrackInactive)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(
                                fraction = when {
                                    item.status == DownloadStatus.COMPLETED -> 1f
                                    item.status == DownloadStatus.QUEUED -> 0.08f
                                    else -> animatedProgress.coerceAtLeast(0.05f)
                                }
                            )
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val sizeText = when {
                        item.totalBytes > 0L && item.status == DownloadStatus.DOWNLOADING ->
                            "${LinkInspector.formatBytes(item.downloadedBytes)} / ${LinkInspector.formatBytes(item.totalBytes)}"
                        item.totalBytes > 0L -> LinkInspector.formatBytes(item.totalBytes)
                        item.downloadedBytes > 0L -> LinkInspector.formatBytes(item.downloadedBytes)
                        else -> item.formatExt
                    }
                    Text(
                        text = sizeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldColors.TextSecondary
                    )

                    val statusText = when (item.status) {
                        DownloadStatus.DOWNLOADING -> {
                            val sp = LinkInspector.formatSpeed(item.speedBytesPerSec)
                            if (sp.isNotEmpty()) sp else stringResource(R.string.status_downloading)
                        }
                        DownloadStatus.QUEUED -> stringResource(R.string.status_queued)
                        DownloadStatus.COMPLETED -> stringResource(R.string.status_completed)
                        DownloadStatus.FAILED -> stringResource(R.string.status_failed)
                        DownloadStatus.CANCELLED -> stringResource(R.string.status_cancelled)
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when (item.status) {
                            DownloadStatus.COMPLETED -> EmeraldColors.MintPrimary
                            DownloadStatus.FAILED, DownloadStatus.CANCELLED -> EmeraldColors.Danger
                            else -> EmeraldColors.TextSecondary
                        }
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            when (item.status) {
                DownloadStatus.COMPLETED -> {
                    IconButton(
                        onClick = onOpen,
                        modifier = Modifier.testTag("open_download_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.action_open_cd),
                            tint = EmeraldColors.MintPrimary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("cancel_download_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_cancel_cd),
                            tint = EmeraldColors.TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                DownloadStatus.FAILED, DownloadStatus.CANCELLED -> {
                    Row {
                        IconButton(
                            onClick = onRetry,
                            modifier = Modifier.testTag("retry_download_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.action_retry_cd),
                                tint = EmeraldColors.Warning,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_download_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete_cd),
                                tint = EmeraldColors.TextTertiary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyHistoryPlaceholder(modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = EmeraldColors.SurfaceCard,
        border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(EmeraldColors.MintSoftContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = null,
                    tint = EmeraldColors.MintPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.empty_history_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldColors.TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.empty_history_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = EmeraldColors.TextSecondary
                )
            }
        }
    }
}
