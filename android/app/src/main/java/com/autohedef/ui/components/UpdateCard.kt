package com.autohedef.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/** Uygulama açılınca yeni sürümü sorar. "Sonra" denirse kart ve Ayarlar satırı durmaya devam eder. */
@Composable
fun UpdateDialog() {
    val state by Updater.state.collectAsStateWithLifecycle()
    val release = state.available?.takeIf { state.prompt } ?: return
    val context = LocalContext.current
    val progress = state.progress

    AlertDialog(
        // Yanlışlıkla dışarı dokununca kapanmasın.
        onDismissRequest = {},
        title = { Text("Yeni sürüm ${release.version}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when {
                    progress == null -> {
                        if (state.message.isNotEmpty()) Text(state.message, color = MaterialTheme.colorScheme.error)
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                            Text(release.notes.ifEmpty { "Kurulu sürüm: ${Updater.installedVersion(context)}" })
                        }
                    }
                    progress < 1f -> {
                        Text("İndiriliyor… %${(progress * 100).toInt()}")
                        LinearProgressIndicator({ progress }, Modifier.fillMaxWidth())
                    }
                    else -> Text("Kuruluyor. Uygulama kapanacak.")
                }
            }
        },
        confirmButton = {
            if (progress == null || progress == 1f) {
                Button({ Updater.install(context) }) { Text(if (progress == null) "Güncelle" else "Tekrar dene") }
            }
        },
        dismissButton = {
            TextButton({ Updater.snooze(context) }) { Text(if (progress == null) "Sonra" else "Gizle") }
        },
    )
}

/** Ayarlar satırı: denetler; yeni sürüm varsa düğmeyi dokunulan yerde gösterir. */
@Composable
fun UpdateRow() {
    val state by Updater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val release = state.available

    if (release == null) {
        ListItem(
            headlineContent = { Text("Güncellemeleri denetle") },
            supportingContent = {
                Text(
                    when {
                        state.checking -> "Denetleniyor…"
                        state.message.isNotEmpty() -> state.message
                        else -> "Sürüm ${Updater.installedVersion(context)}"
                    },
                )
            },
            modifier = Modifier.clickable(enabled = !state.checking) { Updater.check(context, manual = true) },
        )
    } else {
        val progress = state.progress
        ListItem(
            headlineContent = { Text("Yeni sürüm ${release.version}") },
            supportingContent = {
                Text(
                    when {
                        progress == null -> state.message.ifEmpty { "Sürüm ${Updater.installedVersion(context)} kurulu" }
                        progress < 1f -> "İndiriliyor… %${(progress * 100).toInt()}"
                        else -> "Kuruluyor. Uygulama kapanacak."
                    },
                )
            },
            trailingContent = {
                Button({ Updater.install(context) }, enabled = progress == null || progress == 1f) {
                    Text(if (progress == 1f) "Tekrar dene" else "Güncelle")
                }
            },
        )
    }
}
