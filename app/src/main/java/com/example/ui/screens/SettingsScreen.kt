package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.Android
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.QualityPreset
import com.example.ui.theme.EmeraldColors
import com.example.ui.viewmodel.ClipGrabUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: ClipGrabUiState,
    onRecheckRoot: () -> Unit,
    onToggleWatcher: (Boolean) -> Unit,
    onToggleOverlayOnCopy: (Boolean) -> Unit,
    onToggleAutoMax: (Boolean) -> Unit,
    onSelectDefaultQuality: (QualityPreset) -> Unit,
    onSaveYtDlpPath: (String) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var ytPathDraft by remember(uiState.settings.ytDlpPath) {
        mutableStateOf(uiState.settings.ytDlpPath)
    }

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
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = EmeraldColors.TextPrimary
                )
            }

            // Root & Device Status Card
            item {
                val rooted = uiState.rootProbe.isRooted
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = if (rooted) EmeraldColors.MintSoftContainer.copy(alpha = 0.7f)
                    else EmeraldColors.SurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (rooted) EmeraldColors.MintPrimary else EmeraldColors.OutlineSoft
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (rooted) EmeraldColors.MintPrimary.copy(alpha = 0.2f)
                                        else EmeraldColors.SurfaceElevated
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Android,
                                    contentDescription = null,
                                    tint = if (rooted) EmeraldColors.MintPrimary else EmeraldColors.TextSecondary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_root_card_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = EmeraldColors.TextPrimary
                                )
                                Text(
                                    text = when {
                                        uiState.rootProbe.isChecking -> stringResource(R.string.root_status_checking)
                                        rooted -> "${uiState.rootProbe.rootMethod} · ${uiState.rootProbe.suPath}"
                                        else -> stringResource(R.string.root_status_unavailable)
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rooted) EmeraldColors.MintPrimary else EmeraldColors.Warning
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = uiState.rootProbe.details,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldColors.TextSecondary
                        )

                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${uiState.rootProbe.deviceModel} · Android ${uiState.rootProbe.androidRelease} (SDK ${uiState.rootProbe.sdkInt})",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldColors.TextTertiary
                        )

                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onRecheckRoot,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, EmeraldColors.MintPrimary),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("recheck_root_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                                tint = EmeraldColors.MintPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_recheck_root),
                                color = EmeraldColors.MintPrimary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Clipboard Watcher & Overlay Controls
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EmeraldColors.SurfaceCard,
                    border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        SettingSwitchRow(
                            title = stringResource(R.string.auto_max_label),
                            subtitle = "عند التفعيل يتم تحميل أعلى جودة متاحة مباشرة دون إظهار البطاقة.",
                            checked = uiState.settings.autoMaxEnabled,
                            onCheckedChange = onToggleAutoMax,
                            tag = "settings_auto_max_switch"
                        )
                        Spacer(Modifier.height(14.dp))
                        SettingSwitchRow(
                            title = stringResource(R.string.settings_watcher_toggle),
                            subtitle = stringResource(R.string.settings_watcher_subtitle),
                            checked = uiState.settings.watcherEnabled,
                            onCheckedChange = onToggleWatcher,
                            tag = "settings_watcher_switch"
                        )
                        Spacer(Modifier.height(14.dp))
                        SettingSwitchRow(
                            title = stringResource(R.string.settings_overlay_title),
                            subtitle = stringResource(R.string.settings_overlay_subtitle),
                            checked = uiState.settings.showOverlayOnCopy,
                            onCheckedChange = onToggleOverlayOnCopy,
                            tag = "settings_overlay_switch"
                        )

                        Spacer(Modifier.height(16.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (uiState.overlayGranted) {
                                        EmeraldColors.MintSoftContainer
                                    } else {
                                        EmeraldColors.MintPrimary
                                    },
                                    contentColor = if (uiState.overlayGranted) {
                                        EmeraldColors.MintPrimary
                                    } else {
                                        EmeraldColors.OnMint
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("grant_overlay_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (uiState.overlayGranted) {
                                        stringResource(R.string.settings_overlay_granted)
                                    } else {
                                        stringResource(R.string.settings_overlay_grant)
                                    },
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            OutlinedButton(
                                onClick = onRequestNotificationPermission,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, EmeraldColors.OutlineStrong),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("request_notif_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = stringResource(R.string.settings_notif_title),
                                    tint = EmeraldColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        )
                                    }
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, EmeraldColors.OutlineStrong),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("open_accessibility_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AccessibilityNew,
                                    contentDescription = stringResource(R.string.settings_accessibility_title),
                                    tint = EmeraldColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Default Quality Selector
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EmeraldColors.SurfaceCard,
                    border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = stringResource(R.string.settings_default_quality),
                            style = MaterialTheme.typography.titleMedium,
                            color = EmeraldColors.TextPrimary
                        )
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QualityPreset.entries.forEach { preset ->
                                val selected = uiState.settings.defaultQuality == preset
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDefaultQuality(preset) },
                                    label = { Text(preset.shortLabel) },
                                    shape = CircleShape,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldColors.MintPrimary,
                                        selectedLabelColor = EmeraldColors.OnMint,
                                        containerColor = EmeraldColors.SurfaceElevated,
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
                                        .testTag("default_quality_${preset.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Optional Root yt-dlp Binary Config
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = EmeraldColors.SurfaceCard,
                    border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Terminal,
                                contentDescription = null,
                                tint = EmeraldColors.MintPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.settings_ytdlp_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldColors.TextPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.settings_ytdlp_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldColors.TextSecondary
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = ytPathDraft,
                            onValueChange = { ytPathDraft = it },
                            singleLine = true,
                            placeholder = {
                                Text(stringResource(R.string.settings_ytdlp_hint))
                            },
                            textStyle = MaterialTheme.typography.labelMedium.copy(
                                color = EmeraldColors.TextPrimary
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = EmeraldColors.MintPrimary,
                                unfocusedBorderColor = EmeraldColors.OutlineStrong,
                                cursorColor = EmeraldColors.MintPrimary
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ytdlp_path_input")
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onSaveYtDlpPath(ytPathDraft) },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldColors.ActionCreamPill,
                                    contentColor = EmeraldColors.OnActionCreamPill
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_ytdlp_button")
                            ) {
                                Text(
                                    text = "حفظ وفحص",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val cmd = "su -c 'ls -la /data/local/tmp/yt-dlp && id'"
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("RootCheck", cmd))
                                    onCopyMessage("تم نسخ أمر فحص الروت وأداة yt-dlp")
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, EmeraldColors.OutlineStrong),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("copy_root_cmd_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = stringResource(R.string.settings_root_script_copy),
                                    tint = EmeraldColors.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Save location info card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = EmeraldColors.SurfaceCard,
                    border = BorderStroke(1.dp, EmeraldColors.OutlineSoft),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Folder,
                            contentDescription = null,
                            tint = EmeraldColors.MintPrimary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.settings_save_dir),
                                style = MaterialTheme.typography.titleMedium,
                                color = EmeraldColors.TextPrimary
                            )
                            Text(
                                text = stringResource(R.string.settings_save_dir_value),
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldColors.TextSecondary
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = EmeraldColors.TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = EmeraldColors.TextSecondary
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = EmeraldColors.OnMint,
                checkedTrackColor = EmeraldColors.MintPrimary,
                uncheckedThumbColor = EmeraldColors.TextSecondary,
                uncheckedTrackColor = EmeraldColors.SurfaceElevated,
                uncheckedBorderColor = EmeraldColors.OutlineStrong
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}
