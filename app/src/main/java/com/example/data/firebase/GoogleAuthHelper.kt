package com.example.data.firebase

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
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
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? =
  when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
  }

object GoogleAuthHelper {
  private const val TAG = "Auth"

  private fun getWebClientId(context: Context): String? =
    runCatching { context.getString(R.string.default_web_client_id) }
      .getOrNull()
      ?.trim()
      ?.takeIf { it.isNotBlank() }

  private fun currentSigningSha1(context: Context): String {
    return runCatching {
      val sigBytes =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
          info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
          @Suppress("DEPRECATION")
          val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
          @Suppress("DEPRECATION")
          info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching "nieznany"
      val digest = MessageDigest.getInstance("SHA-1").digest(sigBytes)
      digest.joinToString(":") { "%02X".format(it) }
    }.getOrDefault("nieznany")
  }

  private fun isPureUserCancellation(message: String?): Boolean {
    if (message.isNullOrBlank()) return true
    val lower = message.lowercase()
    val errorMarkers = listOf("error", "failed", "reauth", "developer", "mismatch", "[10]", "[16]", "[28444]", "12500", "12501")
    if (errorMarkers.any { lower.contains(it) }) return false
    return lower.contains("cancel") || lower.contains("dismiss")
  }

  private fun formatDiagnosticError(context: Context, prefix: String, err: Throwable): String {
    val detail = err.localizedMessage?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
    val lower = detail.lowercase()
    val hint =
      when {
        lower.contains("28444") || lower.contains("developer") || lower.contains("10") || lower.contains("16") || lower.contains("reauth") ->
          "\nSprawdź odcisk SHA-1 tego APK (${currentSigningSha1(context)}) dla pakietu ${context.packageName} w Firebase Authentication."
        err is FirebaseAuthException ->
          "\nKod Firebase: ${err.errorCode} (${context.packageName})."
        else -> ""
      }
    return "$prefix: $detail$hint"
  }

  fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onUnauthenticated: () -> Unit,
  ) {
    val existing = runCatching { Firebase.auth.currentUser }.getOrNull()
    if (existing != null) {
      onAuthSuccess(existing)
      return
    }
    val activity = context.findActivity() ?: run {
      onUnauthenticated()
      return
    }
    val clientId = getWebClientId(context) ?: run {
      onUnauthenticated()
      return
    }
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

    scope.launch {
      try {
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
          val result = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
          val user = result.user
          if (user != null) onAuthSuccess(user) else onUnauthenticated()
        } else {
          onUnauthenticated()
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Auto Sign-In skipped: ${e.javaClass.simpleName}: ${e.message}")
        onUnauthenticated()
      }
    }
  }

  fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: (FirebaseUser) -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit = {},
  ) {
    val activity = context.findActivity() ?: run {
      onAuthError("Nie można uruchomić logowania Google bez kontekstu Activity.")
      return
    }
    val clientId = getWebClientId(context) ?: run {
      onAuthError("Brak konfiguracji Firebase (default_web_client_id) w tej paczce APK.")
      return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

    scope.launch {
      try {
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
          val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
          if (token.isBlank()) {
            onAuthError("Google nie zwrócił tokenu logowania. Spróbuj ponownie.")
            return@launch
          }
          val result = Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
          val user = result.user
          if (user != null) {
            onAuthSuccess(user)
          } else {
            onAuthError("Firebase nie zwrócił konta po wyborze Google.")
          }
        } else {
          onAuthError("Nieoczekiwany typ poświadczeń Google (${cred.type}).")
        }
      } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled or Play Services rejected: ${e.message}", e)
        if (isPureUserCancellation(e.message)) {
          onAuthCancelled()
        } else {
          onAuthError(formatDiagnosticError(context, "Google przerwało logowanie", e))
        }
      } catch (e: NoCredentialException) {
        Log.w(TAG, "No Google credentials found: ${e.message}", e)
        onAuthError("Brak dostępnego konta Google na tym urządzeniu. Dodaj konto Google w ustawieniach telefonu i spróbuj ponownie.")
      } catch (e: GetCredentialException) {
        Log.e(TAG, "CredentialManager error: ${e.type} - ${e.message}", e)
        onAuthError(formatDiagnosticError(context, "Błąd logowania Google (${e.type})", e))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Firebase Google Sign-In failed", e)
        onAuthError(formatDiagnosticError(context, "Nie udało się zalogować do chmury Zipp", e))
      }
    }
  }

  fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
  ) {
    scope.launch {
      withContext(NonCancellable) {
        try {
          credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
          Log.w(TAG, "Failed to clear credential state: ${e.message}")
        } finally {
          runCatching { Firebase.auth.signOut() }
          onSignOutComplete()
        }
      }
    }
  }
}
