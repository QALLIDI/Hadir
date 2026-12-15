package ma.qallidi.hadir

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import ma.qallidi.hadir.domain.model.Weather
import ma.qallidi.hadir.ui.navigation.HadirNavHost
import ma.qallidi.hadir.ui.theme.HadirTheme
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var weather: WeatherRepository
    @Inject lateinit var photo: ProfilePhoto

    /** Set by the quick-settings tile and the "Fix it" notification button. */
    private val quickFix = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        quickFix.value = intent.wantsQuickFix()
        setContent {
            val s by settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val now by weather.current.collectAsStateWithLifecycle(initialValue = null)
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
            HadirTheme(dark = dark) {
                HadirNavHost(
                    sky = if (s.weatherSky) now?.weather ?: Weather.SUNNY else null,
                    dark = dark,
                    quickFix = quickFix.value,
                    onQuickFixHandled = { quickFix.value = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsQuickFix()) quickFix.value = true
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
