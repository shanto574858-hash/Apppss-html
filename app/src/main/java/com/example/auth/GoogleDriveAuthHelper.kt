package com.example.auth

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface DriveAuthOutcome {
    data class Authorized(val accessToken: String) : DriveAuthOutcome
    data class NeedsUserConsent(val pendingIntent: PendingIntent) : DriveAuthOutcome
    data class Failed(val message: String) : DriveAuthOutcome
}

object GoogleDriveAuthHelper {

    private val driveScopes = listOf(
        Scope("https://www.googleapis.com/auth/drive.file"),
        Scope("https://www.googleapis.com/auth/drive.readonly"),
        Scope("https://www.googleapis.com/auth/userinfo.email"),
        Scope("https://www.googleapis.com/auth/userinfo.profile")
    )

    suspend fun authorizeDrive(context: Context): DriveAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(driveScopes)
                .build()

            Identity.getAuthorizationClient(context)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (!cont.isActive) return@addOnSuccessListener
                    val token = result.accessToken
                    val pendingIntent = result.pendingIntent
                    when {
                        result.hasResolution() && pendingIntent != null -> {
                            cont.resume(DriveAuthOutcome.NeedsUserConsent(pendingIntent))
                        }
                        !token.isNullOrBlank() -> {
                            cont.resume(DriveAuthOutcome.Authorized(token))
                        }
                        else -> {
                            cont.resume(DriveAuthOutcome.Failed("Google Drive authorization returned no access token."))
                        }
                    }
                }
                .addOnFailureListener { error ->
                    if (!cont.isActive) return@addOnFailureListener
                    cont.resume(
                        DriveAuthOutcome.Failed(
                            error.localizedMessage ?: "Unable to connect Google Drive on this device."
                        )
                    )
                }
        }

    fun extractTokenFromResultIntent(context: Context, data: Intent?): Result<String> {
        return runCatching {
            val result = Identity.getAuthorizationClient(context)
                .getAuthorizationResultFromIntent(data)
            result.accessToken
                ?: throw IllegalStateException("No access token returned by Google Drive consent.")
        }
    }

    /**
     * Parses either a Google Drive folder URL:
     * https://drive.google.com/drive/folders/1AbCDef...?usp=sharing
     * or a direct folder ID / "root".
     */
    fun extractFolderIdFromInput(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty() || trimmed.equals("root", ignoreCase = true) || trimmed.equals("My Drive", ignoreCase = true)) {
            return "root"
        }
        val foldersMarker = "/folders/"
        val idx = trimmed.indexOf(foldersMarker)
        if (idx != -1) {
            val after = trimmed.substring(idx + foldersMarker.length)
            return after.substringBefore("?").substringBefore("/").trim().ifEmpty { "root" }
        }
        val idParam = "id="
        val idIdx = trimmed.indexOf(idParam)
        if (idIdx != -1) {
            val after = trimmed.substring(idIdx + idParam.length)
            return after.substringBefore("&").substringBefore("#").trim().ifEmpty { "root" }
        }
        return trimmed
    }
}
