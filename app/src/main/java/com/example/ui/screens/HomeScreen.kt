package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DownloadItem
import com.example.ui.components.DownloadHistoryCard
import com.example.ui.components.EmptyHistoryPlaceholder
import com.example.ui.components.IdleQuickCaptureCard
import com.example.ui.components.QuickActionLinkSheet
import com.example.ui.theme.EmeraldColors
import com.example.ui.viewmodel.ClipGrabUiState

@Composable
fun HomeScreen(
    uiState: ClipGrabUiState,
    onToggleAutoMax: (Boolean) -> Unit,
    onInstallRootModule: () -> Unit,
    onExportMagiskZip: () -> Unit,
    onUrlInputChange: (String) -> Unit,
    onAnalyzeUrl: (String) -> Unit,
    onPasteFromClipboard: () -> Unit,
    onSelectFormat: (String) -> Unit,
    onStartDownload: () -> Unit,
    onDismissPending: () -> Unit,
    onOpenDownloadsTab: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    onOpenItem: (DownloadItem) -> Unit,
    onRetryItem: (DownloadItem) -> Unit,
    onCancelItem: (DownloadItem) -> Unit,
    onDeleteItem: (DownloadItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Bold Header: ClipGrab + Auto-Max toggle switch
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = EmeraldColors.TextPrimary
                        )
                        Text(
                            text = buildString {
                                append(
                                    if (uiState.rootProbe.isRooted) {
                                        "${uiState.rootProbe.rootMethod.ifBlank { "Root" }} · وضع صامت تلقائي"
                                    } else {
                                        "وحدة الروت · تحميل بدون فتح التطبيق"
                                    }
                                )
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (uiState.rootProbe.isRooted) {
                                EmeraldColors.MintPrimary
                            } else {
                                EmeraldColors.TextSecondary
                            }
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.auto_max_short),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (uiState.settings.autoMaxEnabled) {
                                EmeraldColors.MintPrimary
                            } else {
                                EmeraldColors.TextSecondary
                            }
                        )
                        Switch(
                            checked = uiState.settings.autoMaxEnabled,
                            onCheckedChange = onToggleAutoMax,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = EmeraldColors.OnMint,
                                checkedTrackColor = EmeraldColors.MintPrimary,
                                uncheckedThumbColor = EmeraldColors.TextSecondary,
                                uncheckedTrackColor = EmeraldColors.SurfaceElevated,
                                uncheckedBorderColor = EmeraldColors.OutlineStrong
                            ),
                            modifier = Modifier.testTag("auto_max_switch")
                        )
                    }
                }
            }

            // Hero Silent Root Module Card (Direct install OR Magisk/KernelSU ZIP export)
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = EmeraldColors.MintSoftContainer.copy(alpha = 0.72f),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.rootProbe.moduleInstalled) EmeraldColors.MintPrimary
                        else EmeraldColors.OutlineStrong
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (uiState.rootProbe.isRooted || uiState.settings.watcherEnabled) {
                                            EmeraldColors.MintPrimary
                                        } else {
                                            EmeraldColors.Warning
                                        }
                                    )
                            )
                            Text(
                                text = if (uiState.rootProbe.moduleInstalled) {
                                    "إضافة الروت الصامتة مثبّتة وتعمل"
                                } else {
                                    "إضافة التحميل التلقائي بالروت (بدون فتح التطبيق)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldColors.TextPrimary
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "فور نسخ أي رابط فيديو من أي تطبيق يتم التحميل مباشرة بأعلى جودة في الخلفية إلى Downloads/ClipGrab دون فتح واجهة التطبيق.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldColors.TextSecondary
                        )

                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onInstallRootModule,
                                enabled = !uiState.isInstallingModule,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldColors.MintPrimary,
                                    contentColor = EmeraldColors.OnMint
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("install_root_module_button")
                            ) {
                                if (uiState.isInstallingModule) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = EmeraldColors.OnMint,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Terminal,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.rootProbe.moduleInstalled) "إعادة التفعيل" else "تفعيل بالروت",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = onExportMagiskZip,
                                enabled = !uiState.isExportingModule,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, EmeraldColors.MintPrimary),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_magisk_zip_button")
                            ) {
                                if (uiState.isExportingModule) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = EmeraldColors.MintPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Archive,
                                        contentDescription = null,
                                        tint = EmeraldColors.MintPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "تصدير ZIP",
                                        color = EmeraldColors.MintPrimary,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Quick-Action Sheet (when testing/pasting a link inside the app)
            item {
                AnimatedContent(
                    targetState = uiState.pendingLink,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "quickCardTransition"
                ) { pending ->
                    if (pending != null) {
                        QuickActionLinkSheet(
                            pendingLink = pending,
                            rootProbe = uiState.rootProbe,
                            onSelectFormat = onSelectFormat,
                            onStartDownload = onStartDownload,
                            onDismiss = onDismissPending,
                            onOpenRootSettings = onOpenSettingsTab
                        )
                    } else {
                        IdleQuickCaptureCard(
                            rootProbe = uiState.rootProbe,
                            onPasteClick = onPasteFromClipboard,
                            onOpenRootSettings = onOpenSettingsTab
                        )
                    }
                }
            }

            // Compact direct URL input row for quick manual testing
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EmeraldColors.SurfaceCard,
                    border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.urlInput,
                            onValueChange = onUrlInputChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.url_input_hint),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldColors.TextTertiary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = EmeraldColors.MintPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.labelMedium.copy(
                                color = EmeraldColors.TextPrimary
                            ),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { onAnalyzeUrl(uiState.urlInput) }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldColors.MintPrimary.copy(alpha = 0f),
                                unfocusedBorderColor = EmeraldColors.MintPrimary.copy(alpha = 0f),
                                cursorColor = EmeraldColors.MintPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("url_input_field")
                        )
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { onAnalyzeUrl(uiState.urlInput) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldColors.MintSoftContainer,
                                contentColor = EmeraldColors.MintPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("analyze_url_button")
                        ) {
                            Text(
                                text = stringResource(R.string.analyze_btn),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }

            // Download history heading
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.history_section_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = EmeraldColors.TextPrimary
                    )
                    if (uiState.downloads.size > 3) {
                        TextButton(
                            onClick = onOpenDownloadsTab,
                            modifier = Modifier.testTag("see_all_downloads_button")
                        ) {
                            Text(
                                text = stringResource(R.string.see_all_btn),
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldColors.MintPrimary
                            )
                        }
                    }
                }
            }

            if (uiState.downloads.isEmpty()) {
                item { EmptyHistoryPlaceholder() }
            } else {
                items(
                    items = uiState.downloads.take(5),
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

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
