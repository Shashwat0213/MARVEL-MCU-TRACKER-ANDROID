package com.shashwat.mcutracker.data

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.tasks.await

/**
 * Native Android Google Sign-In using Credential Manager + Firebase Auth SDK
 * (never uses WebView OAuth). Same Firebase project = same UID & data as website.
 */
object GoogleSignInHelper {
    suspend fun signInWithGoogle(context: Context): FirebaseUser {
        val credentialManager = CredentialManager.create(context)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(AppConfig.GOOGLE_WEB_CLIENT_ID)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val result = try {
            credentialManager.getCredential(request = request, context = context)
        } catch (_: GetCredentialCancellationException) {
            throw IllegalStateException("Google sign-in cancelled.")
        } catch (_: NoCredentialException) {
            throw IllegalStateException(
                "No Google credential available. Make sure SHA-1/SHA-256 is added in Firebase Console for mcutracker.com and a Google account is signed in on this device."
            )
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
}
