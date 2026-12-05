package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "backup_videos",
    indices = [
        Index(value = ["status"]),
        Index(value = ["folderUri"]),
        Index(value = ["dateModifiedMs"])
    ]
)
data class BackupVideoEntity(
    @PrimaryKey val dedupeKey: String,
    val contentUri: String,
    val folderUri: String?,
    val displayName: String,
    val uploadTitle: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val dateModifiedMs: Long,
    val addedAtMs: Long = System.currentTimeMillis(),
    val status: String = BackupStatus.QUEUED.name,
    val uploadedBytes: Long = 0L,
    val resumableSessionUri: String? = null,
    val youtubeVideoId: String? = null,
    val playlistStatus: String = PlaylistLinkStatus.PENDING.name,
    val privacyStatus: String = YouTubePrivacy.PRIVATE.apiValue,
    val retryCount: Int = 0,
    val priorityScore: Long = 0L,
    val lastError: String? = null,
    val backedUpAtMs: Long? = null
) {
    val backupStatus: BackupStatus
        get() = BackupStatus.fromName(status)

    val playlistLinkStatus: PlaylistLinkStatus
        get() = PlaylistLinkStatus.fromName(playlistStatus)

    val privacy: YouTubePrivacy
        get() = YouTubePrivacy.fromApiValue(privacyStatus)

    val progressFraction: Float
        get() = when {
            backupStatus == BackupStatus.BACKED_UP -> 1f
            sizeBytes <= 0L -> 0f
            else -> (uploadedBytes.toFloat() / sizeBytes.toFloat()).coerceIn(0f, 1f)
        }
}
