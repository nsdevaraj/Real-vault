package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReelVaultDao {

    @Query("SELECT * FROM watched_folders ORDER BY addedAtMs DESC")
    fun observeWatchedFolders(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM watched_folders WHERE isEnabled = 1 ORDER BY addedAtMs DESC")
    suspend fun getEnabledWatchedFolders(): List<WatchedFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchedFolder(folder: WatchedFolderEntity)

    @Query("UPDATE watched_folders SET isEnabled = :enabled WHERE treeUri = :treeUri")
    suspend fun setFolderEnabled(treeUri: String, enabled: Boolean)

    @Query(
        "UPDATE watched_folders SET lastScannedAtMs = :scannedAtMs, discoveredCount = :count WHERE treeUri = :treeUri"
    )
    suspend fun updateFolderScanStats(treeUri: String, scannedAtMs: Long, count: Int)

    @Query("DELETE FROM watched_folders WHERE treeUri = :treeUri")
    suspend fun deleteWatchedFolder(treeUri: String)

    @Query("SELECT * FROM backup_videos ORDER BY dateModifiedMs DESC, addedAtMs DESC")
    fun observeAllVideos(): Flow<List<BackupVideoEntity>>

    @Query("SELECT * FROM backup_videos WHERE dedupeKey = :dedupeKey LIMIT 1")
    suspend fun getVideoByKey(dedupeKey: String): BackupVideoEntity?

    @Query(
        """
        SELECT * FROM backup_videos
        WHERE status IN ('QUEUED', 'UPLOADING')
        ORDER BY priorityScore DESC, dateModifiedMs DESC
        """
    )
    suspend fun getPendingUploadQueue(): List<BackupVideoEntity>

    @Query(
        """
        SELECT * FROM backup_videos
        WHERE status = 'BACKED_UP' AND playlistStatus != 'ADDED' AND youtubeVideoId IS NOT NULL
        ORDER BY backedUpAtMs DESC
        """
    )
    suspend fun getVideosNeedingPlaylistSync(): List<BackupVideoEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVideoIfAbsent(video: BackupVideoEntity): Long

    @Query("UPDATE backup_videos SET uploadTitle = :newTitle WHERE dedupeKey = :dedupeKey")
    suspend fun updateUploadTitle(dedupeKey: String, newTitle: String)

    @Query("UPDATE backup_videos SET privacyStatus = :privacyApiValue WHERE dedupeKey = :dedupeKey")
    suspend fun updatePrivacyStatus(dedupeKey: String, privacyApiValue: String)

    @Query(
        """
        UPDATE backup_videos
        SET status = :status, lastError = :errorMessage
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun updateStatus(dedupeKey: String, status: String, errorMessage: String? = null)

    @Query(
        """
        UPDATE backup_videos
        SET status = 'UPLOADING',
            uploadedBytes = :uploadedBytes,
            resumableSessionUri = :sessionUri,
            lastError = NULL
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun updateUploadProgress(
        dedupeKey: String,
        uploadedBytes: Long,
        sessionUri: String?
    )

    @Query(
        """
        UPDATE backup_videos
        SET status = 'BACKED_UP',
            uploadedBytes = sizeBytes,
            resumableSessionUri = NULL,
            youtubeVideoId = :youtubeVideoId,
            playlistStatus = :playlistStatus,
            backedUpAtMs = :backedUpAtMs,
            lastError = NULL
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun markBackedUp(
        dedupeKey: String,
        youtubeVideoId: String,
        playlistStatus: String,
        backedUpAtMs: Long
    )

    @Query(
        """
        UPDATE backup_videos
        SET playlistStatus = :playlistStatus,
            lastError = :errorMessage
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun updatePlaylistStatus(
        dedupeKey: String,
        playlistStatus: String,
        errorMessage: String? = null
    )

    @Query(
        """
        UPDATE backup_videos
        SET status = 'FAILED',
            retryCount = retryCount + 1,
            lastError = :errorMessage
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun markFailed(dedupeKey: String, errorMessage: String)

    @Query(
        """
        UPDATE backup_videos
        SET status = 'QUEUED',
            priorityScore = :priorityScore,
            lastError = NULL
        WHERE dedupeKey = :dedupeKey
        """
    )
    suspend fun prioritizeAndQueue(dedupeKey: String, priorityScore: Long)

    @Query(
        """
        UPDATE backup_videos
        SET status = 'QUEUED', lastError = NULL
        WHERE status IN ('FAILED', 'PAUSED')
        """
    )
    suspend fun requeueFailedAndPaused(): Int

    @Query("UPDATE backup_videos SET status = 'PAUSED' WHERE status IN ('QUEUED', 'UPLOADING')")
    suspend fun pauseAllActiveAndQueued(): Int

    @Query("UPDATE backup_videos SET status = 'QUEUED' WHERE status = 'PAUSED'")
    suspend fun resumeAllPaused(): Int

    @Query("DELETE FROM backup_videos WHERE dedupeKey = :dedupeKey")
    suspend fun deleteVideo(dedupeKey: String)
}
