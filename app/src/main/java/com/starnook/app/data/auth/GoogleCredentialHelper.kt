package com.starnook.app.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class GoogleSignInCredentialPayload(
    val idToken: String,
    val rawNonce: String,
    val email: String,
    val displayName: String?,
    val photoUrl: String?,
)

sealed interface GoogleSignInAttempt {
    data class Success(val payload: GoogleSignInCredentialPayload) : GoogleSignInAttempt
    data object Cancelled : GoogleSignInAttempt
    data class Error(val message: String) : GoogleSignInAttempt
}

/**
 * Launches Android's native Credential Manager Google Account Picker bottom sheet
 * ("Choose an account to continue to starnook") and returns a verified Google ID Token
 * plus the raw nonce required by Supabase `/auth/v1/token?grant_type=id_token`.
 */
object GoogleCredentialHelper {

    suspend fun requestGoogleAccount(
        activityContext: Context,
        webClientId: String,
    ): GoogleSignInAttempt {
        if (webClientId.isBlank()) {
            return GoogleSignInAttempt.Error("Google Sign-In is not configured on this build.")
        }

        val rawNonce = generateRawNonce()
        val hashedNonce = sha256Hex(rawNonce)

        val option = GetSignInWithGoogleOption.Builder(webClientId.trim())
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val response = credentialManager.getCredential(
                context = activityContext,
                request = request,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleSignInAttempt.Success(
                    GoogleSignInCredentialPayload(
                        idToken = googleCred.idToken,
                        rawNonce = rawNonce,
                        email = googleCred.id,
                        displayName = googleCred.displayName,
                        photoUrl = googleCred.profilePictureUri?.toString(),
                    ),
                )
            } else {
                GoogleSignInAttempt.Error("Unexpected credential type returned by Google.")
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInAttempt.Cancelled
        } catch (_: NoCredentialException) {
            GoogleSignInAttempt.Error("No Google account available on this device.")
        } catch (err: Exception) {
            GoogleSignInAttempt.Error(err.localizedMessage ?: "Google Sign-In failed. Please try Email.")
        }
    }

    private fun generateRawNonce(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
