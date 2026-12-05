package com.example.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.example.ReelVaultApplication
import com.example.data.local.BackupStatus
import com.example.data.local.PlaylistLinkStatus
import com.example.data.youtube.YouTubeApiException
import kotlinx.coroutines.CancellationException

class YouTubeUploadWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        const val CHANNEL_ID = "reelvault_uploads"
        const val NOTIFICATION_ID = 4102
        const val KEY_ACTIVE_DEDUPE_KEY = "active_dedupe_key"
        const val KEY_ACTIVE_TITLE = "active_title"
        const val KEY_UPLOADED_BYTES = "uploaded_bytes"
        const val KEY_TOTAL_BYTES = "total_bytes"
        const val KEY_SPEED_BPS = "speed_bps"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? ReelVaultApplication ?: return Result.failure()
        val repository = app.repository
        val settings = repository.settingsStore.getSnapshot()

        if (settings.isQueuePaused) {
            return Result.success()
        }

        val accessToken = app.authManager.getSilentAccessToken()
        if (accessToken.isNullOrBlank()) {
            val pending = repository.getPendingUploadQueue()
            pending.firstOrNull()?.let { first ->
                repository.updateStatus(
                    first.dedupeKey,
                    BackupStatus.PAUSED,
                    "Reconnect YouTube in Rules to resume automatic uploads."
                )
            }
            return Result.success()
        }

        val playlist = try {
            val resolved = app.youtubeApiClient.findOrCreateBackupPlaylist(
                accessToken = accessToken,
                desiredTitle = settings.playlistTitle,
                cachedPlaylistId = settings.playlistId.ifBlank { null }
            )
            if (resolved.id != settings.playlistId) {
                repository.settingsStore.setResolvedPlaylistId(resolved.id)
            }
            resolved
        } catch (e: YouTubeApiException) {
            if (e.isRetryable) return Result.retry()
            null
        } catch (_: Exception) {
            null
        }

        // Retry playlist insertion for any previously uploaded clips that still need playlist linking
        if (playlist != null) {
            val needPlaylist = repository.getVideosNeedingPlaylistSync()
            for (clip in needPlaylist) {
                val ytId = clip.youtubeVideoId ?: continue
                try {
                    app.youtubeApiClient.insertVideoIntoPlaylist(accessToken, playlist.id, ytId)
                    repository.updatePlaylistStatus(clip.dedupeKey, PlaylistLinkStatus.ADDED)
                } catch (_: Exception) {
                    // Leave for next pass
                }
            }
        }

        val queue = repository.getPendingUploadQueue()
        if (queue.isEmpty()) {
            return Result.success()
        }

        ensureNotificationChannel()

        var anyRetryableFailure = false

        for (video in queue) {
            if (isStopped) break
            val latestSettings = repository.settingsStore.getSnapshot()
            if (latestSettings.isQueuePaused) break

            try {
                try {
                    setForeground(createForegroundInfo(video.uploadTitle, 0))
                } catch (_: Exception) {
                    // Continue gracefully even if foreground promotion is restricted
                }

                repository.updateUploadProgress(
                    dedupeKey = video.dedupeKey,
                    uploadedBytes = video.uploadedBytes,
                    sessionUri = video.resumableSessionUri
                )

                val uploadedVideoId = app.youtubeApiClient.uploadVideoResumable(
                    contentResolver = applicationContext.contentResolver,
                    videoUri = Uri.parse(video.contentUri),
                    accessToken = accessToken,
                    title = video.uploadTitle,
                    description = "Backed up automatically by ReelVault from device camera.",
                    privacyStatus = video.privacyStatus,
                    mimeType = video.mimeType,
                    totalSizeBytes = video.sizeBytes,
                    existingSessionUri = video.resumableSessionUri,
                    onProgress = { uploadedBytes, speedBps, sessionUri ->
                        repository.updateUploadProgress(video.dedupeKey, uploadedBytes, sessionUri)
                        val pct = if (video.sizeBytes > 0L) {
                            ((uploadedBytes * 100L) / video.sizeBytes).toInt().coerceIn(0, 100)
                        } else {
                            0
                        }
                        setProgress(
                            workDataOf(
                                KEY_ACTIVE_DEDUPE_KEY to video.dedupeKey,
                                KEY_ACTIVE_TITLE to video.uploadTitle,
                                KEY_UPLOADED_BYTES to uploadedBytes,
                                KEY_TOTAL_BYTES to video.sizeBytes,
                                KEY_SPEED_BPS to speedBps
                            )
                        )
                        try {
                            setForeground(createForegroundInfo(video.uploadTitle, pct))
                        } catch (_: Exception) {
                            // Ignore notification update errors
                        }
                    }
                )

                val playlistStatus = if (playlist != null) {
                    try {
                        app.youtubeApiClient.insertVideoIntoPlaylist(
                            accessToken = accessToken,
                            playlistId = playlist.id,
                            videoId = uploadedVideoId
                        )
                        PlaylistLinkStatus.ADDED
                    } catch (_: Exception) {
                        PlaylistLinkStatus.FAILED
                    }
                } else {
                    PlaylistLinkStatus.PENDING
                }

                repository.markBackedUp(
                    dedupeKey = video.dedupeKey,
                    youtubeVideoId = uploadedVideoId,
                    playlistStatus = playlistStatus
                )
            } catch (ce: CancellationException) {
                repository.updateStatus(video.dedupeKey, BackupStatus.PAUSED, "Upload paused.")
                throw ce
            } catch (apiEx: YouTubeApiException) {
                if (apiEx.isAuthError) {
                    repository.updateStatus(
                        video.dedupeKey,
                        BackupStatus.FAILED,
                        "YouTube authorization expired. Reconnect in Rules."
                    )
                    return Result.failure()
                } else if (apiEx.isRetryable) {
                    repository.updateStatus(
                        video.dedupeKey,
                        BackupStatus.QUEUED,
                        "Paused by network (${apiEx.message}). Will resume automatically."
                    )
                    anyRetryableFailure = true
                } else {
                    repository.markFailed(
                        video.dedupeKey,
                        apiEx.message ?: "Upload rejected by YouTube."
                    )
                }
            } catch (e: Exception) {
                repository.markFailed(
                    video.dedupeKey,
                    e.localizedMessage ?: "Unexpected error while uploading clip."
                )
            }
        }

        return if (anyRetryableFailure) Result.retry() else Result.success()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    applicationContext.getString(R.string.notification_channel_uploads_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = applicationContext.getString(R.string.notification_channel_uploads_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun createForegroundInfo(title: String, progressPercent: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Archiving to YouTube")
            .setContentText("$title ($progressPercent%)")
            .setProgress(100, progressPercent, progressPercent == 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }
}
