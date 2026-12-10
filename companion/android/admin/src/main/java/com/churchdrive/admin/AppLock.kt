package com.churchdrive.admin

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** What asking the phone to check who is holding it came to. */
enum class LockResult { Passed, Cancelled, Unavailable }

/** The words for a phone that can't do the check (pure, so it is tested). [status] is a BiometricManager.canAuthenticate result. */
object AppLockText {
    const val SUCCESS = 0
    const val NONE_ENROLLED = 11
    const val NO_HARDWARE = 12
    const val HW_UNAVAILABLE = 1

    fun unavailable(status: Int): String = when (status) {
        SUCCESS -> ""
        NONE_ENROLLED -> "This phone has no screen lock or fingerprint set up. Set one in the phone's Settings to use the House PIN."
        NO_HARDWARE -> "This phone can't check a fingerprint, face or screen lock, so the House PIN stays locked."
        HW_UNAVAILABLE -> "The phone's fingerprint or face check isn't available just now. Try again in a moment."
        else -> "The phone can't check who you are just now, so the House PIN stays locked."
    }
}

/**
 * Asks the phone to check who is holding it: fingerprint or face, or the phone's own PIN, pattern or password when that is
 * what the person has. Nothing is stored; the phone does the check. A phone that can't do any of them is refused (the House PIN
 * stays locked), never let through.
 */
object AppLock {
    private const val ALLOWED = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    /** "" when the phone can check, otherwise why it can't. */
    fun problem(activity: FragmentActivity): String = AppLockText.unavailable(BiometricManager.from(activity).canAuthenticate(ALLOWED))

    fun ask(activity: FragmentActivity, title: String, subtitle: String, done: (LockResult) -> Unit) {
        if (problem(activity).isNotEmpty()) { done(LockResult.Unavailable); return }
        val prompt = BiometricPrompt(
            activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = done(LockResult.Passed)
                // Cancelled, too many tries, or the phone refused: not let through. A wrong finger is not an error: the phone lets them retry.
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = done(LockResult.Cancelled)
            },
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder().setTitle(title).setSubtitle(subtitle).setAllowedAuthenticators(ALLOWED).build(),
        )
    }
}
