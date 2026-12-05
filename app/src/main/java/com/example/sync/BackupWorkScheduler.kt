package com.example.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.data.local.BackupSettings
import com.example.data.local.NetworkPolicy
import kotlinx.coroutines.flow.Flow
import java.util.concurrent.TimeUnit

class BackupWorkScheduler(context: Context) {

    companion object {
        const val PERIODIC_SCAN_WORK_NAME = "reelvault_periodic_camera_scan"
        const val IMMEDIATE_SCAN_WORK_NAME = "reelvault_immediate_camera_scan"
        const val UPLOAD_WORK_NAME = "reelvault_youtube_upload_queue"
    }

    private val workManager = WorkManager.getInstance(context.applicationContext)

    val uploadWorkInfosFlow: Flow<List<WorkInfo>> =
        workManager.getWorkInfosForUniqueWorkFlow(UPLOAD_WORK_NAME)

    fun syncPeriodicSchedule(settings: BackupSettings) {
        if (!settings.autoBackupEnabled) {
            workManager.cancelUniqueWork(PERIODIC_SCAN_WORK_NAME)
            return
        }

        val intervalMinutes = settings.scanIntervalMinutes.coerceAtLeast(15).toLong()
        val request = PeriodicWorkRequestBuilder<FolderScanWorker>(
            intervalMinutes,
            TimeUnit.MINUTES
        ).setConstraints(
            Constraints.Builder()
                .setRequiresBatteryNotLow(false)
                .build()
        ).build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_SCAN_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun enqueueScanNow() {
        val request = OneTimeWorkRequestBuilder<FolderScanWorker>().build()
        workManager.enqueueUniqueWork(
            IMMEDIATE_SCAN_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueUploadNow(settings: BackupSettings, overrideNetworkPolicy: Boolean = false) {
        if (settings.isQueuePaused) return

        val constraints = buildUploadConstraints(settings, overrideNetworkPolicy)
        val request = OneTimeWorkRequestBuilder<YouTubeUploadWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(
            UPLOAD_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun cancelActiveUploads() {
        workManager.cancelUniqueWork(UPLOAD_WORK_NAME)
    }

    private fun buildUploadConstraints(
        settings: BackupSettings,
        overrideNetworkPolicy: Boolean
    ): Constraints {
        if (overrideNetworkPolicy) {
            return Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        }
        return when (settings.networkPolicy) {
            NetworkPolicy.WIFI_ONLY -> Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .build()

            NetworkPolicy.WIFI_AND_CHARGING -> Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .setRequiresCharging(true)
                .build()

            NetworkPolicy.ANY_NETWORK -> Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        }
    }
}
