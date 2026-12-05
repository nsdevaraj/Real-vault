package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.ActiveTransferTelemetry
import com.example.ui.VaultUiState
import com.example.ui.VideoFilter
import com.example.ui.components.PulsingTallyDot
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultFormatters
import com.example.ui.components.VideoBackupRowCard
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.TelemetryMonoBody
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun VaultDashboardScreen(
    uiState: VaultUiState,
    onConnectYouTube: () -> Unit,
    onLinkCameraFolder: () -> Unit,
    onImportVideos: () -> Unit,
    onScanAndSyncNow: () -> Unit,
    onUploadOverCellularOverride: () -> Unit,
    onTogglePauseQueue: () -> Unit,
    onSelectFilter: (VideoFilter) -> Unit,
    onVideoClick: (String) -> Unit,
    onDismissOnboarding: () -> Unit,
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
        item(key = "vault_header") {
            VaultBrandHeader(uiState = uiState)
        }

        if (uiState.showOnboardingHero) {
            item(key = "onboarding_card") {
                VaultOnboardingCard(
                    isYouTubeConnected = uiState.settings.isYouTubeConnected,
                    isConnectingYouTube = uiState.isConnectingYouTube,
                    hasLinkedFolder = uiState.watchedFolders.isNotEmpty(),
                    onConnectYouTube = onConnectYouTube,
                    onLinkCameraFolder = onLinkCameraFolder,
                    onDismiss = onDismissOnboarding
                )
            }
        }

        item(key = "sync_hero") {
            LiveSyncHeroCard(
                uiState = uiState,
                onScanAndSyncNow = onScanAndSyncNow,
                onUploadOverCellularOverride = onUploadOverCellularOverride,
                onTogglePauseQueue = onTogglePauseQueue
            )
        }

        item(key = "active_transfer_strip") {
            AnimatedVisibility(
                visible = uiState.activeTransfer != null && uiState.isWorkRunning,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                uiState.activeTransfer?.let { transfer ->
                    ActiveTransferCard(
                        transfer = transfer,
                        onPause = onTogglePauseQueue
                    )
                }
            }
        }

        item(key = "library_filter_row") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Camera Archive",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.allVideos.size} clips tracked",
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(VideoFilter.entries) { filter ->
                        val count = when (filter) {
                            VideoFilter.ALL -> uiState.allVideos.size
                            VideoFilter.QUEUED -> uiState.queuedCount
                            VideoFilter.BACKED_UP -> uiState.backedUpCount
                            VideoFilter.FAILED -> uiState.failedCount
                        }
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { onSelectFilter(filter) },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = uiState.selectedFilter == filter,
                                borderColor = vaultColors.hairline,
                                selectedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("filter_chip_${filter.name.lowercase()}")
                        )
                    }
                }
            }
        }

        if (uiState.filteredVideos.isEmpty()) {
            item(key = "empty_vault_state") {
                EmptyVaultFeedCard(
                    filter = uiState.selectedFilter,
                    hasLinkedFolder = uiState.watchedFolders.isNotEmpty(),
                    onLinkCameraFolder = onLinkCameraFolder,
                    onImportVideos = onImportVideos
                )
            }
        } else {
            items(
                items = uiState.filteredVideos,
                key = { it.dedupeKey }
            ) { video ->
                VideoBackupRowCard(
                    video = video,
                    onClick = { onVideoClick(video.dedupeKey) }
                )
            }
        }
    }
}

@Composable
private fun VaultBrandHeader(uiState: VaultUiState) {
    val vaultColors = LocalVaultColors.current
    val networkIcon = when {
        !uiState.networkState.isConnected -> Icons.Filled.CloudOff
        uiState.networkState.isUnmeteredWifi -> Icons.Filled.Wifi
        else -> Icons.Filled.SignalCellularAlt
    }
    val networkTint = when {
        !uiState.networkState.isConnected -> vaultColors.alert
        uiState.networkState.isUnmeteredWifi -> vaultColors.verified
        else -> vaultColors.standby
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PulsingTallyDot(
                    color = when {
                        uiState.isWorkRunning -> MaterialTheme.colorScheme.primary
                        uiState.settings.autoBackupEnabled && uiState.settings.isYouTubeConnected ->
                            vaultColors.verified
                        else -> vaultColors.standby
                    },
                    isPulsing = uiState.isWorkRunning || uiState.isScanning
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            Text(
                text = uiState.settings.connectedChannelTitle.ifBlank {
                    stringResource(R.string.hero_tagline)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (uiState.networkState.isCharging) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, vaultColors.hairline)
                ) {
                    Icon(
                        imageVector = Icons.Filled.BatteryChargingFull,
                        contentDescription = "Charging",
                        tint = vaultColors.verified,
                        modifier = Modifier
                            .padding(6.dp)
                            .size(16.dp)
                    )
                }
            }
            StatusPill(
                label = uiState.networkState.label,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = networkTint,
                icon = networkIcon
            )
        }
    }
}

