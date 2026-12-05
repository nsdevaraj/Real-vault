package com.example.data.youtube

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.tasks.await

sealed interface YouTubeAuthResult {
    data class Authorized(val accessToken: String) : YouTubeAuthResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : YouTubeAuthResult
    data class Error(val message: String) : YouTubeAuthResult
}

class YouTubeAuthManager(private val context: Context) {

    companion object {
        const val SCOPE_YOUTUBE_UPLOAD = "https://www.googleapis.com/auth/youtube.upload"
        const val SCOPE_YOUTUBE_MANAGE = "https://www.googleapis.com/auth/youtube"
    }

    private val requestedScopes = listOf(
        Scope(SCOPE_YOUTUBE_UPLOAD),
        Scope(SCOPE_YOUTUBE_MANAGE)
    )

    private fun buildRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(requestedScopes)
            .build()

    suspend fun authorize(): YouTubeAuthResult {
        return try {
            val result = Identity.getAuthorizationClient(context)
                .authorize(buildRequest())
                .await()

            val pendingIntent = result.pendingIntent
            val accessToken = result.accessToken
            when {
                result.hasResolution() && pendingIntent != null ->
                    YouTubeAuthResult.NeedsConsent(pendingIntent)
                !accessToken.isNullOrBlank() ->
                    YouTubeAuthResult.Authorized(accessToken)
                else ->
                    YouTubeAuthResult.Error("Google authorization did not return a YouTube access token.")
            }
        } catch (e: ApiException) {
            YouTubeAuthResult.Error(
                "Google Play Services authorization error (${e.statusCode}). Ensure a Google account is signed in on this device."
            )
        } catch (e: Exception) {
            YouTubeAuthResult.Error(
                e.localizedMessage ?: "Unable to connect to Google YouTube authorization."
            )
        }
    }

    suspend fun getSilentAccessToken(): String? {
        return when (val result = authorize()) {
            is YouTubeAuthResult.Authorized -> result.accessToken
            else -> null
        }
    }

    fun extractTokenFromConsentResult(intent: Intent?): YouTubeAuthResult {
        if (intent == null) {
            return YouTubeAuthResult.Error("YouTube authorization was canceled.")
        }
        return try {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(intent)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                YouTubeAuthResult.Authorized(token)
            } else {
                YouTubeAuthResult.Error("No YouTube access token returned after consent.")
            }
        } catch (e: ApiException) {
            YouTubeAuthResult.Error("Authorization failed (${e.statusCode}). Please try connecting again.")
        } catch (e: Exception) {
            YouTubeAuthResult.Error(e.localizedMessage ?: "Failed to read YouTube authorization result.")
        }
    }
}
