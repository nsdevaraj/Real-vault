package com.example.ui

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.example.ReelVaultApplication
import com.example.data.ReelVaultRepository
import com.example.data.local.BackupSettings
import com.example.data.local.BackupStatus
import com.example.data.local.BackupVideoEntity
import com.example.data.local.NetworkPolicy
import com.example.data.local.TitleFormat
import com.example.data.local.WatchedFolderEntity
import com.example.data.local.YouTubePrivacy
import com.example.data.youtube.YouTubeApiClient
import com.example.data.youtube.YouTubeAuthManager
import com.example.data.youtube.YouTubeAuthResult
import com.example.sync.BackupWorkScheduler
import com.example.sync.DeviceNetworkState
import com.example.sync.NetworkMonitor
import com.example.sync.YouTubeUploadWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class VideoFilter(val label: String) {
    ALL("All"),
    QUEUED("Queued"),
    BACKED_UP("Backed Up"),
    FAILED("Failed")
}

data class ActiveTransferTelemetry(
    val dedupeKey: String,
    val title: String,
    val uploadedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long
) {
    val progress: Float
        get() = if (totalBytes <= 0L) 0f else (uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

data class VaultUiState(
    val settings: BackupSettings = BackupSettings(),
    val watchedFolders: List<WatchedFolderEntity> = emptyList(),
    val allVideos: List<BackupVideoEntity> = emptyList(),
    val filteredVideos: List<BackupVideoEntity> = emptyList(),
    val queueVideos: List<BackupVideoEntity> = emptyList(),
    val selectedFilter: VideoFilter = VideoFilter.ALL,
    val networkState: DeviceNetworkState = DeviceNetworkState(),
    val activeTransfer: ActiveTransferTelemetry? = null,
    val isWorkRunning: Boolean = false,
    val isWorkWaitingForConstraints: Boolean = false,
    val isScanning: Boolean = false,
    val isConnectingYouTube: Boolean = false,
    val isSyncingPlaylist: Boolean = false,
    val selectedVideo: BackupVideoEntity? = null,
    val pendingConsentIntent: PendingIntent? = null,
    val snackbarMessage: String? = null
) {
    val backedUpCount: Int
        get() = allVideos.count { it.backupStatus == BackupStatus.BACKED_UP }

    val queuedCount: Int
        get() = allVideos.count {
            it.backupStatus == BackupStatus.QUEUED ||
                it.backupStatus == BackupStatus.UPLOADING ||
                it.backupStatus == BackupStatus.PAUSED
        }

    val failedCount: Int
        get() = allVideos.count { it.backupStatus == BackupStatus.FAILED }

    val archivedBytes: Long
        get() = allVideos.filter { it.backupStatus == BackupStatus.BACKED_UP }.sumOf { it.sizeBytes }

    val showOnboardingHero: Boolean
        get() = !settings.onboardingDismissed &&
            (!settings.isYouTubeConnected || watchedFolders.isEmpty())

    val blockedByWifiPolicy: Boolean
        get() = settings.networkPolicy != NetworkPolicy.ANY_NETWORK &&
            networkState.isConnected &&
            !networkState.isUnmeteredWifi
}

private data class TransientUiState(
    val selectedFilter: VideoFilter = VideoFilter.ALL,
    val isScanning: Boolean = false,
    val isConnectingYouTube: Boolean = false,
    val isSyncingPlaylist: Boolean = false,
    val selectedVideoKey: String? = null,
    val pendingConsentIntent: PendingIntent? = null,
    val snackbarMessage: String? = null
)

class VaultViewModel(
    private val repository: ReelVaultRepository,
    private val authManager: YouTubeAuthManager,
    private val youtubeApiClient: YouTubeApiClient,
    private val workScheduler: BackupWorkScheduler,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val transientState = MutableStateFlow(TransientUiState())

    private val coreDataFlow = combine(
        repository.settingsFlow,
        repository.watchedFoldersFlow,
        repository.allVideosFlow,
        networkMonitor.state,
        workScheduler.uploadWorkInfosFlow
    ) { settings, folders, videos, network, workInfos ->
        CoreBundle(settings, folders, videos, network, workInfos)
    }

    val uiState: StateFlow<VaultUiState> = combine(
        coreDataFlow,
        transientState
    ) { core, ui ->
        val runningInfo = core.workInfos.firstOrNull { it.state == WorkInfo.State.RUNNING }
        val enqueuedInfo = core.workInfos.firstOrNull { it.state == WorkInfo.State.ENQUEUED }

        val activeTransfer = runningInfo?.progress?.let { data ->
            val key = data.getString(YouTubeUploadWorker.KEY_ACTIVE_DEDUPE_KEY)
            val title = data.getString(YouTubeUploadWorker.KEY_ACTIVE_TITLE)
            if (!key.isNullOrBlank() && !title.isNullOrBlank()) {
                ActiveTransferTelemetry(
                    dedupeKey = key,
                    title = title,
                    uploadedBytes = data.getLong(YouTubeUploadWorker.KEY_UPLOADED_BYTES, 0L),
                    totalBytes = data.getLong(YouTubeUploadWorker.KEY_TOTAL_BYTES, 0L),
                    speedBytesPerSec = data.getLong(YouTubeUploadWorker.KEY_SPEED_BPS, 0L)
                )
            } else {
                null
            }
        } ?: core.videos.firstOrNull { it.backupStatus == BackupStatus.UPLOADING }?.let { active ->
            ActiveTransferTelemetry(
                dedupeKey = active.dedupeKey,
                title = active.uploadTitle,
                uploadedBytes = active.uploadedBytes,
                totalBytes = active.sizeBytes,
                speedBytesPerSec = 0L
            )
        }

        val filtered = when (ui.selectedFilter) {
            VideoFilter.ALL -> core.videos
            VideoFilter.QUEUED -> core.videos.filter {
                it.backupStatus == BackupStatus.QUEUED ||
                    it.backupStatus == BackupStatus.UPLOADING ||
                    it.backupStatus == BackupStatus.PAUSED
            }
            VideoFilter.BACKED_UP -> core.videos.filter { it.backupStatus == BackupStatus.BACKED_UP }
            VideoFilter.FAILED -> core.videos.filter { it.backupStatus == BackupStatus.FAILED }
        }

        val queueVideos = core.videos.filter {
            it.backupStatus != BackupStatus.BACKED_UP && it.backupStatus != BackupStatus.SKIPPED
        }.sortedWith(
            compareByDescending<BackupVideoEntity> { it.backupStatus == BackupStatus.UPLOADING }
                .thenByDescending { it.priorityScore }
                .thenByDescending { it.dateModifiedMs }
        )

        VaultUiState(
            settings = core.settings,
            watchedFolders = core.folders,
            allVideos = core.videos,
            filteredVideos = filtered,
            queueVideos = queueVideos,
            selectedFilter = ui.selectedFilter,
            networkState = core.network,
            activeTransfer = activeTransfer,
            isWorkRunning = runningInfo != null,
            isWorkWaitingForConstraints = runningInfo == null && enqueuedInfo != null,
            isScanning = ui.isScanning,
            isConnectingYouTube = ui.isConnectingYouTube,
            isSyncingPlaylist = ui.isSyncingPlaylist,
            selectedVideo = ui.selectedVideoKey?.let { key ->
                core.videos.firstOrNull { it.dedupeKey == key }
            },
            pendingConsentIntent = ui.pendingConsentIntent,
            snackbarMessage = ui.snackbarMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VaultUiState()
    )

    init {
        viewModelScope.launch {
            val snapshot = repository.settingsStore.getSnapshot()
            workScheduler.syncPeriodicSchedule(snapshot)
        }
    }

    fun selectFilter(filter: VideoFilter) {
        transientState.value = transientState.value.copy(selectedFilter = filter)
    }

    fun openVideoDetail(dedupeKey: String) {
        transientState.value = transientState.value.copy(selectedVideoKey = dedupeKey)
    }

    fun closeVideoDetail() {
        transientState.value = transientState.value.copy(selectedVideoKey = null)
    }

    fun clearSnackbar() {
        transientState.value = transientState.value.copy(snackbarMessage = null)
    }

    fun consumeConsentIntent() {
        transientState.value = transientState.value.copy(pendingConsentIntent = null)
    }

    fun dismissOnboarding() {
        viewModelScope.launch {
            repository.settingsStore.dismissOnboarding()
        }
    }

    fun connectYouTube() {
        if (transientState.value.isConnectingYouTube) return
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isConnectingYouTube = true)
            when (val result = authManager.authorize()) {
                is YouTubeAuthResult.Authorized -> {
                    completeYouTubeConnection(result.accessToken)
                }

                is YouTubeAuthResult.NeedsConsent -> {
                    transientState.value = transientState.value.copy(
                        isConnectingYouTube = false,
                        pendingConsentIntent = result.pendingIntent
                    )
                }

                is YouTubeAuthResult.Error -> {
                    transientState.value = transientState.value.copy(
                        isConnectingYouTube = false,
                        snackbarMessage = result.message
                    )
                }
            }
        }
    }

    fun handleYouTubeConsentResult(intent: Intent?) {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isConnectingYouTube = true)
            when (val result = authManager.extractTokenFromConsentResult(intent)) {
                is YouTubeAuthResult.Authorized -> completeYouTubeConnection(result.accessToken)
                is YouTubeAuthResult.Error -> {
                    transientState.value = transientState.value.copy(
                        isConnectingYouTube = false,
                        snackbarMessage = result.message
                    )
                }

                is YouTubeAuthResult.NeedsConsent -> {
                    transientState.value = transientState.value.copy(
                        isConnectingYouTube = false,
                        pendingConsentIntent = result.pendingIntent
                    )
                }
            }
        }
    }

    private suspend fun completeYouTubeConnection(accessToken: String) {
        try {
            val channel = youtubeApiClient.fetchMyChannel(accessToken)
            val title = channel?.title ?: "Connected YouTube Channel"
            val handle = channel?.handle ?: "@youtube"
            repository.settingsStore.setConnectedChannel(title, handle)

            val settings = repository.settingsStore.getSnapshot()
            val playlist = try {
                youtubeApiClient.findOrCreateBackupPlaylist(
                    accessToken = accessToken,
                    desiredTitle = settings.playlistTitle,
                    cachedPlaylistId = settings.playlistId.ifBlank { null }
                )
            } catch (_: Exception) {
                null
            }
            if (playlist != null) {
                repository.settingsStore.setPlaylistTarget(playlist.title, playlist.id)
            }

            val updatedSettings = repository.settingsStore.getSnapshot()
            workScheduler.syncPeriodicSchedule(updatedSettings)
            if (repository.getPendingUploadQueue().isNotEmpty() && !updatedSettings.isQueuePaused) {
                workScheduler.enqueueUploadNow(updatedSettings)
            }

            transientState.value = transientState.value.copy(
                isConnectingYouTube = false,
                snackbarMessage = "Connected to $title · Backup playlist ready."
            )
        } catch (e: Exception) {
            transientState.value = transientState.value.copy(
                isConnectingYouTube = false,
                snackbarMessage = e.localizedMessage ?: "Connected Google account, but failed to fetch YouTube channel."
            )
        }
    }

    fun disconnectYouTube() {
        viewModelScope.launch {
            workScheduler.cancelActiveUploads()
            repository.settingsStore.clearYouTubeConnection()
            transientState.value = transientState.value.copy(
                snackbarMessage = "Disconnected YouTube channel."
            )
        }
    }

    fun onFolderLinked(treeUri: Uri) {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isScanning = true)
            val folder = repository.addWatchedFolder(treeUri)
            val (found, added) = repository.scanFolderByUri(folder.treeUri)
            val settings = repository.settingsStore.getSnapshot()
            workScheduler.syncPeriodicSchedule(settings)

            if (added > 0 && settings.isYouTubeConnected && !settings.isQueuePaused) {
                workScheduler.enqueueUploadNow(settings)
            }

            transientState.value = transientState.value.copy(
                isScanning = false,
                snackbarMessage = "Watching ${folder.displayName} · $found clips found ($added queued)."
            )
        }
    }

    fun onVideosImported(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val added = repository.importPickedVideos(uris)
            val settings = repository.settingsStore.getSnapshot()
            if (added > 0 && settings.isYouTubeConnected && !settings.isQueuePaused) {
                workScheduler.enqueueUploadNow(settings)
            }
            val msg = when {
                added == 0 -> "Selected videos are already tracked in ReelVault."
                !settings.isYouTubeConnected -> "Queued $added clip(s). Connect YouTube to start uploading."
                settings.isQueuePaused -> "Added $added clip(s) while queue is paused."
                else -> "Queued $added clip(s) for private YouTube backup."
            }
            transientState.value = transientState.value.copy(snackbarMessage = msg)
        }
    }

    fun scanAndSyncNow(overrideNetworkPolicy: Boolean = false) {
        viewModelScope.launch {
            networkMonitor.refresh()
            transientState.value = transientState.value.copy(isScanning = true)
            val summary = repository.scanAllEnabledFolders()
            val settings = repository.settingsStore.getSnapshot()
            val pending = repository.getPendingUploadQueue()

            val message = when {
                !settings.isYouTubeConnected ->
                    "Scanned ${summary.foldersScanned} folder(s) (${summary.newlyQueued} new). Connect YouTube to upload."

                settings.isQueuePaused -> {
                    repository.resumeAllUploads()
                    val refreshed = repository.settingsStore.getSnapshot()
                    workScheduler.enqueueUploadNow(refreshed, overrideNetworkPolicy)
                    "Queue resumed · ${summary.newlyQueued} new clip(s) detected."
                }

                pending.isEmpty() ->
                    "Vault is up to date (${summary.totalDiscovered} camera clips verified)."

                else -> {
                    workScheduler.enqueueUploadNow(settings, overrideNetworkPolicy)
                    if (!overrideNetworkPolicy && uiState.value.blockedByWifiPolicy) {
                        "Queued ${pending.size} clip(s) · Waiting for Wi-Fi."
                    } else {
                        "Syncing ${pending.size} clip(s) to YouTube."
                    }
                }
            }

            transientState.value = transientState.value.copy(
                isScanning = false,
                snackbarMessage = message
            )
        }
    }

    fun togglePauseQueue() {
        viewModelScope.launch {
            val current = repository.settingsStore.getSnapshot()
            if (current.isQueuePaused) {
                repository.resumeAllUploads()
                val updated = repository.settingsStore.getSnapshot()
                if (updated.isYouTubeConnected && repository.getPendingUploadQueue().isNotEmpty()) {
                    workScheduler.enqueueUploadNow(updated)
                }
                transientState.value = transientState.value.copy(snackbarMessage = "Backup queue resumed.")
            } else {
                workScheduler.cancelActiveUploads()
                repository.pauseAllUploads()
                transientState.value = transientState.value.copy(snackbarMessage = "Backup queue paused.")
            }
        }
    }

    fun toggleFolderEnabled(treeUri: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.setFolderEnabled(treeUri, enabled)
        }
    }

    fun rescanFolder(treeUri: String) {
        viewModelScope.launch {
            transientState.value = transientState.value.copy(isScanning = true)
            val (found, added) = repository.scanFolderByUri(treeUri)
            val settings = repository.settingsStore.getSnapshot()
            if (added > 0 && settings.isYouTubeConnected && !settings.isQueuePaused) {
                workScheduler.enqueueUploadNow(settings)
            }
            transientState.value = transientState.value.copy(
                isScanning = false,
                snackbarMessage = "Folder scan complete · $found clips ($added newly queued)."
            )
        }
    }

    fun removeFolder(treeUri: String) {
        viewModelScope.launch {
            repository.removeWatchedFolder(treeUri)
            transientState.value = transientState.value.copy(
                snackbarMessage = "Folder unlinked from automatic watch."
            )
        }
    }

    fun prioritizeVideo(dedupeKey: String) {
        viewModelScope.launch {
            repository.prioritizeVideo(dedupeKey)
            val settings = repository.settingsStore.getSnapshot()
            if (settings.isYouTubeConnected && !settings.isQueuePaused) {
                workScheduler.enqueueUploadNow(settings)
            }
            transientState.value = transientState.value.copy(
                snackbarMessage = "Moved clip to top of upload queue."
            )
        }
    }

    fun retryAllFailed() {
        viewModelScope.launch {
            val count = repository.retryFailedVideos()
            val settings = repository.settingsStore.getSnapshot()
            if (count > 0 && settings.isYouTubeConnected && !settings.isQueuePaused) {
                workScheduler.enqueueUploadNow(settings)
            }
            transientState.value = transientState.value.copy(
                snackbarMessage = if (count > 0) "Re-queued $count clip(s) for retry." else "No failed clips to retry."
            )
        }
    }

    fun toggleSkipVideo(video: BackupVideoEntity) {
        viewModelScope.launch {
            if (video.backupStatus == BackupStatus.SKIPPED) {
                repository.updateStatus(video.dedupeKey, BackupStatus.QUEUED)
                val settings = repository.settingsStore.getSnapshot()
                if (settings.isYouTubeConnected && !settings.isQueuePaused) {
                    workScheduler.enqueueUploadNow(settings)
                }
                transientState.value = transientState.value.copy(snackbarMessage = "Clip restored to backup queue.")
            } else {
                repository.updateStatus(video.dedupeKey, BackupStatus.SKIPPED)
                transientState.value = transientState.value.copy(snackbarMessage = "Clip skipped from backup.")
            }
        }
    }

    fun updateVideoMetadata(dedupeKey: String, newTitle: String, privacy: YouTubePrivacy) {
        viewModelScope.launch {
            repository.updateVideoDetails(dedupeKey, newTitle, privacy)
            transientState.value = transientState.value.copy(
                snackbarMessage = "Updated clip upload title & privacy."
            )
        }
    }

    fun deleteVideoRecord(dedupeKey: String) {
        viewModelScope.launch {
            repository.deleteVideoRecord(dedupeKey)
            transientState.value = transientState.value.copy(
                selectedVideoKey = null,
                snackbarMessage = "Removed record from ReelVault history."
            )
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.settingsStore.setAutoBackupEnabled(enabled)
            val updated = repository.settingsStore.getSnapshot()
            workScheduler.syncPeriodicSchedule(updated)
        }
    }

    fun setNetworkPolicy(policy: NetworkPolicy) {
        viewModelScope.launch {
            repository.settingsStore.setNetworkPolicy(policy)
            val updated = repository.settingsStore.getSnapshot()
            workScheduler.cancelActiveUploads()
            if (updated.isYouTubeConnected && !updated.isQueuePaused && repository.getPendingUploadQueue().isNotEmpty()) {
                workScheduler.enqueueUploadNow(updated)
            }
            transientState.value = transientState.value.copy(
                snackbarMessage = "Upload network rule set to ${policy.displayLabel}."
            )
        }
    }

    fun setDefaultPrivacy(privacy: YouTubePrivacy) {
        viewModelScope.launch {
            repository.settingsStore.setDefaultPrivacy(privacy)
        }
    }

    fun setScanIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.settingsStore.setScanIntervalMinutes(minutes)
            val updated = repository.settingsStore.getSnapshot()
            workScheduler.syncPeriodicSchedule(updated)
        }
    }

    fun setTitleFormat(format: TitleFormat) {
        viewModelScope.launch {
            repository.settingsStore.setTitleFormat(format)
        }
    }

    fun updatePlaylistTarget(newTitle: String) {
        viewModelScope.launch {
            val cleaned = newTitle.trim().ifEmpty { "ReelVault Camera Backup" }
            repository.settingsStore.setPlaylistTarget(cleaned, "")
            syncPlaylistNow()
        }
    }

    fun syncPlaylistNow() {
        viewModelScope.launch {
            val settings = repository.settingsStore.getSnapshot()
            if (!settings.isYouTubeConnected) {
                transientState.value = transientState.value.copy(
                    snackbarMessage = "Saved playlist name. Connect YouTube to create or link it."
                )
                return@launch
            }
            transientState.value = transientState.value.copy(isSyncingPlaylist = true)
            val token = authManager.getSilentAccessToken()
            if (token.isNullOrBlank()) {
                transientState.value = transientState.value.copy(
                    isSyncingPlaylist = false,
                    snackbarMessage = "Tap Connect YouTube to authorize playlist sync."
                )
                return@launch
            }
            try {
                val playlist = youtubeApiClient.findOrCreateBackupPlaylist(
                    accessToken = token,
                    desiredTitle = settings.playlistTitle,
                    cachedPlaylistId = settings.playlistId.ifBlank { null }
                )
                repository.settingsStore.setPlaylistTarget(playlist.title, playlist.id)
                transientState.value = transientState.value.copy(
                    isSyncingPlaylist = false,
                    snackbarMessage = "Linked private playlist \"${playlist.title}\"."
                )
            } catch (e: Exception) {
                transientState.value = transientState.value.copy(
                    isSyncingPlaylist = false,
                    snackbarMessage = e.localizedMessage ?: "Unable to verify backup playlist on YouTube."
                )
            }
        }
    }

    private data class CoreBundle(
        val settings: BackupSettings,
        val folders: List<WatchedFolderEntity>,
        val videos: List<BackupVideoEntity>,
        val network: DeviceNetworkState,
        val workInfos: List<WorkInfo>
    )

    companion object {
        fun factory(application: ReelVaultApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return VaultViewModel(
                        repository = application.repository,
                        authManager = application.authManager,
                        youtubeApiClient = application.youtubeApiClient,
                        workScheduler = application.workScheduler,
                        networkMonitor = application.networkMonitor
                    ) as T
                }
            }
    }
}
