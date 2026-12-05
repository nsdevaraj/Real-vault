package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAddCheck
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.example.R
import com.example.data.local.BackupStatus
import com.example.data.local.BackupVideoEntity
import com.example.data.local.PlaylistLinkStatus
import com.example.data.local.YouTubePrivacy
import com.example.ui.theme.LocalVaultColors
import com.example.ui.theme.TelemetryMonoBody
import com.example.ui.theme.TelemetryMonoSmall

@Composable
fun PulsingTallyDot(
    color: Color,
    isPulsing: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "tally_pulse")
    val alpha by transition.animateFloat(
        initialValue = if (isPulsing) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tally_alpha"
    )

    Box(
        modifier = modifier.size(12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isPulsing) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = alpha * 0.32f))
            )
        }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color.copy(alpha = if (isPulsing) alpha else 1f))
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    containerColor: Color,
    contentColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VideoThumbnailBox(
    contentUri: String,
    durationMs: Long,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val request = remember(contentUri) {
        ImageRequest.Builder(context)
            .data(Uri.parse(contentUri))
            .videoFrameMillis(1_000L)
            .crossfade(true)
            .build()
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, LocalVaultColors.current.hairline, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Filled.Videocam,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(26.dp)
        )
        AsyncImage(
            model = request,
            contentDescription = stringResource(R.string.cd_video_thumbnail),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (durationMs > 0L) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = VaultFormatters.formatDuration(durationMs),
                    style = TelemetryMonoSmall,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun VideoBackupRowCard(
    video: BackupVideoEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vaultColors = LocalVaultColors.current
    val statusStyle = remember(video.status) {
        when (video.backupStatus) {
            BackupStatus.BACKED_UP -> Triple(
                vaultColors.verifiedContainer,
                vaultColors.verified,
                Icons.Filled.CloudDone
            )
            BackupStatus.UPLOADING -> Triple(
                Color(0xFF3B1518),
                Color(0xFFFF6E6B),
                Icons.Filled.CloudUpload
            )
            BackupStatus.QUEUED -> Triple(
                Color(0xFF242832),
                Color(0xFFD0D6E2),
                Icons.Filled.Schedule
            )
            BackupStatus.PAUSED -> Triple(
                vaultColors.standbyContainer,
                vaultColors.standby,
                Icons.Filled.PauseCircleOutline
            )
            BackupStatus.FAILED -> Triple(
                vaultColors.alertContainer,
                vaultColors.alert,
                Icons.Filled.ErrorOutline
            )
            BackupStatus.SKIPPED -> Triple(
                Color(0xFF22252E),
                Color(0xFF8A91A0),
                Icons.Filled.VisibilityOff
            )
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (video.backupStatus == BackupStatus.UPLOADING) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                vaultColors.hairline
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("video_card_${video.dedupeKey.take(8)}")
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VideoThumbnailBox(
                    contentUri = video.contentUri,
                    durationMs = video.durationMs,
                    modifier = Modifier
                        .width(92.dp)
                        .height(62.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = video.uploadTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = VaultFormatters.formatBytes(video.sizeBytes),
                            style = TelemetryMonoSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "•",
                            style = TelemetryMonoSmall,
                            color = vaultColors.mutedText
                        )
                        Icon(
                            imageVector = when (video.privacy) {
                                YouTubePrivacy.PRIVATE -> Icons.Filled.Lock
                                YouTubePrivacy.UNLISTED -> Icons.Filled.VisibilityOff
                                YouTubePrivacy.PUBLIC -> Icons.Filled.Public
                            },
                            contentDescription = video.privacy.displayLabel,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = video.privacy.displayLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            label = if (video.backupStatus == BackupStatus.UPLOADING) {
                                "Uploading ${(video.progressFraction * 100).toInt()}%"
                            } else {
                                video.backupStatus.label
                            },
                            containerColor = statusStyle.first,
                            contentColor = statusStyle.second,
                            icon = statusStyle.third
                        )

                        if (video.backupStatus == BackupStatus.BACKED_UP &&
                            video.playlistLinkStatus == PlaylistLinkStatus.ADDED
                        ) {
                            StatusPill(
                                label = "Playlist",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                icon = Icons.Filled.PlaylistAddCheck
                            )
                        }
                    }
                }
            }

            if (video.backupStatus == BackupStatus.UPLOADING ||
                (video.backupStatus == BackupStatus.PAUSED && video.uploadedBytes > 0L)
            ) {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { video.progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = if (video.backupStatus == BackupStatus.UPLOADING) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        vaultColors.standby
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    strokeCap = StrokeCap.Round
                )
            }

            if (!video.lastError.isNullOrBlank() &&
                (video.backupStatus == BackupStatus.FAILED || video.backupStatus == BackupStatus.PAUSED)
            ) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = video.lastError,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (video.backupStatus == BackupStatus.FAILED) {
                        vaultColors.alert
                    } else {
                        vaultColors.standby
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VideoDetailBottomSheet(
    video: BackupVideoEntity,
    playlistTitle: String,
    onDismiss: () -> Unit,
    onSaveMetadata: (String, YouTubePrivacy) -> Unit,
    onOpenOnYouTube: (String) -> Unit,
    onPrioritizeOrRetry: () -> Unit,
    onToggleSkip: () -> Unit,
    onDeleteRecord: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val vaultColors = LocalVaultColors.current
    var editableTitle by remember(video.dedupeKey, video.uploadTitle) {
        mutableStateOf(video.uploadTitle)
    }
    var selectedPrivacy by remember(video.dedupeKey, video.privacyStatus) {
        mutableStateOf(video.privacy)
    }
    val isEditable = video.backupStatus != BackupStatus.BACKED_UP &&
        video.backupStatus != BackupStatus.UPLOADING

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                VideoThumbnailBox(
                    contentUri = video.contentUri,
                    durationMs = video.durationMs,
                    modifier = Modifier
                        .width(108.dp)
                        .height(72.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = video.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${VaultFormatters.formatBytes(video.sizeBytes)} · ${video.mimeType}",
                        style = TelemetryMonoSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = VaultFormatters.formatDateStamp(video.dateModifiedMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = vaultColors.mutedText
                    )
                }
            }

            if (isEditable) {
                OutlinedTextField(
                    value = editableTitle,
                    onValueChange = { editableTitle = it.take(100) },
                    label = { Text("YouTube Video Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = vaultColors.hairline
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_detail_title_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Upload Visibility",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        YouTubePrivacy.entries.forEach { option ->
                            FilterChip(
                                selected = selectedPrivacy == option,
                                onClick = { selectedPrivacy = option },
                                label = { Text(option.displayLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("video_privacy_${option.apiValue}")
                            )
                        }
                    }
                }

                if (editableTitle.trim() != video.uploadTitle || selectedPrivacy != video.privacy) {
                    Button(
                        onClick = { onSaveMetadata(editableTitle, selectedPrivacy) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("save_video_metadata_button")
                    ) {
                        Text("Save Title & Privacy")
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, vaultColors.hairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = video.uploadTitle,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                label = video.privacy.displayLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                icon = Icons.Filled.Lock
                            )
                            StatusPill(
                                label = "$playlistTitle · ${video.playlistLinkStatus.label}",
                                containerColor = if (video.playlistLinkStatus == PlaylistLinkStatus.ADDED) {
                                    vaultColors.verifiedContainer
                                } else {
                                    vaultColors.standbyContainer
                                },
                                contentColor = if (video.playlistLinkStatus == PlaylistLinkStatus.ADDED) {
                                    vaultColors.verified
                                } else {
                                    vaultColors.standby
                                },
                                icon = Icons.Filled.PlaylistAddCheck
                            )
                        }
                        if (!video.youtubeVideoId.isNullOrBlank()) {
                            Text(
                                text = "YouTube ID: ${video.youtubeVideoId}",
                                style = TelemetryMonoBody,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (!video.lastError.isNullOrBlank()) {
                Surface(
                    color = vaultColors.alertContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = video.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = vaultColors.alert,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            HorizontalDivider(color = vaultColors.hairline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val ytId = video.youtubeVideoId
                if (!ytId.isNullOrBlank()) {
                    Button(
                        onClick = { onOpenOnYouTube(ytId) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("open_youtube_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_open_youtube))
                    }
                } else {
                    Button(
                        onClick = {
                            onPrioritizeOrRetry()
                            onDismiss()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("prioritize_or_retry_video_button")
                    ) {
                        Icon(
                            imageVector = if (video.backupStatus == BackupStatus.FAILED) {
                                Icons.Filled.Refresh
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (video.backupStatus == BackupStatus.FAILED) "Retry Upload"
                            else "Upload Next"
                        )
                    }
                }

                if (video.backupStatus != BackupStatus.BACKED_UP) {
                    OutlinedButton(
                        onClick = {
                            onToggleSkip()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, vaultColors.hairline),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("toggle_skip_video_button")
                    ) {
                        Text(if (video.backupStatus == BackupStatus.SKIPPED) "Re-Queue" else "Skip")
                    }
                }
            }

            TextButton(
                onClick = onDeleteRecord,
                colors = ButtonDefaults.textButtonColors(contentColor = vaultColors.alert),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("remove_video_record_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Remove from ReelVault History (keeps local file)")
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
