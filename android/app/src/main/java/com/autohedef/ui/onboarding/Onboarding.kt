package com.autohedef.ui.onboarding

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.autohedef.schedule.Alarms
import com.autohedef.ui.components.appSettingsIntent
import com.autohedef.ui.components.appUri
import com.autohedef.ui.components.batteryIntent
import com.autohedef.ui.components.batteryUnrestricted
import com.autohedef.ui.components.openSettings
import kotlinx.coroutines.launch

private const val STEP_NOTIFICATION = 0
private const val STEP_BATTERY = 1
private const val STEP_ALARM = 2
private const val STEP_TUTORIAL = 3

/** İlk girişten sonra: önce izin pencereleri sırayla, ardından öğretici. */
@Composable
fun Onboarding(hedef: Boolean, school: Boolean, onFinish: () -> Unit) {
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
            else -> if (hedef && Build.VERSION.SDK_INT >= 31 && !Alarms.canExact(context)) {
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, appUri(context))
            } else {
                null
            }
        }
        // Bazı telefonlarda ayar ekranı bulunmayabilir.
        if (needed == null || runCatching { screen.launch(needed) }.isFailure) step++
    }

    if (step == STEP_TUTORIAL) Tutorial(pages(hedef, school), onFinish)
}

private class Page(val title: String, val points: List<String>)

private fun pages(hedef: Boolean, school: Boolean) = listOfNotNull(
    Page(
        "Soru girişi nasıl çalışır?",
        listOf(
            "Bildirim saatinde o günün önerilen sayıları gelir; onaylayabilir ya da düzenleyebilirsin.",
            "Belirlediğin aralıkta rastgele bir dakikada siteye girilir. Onay vermezsen önerilen sayılar girilir.",
            "O güne sitede kayıt ya da not varsa dokunulmaz.",
            "Bildirim saatinde site denetlenir; bir sorun varsa giriş saatinden önce haber verilir.",
            "Otomatik girişi Bugün ekranından sen açarsın.",
        ),
    ).takeIf { hedef },
    Page(
        "Yarın",
        listOf(
            "Yarın ekranı sıradaki okul gününün derslerini, yemeğini ve teslim edilecek ödevlerini gösterir.",
            "Ders programı günde bir kez kendiliğinden yenilenir.",
            "Yemek listesini ayda bir sen eklersin; Yarın ekranındaki çatal bıçak simgesi adımları resimleriyle gösterir.",
            "Akşam özeti bunları tek bildirimde gönderir; saatini Ayarlar'dan seçersin.",
        ),
    ).takeIf { school },
    Page(
        "Ödevler",
        listOf(
            "Ödevlerin Ödevler ekranında listelenir.",
            "Her ödeve kendi durumunu verirsin; bunlar siteye gönderilmez.",
            "Arama, filtre ve sıralama arama kutusunun yanındadır.",
        ),
    ).takeIf { school },
    Page(
        "Bilmen gerekenler",
        listOfNotNull(
            "Ödev detayları aramada bulunsun diye otomatik alınır; alınan her ödev öğretmene \"Görüldü\" yansır."
                .takeIf { school },
            "Ödev takibi açıkken sabit bir bildirim durur ve pil daha çok harcanır.".takeIf { school },
            "Kaçan bir gün kendiliğinden sonradan girilmez, sana bildirilir.".takeIf { hedef },
        ),
    ),
    Page(
        "Son bir ayar",
        listOf(
            "Vivo, Xiaomi, Oppo, Huawei ve Samsung gibi telefonlar arka plandaki uygulamaları kapatabilir.",
            "Uygulama ayarlarından \"Otomatik başlatma\"yı aç ve arka planda pil kullanımına izin ver.",
            "Uygulamayı zorla durdurma.",
        ),
    ),
)

@Composable
private fun Tutorial(pages: List<Page>, onFinish: () -> Unit) {
    val context = LocalContext.current
    val pager = rememberPagerState { pages.size }
    val scope = rememberCoroutineScope()
    val index = pager.currentPage
    val last = index == pages.lastIndex
    fun go(page: Int) {
        scope.launch { pager.animateScrollToPage(page) }
    }
    BackHandler(enabled = index > 0) { go(index - 1) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LinearProgressIndicator(
                { (index + 1f) / pages.size },
                Modifier.weight(1f).semantics { contentDescription = "Sayfa ${index + 1} / ${pages.size}" },
            )
            TextButton(onFinish) { Text("Atla") }
        }
        HorizontalPager(pager, Modifier.weight(1f), pageSpacing = 24.dp) { number ->
            val page = pages[number]
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(page.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                page.points.forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
                if (number == pages.lastIndex) {
                    OutlinedButton({ openSettings(context, appSettingsIntent(context)) }) { Text("Uygulama ayarları") }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            OutlinedButton({ go(index - 1) }, enabled = index > 0) { Text("Geri") }
            Button({ if (last) onFinish() else go(index + 1) }) { Text(if (last) "Bitir" else "İleri") }
        }
    }
}
