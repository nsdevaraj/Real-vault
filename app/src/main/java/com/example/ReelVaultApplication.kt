package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.example.data.ReelVaultRepository
import com.example.data.local.ReelVaultDatabase
import com.example.data.local.SettingsStore
import com.example.data.youtube.YouTubeApiClient
import com.example.data.youtube.YouTubeAuthManager
import com.example.sync.BackupWorkScheduler
import com.example.sync.NetworkMonitor

class ReelVaultApplication : Application(), ImageLoaderFactory {

    lateinit var database: ReelVaultDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var repository: ReelVaultRepository
        private set
    lateinit var authManager: YouTubeAuthManager
        private set
    lateinit var youtubeApiClient: YouTubeApiClient
        private set
    lateinit var workScheduler: BackupWorkScheduler
        private set
    lateinit var networkMonitor: NetworkMonitor
        private set

    override fun onCreate() {
        super.onCreate()
        database = ReelVaultDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        repository = ReelVaultRepository(this, database.reelVaultDao(), settingsStore)
        authManager = YouTubeAuthManager(this)
        youtubeApiClient = YouTubeApiClient()
        workScheduler = BackupWorkScheduler(this)
        networkMonitor = NetworkMonitor(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
}
