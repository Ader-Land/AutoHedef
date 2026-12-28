package com.autohedef.ui.tomorrow

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.autohedef.R
import com.autohedef.data.MenuSource
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.ScrollColumn
import com.autohedef.ui.components.SectionTitle
import com.autohedef.ui.theme.tabular

private const val OKULSIS = "com.bilsa.bilsa_demo"

/** Görseldeki turuncu çerçeve dokunulacak yeri gösterir; [picture] bunu ekran okuyucuya anlatır. */
private class Step(val title: String, val detail: String, @DrawableRes val image: Int, val picture: String)

private val steps = listOf(
    Step(
        "Tüm menü'yü aç", "OkulSis uygulamasında, ana sayfanın altındaki satıra dokun.",
        R.drawable.guide_1, "OkulSis ana sayfasının altında Tüm menü satırı işaretli",
    ),
    Step(
        "Yemek Listesi'ni seç", "Listeyi aşağı kaydır; \"Duyuru ve Anket\" bölümündedir.",
        R.drawable.guide_2, "Duyuru ve Anket bölümünde Yemek Listesi işaretli",
    ),
    Step(
        "Ayı aç", "İstediğin ayın yanındaki yeşil Detay Görüntüle düğmesine dokun.",
        R.drawable.guide_3, "Ay listesinde ilk Detay Görüntüle düğmesi işaretli",
    ),
    Step(
        "Tarayıcıda aç", "Liste görününce sağ üstteki oklu kare simgesine dokun.",
        R.drawable.guide_4, "Yemek listesinin sağ üstünde dışarıda aç simgesi işaretli",
    ),
    Step(
        "Chrome'un menüsünü aç", "Sağ üstteki üç noktaya dokun.",
        R.drawable.guide_5, "Chrome'da adres çubuğunun yanındaki üç nokta işaretli",
    ),
    Step(
        "Paylaş'a dokun", "Yanında AutoHedef simgesi varsa doğrudan ona dokunup sonraki adımı atlayabilirsin.",
        R.drawable.guide_6, "Chrome menüsünde Paylaş satırı işaretli",
    ),
    Step(
        "AutoHedef'i seç", "Görünmüyorsa uygulama satırını sola kaydır.",
        R.drawable.guide_7, "Paylaşım listesinde AutoHedef simgesi işaretli",
    ),
    Step(
        "Kaydet", "Ay ve ilk yemekler doğruysa Kaydet'e dokun. Yemekler artık Yarın ekranında görünür.",
        R.drawable.guide_8, "AutoHedef'in menü özetinde Kaydet düğmesi işaretli",
    ),
)

private val problems = listOf(
    "Yeni ay listede yok" to "Okul henüz yayınlamamıştır. Birkaç gün sonra yeniden bak.",
    "Liste Chrome'da açılmadı" to "Açılan uygulamada Paylaş'ı bul ya da dosyayı indirip aşağıdan telefondaki PDF'i seç.",
    "Menü okunamadı" to "Doğru dosyayı paylaştığından emin ol. Okul listenin düzenini değiştirdiyse uygulamanın güncellenmesi gerekir.",
)

@Composable
fun MenuGuideScreen(onPick: (MenuSource) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val okulsis = remember { context.packageManager.getLaunchIntentForPackage(OKULSIS) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onPick(MenuSource.File(uri))
    }

    ScreenScaffold("Yemek listesi ekle", onBack) { modifier ->
        ScrollColumn(modifier) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Okul her ay yeni bir liste yayınlar. Aşağıdaki adımları ayda bir kez yapman yeter.")
                if (okulsis != null) {
                    Button({ context.startActivity(okulsis) }, Modifier.fillMaxWidth()) { Text("OkulSis'i aç") }
                }
            }
            steps.forEachIndexed { i, step -> StepItem(i + 1, step) }

            SectionTitle("Sorun olursa")
            problems.forEach { (title, answer) ->
                Column(
                    Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(answer, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            OutlinedButton(
                { picker.launch(arrayOf("application/pdf")) },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("Telefondaki PDF'i seç") }
        }
    }
}

@Composable
private fun StepItem(number: Int, step: Step) {
    Column(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row {
            Text(
                "$number.",
                Modifier.widthIn(min = 28.dp),
                style = MaterialTheme.typography.titleLarge.tabular(),
                color = MaterialTheme.colorScheme.primary,
            )
            Column {
                Text(step.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                Text(step.detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val shape = MaterialTheme.shapes.medium
        Image(
            painterResource(step.image), step.picture,
            Modifier.fillMaxWidth().clip(shape).border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
            contentScale = ContentScale.FillWidth,
        )
    }
}
