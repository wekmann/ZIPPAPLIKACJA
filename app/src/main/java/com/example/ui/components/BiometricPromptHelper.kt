package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

object BiometricPromptHelper {

  fun isDeviceAuthAvailable(context: Context): Boolean {
    val mgr = BiometricManager.from(context)
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      val authenticators =
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
      mgr.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
    } else {
      @Suppress("DEPRECATION")
      mgr.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
    }
  }

  fun authenticate(
    context: Context,
    title: String = "Odblokuj aplikację Zipp",
    subtitle: String = "Potwierdź tożsamość odciskiem palca, twarzą lub kodem PIN urządzenia",
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) {
    val activity = context.findFragmentActivity()
    if (activity == null) {
      onError("Brak aktywnego okna FragmentActivity dla biometrii.")
      return
    }
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt =
      BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            onSuccess()
          }

          override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            super.onAuthenticationError(errorCode, errString)
            if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
              errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
              errorCode != BiometricPrompt.ERROR_CANCELED
            ) {
              onError(errString.toString())
            }
          }
        },
      )

    val builder =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(title)
        .setSubtitle(subtitle)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      builder.setAllowedAuthenticators(
        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
      )
    } else {
      @Suppress("DEPRECATION")
      builder.setDeviceCredentialAllowed(true)
    }

    runCatching { prompt.authenticate(builder.build()) }
      .onFailure { onError(it.localizedMessage ?: "Nie udało się uruchomić biometrii.") }
  }

  private tailrec fun Context.findFragmentActivity(): FragmentActivity? =
    when (this) {
      is FragmentActivity -> this
      is ContextWrapper -> baseContext.findFragmentActivity()
      else -> null
    }
}
