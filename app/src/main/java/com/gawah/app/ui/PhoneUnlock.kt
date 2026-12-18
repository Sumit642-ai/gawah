package com.gawah.app.ui

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat

/**
 * Asks for the phone's own fingerprint, face, PIN, pattern or password, using Android's built-in
 * screens. Gawah never sees or stores any of these: Android only tells it "passed" or not.
 * No library and no internet are needed.
 *
 * Android 11+: one prompt that offers fingerprint/face and the screen lock.
 * Android 10: the same, with the older switch.
 * Android 9: fingerprint prompt with a "Use PIN" button that opens the screen lock.
 * Android 8: the screen lock only.
 *
 * Create it in onCreate (it registers for an activity result).
 */
class PhoneUnlock(private val activity: ComponentActivity, private val onResult: (Result) -> Unit) {

    enum class Result { Passed, Cancelled, NoScreenLock }

    private val keyguard = activity.getSystemService(KeyguardManager::class.java)
    private val executor = ContextCompat.getMainExecutor(activity)
    private var signal: CancellationSignal? = null
    private var title = ""
    private var line = ""

    /** True while a prompt or the screen-lock page is open. */
    var busy = false
        private set

    private val screenLockPage = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        done(if (r.resultCode == Activity.RESULT_OK) Result.Passed else Result.Cancelled)
    }

    /** The phone has a PIN, pattern or password. Fingerprint and face need one too. */
    fun hasScreenLock(): Boolean = keyguard?.isDeviceSecure == true

    fun ask(title: String, line: String, pinButton: String) {
        if (busy) return
        if (!hasScreenLock()) {
            onResult(Result.NoScreenLock)
            return
        }
        busy = true
        this.title = title
        this.line = line
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) prompt(pinButton) else openScreenLock()
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun prompt(pinButton: String) {
        val b = BiometricPrompt.Builder(activity).setTitle(title).setSubtitle(line)
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
                b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            Build.VERSION.SDK_INT == Build.VERSION_CODES.Q ->
                @Suppress("DEPRECATION") b.setDeviceCredentialAllowed(true)
            else -> b.setNegativeButton(pinButton, executor) { _, _ -> openScreenLock() }
        }
        val s = CancellationSignal()
        signal = s
        val prompt = runCatching { b.build() }.getOrElse { openScreenLock(); return }
        prompt.authenticate(s, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = done(Result.Passed)

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                when (errorCode) {
                    // Android 10+: the screen lock was removed.
                    BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL -> done(Result.NoScreenLock)
                    // Android 9 with no fingerprint set up, or a sensor that is not working: use the screen lock.
                    BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT,
                    BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                    BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS,
                    -> openScreenLock()
                    else -> done(Result.Cancelled)
                }
            }
        })
    }

    private fun openScreenLock() {
        signal = null
        @Suppress("DEPRECATION")
        val intent = keyguard?.createConfirmDeviceCredentialIntent(title, line)
        if (intent == null) {
            done(Result.NoScreenLock) // null means there is no screen lock
            return
        }
        busy = true
        runCatching { screenLockPage.launch(intent) }.onFailure { done(Result.Cancelled) }
    }

    private fun done(r: Result) {
        busy = false
        signal = null
        onResult(r)
    }

    private companion object {
        /** BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL, added in Android 10. */
        const val BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL = 14
    }
}

/** What the Record screen needs to show and change the app lock. [note] is a string to show once. */
data class LockUi(
    val on: Boolean = false,
    val note: Int? = null,
    val onToggle: () -> Unit = {},
    val onNoteSeen: () -> Unit = {},
)
