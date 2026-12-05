package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NetworkPolicy
import com.example.data.local.TitleFormat
import com.example.data.local.YouTubePrivacy
import com.example.ui.VaultUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.TelemetryMonoSmall

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesSettingsScreen(
    uiState: VaultUiState,
    onConnectYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onOpenPlaylistOnYouTube: (String) -> Unit,
    onUpdatePlaylistTitle: (String) -> Unit,
    onSyncPlaylistNow: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onSetNetworkPolicy: (NetworkPolicy) -> Unit,
    onSetDefaultPrivacy: (YouTubePrivacy) -> Unit,
    onSetScanIntervalMinutes: (Int) -> Unit,
    onSetTitleFormat: (TitleFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    val settings = uiState.settings
    var showRenamePlaylistDialog by remember { mutableStateOf(false) }

    if (showRenamePlaylistDialog) {
        RenamePlaylistDialog(
            currentTitle = settings.playlistTitle,
            onDismiss = { showRenamePlaylistDialog = false },
            onConfirm = { newTitle ->
                showRenamePlaylistDialog = false
                onUpdatePlaylistTitle(newTitle)
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_title") {
            Column {
                Text(
                    text = "Backup Rules & YouTube",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Configure your destination channel, private playlist, and Wi-Fi sync rules",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // YouTube Account Card
        item(key = "youtube_account_card") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, vaultColors.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_youtube_account_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountCircle,
                            contentDescription = null,
                            tint = if (settings.isYouTubeConnected) {
                                vaultColors.verified
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.size(34.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (settings.isYouTubeConnected) {
                                    settings.connectedChannelTitle.ifBlank { "YouTube Connected" }
                                } else {
                                    "Connect YouTube Channel"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (settings.isYouTubeConnected) {
                                    "${settings.connectedChannelHandle} · OAuth authorized"
                                } else {
                                    "Authorize youtube.upload & playlist scopes via Google"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (settings.isYouTubeConnected) {
                            StatusPill(
                                label = "Active",
                                containerColor = vaultColors.verifiedContainer,
                                contentColor = vaultColors.verified,
                                icon = Icons.Filled.CheckCircle
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onConnectYouTube,
                            enabled = !uiState.isConnectingYouTube,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_connect_youtube_button")
                        ) {
                            if (uiState.isConnectingYouTube) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                if (settings.isYouTubeConnected) "Re-Authorize Channel"
                                else stringResource(R.string.action_connect_youtube)
                            )
                        }

                        if (settings.isYouTubeConnected) {
                            OutlinedButton(
                                onClick = onDisconnectYouTube,
                                border = BorderStroke(1.dp, vaultColors.hairline),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_disconnect_youtube_button")
                            ) {
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }
        }

        // Dedicated Backup Playlist Card
        item(key = "playlist_target_card") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, vaultColors.hairline),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_playlist_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dedicated Backup Playlist",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = settings.playlistTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        StatusPill(
                            label = "Private",
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            icon = Icons.Filled.Lock
                        )
                    }

                    Text(
                        text = if (settings.playlistId.isNotBlank()) {
                            "Playlist ID: ${settings.playlistId}"
                        } else {
                            "Will auto-create this private playlist on your first backup or when synced."
                        },
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { showRenamePlaylistDialog = true },
                            border = BorderStroke(1.dp, vaultColors.hairline),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("rename_playlist_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edit Name")
                        }

                        if (settings.playlistId.isNotBlank()) {
                            FilledTonalButton(
                                onClick = { onOpenPlaylistOnYouTube(settings.playlistId) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("open_playlist_youtube_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_open_playlist))
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onSyncPlaylistNow,
                                enabled = !uiState.isSyncingPlaylist,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("verify_playlist_button")
                            ) {
                                if (uiState.isSyncingPlaylist) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Verify Playlist")
                            }
                        }
                    }
                }
            }
        }

        // Automatic Backup Rules Card
        item(key = "backup_rules_card") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, vaultColors.hairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Automatic Background Backup",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Periodically scans linked folders and queues new clips",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoBackupEnabled,
                            onCheckedChange = onSetAutoBackupEnabled,
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("auto_backup_master_switch")
                        )
                    }

                    HorizontalDivider(color = vaultColors.hairline)

                    // Network Policy
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Upload Network Condition",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            NetworkPolicy.entries.forEach { policy ->
                                FilterChip(
                                    selected = settings.networkPolicy == policy,
                                    onClick = { onSetNetworkPolicy(policy) },
                                    label = { Text(policy.displayLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("network_policy_${policy.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = settings.networkPolicy.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = vaultColors.hairline)

                    // Default Privacy
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Default Video Privacy",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            YouTubePrivacy.entries.forEach { privacy ->
                                FilterChip(
                                    selected = settings.defaultPrivacy == privacy,
                                    onClick = { onSetDefaultPrivacy(privacy) },
                                    label = { Text(privacy.displayLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("default_privacy_${privacy.apiValue}")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = vaultColors.hairline)

                    // Scan Cadence
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Background Scan Cadence",
                            style = MaterialTheme.typography.titleSmall
                        )
                        val intervals = listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour", 360 to "6 hours")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            intervals.forEach { (minutes, label) ->
                                FilterChip(
                                    selected = settings.scanIntervalMinutes == minutes,
                                    onClick = { onSetScanIntervalMinutes(minutes) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("scan_interval_$minutes")
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = vaultColors.hairline)

                    // Naming Format
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "YouTube Clip Naming",
                            style = MaterialTheme.typography.titleSmall
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TitleFormat.entries.forEach { format ->
                                FilterChip(
                                    selected = settings.titleFormat == format,
                                    onClick = { onSetTitleFormat(format) },
                                    label = { Text(format.displayLabel) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("title_format_${format.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = "Preview: ${settings.titleFormat.example}",
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RenamePlaylistDialog(
    currentTitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var title by remember { mutableStateOf(currentTitle) }
    val vaultColors = LocalVaultColors.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = "Dedicated Backup Playlist",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ReelVault will locate or create this private playlist on your YouTube channel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = vaultColors.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playlist_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title) },
                enabled = title.trim().isNotEmpty(),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("confirm_playlist_name_button")
            ) {
                Text("Save & Link")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
