package com.example.data.local

enum class BackupStatus(val label: String) {
    QUEUED("Queued"),
    UPLOADING("Uploading"),
    PAUSED("Paused"),
    BACKED_UP("Backed Up"),
    FAILED("Failed"),
    SKIPPED("Skipped");

    companion object {
        fun fromName(value: String): BackupStatus =
            entries.firstOrNull { it.name == value } ?: QUEUED
    }
}

enum class PlaylistLinkStatus(val label: String) {
    PENDING("Pending"),
    ADDED("In Playlist"),
    FAILED("Playlist Retry");

    companion object {
        fun fromName(value: String): PlaylistLinkStatus =
            entries.firstOrNull { it.name == value } ?: PENDING
    }
}

enum class YouTubePrivacy(val apiValue: String, val displayLabel: String) {
    PRIVATE("private", "Private"),
    UNLISTED("unlisted", "Unlisted"),
    PUBLIC("public", "Public");

    companion object {
        fun fromApiValue(value: String): YouTubePrivacy =
            entries.firstOrNull { it.apiValue == value } ?: PRIVATE
    }
}

enum class NetworkPolicy(val displayLabel: String, val subtitle: String) {
    WIFI_ONLY("Wi-Fi only", "Uploads pause automatically on cellular data"),
    WIFI_AND_CHARGING("Wi-Fi + Charging", "Uploads run on unmetered Wi-Fi while plugged in"),
    ANY_NETWORK("Any network", "Uploads run over Wi-Fi or mobile data");

    companion object {
        fun fromName(value: String): NetworkPolicy =
            entries.firstOrNull { it.name == value } ?: WIFI_ONLY
    }
}

enum class TitleFormat(val displayLabel: String, val example: String) {
    DATE_STAMPED("Date-stamped camera clip", "2026-12-04 19:30 · VID_0412"),
    ORIGINAL_FILENAME("Original file name", "VID_20261204_193012");

    companion object {
        fun fromName(value: String): TitleFormat =
            entries.firstOrNull { it.name == value } ?: DATE_STAMPED
    }
}
