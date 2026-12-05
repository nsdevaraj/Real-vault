package com.example.data.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.local.TitleFormat
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalVideoMeta(
    val contentUri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val dateModifiedMs: Long
)

object VideoMetadataReader {

    private val videoExtensions = setOf("mp4", "mov", "mkv", "webm", "3gp", "m4v", "avi")

    fun isVideoFile(name: String?, mimeType: String?): Boolean {
        if (!mimeType.isNullOrBlank() && mimeType.startsWith("video/", ignoreCase = true)) {
            return true
        }
        val ext = name?.substringAfterLast('.', "")?.lowercase(Locale.US).orEmpty()
        return ext in videoExtensions
    }

    fun readableFolderName(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val cleaned = docId.substringAfter(':', docId).trim('/')
            if (cleaned.isBlank()) "Device Storage"
            else cleaned.replace("/", " / ")
        } catch (_: Exception) {
            treeUri.lastPathSegment?.substringAfter(':')?.replace("/", " / ") ?: "Watched Folder"
        }
    }

    fun extractDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Ignore release failure
            }
        }
    }

    fun readPickedVideoMeta(context: Context, uri: Uri): LocalVideoMeta? {
        val resolver = context.contentResolver
        var displayName = "Camera_Video.mp4"
        var sizeBytes = 0L

        resolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                    displayName = cursor.getString(nameIdx)
                }
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }

        if (sizeBytes <= 0L) {
            try {
                resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                    if (afd.length > 0L) sizeBytes = afd.length
                }
            } catch (_: Exception) {
                // Keep 0 if unknown
            }
        }

        val mimeType = resolver.getType(uri) ?: "video/mp4"
        val durationMs = extractDurationMs(context, uri)
        return LocalVideoMeta(
            contentUri = uri,
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            durationMs = durationMs,
            dateModifiedMs = System.currentTimeMillis()
        )
    }

    fun buildDedupeKey(uriString: String, sizeBytes: Long, modifiedMs: Long): String {
        val input = "$uriString|$sizeBytes|$modifiedMs"
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    fun formatUploadTitle(displayName: String, modifiedMs: Long, format: TitleFormat): String {
        val baseName = displayName.substringBeforeLast('.').trim().ifBlank { "Camera Clip" }
        return when (format) {
            TitleFormat.ORIGINAL_FILENAME -> baseName.take(100)
            TitleFormat.DATE_STAMPED -> {
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(modifiedMs))
                "$stamp · $baseName".take(100)
            }
        }
    }
}
