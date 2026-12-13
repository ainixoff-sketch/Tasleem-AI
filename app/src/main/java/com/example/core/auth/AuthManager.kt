package com.example.core.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

data class AuthUser(
  val uid: String,
  val displayName: String,
  val email: String?,
  val photoUrl: String?,
)

interface AuthController {
  val currentUserFlow: Flow<AuthUser?>
  val currentUser: AuthUser?

  fun attemptAutoSignIn(
    context: Context,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
  )

  fun signInWithGoogle(
    context: Context,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthCancelled: () -> Unit,
    onAuthError: (String) -> Unit,
  )

  fun signOut(
    context: Context,
    scope: CoroutineScope,
    onBeforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {},
  )
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    trySend(firebaseAuth.currentUser)
  }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

private fun FirebaseUser.toAuthUser(): AuthUser = AuthUser(
  uid = uid,
  displayName = displayName?.takeIf { it.isNotBlank() }
    ?: email?.substringBefore("@")?.takeIf { it.isNotBlank() }
    ?: "Tasleem User",
  email = email,
  photoUrl = photoUrl?.toString(),
)

private tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

class FirebaseAuthController(
  private val auth: FirebaseAuth = Firebase.auth,
) : AuthController {

  override val currentUserFlow: Flow<AuthUser?> =
    auth.authStateFlow().map { it?.toAuthUser() }

  override val currentUser: AuthUser?
    get() = auth.currentUser?.toAuthUser()

  override fun attemptAutoSignIn(
    context: Context,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
  ) {
    if (auth.currentUser != null) {
      onAuthSuccess()
      return
    }
    val activity = context.findActivity() ?: run {
      onUnauthenticated()
      return
    }
    val clientId = try {
      context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
      onUnauthenticated()
      return
    }

    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(clientId)
      .setAutoSelectEnabled(true)
      .build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(googleIdOption)
      .build()

    scope.launch {
      try {
        val credential = credentialManager.getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
          auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
          onAuthSuccess()
        } else {
          onUnauthenticated()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.d(TAG, "Silent auto sign-in unavailable: ${e.message}")
        onUnauthenticated()
      }
    }
  }

  override fun signInWithGoogle(
    context: Context,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthCancelled: () -> Unit,
    onAuthError: (String) -> Unit,
  ) {
    val activity = context.findActivity() ?: run {
      onAuthError("Unable to launch Google Sign-In without an Activity context.")
      return
    }
    val clientId = try {
      context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
      onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
      return
    }

    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
      .addCredentialOption(signInOption)
      .build()

    scope.launch {
      try {
        val credential = credentialManager.getCredential(activity, request).credential
        if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
          auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
          onAuthSuccess()
        } else {
          onAuthError("Unexpected credential type returned by Google Sign-In.")
        }
      } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
        onAuthCancelled()
      } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google credential available: ${e.message}", e)
        onAuthError("No Google account found on this device. Add a Google account in Settings and try again.")
      } catch (e: GetCredentialException) {
        Log.e(TAG, "Credential Manager error during Google Sign-In", e)
        onAuthError(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In failed", e)
        onAuthError(e.localizedMessage ?: "Sign in failed. Please check your connection and try again.")
      }
    }
  }

  override fun signOut(
    context: Context,
    scope: CoroutineScope,
    onBeforeSignOut: suspend () -> Unit,
    onSignOutComplete: () -> Unit,
  ) {
    val credentialManager = CredentialManager.create(context.applicationContext)
    scope.launch {
      withContext(NonCancellable) {
        try {
          onBeforeSignOut()
        } catch (e: Exception) {
          Log.w(TAG, "Pre-signout cleanup warning: ${e.message}")
        }
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w(TAG, "Failed to clear credential state: ${e.message}")
        } finally {
          auth.signOut()
          onSignOutComplete()
        }
      }
    }
  }
}
