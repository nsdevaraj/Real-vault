package com.example.data.youtube

import android.content.ContentResolver
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class YouTubeChannelInfo(
    val id: String,
    val title: String,
    val handle: String
)

data class YouTubePlaylistInfo(
    val id: String,
    val title: String,
    val privacyStatus: String
)

class YouTubeApiException(
    message: String,
    val httpCode: Int = 0,
    val isAuthError: Boolean = false,
    val isRetryable: Boolean = false
) : IOException(message)

class YouTubeApiClient {

    companion object {
        private const val DATA_API_BASE = "https://youtube.googleapis.com/youtube/v3"
        private const val UPLOAD_API_URL =
            "https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"
        // 2 MB chunk size (exact multiple of YouTube's required 256 KB granularity)
        private const val CHUNK_SIZE_BYTES = 2 * 1024 * 1024
        private val JSON_MEDIA_TYPE = "application/json; charset=UTF-8".toMediaType()
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private fun isAllowedGoogleApiUrl(url: String): Boolean {
        val parsed = url.toHttpUrlOrNull() ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host.lowercase()
        return host == "www.googleapis.com" ||
            host == "youtube.googleapis.com" ||
            host.endsWith(".googleapis.com")
    }

    suspend fun fetchMyChannel(accessToken: String): YouTubeChannelInfo? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$DATA_API_BASE/channels?part=snippet&mine=true")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw parseApiError(response.code, body, "Failed to load YouTube channel")
            }
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return@withContext null
            if (items.length() == 0) return@withContext null
            val first = items.getJSONObject(0)
            val snippet = first.optJSONObject("snippet") ?: JSONObject()
            YouTubeChannelInfo(
                id = first.optString("id"),
                title = snippet.optString("title").ifBlank { "My YouTube Channel" },
                handle = snippet.optString("customUrl").ifBlank { "@youtube" }
            )
        }
    }

    suspend fun findOrCreateBackupPlaylist(
        accessToken: String,
        desiredTitle: String,
        cachedPlaylistId: String?
    ): YouTubePlaylistInfo = withContext(Dispatchers.IO) {
        val cleanTitle = desiredTitle.trim().ifEmpty { "ReelVault Camera Backup" }

        val listRequest = Request.Builder()
            .url("$DATA_API_BASE/playlists?part=snippet,status&mine=true&maxResults=50")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .get()
            .build()

        client.newCall(listRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful) {
                val items = JSONObject(body).optJSONArray("items") ?: JSONArray()
                var matchById: YouTubePlaylistInfo? = null
                var matchByTitle: YouTubePlaylistInfo? = null
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val id = item.optString("id")
                    val snippet = item.optJSONObject("snippet")
                    val status = item.optJSONObject("status")
                    val title = snippet?.optString("title").orEmpty()
                    val privacy = status?.optString("privacyStatus").orEmpty().ifBlank { "private" }
                    if (!cachedPlaylistId.isNullOrBlank() && id == cachedPlaylistId) {
                        matchById = YouTubePlaylistInfo(id, title.ifBlank { cleanTitle }, privacy)
                    }
                    if (title.equals(cleanTitle, ignoreCase = true)) {
                        matchByTitle = YouTubePlaylistInfo(id, title, privacy)
                    }
                }
                val existing = matchById ?: matchByTitle
                if (existing != null) return@withContext existing
            } else if (response.code == 401 || response.code == 403) {
                throw parseApiError(response.code, body, "Cannot access YouTube playlists")
            }
        }

        val payload = JSONObject().apply {
            put(
                "snippet",
                JSONObject().apply {
                    put("title", cleanTitle)
                    put(
                        "description",
                        "Automatic private camera video backups archived by ReelVault."
                    )
                }
            )
            put(
                "status",
                JSONObject().apply {
                    put("privacyStatus", "private")
                }
            )
        }

        val createRequest = Request.Builder()
            .url("$DATA_API_BASE/playlists?part=snippet,status")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(createRequest).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw parseApiError(response.code, body, "Failed to create backup playlist")
            }
            val created = JSONObject(body)
            YouTubePlaylistInfo(
                id = created.getString("id"),
                title = created.optJSONObject("snippet")?.optString("title").orEmpty()
                    .ifBlank { cleanTitle },
                privacyStatus = created.optJSONObject("status")?.optString("privacyStatus").orEmpty()
                    .ifBlank { "private" }
            )
        }
    }

    suspend fun insertVideoIntoPlaylist(
        accessToken: String,
        playlistId: String,
        videoId: String
    ) = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put(
                "snippet",
                JSONObject().apply {
                    put("playlistId", playlistId)
                    put("position", 0)
                    put(
                        "resourceId",
                        JSONObject().apply {
                            put("kind", "youtube#video")
                            put("videoId", videoId)
                        }
                    )
                }
            )
        }

        val request = Request.Builder()
            .url("$DATA_API_BASE/playlistItems?part=snippet")
            .header("Authorization", "Bearer $accessToken")
            .header("Accept", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw parseApiError(response.code, body, "Failed to add video to backup playlist")
            }
        }
    }

    suspend fun uploadVideoResumable(
        contentResolver: ContentResolver,
        videoUri: Uri,
        accessToken: String,
        title: String,
        description: String,
        privacyStatus: String,
        mimeType: String,
        totalSizeBytes: Long,
        existingSessionUri: String?,
        onProgress: suspend (uploadedBytes: Long, bytesPerSec: Long, sessionUri: String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        if (totalSizeBytes <= 0L) {
            throw YouTubeApiException("Video file appears empty or unreadable.", isRetryable = false)
        }

        val safeMime = mimeType.ifBlank { "video/mp4" }
        var sessionUri = existingSessionUri?.takeIf { isAllowedGoogleApiUrl(it) }
        var offset = 0L

        if (sessionUri != null) {
            val probedOffset = probeResumableOffset(sessionUri, accessToken, totalSizeBytes)
            if (probedOffset >= 0L) {
                offset = probedOffset
            } else {
                sessionUri = null
            }
        }

        if (sessionUri == null) {
            sessionUri = initiateResumableSession(
                accessToken = accessToken,
                title = title,
                description = description,
                privacyStatus = privacyStatus,
                mimeType = safeMime,
                totalSizeBytes = totalSizeBytes
            )
            onProgress(0L, 0L, sessionUri)
        }

        val inputStream = contentResolver.openInputStream(videoUri)
            ?: throw YouTubeApiException(
                "Cannot open camera video file. Check folder access permissions.",
                isRetryable = false
            )

        inputStream.use { stream ->
            if (offset > 0L) {
                skipFully(stream, offset)
            }

            val buffer = ByteArray(CHUNK_SIZE_BYTES)
            val chunkMediaType = safeMime.toMediaType()

            while (offset < totalSizeBytes) {
                coroutineContext.ensureActive()

                val bytesToRead = minOf(CHUNK_SIZE_BYTES.toLong(), totalSizeBytes - offset).toInt()
                val readCount = readFully(stream, buffer, bytesToRead)
                if (readCount <= 0) {
                    throw YouTubeApiException(
                        "Unexpected end of video stream before reaching declared file size.",
                        isRetryable = true
                    )
                }

                val chunkStart = offset
                val chunkEnd = offset + readCount - 1
                val chunkStartMs = SystemClock.elapsedRealtime()

                val chunkBody = buffer.toRequestBody(
                    contentType = chunkMediaType,
                    offset = 0,
                    byteCount = readCount
                )

                val chunkRequest = Request.Builder()
                    .url(sessionUri)
                    .header("Authorization", "Bearer $accessToken")
                    .header("Content-Range", "bytes $chunkStart-$chunkEnd/$totalSizeBytes")
                    .put(chunkBody)
                    .build()

                client.newCall(chunkRequest).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    val elapsedMs = (SystemClock.elapsedRealtime() - chunkStartMs).coerceAtLeast(1L)
                    val speedBytesPerSec = (readCount * 1000L) / elapsedMs

                    when (response.code) {
                        200, 201 -> {
                            onProgress(totalSizeBytes, speedBytesPerSec, sessionUri)
                            val videoId = JSONObject(responseBody).optString("id")
                            if (videoId.isBlank()) {
                                throw YouTubeApiException(
                                    "Upload completed but YouTube did not return a video ID.",
                                    httpCode = response.code,
                                    isRetryable = false
                                )
                            }
                            return@withContext videoId
                        }

                        308 -> {
                            val rangeHeader = response.header("Range")
                            val serverNextOffset = parseRangeNextOffset(rangeHeader)
                            offset = if (serverNextOffset != null && serverNextOffset > chunkStart) {
                                serverNextOffset
                            } else {
                                chunkEnd + 1
                            }
                            onProgress(offset, speedBytesPerSec, sessionUri)
                        }

                        else -> {
                            throw parseApiError(response.code, responseBody, "Video chunk upload failed")
                        }
                    }
                }
            }
        }

        throw YouTubeApiException("Upload loop finished without YouTube confirmation.", isRetryable = true)
    }

    private fun initiateResumableSession(
        accessToken: String,
        title: String,
        description: String,
        privacyStatus: String,
        mimeType: String,
        totalSizeBytes: Long
    ): String {
        val metadata = JSONObject().apply {
            put(
                "snippet",
                JSONObject().apply {
                    put("title", title.take(100))
                    put("description", description)
                    put("categoryId", "22")
                }
            )
            put(
                "status",
                JSONObject().apply {
                    put("privacyStatus", privacyStatus)
                    put("selfDeclaredMadeForKids", false)
                }
            )
        }

        val request = Request.Builder()
            .url(UPLOAD_API_URL)
            .header("Authorization", "Bearer $accessToken")
            .header("X-Upload-Content-Length", totalSizeBytes.toString())
            .header("X-Upload-Content-Type", mimeType)
            .post(metadata.toString().toRequestBody(JSON_MEDIA_TYPE))
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw parseApiError(response.code, body, "Failed to initialize YouTube upload")
            }
            val location = response.header("Location")
            if (location.isNullOrBlank() || !isAllowedGoogleApiUrl(location)) {
                throw YouTubeApiException(
                    "YouTube returned an invalid upload session URL.",
                    httpCode = response.code,
                    isRetryable = true
                )
            }
            return location
        }
    }

    private fun probeResumableOffset(
        sessionUri: String,
        accessToken: String,
        totalSizeBytes: Long
    ): Long {
        val request = Request.Builder()
            .url(sessionUri)
            .header("Authorization", "Bearer $accessToken")
            .header("Content-Range", "bytes */$totalSizeBytes")
            .put(ByteArray(0).toRequestBody(null, 0, 0))
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    308 -> parseRangeNextOffset(response.header("Range")) ?: 0L
                    404, 410 -> -1L
                    else -> -1L
                }
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun parseRangeNextOffset(rangeHeader: String?): Long? {
        if (rangeHeader.isNullOrBlank()) return null
        val match = Regex("bytes=\\d+-(\\d+)").find(rangeHeader) ?: return null
        return match.groupValues[1].toLongOrNull()?.plus(1L)
    }

    private fun skipFully(stream: java.io.InputStream, bytesToSkip: Long) {
        var remaining = bytesToSkip
        val scratch = ByteArray(16 * 1024)
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                val read = stream.read(scratch, 0, minOf(scratch.size.toLong(), remaining).toInt())
                if (read < 0) break
                remaining -= read
            }
        }
    }

    private fun readFully(stream: java.io.InputStream, buffer: ByteArray, maxBytes: Int): Int {
        var totalRead = 0
        while (totalRead < maxBytes) {
            val read = stream.read(buffer, totalRead, maxBytes - totalRead)
            if (read == -1) break
            totalRead += read
        }
        return totalRead
    }

    private fun parseApiError(httpCode: Int, responseBody: String, fallback: String): YouTubeApiException {
        val extracted = try {
            JSONObject(responseBody)
                .optJSONObject("error")
                ?.optString("message")
                ?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
        val detail = extracted ?: "$fallback (HTTP $httpCode)"
        val isAuth = httpCode == 401 || httpCode == 403
        val retryable = httpCode == 408 || httpCode == 429 || httpCode in 500..599
        return YouTubeApiException(
            message = detail,
            httpCode = httpCode,
            isAuthError = isAuth,
            isRetryable = retryable
        )
    }
}
