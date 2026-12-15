package ma.qallidi.hadir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import ma.qallidi.hadir.ui.navigation.HadirNavHost
import ma.qallidi.hadir.ui.theme.HadirTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HadirTheme {
                HadirNavHost()
            }
        }
    }
}
