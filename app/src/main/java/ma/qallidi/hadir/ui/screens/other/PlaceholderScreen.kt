package ma.qallidi.hadir.ui.screens.other

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ma.qallidi.hadir.ui.theme.Hadir

@Composable
fun PlaceholderScreen(title: String, message: String) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 18.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineLarge, color = Hadir.colors.ink)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = Hadir.colors.muted)
    }
}
