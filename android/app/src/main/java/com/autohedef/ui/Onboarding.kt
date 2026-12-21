package com.autohedef.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.autohedef.schedule.Alarms

fun appUri(context: Context): Uri = Uri.parse("package:${context.packageName}")

fun notificationsAllowed(context: Context): Boolean =
    context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

fun batteryUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)

@SuppressLint("BatteryLife")
fun batteryIntent(context: Context) = Intent(ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, appUri(context))

private const val STEP_NOTIFICATION = 0
private const val STEP_BATTERY = 1
private const val STEP_ALARM = 2
private const val STEP_TUTORIAL = 3

/** İlk girişten sonra: önce izin pencereleri sırayla, ardından öğretici. */
@Composable
fun Onboarding(onFinish: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(STEP_NOTIFICATION) }
    // Ekran yeniden kurulursa aynı pencere ikinci kez açılmasın.
    var asked by rememberSaveable { mutableIntStateOf(-1) }

    val notification = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        step = STEP_BATTERY
    }
    val screen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        step++
    }

    LaunchedEffect(step) {
        if (step == STEP_TUTORIAL || asked == step) return@LaunchedEffect
        asked = step
        val needed: Intent? = when (step) {
            STEP_NOTIFICATION -> {
                if (Build.VERSION.SDK_INT >= 33 &&
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notification.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    step = STEP_BATTERY
                }
                return@LaunchedEffect
            }
            STEP_BATTERY -> batteryIntent(context).takeUnless { batteryUnrestricted(context) }
            else -> if (Build.VERSION.SDK_INT >= 31 && !Alarms.canExact(context)) {
                Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri(context))
            } else {
                null
            }
        }
        // Bazı telefonlarda ayar ekranı bulunmayabilir.
        if (needed == null || runCatching { screen.launch(needed) }.isFailure) step++
    }

    if (step == STEP_TUTORIAL) Tutorial(onFinish)
}

private class Page(val title: String, val points: List<String>)

private val PAGES = listOf(
    Page(
        "Nasıl çalışır?",
        listOf(
            "Her gün bildirim saatinde o günün önerilen soru sayıları gelir.",
            "Onaylayabilir ya da düzeltebilirsin.",
            "Belirlediğin aralıkta rastgele bir dakikada siteye girilir. Onay vermezsen önerilen sayılar girilir.",
            "O güne sitede zaten kayıt ya da not varsa hiçbir şeye dokunulmaz.",
        ),
    ),
    Page(
        "Bugün",
        listOf(
            "Otomatik giriş anahtarı buradadır. Kapalıyken ne giriş ne bildirim olur.",
            "Sıradaki girişin günü, saati ve sayıları burada görünür.",
            "Sayıları değiştirip ya da ders ekleyip \"Onayla\"ya basabilirsin.",
            "Giriş saati geçtikten sonra açarsan günün kaydı yaklaşık 20 saniye içinde girilir.",
        ),
    ),
    Page(
        "Dersler",
        listOf(
            "Sabit sayı yazarsan o ders her gün o sayıyla girilir. Paragraf 20 olarak ayarlı.",
            "Boş bırakırsan ders ağırlığına göre seçilir. Her gün 1 ya da 2 ders seçilir.",
            "Ağırlık yükseldikçe ders daha sık çıkar; 0 ise hiç çıkmaz.",
            "Ağırlığı 0 olmayan her ders 14 günde en az bir kez çıkar.",
            "Sayı, \"en az\" ile \"en çok\" arasından rastgele belirlenir. Değişiklikten sonra \"Kaydet\"e bas.",
        ),
    ),
    Page(
        "Saatler",
        listOf(
            "Bildirim saatini ve giriş aralığını buradan ayarlarsın.",
            "Hafta içi ve hafta sonu ayrıdır.",
            "Bildirim aralıktan önce olmalı, aralık en geç 23:50'de bitmeli.",
        ),
    ),
    Page(
        "Uyarılar",
        listOf(
            "Giriş yapılınca \"Kaydedildi\" bildirimi gelir.",
            "Giriş yapılamazsa haber verilir ve denemeler sürer.",
            "23:55'te hâlâ girilmemişse sesli, ciddi bir uyarı gelir.",
            "Gün kaçarsa kendiliğinden sonradan girilmez, sana bildirilir.",
        ),
    ),
    Page(
        "Ödevler",
        listOf(
            "Alttaki \"Ödevler\" bölümünde OkulSis bilginle giriş yaparsan ödevlerin listelenir.",
            "Yeni ödev 1-2 dakikada bir kontrol edilir; bu sırada sabit bir bildirim durur ve pil daha çok harcanır.",
            "Her ödeve kendi durumunu verirsin: Gördüm, Planladım, Başladım… Bunlar siteye gönderilmez.",
            "\"Tümü\" sekmesinde her ayrıntıda arayabilir, filtreleyip sıralayabilirsin.",
            "Bunun için ödev detayları otomatik alınır; alınan her ödev öğretmene \"Görüldü\" yansır.",
        ),
    ),
    Page(
        "Son bir ayar",
        listOf(
            "Vivo, Xiaomi, Oppo, Huawei ve Samsung gibi telefonlar arka plandaki uygulamaları kapatabilir.",
            "Uygulama ayarlarından \"Otomatik başlatma\"yı aç ve arka planda pil kullanımına izin ver.",
            "Son uygulamalar ekranında AutoHedef'i kilitle; zorla durdurma.",
            "İzinleri sonradan Kurulum sekmesinden de verebilirsin. Otomatik girişi Bugün sekmesinden sen açacaksın.",
        ),
    ),
)

@Composable
private fun Tutorial(onFinish: () -> Unit) {
    val context = LocalContext.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    val page = PAGES[index]
    val last = index == PAGES.lastIndex
    BackHandler(enabled = index > 0) { index-- }

    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${index + 1} / ${PAGES.size}")
            TextButton(onFinish) { Text("Atla") }
        }
        LinearProgressIndicator({ (index + 1f) / PAGES.size }, Modifier.fillMaxWidth())
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(page.title, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            page.points.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
            if (last) {
                OutlinedButton({
                    runCatching {
                        context.startActivity(Intent(ACTION_APPLICATION_DETAILS_SETTINGS, appUri(context)))
                    }
                }) { Text("Uygulama ayarları") }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton({ index-- }, enabled = index > 0) { Text("Geri") }
            Button({ if (last) onFinish() else index++ }) { Text(if (last) "Bitir" else "İleri") }
        }
    }
}
