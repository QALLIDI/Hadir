package ma.qallidi.hadir

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import ma.qallidi.hadir.data.prefs.AppSettings
import ma.qallidi.hadir.data.prefs.SettingsRepository
import ma.qallidi.hadir.data.prefs.ThemeMode
import ma.qallidi.hadir.data.profile.ProfilePhoto
import ma.qallidi.hadir.data.weather.WeatherRepository
import ma.qallidi.hadir.i18n.resolve
import ma.qallidi.hadir.i18n.strings
import ma.qallidi.hadir.ui.lock.AppLock
import ma.qallidi.hadir.ui.lock.LockScreen
import ma.qallidi.hadir.ui.navigation.HadirNavHost
import ma.qallidi.hadir.ui.theme.Hadir
import ma.qallidi.hadir.ui.theme.HadirTheme
import ma.qallidi.hadir.ui.theme.isDark
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var weather: WeatherRepository
    @Inject lateinit var photo: ProfilePhoto

    /** Set by the quick-settings tile and the "Fix it" notification button. */
    private val quickFix = mutableStateOf(false)

    /** The prompt opens by itself once per lock; after a cancel the user taps "Unlock" (no prompt loop). */
    private var autoAsked = false

    /** The app was shown at least once, so its screens stay alive (hidden) behind the lock. */
    private val opened = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLock.prompting = false // a prompt from a previous activity can no longer answer
        quickFix.value = intent.wantsQuickFix()
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val appLock by settings.appLock.collectAsStateWithLifecycle(initialValue = null)
            val modeDark = when (s.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val dark = s.style.isDark(modeDark)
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
            // null = setting not read yet: show nothing rather than flashing the record.
            val locked = appLock == true && !AppLock.unlocked
            val lang = s.language.resolve()
            LaunchedEffect(appLock, locked) { if (appLock != null && !locked) opened.value = true }
            // Only ask while resumed: the system cancels a prompt opened by an app still coming to the front.
            LifecycleResumeEffect(locked) {
                if (locked && !autoAsked) {
                    autoAsked = true
                    unlock(lang)
                }
                onPauseOrDispose { }
            }
            HadirTheme(dark = dark, style = s.style, lang = lang) {
                Box(Modifier.fillMaxSize().background(Hadir.colors.bg)) {
                    // Kept alive under the lock, so a photo or file picked outside the app is not lost.
                    if (appLock != null && (!locked || opened.value)) {
                        Box(if (locked) Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                            HadirNavHost(
                                quickFix = quickFix.value,
                                onQuickFixHandled = { quickFix.value = false },
                            )
                        }
                    }
                    if (locked) {
                        BackHandler { moveTaskToBack(true) }
                        LockScreen(AppLock.error) { unlock(lang) }
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Re-lock when the app leaves the foreground, but not on rotation or while the prompt itself covers us.
        if (!isChangingConfigurations && !AppLock.prompting) {
            AppLock.unlocked = false
            autoAsked = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsQuickFix()) quickFix.value = true
    }

    /** Opens the system prompt. If the phone no longer has a screen lock, don't trap the user outside. */
    private fun unlock(lang: ma.qallidi.hadir.i18n.Lang) {
        if (AppLock.available(this)) strings(lang).let { AppLock.ask(this, it, it.lockTitle) } else AppLock.unlocked = true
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
