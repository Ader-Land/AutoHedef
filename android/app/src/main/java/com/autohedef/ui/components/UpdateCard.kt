package com.autohedef.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.update.Updater

/** Yeni sürüm yoksa hiçbir şey çizmez. */
@Composable
fun UpdateCard(modifier: Modifier = Modifier) {
    val state by Updater.state.collectAsStateWithLifecycle()
    val release = state.available ?: return
    val context = LocalContext.current
    val progress = state.progress

    Group(modifier.padding(bottom = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Yeni sürüm ${release.version}", style = MaterialTheme.typography.titleMedium)
            if (state.message.isNotEmpty()) Text(state.message)
            when {
                progress == null -> Button({ Updater.install(context) }) { Text("Güncelle") }
                progress < 1f -> {
                    Text("İndiriliyor…")
                    LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
                }
                else -> {
                    Text("Kuruluyor. Uygulama kapanacak.")
                    Button({ Updater.install(context) }) { Text("Tekrar dene") }
                }
            }
        }
    }
}
