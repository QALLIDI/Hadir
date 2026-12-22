package ma.qallidi.hadir.ui.lock

import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import ma.qallidi.hadir.i18n.Strings

/** App lock: fingerprint / face, or the phone's PIN, pattern or password. */
object AppLock {
    /** True once the user has proved who they are; reset when the app leaves the foreground. */
    var unlocked by mutableStateOf(false)

    /** Why the last attempt failed, shown on the lock screen. null = nothing to say (or a plain cancel). */
    var error by mutableStateOf<String?>(null)

    /** The system prompt is open. On some phones it is a separate screen, which stops our activity. */
    var prompting = false

    /** Without a screen lock on the phone there is nothing to check against. */
    fun available(context: Context): Boolean =
        context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

    fun ask(activity: FragmentActivity, t: Strings, title: String, onSuccess: () -> Unit = {}) {
        error = null
        // In this state the library gives up without calling back, which would leave us waiting forever.
        if (activity.supportFragmentManager.isStateSaved) return
        prompting = true
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                prompting = false
                unlocked = true
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                prompting = false
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                if (!cancelled) error = "$errString ($errorCode)"
            }
        }
        try {
            BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback).authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .setSubtitle(t.lockSubtitle)
                    .setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                    )
                    .build(),
            )
        } catch (e: Exception) {
            prompting = false
            error = e.message ?: e.javaClass.simpleName
        }
    }
}

/** The activity behind a Compose LocalContext. */
fun Context.fragmentActivity(): FragmentActivity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is FragmentActivity) return c
        c = c.baseContext
    }
    return null
}
