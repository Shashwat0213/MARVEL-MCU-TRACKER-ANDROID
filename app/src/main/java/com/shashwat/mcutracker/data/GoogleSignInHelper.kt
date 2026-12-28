package com.shashwat.mcutracker.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Native Android Google Sign-In using Credential Manager + Firebase Auth SDK
 * (never uses WebView OAuth). Same Firebase project = same UID & data as website.
 *
 * Uses GetSignInWithGoogleOption (explicit Google account picker bottom sheet)
 * with GetGoogleIdOption fallback so Credential Manager doesn't spuriously fail
 * with NoCredentialException on devices with authorized/existing accounts.
 */
object GoogleSignInHelper {
    suspend fun signInWithGoogle(context: Context): FirebaseUser {
        val activityContext = context.findActivity() ?: context
        val credentialManager = CredentialManager.create(activityContext)

        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(
                GetSignInWithGoogleOption.Builder(AppConfig.GOOGLE_WEB_CLIENT_ID).build()
            )
            .build()

        val result = try {
            credentialManager.getCredential(request = primaryRequest, context = activityContext)
        } catch (_: GetCredentialCancellationException) {
            throw IllegalStateException("Google sign-in cancelled.")
        } catch (primaryErr: NoCredentialException) {
            // Fallback to GetGoogleIdOption in case device handles it differently
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(
                    GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(AppConfig.GOOGLE_WEB_CLIENT_ID)
                        .setAutoSelectEnabled(false)
                        .build()
                )
                .build()
            try {
                credentialManager.getCredential(request = fallbackRequest, context = activityContext)
            } catch (_: GetCredentialCancellationException) {
                throw IllegalStateException("Google sign-in cancelled.")
            } catch (fallbackErr: GetCredentialException) {
                val detail = fallbackErr.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: primaryErr.errorMessage?.toString()?.takeIf { it.isNotBlank() }
                    ?: fallbackErr.message
                throw IllegalStateException(
                    buildString {
                        append("Google sign-in failed: add this APK's SHA-1 & SHA-256 in Firebase Console for mcutracker.com and re-upload google-services.json.")
                        if (!detail.isNullOrBlank()) append(" ($detail)")
                    }
                )
            }
        } catch (err: GetCredentialException) {
            val detail = err.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: err.message ?: "Unknown error"
            throw IllegalStateException("Google sign-in error: $detail")
        }

        val credential = result.credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            throw IllegalStateException("Unexpected Google credential type.")
        }

        val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
        val authResult = FirebaseAuth.getInstance().signInWithCredential(firebaseCred).await()
        return authResult.user ?: throw IllegalStateException("Firebase sign-in returned no user.")
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
