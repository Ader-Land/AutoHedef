package com.autohedef.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.autohedef.R
import com.autohedef.ui.components.ConfirmDialog
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.components.SwitchRow
import com.autohedef.ui.components.UpdateCard
import com.autohedef.ui.homework.HomeworkViewModel
import com.autohedef.update.Updater

@Composable
private fun LinkRow(title: String, supporting: String? = null, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron), null) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun ChoiceRow(title: String, current: String, options: List<Pair<Int, String>>, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(current) },
            modifier = Modifier.clickable(onClickLabel = "Değiştir") { open = true },
        )
        DropdownMenu(open, { open = false }) {
            options.forEach { (value, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(value) })
            }
        }
    }
}

@Composable
fun SettingsScreen(
    homework: HomeworkViewModel,
    hedef: Boolean,
    onHedefLogin: () -> Unit,
    onSchoolLogin: () -> Unit,
    onSubjects: () -> Unit,
    onTimes: () -> Unit,
    onPermissions: () -> Unit,
    onTutorial: () -> Unit,
    onSignOut: () -> Unit,
) {
    val state by homework.state.collectAsStateWithLifecycle()
    val update by Updater.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var leavingHedef by rememberSaveable { mutableStateOf(false) }
    var leavingSchool by rememberSaveable { mutableStateOf(false) }

    ScreenScaffold("Ayarlar") { modifier ->
        ScrollColumn(modifier) {
            UpdateCard()
            if (hedef) {
                SectionTitle("Soru girişi")
                LinkRow("Dersler", "Sabit sayılar, ağırlıklar ve aralıklar", onSubjects)
                LinkRow("Saatler", "Bildirim saati ve giriş aralığı", onTimes)
            }

            if (state.signedIn) {
                SectionTitle("Ödev takibi")
                SwitchRow(
                    "Yeni ödevleri izle", state.tracking, { homework.setTracking(it) },
                    "Açıkken sabit bir bildirim durur ve pil daha çok harcanır.",
                )
                ChoiceRow(
                    "Kontrol sıklığı", "${state.interval} dakikada bir",
                    listOf(1 to "1 dakikada bir", 2 to "2 dakikada bir"),
                ) { homework.setInterval(it) }
                SwitchRow("Gece yavaşlat", state.nightSlow, { homework.setNightSlow(it) }, "00.00–07.00 arası 30 dakikada bir")
                ChoiceRow("Hatırlatma saati", "${state.reminderHour}.00", (7..22).map { it to "$it.00" }) {
                    homework.setReminderHour(it)
                }
            }

            SectionTitle("Hesaplar")
            if (hedef) {
                ListItem(
                    headlineContent = { Text("ASO Hedef hesabından çık") },
                    modifier = Modifier.clickable { leavingHedef = true },
                )
            } else {
                LinkRow("ASO Hedef'e giriş yap", "Günlük soru girişi için", onHedefLogin)
            }
            if (state.signedIn) {
                ListItem(
                    headlineContent = { Text("OkulSis hesabından çık") },
                    modifier = Modifier.clickable { leavingSchool = true },
                )
            } else {
                LinkRow("OkulSis'e giriş yap", "Ödev takibi için", onSchoolLogin)
            }

            SectionTitle("Telefon")
            LinkRow("İzinler ve telefon ayarları", onClick = onPermissions)
            LinkRow("Öğreticiyi tekrar göster", onClick = onTutorial)

            SectionTitle("Uygulama")
            ListItem(
                headlineContent = { Text("Güncellemeleri denetle") },
                supportingContent = {
                    Text(
                        when {
                            update.checking -> "Denetleniyor…"
                            update.message.isNotEmpty() && update.available == null -> update.message
                            else -> "Sürüm ${Updater.installedVersion(context)}"
                        },
                    )
                },
                modifier = Modifier.clickable(enabled = !update.checking) { Updater.check(context, manual = true) },
            )
        }
    }

    if (leavingHedef) {
        ConfirmDialog(
            "ASO Hedef'ten çıkılsın mı?",
            "Otomatik giriş kapanır; kayıtlı şifre ve planlanan sayılar silinir.",
            "Çık", onSignOut, { leavingHedef = false },
        )
    }
    if (leavingSchool) {
        ConfirmDialog(
            "OkulSis'ten çıkılsın mı?",
            "Ödev takibi durur; tüm ödevlerin ve verdiğin durumlar bu telefondan silinir. Geri alınamaz.",
            "Çık ve sil", homework::signOut, { leavingSchool = false },
        )
    }
}
