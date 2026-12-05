package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reelVaultDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "reelvault_settings"
)

data class BackupSettings(
    val autoBackupEnabled: Boolean = true,
    val networkPolicy: NetworkPolicy = NetworkPolicy.WIFI_ONLY,
    val defaultPrivacy: YouTubePrivacy = YouTubePrivacy.PRIVATE,
    val playlistTitle: String = "ReelVault Camera Backup",
    val playlistId: String = "",
    val scanIntervalMinutes: Int = 30,
    val titleFormat: TitleFormat = TitleFormat.DATE_STAMPED,
    val isQueuePaused: Boolean = false,
    val isYouTubeConnected: Boolean = false,
    val connectedChannelTitle: String = "",
    val connectedChannelHandle: String = "",
    val onboardingDismissed: Boolean = false
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val NETWORK_POLICY = stringPreferencesKey("network_policy")
        val DEFAULT_PRIVACY = stringPreferencesKey("default_privacy")
        val PLAYLIST_TITLE = stringPreferencesKey("playlist_title")
        val PLAYLIST_ID = stringPreferencesKey("playlist_id")
        val SCAN_INTERVAL_MINUTES = intPreferencesKey("scan_interval_minutes")
        val TITLE_FORMAT = stringPreferencesKey("title_format")
        val QUEUE_PAUSED = booleanPreferencesKey("queue_paused")
        val YOUTUBE_CONNECTED = booleanPreferencesKey("youtube_connected")
        val CHANNEL_TITLE = stringPreferencesKey("channel_title")
        val CHANNEL_HANDLE = stringPreferencesKey("channel_handle")
        val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
    }

    val settingsFlow: Flow<BackupSettings> = context.reelVaultDataStore.data.map { prefs ->
        BackupSettings(
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            networkPolicy = NetworkPolicy.fromName(
                prefs[Keys.NETWORK_POLICY] ?: NetworkPolicy.WIFI_ONLY.name
            ),
            defaultPrivacy = YouTubePrivacy.fromApiValue(
                prefs[Keys.DEFAULT_PRIVACY] ?: YouTubePrivacy.PRIVATE.apiValue
            ),
            playlistTitle = prefs[Keys.PLAYLIST_TITLE] ?: "ReelVault Camera Backup",
            playlistId = prefs[Keys.PLAYLIST_ID] ?: "",
            scanIntervalMinutes = prefs[Keys.SCAN_INTERVAL_MINUTES] ?: 30,
            titleFormat = TitleFormat.fromName(
                prefs[Keys.TITLE_FORMAT] ?: TitleFormat.DATE_STAMPED.name
            ),
            isQueuePaused = prefs[Keys.QUEUE_PAUSED] ?: false,
            isYouTubeConnected = prefs[Keys.YOUTUBE_CONNECTED] ?: false,
            connectedChannelTitle = prefs[Keys.CHANNEL_TITLE] ?: "",
            connectedChannelHandle = prefs[Keys.CHANNEL_HANDLE] ?: "",
            onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false
        )
    }

    suspend fun getSnapshot(): BackupSettings = settingsFlow.first()

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setNetworkPolicy(policy: NetworkPolicy) {
        context.reelVaultDataStore.edit { it[Keys.NETWORK_POLICY] = policy.name }
    }

    suspend fun setDefaultPrivacy(privacy: YouTubePrivacy) {
        context.reelVaultDataStore.edit { it[Keys.DEFAULT_PRIVACY] = privacy.apiValue }
    }

    suspend fun setPlaylistTarget(title: String, playlistId: String = "") {
        val cleaned = title.trim().ifEmpty { "ReelVault Camera Backup" }
        context.reelVaultDataStore.edit {
            it[Keys.PLAYLIST_TITLE] = cleaned
            it[Keys.PLAYLIST_ID] = playlistId.trim()
        }
    }

    suspend fun setResolvedPlaylistId(playlistId: String) {
        context.reelVaultDataStore.edit { it[Keys.PLAYLIST_ID] = playlistId.trim() }
    }

    suspend fun setScanIntervalMinutes(minutes: Int) {
        context.reelVaultDataStore.edit { it[Keys.SCAN_INTERVAL_MINUTES] = minutes.coerceAtLeast(15) }
    }

    suspend fun setTitleFormat(format: TitleFormat) {
        context.reelVaultDataStore.edit { it[Keys.TITLE_FORMAT] = format.name }
    }

    suspend fun setQueuePaused(paused: Boolean) {
        context.reelVaultDataStore.edit { it[Keys.QUEUE_PAUSED] = paused }
    }

    suspend fun setConnectedChannel(title: String, handle: String) {
        context.reelVaultDataStore.edit {
            it[Keys.YOUTUBE_CONNECTED] = true
            it[Keys.CHANNEL_TITLE] = title
            it[Keys.CHANNEL_HANDLE] = handle
        }
    }

    suspend fun clearYouTubeConnection() {
        context.reelVaultDataStore.edit {
            it[Keys.YOUTUBE_CONNECTED] = false
            it[Keys.CHANNEL_TITLE] = ""
            it[Keys.CHANNEL_HANDLE] = ""
            it[Keys.PLAYLIST_ID] = ""
        }
    }

    suspend fun dismissOnboarding() {
        context.reelVaultDataStore.edit { it[Keys.ONBOARDING_DISMISSED] = true }
    }
}
