// Asks for the phone's own lock (fingerprint, face, PIN or pattern) on Android.
package com.emberr.domain.util.system

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Returns a prompt that stays the same while the screen redraws. */
@Composable
actual fun rememberDeviceLockPrompt(): DeviceLockPrompt {
    val context = LocalContext.current

    return remember(context) {
        object : DeviceLockPrompt {
            /** Asks for the lock, or reports that the phone has none. */
            override suspend fun confirm(title: String, description: String): DeviceLockConfirmation {
                val keyguardManager = context.getSystemService(KeyguardManager::class.java)
                if (keyguardManager?.isDeviceSecure != true) return DeviceLockConfirmation.NO_DEVICE_LOCK
                val wasConfirmed = context.showDeviceLockPrompt(title, description)
                return if (wasConfirmed) DeviceLockConfirmation.CONFIRMED else DeviceLockConfirmation.NOT_CONFIRMED
            }
        }
    }
}

/** Shows the system's lock prompt and returns whether the user passed it. */
private suspend fun Context.showDeviceLockPrompt(title: String, description: String): Boolean =
    suspendCancellableCoroutine { continuation ->
        val cancellationSignal = CancellationSignal()
        continuation.invokeOnCancellation { cancellationSignal.cancel() }

        val prompt = BiometricPrompt.Builder(this)
            .setTitle(title)
            .setDescription(description)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_STRONG or Authenticators.DEVICE_CREDENTIAL)
            .build()

        prompt.authenticate(
            cancellationSignal,
            mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    if (continuation.isActive) continuation.resume(true)
                }

                override fun onAuthenticationError(errorCode: Int, errorMessage: CharSequence) {
                    if (continuation.isActive) continuation.resume(false)
                }
            }
        )
    }
