package com.autohedef.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.autohedef.R
import com.autohedef.schedule.Alarms
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.appSettingsIntent
import com.autohedef.ui.components.appUri
import com.autohedef.ui.components.batteryIntent
import com.autohedef.ui.components.batteryUnrestricted
import com.autohedef.ui.components.notificationSettingsIntent
import com.autohedef.ui.components.notificationsAllowed
import com.autohedef.ui.components.openSettings

@Composable
private fun PermissionRow(title: String, why: String, granted: Boolean, request: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(if (granted) "Verildi" else why) },
        leadingContent = {
            Icon(
                painterResource(if (granted) R.drawable.ic_check_circle else R.drawable.ic_warning),
                null,
                tint = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
        },
        trailingContent = if (granted) null else {
            { TextButton(request) { Text("İzin ver") } }
        },
    )
}

@Composable
fun PermissionsScreen(hedef: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    // Ayarlardan dönünce izinler yeniden okunur.
    var version by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        version++
        onPauseOrDispose {}
    }
    val notifications = remember(version) { notificationsAllowed(context) }
    val battery = remember(version) { batteryUnrestricted(context) }
    val exact = remember(version) { Alarms.canExact(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) openSettings(context, notificationSettingsIntent(context))
        version++
    }

    ScreenScaffold("İzinler", onBack) { modifier ->
        ScrollColumn(modifier) {
            PermissionRow("Bildirimler", "Bildirimler ve uyarılar gelmez.", notifications) {
                if (Build.VERSION.SDK_INT >= 33) {
                    ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    openSettings(context, notificationSettingsIntent(context))
                }
            }
            PermissionRow("Pil kısıtlaması kapalı", "Telefon arka plandaki işleri geciktirebilir.", battery) {
                openSettings(context, batteryIntent(context))
            }
            if (hedef) {
                PermissionRow("Kesin alarm", "Giriş seçilen dakikada yapılamayabilir.", exact) {
                    if (Build.VERSION.SDK_INT >= 31) {
                        openSettings(context, Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri(context)))
                    }
                }
            }
            Text(
                "Xiaomi, Huawei, Oppo, Vivo ve Samsung gibi telefonlarda ayrıca \"Otomatik başlatma\"yı aç, " +
                    "pil kullanımını \"Kısıtlamasız\" yap ve uygulamayı zorla durdurma.",
                Modifier.padding(16.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                { openSettings(context, appSettingsIntent(context)) },
                Modifier.padding(horizontal = 16.dp),
            ) { Text("Uygulama ayarları") }
        }
    }
}
