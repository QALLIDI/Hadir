package ma.qallidi.hadir

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ma.qallidi.hadir.data.prefs.AppSettings
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.ThemeMode
import ma.qallidi.hadir.data.profile.ProfilePhoto
import ma.qallidi.hadir.data.weather.WeatherRepository
import ma.qallidi.hadir.i18n.resolve
import ma.qallidi.hadir.i18n.strings
import ma.qallidi.hadir.ui.components.ButtonKind
import ma.qallidi.hadir.ui.components.HButton
import ma.qallidi.hadir.ui.navigation.HadirNavHost
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.HadirTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var weather: WeatherRepository
    @Inject lateinit var photo: ProfilePhoto

    /** Set by the quick-settings tile and the "Fix it" notification button. */
    private val quickFix = mutableStateOf(false)

    /** App-lock state: unlocked for this foreground session; re-locks when the app is backgrounded. */
    private val authed = mutableStateOf(false)
    private var appLockOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quickFix.value = intent.wantsQuickFix()
        lifecycleScope.launch { appLockOn = settings.appLock.first() }
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val appLock by settings.appLock.collectAsStateWithLifecycle(initialValue = false)
            appLockOn = appLock
            val dark = when (s.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                )
            }
            LifecycleResumeEffect(Unit) {
                lifecycleScope.launch {
                    photo.load()
                    weather.refreshIfStale()
                }
                onPauseOrDispose { }
            }
            val locked = appLock && !authed.value
            LaunchedEffect(locked) { if (locked) promptUnlock(s.language.resolve()) }
            HadirTheme(dark = dark, lang = s.language.resolve()) {
                if (locked) {
                    LockGate { promptUnlock(s.language.resolve()) }
                } else {
                    HadirNavHost(
                        quickFix = quickFix.value,
                        onQuickFixHandled = { quickFix.value = false },
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Re-lock when the app leaves the foreground, so a reopened app asks again.
        if (appLockOn) authed.value = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsQuickFix()) quickFix.value = true
    }

    /** Shows the system biometric / device-credential prompt. If no lock is set up, don't trap the user. */
    private fun promptUnlock(lang: ma.qallidi.hadir.i18n.Lang) {
        val t = strings(lang)
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(this).canAuthenticate(allowed) != BiometricManager.BIOMETRIC_SUCCESS) {
            authed.value = true
            return
        }
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    authed.value = true
                }
            },
        )
        runCatching {
            prompt.authenticate(
                BiometricPrompt.PromptInfo.Builder()
                    .setTitle(t.lockTitle)
                    .setSubtitle(t.lockSubtitle)
                    .setAllowedAuthenticators(allowed)
                    .build(),
            )
        }
    }

    companion object {
        const val EXTRA_QUICK_FIX = "ma.qallidi.hadir.QUICK_FIX"

        fun quickFixIntent(context: android.content.Context): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_QUICK_FIX, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        private fun Intent?.wantsQuickFix() = this?.getBooleanExtra(EXTRA_QUICK_FIX, false) == true
    }
}

@androidx.compose.runtime.Composable
private fun LockGate(onUnlock: () -> Unit) {
    val c = Hadir.colors
    val t = Hadir.strings
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = c.gold, modifier = Modifier.size(48.dp))
        Text(t.lockTitle, color = c.ink, fontSize = 20.sp, modifier = Modifier.padding(top = 16.dp))
        Text(t.lockSubtitle, color = c.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, bottom = 24.dp))
        HButton(t.lockUnlock, onUnlock, kind = ButtonKind.GOLD)
    }
}
