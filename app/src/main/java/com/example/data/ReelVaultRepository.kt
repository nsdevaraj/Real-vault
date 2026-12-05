package com.example.data

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.data.local.BackupSettings
import com.example.data.local.BackupStatus
import com.example.data.local.BackupVideoEntity
import com.example.data.local.PlaylistLinkStatus
import com.example.data.local.ReelVaultDao
import com.example.data.local.SettingsStore
import com.example.data.local.WatchedFolderEntity
import com.example.data.local.YouTubePrivacy
import com.example.data.media.VideoMetadataReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

data class ScanSummary(
    val foldersScanned: Int,
    val totalDiscovered: Int,
    val newlyQueued: Int
)

class ReelVaultRepository(
    private val context: Context,
    private val dao: ReelVaultDao,
    val settingsStore: SettingsStore
) {
    val watchedFoldersFlow: Flow<List<WatchedFolderEntity>> = dao.observeWatchedFolders()
    val allVideosFlow: Flow<List<BackupVideoEntity>> = dao.observeAllVideos()
    val settingsFlow: Flow<BackupSettings> = settingsStore.settingsFlow

    suspend fun addWatchedFolder(treeUri: Uri): WatchedFolderEntity {
        val displayName = VideoMetadataReader.readableFolderName(treeUri)
        val folder = WatchedFolderEntity(
            treeUri = treeUri.toString(),
            displayName = displayName,
            isEnabled = true,
            lastScannedAtMs = 0L,
            discoveredCount = 0
        )
        dao.upsertWatchedFolder(folder)
        return folder
    }

    suspend fun setFolderEnabled(treeUri: String, enabled: Boolean) {
        dao.setFolderEnabled(treeUri, enabled)
    }

    suspend fun removeWatchedFolder(treeUri: String) {
        dao.deleteWatchedFolder(treeUri)
    }

    suspend fun scanAllEnabledFolders(): ScanSummary = withContext(Dispatchers.IO) {
        val settings = settingsStore.getSnapshot()
        val folders = dao.getEnabledWatchedFolders()
        var totalDiscovered = 0
        var newlyQueued = 0

        for (folder in folders) {
            val result = scanSingleFolder(folder, settings)
            totalDiscovered += result.first
            newlyQueued += result.second
        }

        ScanSummary(
            foldersScanned = folders.size,
            totalDiscovered = totalDiscovered,
            newlyQueued = newlyQueued
        )
    }

    suspend fun scanFolderByUri(treeUri: String): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val settings = settingsStore.getSnapshot()
        val folder = dao.getEnabledWatchedFolders().firstOrNull { it.treeUri == treeUri }
            ?: WatchedFolderEntity(
                treeUri = treeUri,
                displayName = VideoMetadataReader.readableFolderName(Uri.parse(treeUri))
            )
        scanSingleFolder(folder, settings)
    }

    private suspend fun scanSingleFolder(
        folder: WatchedFolderEntity,
        settings: BackupSettings
    ): Pair<Int, Int> {
        val rootDoc = DocumentFile.fromTreeUri(context, Uri.parse(folder.treeUri))
            ?: return 0 to 0

        val foundDocs = mutableListOf<DocumentFile>()
        collectVideosRecursively(rootDoc, foundDocs, maxDepth = 2)

        var newlyQueued = 0
        val initialStatus = if (settings.isQueuePaused) BackupStatus.PAUSED.name else BackupStatus.QUEUED.name

        for (doc in foundDocs) {
            val name = doc.name ?: continue
            val size = doc.length()
            if (size <= 0L) continue
            val modified = doc.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis()
            val uriStr = doc.uri.toString()
            val dedupeKey = VideoMetadataReader.buildDedupeKey(uriStr, size, modified)

            if (dao.getVideoByKey(dedupeKey) == null) {
                val durationMs = VideoMetadataReader.extractDurationMs(context, doc.uri)
                val entity = BackupVideoEntity(
                    dedupeKey = dedupeKey,
                    contentUri = uriStr,
                    folderUri = folder.treeUri,
                    displayName = name,
                    uploadTitle = VideoMetadataReader.formatUploadTitle(name, modified, settings.titleFormat),
                    mimeType = doc.type ?: "video/mp4",
                    sizeBytes = size,
                    durationMs = durationMs,
                    dateModifiedMs = modified,
                    status = initialStatus,
                    privacyStatus = settings.defaultPrivacy.apiValue
                )
                if (dao.insertVideoIfAbsent(entity) != -1L) {
                    newlyQueued++
                }
            }
        }

        dao.updateFolderScanStats(
            treeUri = folder.treeUri,
            scannedAtMs = System.currentTimeMillis(),
            count = foundDocs.size
        )
        return foundDocs.size to newlyQueued
    }

    private fun collectVideosRecursively(
        dir: DocumentFile,
        out: MutableList<DocumentFile>,
        maxDepth: Int
    ) {
        val children = try {
            dir.listFiles()
        } catch (_: Exception) {
            emptyArray()
        }
        for (child in children) {
            if (child.isDirectory && maxDepth > 0) {
                val name = child.name.orEmpty()
                if (!name.startsWith(".")) {
                    collectVideosRecursively(child, out, maxDepth - 1)
                }
            } else if (child.isFile && VideoMetadataReader.isVideoFile(child.name, child.type)) {
                out.add(child)
            }
        }
    }

    suspend fun importPickedVideos(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val settings = settingsStore.getSnapshot()
        val initialStatus = if (settings.isQueuePaused) BackupStatus.PAUSED.name else BackupStatus.QUEUED.name
        var addedCount = 0

        for (uri in uris) {
            val meta = VideoMetadataReader.readPickedVideoMeta(context, uri) ?: continue
            val dedupeKey = VideoMetadataReader.buildDedupeKey(
                uriString = meta.contentUri.toString(),
                sizeBytes = meta.sizeBytes,
                modifiedMs = meta.dateModifiedMs
            )
            val entity = BackupVideoEntity(
                dedupeKey = dedupeKey,
                contentUri = meta.contentUri.toString(),
                folderUri = null,
                displayName = meta.displayName,
                uploadTitle = VideoMetadataReader.formatUploadTitle(
                    meta.displayName,
                    meta.dateModifiedMs,
                    settings.titleFormat
                ),
                mimeType = meta.mimeType,
                sizeBytes = meta.sizeBytes,
                durationMs = meta.durationMs,
                dateModifiedMs = meta.dateModifiedMs,
                status = initialStatus,
                privacyStatus = settings.defaultPrivacy.apiValue
            )
            if (dao.insertVideoIfAbsent(entity) != -1L) {
                addedCount++
            }
        }
        addedCount
    }

    suspend fun getPendingUploadQueue(): List<BackupVideoEntity> = dao.getPendingUploadQueue()

    suspend fun getVideosNeedingPlaylistSync(): List<BackupVideoEntity> =
        dao.getVideosNeedingPlaylistSync()

    suspend fun updateUploadProgress(dedupeKey: String, uploadedBytes: Long, sessionUri: String?) {
        dao.updateUploadProgress(dedupeKey, uploadedBytes, sessionUri)
    }

    suspend fun markBackedUp(
        dedupeKey: String,
        youtubeVideoId: String,
        playlistStatus: PlaylistLinkStatus
    ) {
        dao.markBackedUp(
            dedupeKey = dedupeKey,
            youtubeVideoId = youtubeVideoId,
            playlistStatus = playlistStatus.name,
            backedUpAtMs = System.currentTimeMillis()
        )
    }

    suspend fun updatePlaylistStatus(
        dedupeKey: String,
        status: PlaylistLinkStatus,
        errorMessage: String? = null
    ) {
        dao.updatePlaylistStatus(dedupeKey, status.name, errorMessage)
    }

    suspend fun markFailed(dedupeKey: String, errorMessage: String) {
        dao.markFailed(dedupeKey, errorMessage)
    }

    suspend fun updateStatus(dedupeKey: String, status: BackupStatus, errorMessage: String? = null) {
        dao.updateStatus(dedupeKey, status.name, errorMessage)
    }

    suspend fun updateVideoDetails(dedupeKey: String, newTitle: String, privacy: YouTubePrivacy) {
        val cleaned = newTitle.trim().take(100)
        if (cleaned.isNotEmpty()) {
            dao.updateUploadTitle(dedupeKey, cleaned)
        }
        dao.updatePrivacyStatus(dedupeKey, privacy.apiValue)
    }

    suspend fun prioritizeVideo(dedupeKey: String) {
        dao.prioritizeAndQueue(dedupeKey, System.currentTimeMillis())
    }

    suspend fun retryFailedVideos(): Int = dao.requeueFailedAndPaused()

    suspend fun pauseAllUploads() {
        settingsStore.setQueuePaused(true)
        dao.pauseAllActiveAndQueued()
    }

    suspend fun resumeAllUploads() {
        settingsStore.setQueuePaused(false)
        dao.resumeAllPaused()
    }

    suspend fun deleteVideoRecord(dedupeKey: String) {
        dao.deleteVideo(dedupeKey)
    }
}
