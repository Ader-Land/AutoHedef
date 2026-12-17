package com.autohedef.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS
import android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS
import android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM
import android.provider.Settings.EXTRA_APP_PACKAGE
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.autohedef.data.Account
import com.autohedef.data.DayPlan
import com.autohedef.data.Status
import com.autohedef.domain.DaySchedule
import com.autohedef.domain.MAX_WEIGHT
import com.autohedef.domain.Planner
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Settings
import com.autohedef.domain.Subject
import com.autohedef.domain.SubjectConfig
import com.autohedef.schedule.Alarms
import com.autohedef.schedule.Controller
import com.autohedef.site.HedefClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun LoginScreen(controller: Controller, onDone: () -> Unit) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Text("AutoHedef", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
    Text("ASO Hedef bilgilerin yalnızca bu telefonda, şifrelenerek saklanır.")
    OutlinedTextField(
        username, { username = it }, Modifier.fillMaxWidth(),
        label = { Text("Kullanıcı adı veya okul numarası") }, singleLine = true,
    )
    OutlinedTextField(
        password, { password = it }, Modifier.fillMaxWidth(),
        label = { Text("Şifre") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    Button(
        enabled = !busy && username.isNotBlank() && password.isNotEmpty(),
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            busy = true
            error = ""
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val client = HedefClient()
                        val id = client.login(username.trim(), password)
                        val history = client.fetchDaily(id).history
                        controller.signIn(
                            Account(username.trim(), password, id),
                            Settings(subjects = Planner.subjectsFromHistory(history)),
                        )
                    }
                    onDone()
                } catch (e: Exception) {
                    error = e.message ?: "Bağlantı kurulamadı."
                }
                busy = false
            }
        },
    ) { Text(if (busy) "Giriş yapılıyor…" else "Giriş yap") }
}

@Composable
fun TodayScreen(controller: Controller, key: Int, onChange: () -> Unit) {
    val store = controller.store
    val enabled = remember(key) { store.enabled }
    val message = remember(key) { store.lastMessage }
    val plan = remember(key) {
        val today = LocalDate.now(SITE_ZONE)
        store.plans.values.filter { it.date >= today && it.status == Status.PENDING }.minByOrNull { it.date }
    }

    Section("Otomatik giriş") {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(if (enabled) "Açık" else "Kapalı")
            Switch(enabled, { controller.setEnabled(it); onChange() })
        }
        if (!enabled) Text("Kapalıyken giriş de bildirim de olmaz. Açmadan önce Dersler ve Kurulum sekmelerine bak.")
        if (message.isNotEmpty()) Text("Son durum: $message")
    }
    if (enabled && plan != null) PlanEditor(controller, plan, onChange)
}

@Composable
private fun PlanEditor(controller: Controller, plan: DayPlan, onChange: () -> Unit) {
    var fields by remember(plan) { mutableStateOf(plan.values.mapValues { it.value.toString() }) }
    var showAll by remember { mutableStateOf(false) }

    Section("${plan.date.format(DAY)} · giriş saati ${plan.time.format(CLOCK)}") {
        Text(if (plan.approved) "Onaylandı." else "Onay vermezsen bu sayılar girilir.")
        Subject.entries.filter { showAll || plan.values.getValue(it) > 0 }.forEach { subject ->
            NumberField(subject.label, fields.getValue(subject), { fields = fields + (subject to it) }, Modifier.fillMaxWidth())
        }
        OutlinedButton({ showAll = !showAll }) { Text(if (showAll) "Sadece seçilenler" else "Başka ders ekle") }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                controller.approve(plan.date, fields.mapValues { it.value.toIntOrNull() ?: 0 })
                onChange()
            },
        ) { Text("Onayla") }
    }
}

private data class SubjectFields(val fixed: String, val weight: Int, val min: String, val max: String)

@Composable
fun SubjectsScreen(controller: Controller) {
    var fields by remember {
        val settings = controller.store.settings
        mutableStateOf(
            Subject.entries.associateWith {
                val c = settings.config(it)
                SubjectFields(c.fixed?.toString() ?: "", c.weight, c.min.toString(), c.max.toString())
            },
        )
    }
    var saved by remember { mutableStateOf(false) }
    fun update(subject: Subject, value: SubjectFields) {
        fields = fields + (subject to value)
        saved = false
    }

    Text(
        "Sabit sayı doluysa ders her gün girilir. Boşsa ağırlığa göre günde 1–2 ders seçilir; " +
            "ağırlık 0 ise hiç seçilmez.",
    )
    Subject.entries.forEach { subject ->
        val f = fields.getValue(subject)
        Section(subject.label) {
            NumberField("Sabit sayı (isteğe bağlı)", f.fixed, { update(subject, f.copy(fixed = it)) }, Modifier.fillMaxWidth())
            if (f.fixed.isEmpty()) {
                Text("Ağırlık: ${f.weight}")
                Slider(
                    value = f.weight.toFloat(),
                    onValueChange = { update(subject, f.copy(weight = it.roundToInt())) },
                    valueRange = 0f..MAX_WEIGHT.toFloat(),
                    steps = MAX_WEIGHT - 1,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField("En az", f.min, { update(subject, f.copy(min = it)) }, Modifier.weight(1f))
                    NumberField("En çok", f.max, { update(subject, f.copy(max = it)) }, Modifier.weight(1f))
                }
            }
        }
    }
    Button(
        modifier = Modifier.fillMaxWidth(),
        onClick = {
            val subjects = fields.mapValues { (_, f) ->
                val min = (f.min.toIntOrNull() ?: 1).coerceAtLeast(1)
                SubjectConfig(f.fixed.toIntOrNull(), f.weight, min, (f.max.toIntOrNull() ?: min).coerceAtLeast(min))
            }
            controller.updateSettings(controller.store.settings.copy(subjects = subjects))
            saved = true
        },
    ) { Text(if (saved) "Kaydedildi" else "Kaydet") }
}

