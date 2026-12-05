package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VerticalAlignTop
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BackupStatus
import com.example.data.local.BackupVideoEntity
import com.example.data.local.WatchedFolderEntity
import com.example.ui.VaultUiState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultFormatters
import com.example.ui.components.VideoThumbnailBox
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun FoldersAndQueueScreen(
    uiState: VaultUiState,
    onLinkCameraFolder: () -> Unit,
    onToggleFolderEnabled: (String, Boolean) -> Unit,
    onRescanFolder: (String) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onRetryAllFailed: () -> Unit,
    onPrioritizeVideo: (String) -> Unit,
    onToggleSkipVideo: (BackupVideoEntity) -> Unit,
    onVideoClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current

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
        item(key = "folders_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Watched Folders",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Scoped Android folders monitored for new camera clips",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item(key = "add_folder_cta") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CreateNewFolder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add Camera or Video Folder",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Tip: Pick DCIM / Camera to archive every shot automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onLinkCameraFolder,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("add_watched_folder_button")
                    ) {
                        Text("Add")
                    }
                }
            }
        }

        if (uiState.watchedFolders.isEmpty()) {
            item(key = "no_folders_placeholder") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, vaultColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No watched folders linked yet. Tap Add above to select your Camera folder.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.watchedFolders,
                key = { it.treeUri }
            ) { folder ->
                WatchedFolderCard(
                    folder = folder,
                    onToggleEnabled = { onToggleFolderEnabled(folder.treeUri, it) },
                    onRescan = { onRescanFolder(folder.treeUri) },
                    onRemove = { onRemoveFolder(folder.treeUri) }
                )
            }
        }

        item(key = "queue_section_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Upload Queue",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.queueVideos.size} pending or failed clip(s)",
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (uiState.failedCount > 0) {
                    FilledTonalButton(
                        onClick = onRetryAllFailed,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("retry_all_failed_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_retry_failed))
                    }
                }
            }
        }

        if (uiState.queueVideos.isEmpty()) {
            item(key = "empty_queue_card") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, vaultColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Upload queue is empty. Newly recorded camera videos will appear here automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(
                items = uiState.queueVideos,
                key = { "queue_${it.dedupeKey}" }
            ) { video ->
                QueueActionCard(
                    video = video,
                    onClick = { onVideoClick(video.dedupeKey) },
                    onPrioritize = { onPrioritizeVideo(video.dedupeKey) },
                    onSkip = { onToggleSkipVideo(video) }
                )
            }
        }
    }
}

@Composable
private fun WatchedFolderCard(
    folder: WatchedFolderEntity,
    onToggleEnabled: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onRemove: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, vaultColors.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("watched_folder_card_${folder.displayName.hashCode()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.FolderOpen,
                    contentDescription = null,
                    tint = if (folder.isEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(24.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = folder.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${folder.discoveredCount} videos · Scanned ${VaultFormatters.formatRelativeTime(folder.lastScannedAtMs)}",
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = folder.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = MaterialTheme.colorScheme.primary,
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("folder_toggle_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onRescan,
                    border = BorderStroke(1.dp, vaultColors.hairline),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("rescan_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Folder")
                }

                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("unlink_folder_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Unlink watched folder",
                        tint = vaultColors.alert
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueActionCard(
    video: BackupVideoEntity,
    onClick: () -> Unit,
    onPrioritize: () -> Unit,
    onSkip: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, vaultColors.hairline),
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("queue_item_${video.dedupeKey.take(8)}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VideoThumbnailBox(
                    contentUri = video.contentUri,
                    durationMs = video.durationMs,
                    modifier = Modifier
                        .width(78.dp)
                        .height(54.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = video.uploadTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = VaultFormatters.formatBytes(video.sizeBytes),
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(
                        label = video.backupStatus.label,
                        containerColor = when (video.backupStatus) {
                            BackupStatus.FAILED -> vaultColors.alertContainer
                            BackupStatus.PAUSED -> vaultColors.standbyContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = when (video.backupStatus) {
                            BackupStatus.FAILED -> vaultColors.alert
                            BackupStatus.PAUSED -> vaultColors.standby
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            if (video.backupStatus != BackupStatus.UPLOADING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPrioritize,
                        border = BorderStroke(1.dp, vaultColors.hairline),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("queue_prioritize_button")
                    ) {
                        Icon(
                            imageVector = if (video.backupStatus == BackupStatus.FAILED) {
                                Icons.Filled.Refresh
                            } else {
                                Icons.Filled.VerticalAlignTop
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (video.backupStatus == BackupStatus.FAILED) "Retry" else "Upload Next")
                    }

                    OutlinedButton(
                        onClick = onSkip,
                        border = BorderStroke(1.dp, vaultColors.hairline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("queue_skip_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Skip")
                    }
                }
            }
        }
    }
}
