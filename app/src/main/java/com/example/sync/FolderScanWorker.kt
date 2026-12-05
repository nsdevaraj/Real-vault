package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.ReelVaultApplication

class FolderScanWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ReelVaultApplication ?: return Result.failure()
        val repository = app.repository
        val settings = repository.settingsStore.getSnapshot()

        val summary = repository.scanAllEnabledFolders()
        val pending = repository.getPendingUploadQueue()

        if (pending.isNotEmpty() && settings.autoBackupEnabled && !settings.isQueuePaused && settings.isYouTubeConnected) {
            app.workScheduler.enqueueUploadNow(settings, overrideNetworkPolicy = false)
        }

        return Result.success()
    }
}