@Composable
private fun VaultOnboardingCard(
    isYouTubeConnected: Boolean,
    isConnectingYouTube: Boolean,
    hasLinkedFolder: Boolean,
    onConnectYouTube: () -> Unit,
    onLinkCameraFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, vaultColors.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_hero_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_vault_studio_hero_1796452738009),
                    contentDescription = stringResource(R.string.cd_vault_hero_image),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    StatusPill(
                        label = "PRIVATE VAULT SETUP",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        icon = Icons.Filled.Lock
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Arm Your Automatic YouTube Backup",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Connect your YouTube channel and select your Camera folder. New videos archive privately over Wi-Fi into one dedicated playlist.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ReadinessStepRow(
                    stepNumber = "01",
                    title = if (isYouTubeConnected) "YouTube Channel Connected" else "Connect YouTube Channel",
                    subtitle = "Grants upload & private backup playlist access",
                    isDone = isYouTubeConnected,
                    isBusy = isConnectingYouTube,
                    actionLabel = if (isYouTubeConnected) "Ready" else "Connect",
                    testTag = "onboarding_connect_youtube_button",
                    onClick = onConnectYouTube
                )

                ReadinessStepRow(
                    stepNumber = "02",
                    title = if (hasLinkedFolder) "Camera Folder Linked" else "Link Camera Folder (DCIM/Camera)",
                    subtitle = "Scoped folder access — no broad media permissions",
                    isDone = hasLinkedFolder,
                    isBusy = false,
                    actionLabel = if (hasLinkedFolder) "Linked" else "Select",
                    testTag = "onboarding_link_folder_button",
                    onClick = onLinkCameraFolder
                )

                if (isYouTubeConnected || hasLinkedFolder) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.End)
                            .heightIn(min = 48.dp)
                            .testTag("dismiss_onboarding_button")
                    ) {
                        Text("Hide setup checklist")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessStepRow(
    stepNumber: String,
    title: String,
    subtitle: String,
    isDone: Boolean,
    isBusy: Boolean,
    actionLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(
            1.dp,
            if (isDone) vaultColors.verified.copy(alpha = 0.4f) else vaultColors.hairline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isDone) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Completed",
                    tint = vaultColors.verified,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Text(
                    text = stepNumber,
                    style = TelemetryMonoBody,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!isDone) {
                FilledTonalButton(
                    onClick = onClick,
                    enabled = !isBusy,
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(testTag)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    } else {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveSyncHeroCard(
    uiState: VaultUiState,
    onScanAndSyncNow: () -> Unit,
    onUploadOverCellularOverride: () -> Unit,
    onTogglePauseQueue: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val statusHeadline = when {
        uiState.isScanning -> "Scanning Camera Folders…"
        uiState.isWorkRunning -> "Archiving to YouTube"
        uiState.settings.isQueuePaused -> "Backup Queue Paused"
        !uiState.settings.isYouTubeConnected -> "YouTube Not Connected"
        uiState.queuedCount > 0 && uiState.blockedByWifiPolicy -> "Waiting for Wi-Fi"
        uiState.queuedCount > 0 -> "${uiState.queuedCount} Clip(s) Queued"
        uiState.watchedFolders.isEmpty() -> "Ready to Watch Camera"
        else -> "Vault Armed · All Caught Up"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, vaultColors.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_sync_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                vaultColors.crimsonGlow,
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.14f),
                            radius = size.width * 0.72f
                        )
                    )
                }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = statusHeadline,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${uiState.settings.playlistTitle} · ${uiState.settings.defaultPrivacy.displayLabel}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                TelemetryMetricTile(
                    label = "ARCHIVED",
                    value = VaultFormatters.formatBytes(uiState.archivedBytes),
                    accent = vaultColors.verified,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricTile(
                    label = "BACKED UP",
                    value = "${uiState.backedUpCount}",
                    accent = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TelemetryMetricTile(
                    label = "IN QUEUE",
                    value = "${uiState.queuedCount}",
                    accent = if (uiState.queuedCount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onScanAndSyncNow,
                    enabled = !uiState.isScanning,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 48.dp)
                        .testTag("scan_sync_now_button")
                ) {
                    if (uiState.isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_scan_sync))
                }

                OutlinedButton(
                    onClick = onTogglePauseQueue,
                    border = BorderStroke(1.dp, vaultColors.hairline),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("pause_resume_queue_button")
                ) {
                    Icon(
                        imageVector = if (uiState.settings.isQueuePaused) {
                            Icons.Filled.PlayArrow
                        } else {
                            Icons.Filled.Pause
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (uiState.settings.isQueuePaused) "Resume" else "Pause"
                    )
                }
            }

            if (uiState.blockedByWifiPolicy && uiState.queuedCount > 0 && uiState.settings.isYouTubeConnected) {
                Surface(
                    color = vaultColors.standbyContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Wi-Fi only policy active",
                            style = MaterialTheme.typography.bodySmall,
                            color = vaultColors.standby,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onUploadOverCellularOverride,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("upload_anyway_cellular_button")
                        ) {
                            Text(
                                text = "Upload Anyway",
                                color = vaultColors.standby
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, LocalVaultColors.current.hairline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ActiveTransferCard(
    transfer: ActiveTransferTelemetry,
    onPause: () -> Unit
) {
    val pct = (transfer.progress * 100).toInt()
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("active_transfer_strip")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    PulsingTallyDot(
                        color = MaterialTheme.colorScheme.primary,
                        isPulsing = true
                    )
                    Text(
                        text = transfer.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onPause,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("active_transfer_pause_button")
                ) {
                    Text("Pause")
                }
            }

            LinearProgressIndicator(
                progress = { transfer.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${VaultFormatters.formatBytes(transfer.uploadedBytes)} / ${VaultFormatters.formatBytes(transfer.totalBytes)}",
                    style = TelemetryMonoSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "$pct% · ${VaultFormatters.formatSpeed(transfer.speedBytesPerSec)}",
                    style = TelemetryMonoSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun EmptyVaultFeedCard(
    filter: VideoFilter,
    hasLinkedFolder: Boolean,
    onLinkCameraFolder: () -> Unit,
    onImportVideos: () -> Unit
) {
    val vaultColors = LocalVaultColors.current
    val (title, subtitle) = when (filter) {
        VideoFilter.ALL -> if (hasLinkedFolder) {
            "No camera clips found yet" to "Record a new video or import clips directly with the button below."
        } else {
            "Your studio vault is ready" to "Link your DCIM/Camera folder for automatic Wi-Fi backups, or import individual videos."
        }

        VideoFilter.QUEUED -> "Queue is clear" to "Every detected camera clip has already been archived."
        VideoFilter.BACKED_UP -> "No archived clips yet" to "Completed private YouTube backups will appear here with direct links."
        VideoFilter.FAILED -> "Zero failed uploads" to "Resumable uploads automatically recover from Wi-Fi drops."
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, vaultColors.hairline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_vault_card")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (filter == VideoFilter.FAILED || filter == VideoFilter.QUEUED) {
                    Icons.Filled.CloudDone
                } else {
                    Icons.Filled.VideoLibrary
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(36.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (filter == VideoFilter.ALL) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!hasLinkedFolder) {
                        Button(
                            onClick = onLinkCameraFolder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("empty_link_folder_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CreateNewFolder,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Link Folder")
                        }
                    }
                    OutlinedButton(
                        onClick = onImportVideos,
                        border = BorderStroke(1.dp, vaultColors.hairline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("empty_import_videos_button")
                    ) {
                        Text("Import Clips")
                    }
                }
            }
        }
    }
}