@Composable
fun TimesScreen(controller: Controller) {
    var settings by remember { mutableStateOf(controller.store.settings) }
    var error by remember { mutableStateOf("") }

    fun apply(new: Settings) {
        val problem = new.weekday.error() ?: new.weekend.error()
        error = problem ?: ""
        if (problem == null) {
            settings = new
            controller.updateSettings(new)
        }
    }

    if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    ScheduleSection("Hafta içi", settings.weekday) { apply(settings.copy(weekday = it)) }
    ScheduleSection("Hafta sonu", settings.weekend) { apply(settings.copy(weekend = it)) }
    Text("Giriş, aralığın içinden her gün rastgele seçilen dakikada yapılır. Saatler Türkiye saatidir.")
}

@Composable
private fun ScheduleSection(title: String, schedule: DaySchedule, onChange: (DaySchedule) -> Unit) {
    Section(title) {
        TimeRow("Bildirim", schedule.notify) { onChange(schedule.copy(notify = it)) }
        TimeRow("Giriş başlangıcı", schedule.start) { onChange(schedule.copy(start = it)) }
        TimeRow("Giriş bitişi", schedule.end) { onChange(schedule.copy(end = it)) }
    }
}

@Composable
private fun TimeRow(label: String, time: LocalTime, onPick: (LocalTime) -> Unit) {
    val context = LocalContext.current
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label)
        OutlinedButton({
            TimePickerDialog(context, { _, h, m -> onPick(LocalTime.of(h, m)) }, time.hour, time.minute, true).show()
        }) { Text(time.format(CLOCK)) }
    }
}

@Composable
fun SetupScreen(controller: Controller, key: Int, onChange: () -> Unit) {
    val context = LocalContext.current
    val notifications = remember(key) { notificationsAllowed(context) }
    val battery = remember(key) { batteryUnrestricted(context) }
    val exact = remember(key) { Alarms.canExact(context) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) {
            open(context, Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
        }
        onChange()
    }
    val own = appUri(context)

    Permission("Bildirim izni", notifications) {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            open(context, Intent(ACTION_APP_NOTIFICATION_SETTINGS).putExtra(EXTRA_APP_PACKAGE, context.packageName))
        }
    }
    Permission("Pil kısıtlaması kapalı", battery) {
        open(context, batteryIntent(context))
    }
    Permission("Kesin alarm izni", exact) {
        if (android.os.Build.VERSION.SDK_INT >= 31) open(context, Intent(ACTION_REQUEST_SCHEDULE_EXACT_ALARM, own))
    }
    Section("Telefon markasına özel ayar") {
        Text(
            "Xiaomi, Huawei, Oppo, Vivo ve Samsung gibi telefonlarda uygulama ayarlarından " +
                "\"Otomatik başlatma\" seçeneğini aç ve pil kullanımını \"Kısıtlamasız\" yap. " +
                "Uygulamayı zorla durdurma; durdurursan bir kez yeniden açman gerekir.",
        )
        OutlinedButton({ open(context, Intent(ACTION_APPLICATION_DETAILS_SETTINGS, own)) }) { Text("Uygulama ayarları") }
    }
    OutlinedButton({ controller.store.onboarded = false; onChange() }, Modifier.fillMaxWidth()) {
        Text("Öğreticiyi tekrar göster")
    }
    OutlinedButton({ controller.signOut(); onChange() }, Modifier.fillMaxWidth()) { Text("Hesaptan çık") }
}

@Composable
private fun Permission(title: String, granted: Boolean, request: () -> Unit) {
    Section(title) {
        if (granted) Text("Tamam ✓") else Button(request) { Text("İzin ver") }
    }
}

private fun open(context: Context, intent: Intent) {
    // Bazı telefonlarda ayar ekranı bulunmayabilir.
    runCatching { context.startActivity(intent) }
}
