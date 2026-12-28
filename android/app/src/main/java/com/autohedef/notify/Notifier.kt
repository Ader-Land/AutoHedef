package com.autohedef.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import com.autohedef.R
import com.autohedef.data.DayPlan
import com.autohedef.domain.EveningSummary
import com.autohedef.domain.HwChange
import com.autohedef.domain.SITE_ZONE
import com.autohedef.schedule.Alarms
import com.autohedef.ui.MainActivity
import java.time.Instant
import java.time.format.DateTimeFormatter

object Notifier {
    private const val APPROVAL = "approval"
    private const val RESULT = "result"
    private const val ERROR = "error"
    private const val URGENT = "urgent"

    private const val ID_APPROVAL = 1
    private const val ID_RESULT = 2
    private const val ID_ERROR = 3
    private const val ID_URGENT = 4
    const val ID_WATCH = 5
    private const val ID_PROBLEM = 6
    private const val ID_UPDATED = 7
    private const val ID_EVENING = 8
    private const val ID_SCHEDULE = 9
    private const val HOMEWORK = "homework"
    private const val REMINDER = "reminder"
    private const val WATCH = "watch"
    const val EXTRA_HOMEWORK = "homework"
    const val EXTRA_TOMORROW = "tomorrow"

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    private fun createChannels(context: Context) {
        val urgent = NotificationChannel(URGENT, "Ciddi uyarı", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 800, 400, 800, 400, 800)
        }
        manager(context).createNotificationChannels(
            listOf(
                NotificationChannel(APPROVAL, "Günün onayı", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(RESULT, "Giriş sonucu", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(ERROR, "Giriş hatası", NotificationManager.IMPORTANCE_HIGH),
                urgent,
                NotificationChannel(HOMEWORK, "Yeni ödev", NotificationManager.IMPORTANCE_HIGH),
                NotificationChannel(REMINDER, "Akşam özeti", NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(WATCH, "Ödev takibi (sabit)", NotificationManager.IMPORTANCE_LOW),
            ),
        )
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun builder(context: Context, channel: String, title: String, text: String): Notification.Builder {
        createChannels(context)
        return Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_check)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
    }

    fun summary(plan: DayPlan): String =
        plan.values.filterValues { it > 0 }.entries.joinToString(", ") { "${it.key.label} ${it.value}" }
            .ifEmpty { "0 soru" }

    fun approval(context: Context, plan: DayPlan) {
        val time = plan.time.format(DateTimeFormatter.ofPattern("HH:mm"))
        val approve = Notification.Action.Builder(null, "Onayla", Alarms.approveIntent(context, plan.date)).build()
        val edit = Notification.Action.Builder(null, "Düzelt", openApp(context)).build()
        val notification = builder(
            context, APPROVAL, "Bugünün kaydı, giriş saati $time", summary(plan),
        ).addAction(approve).addAction(edit).build()
        manager(context).notify(ID_APPROVAL, notification)
    }

    fun cancelApproval(context: Context) = manager(context).cancel(ID_APPROVAL)

    fun success(context: Context, title: String, text: String) {
        cancelApproval(context)
        manager(context).cancel(ID_ERROR)
        manager(context).cancel(ID_URGENT)
        manager(context).notify(ID_RESULT, builder(context, RESULT, title, text).build())
    }

    fun error(context: Context, text: String) =
        manager(context).notify(ID_ERROR, builder(context, ERROR, "Giriş yapılamadı", text).build())

    /** Girişten önceki denetim sorun buldu; başarılı girişte kendiliğinden kalkar. */
    fun checkProblem(context: Context, text: String) =
        manager(context).notify(ID_ERROR, builder(context, ERROR, "Bu akşamki giriş riskli", text).build())

    fun urgent(context: Context, title: String, text: String) =
        manager(context).notify(ID_URGENT, builder(context, URGENT, title, text).build())

    fun updated(context: Context) = manager(context).notify(
        ID_UPDATED, builder(context, RESULT, "AutoHedef güncellendi", "Açmak için dokun.").build(),
    )

    /** Soru girişi kapatılınca yalnızca onun bildirimleri kalkar. */
    fun cancelAll(context: Context) =
        listOf(ID_APPROVAL, ID_RESULT, ID_ERROR, ID_URGENT).forEach { manager(context).cancel(it) }

    private fun openHomework(context: Context) = PendingIntent.getActivity(
        context, 2, Intent(context, MainActivity::class.java).putExtra(EXTRA_HOMEWORK, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun homeworkNotice(context: Context, channel: String, tag: String, title: String, text: String) =
        manager(context).notify(tag, 0, builder(context, channel, title, text).setContentIntent(openHomework(context)).build())

    fun homework(context: Context, change: HwChange) {
        val item = change.homework
        val due = item.due.format(DAY)
        val title = when (change) {
            is HwChange.Added -> "Yeni ödev: ${item.course}"
            is HwChange.DueChanged -> "Teslim tarihi değişti: ${item.course}"
            is HwChange.SchoolChanged -> "${item.school}: ${item.course}"
        }
        homeworkNotice(context, HOMEWORK, item.id, title, "${item.title} · Teslim: $due")
    }

    fun homeworkImported(context: Context, count: Int) =
        homeworkNotice(context, HOMEWORK, "import", "Ödev takibi başladı", "$count ödev alındı.")

    private fun openTomorrow(context: Context) = PendingIntent.getActivity(
        context, 3, Intent(context, MainActivity::class.java).putExtra(EXTRA_TOMORROW, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun evening(context: Context, summary: EveningSummary) = manager(context).notify(
        ID_EVENING,
        builder(context, REMINDER, summary.title, summary.text).setContentIntent(openTomorrow(context)).build(),
    )

    fun scheduleChanged(context: Context) = manager(context).notify(
        ID_SCHEDULE,
        builder(context, HOMEWORK, "Ders programı değişti", "Yeni programı görmek için dokun.")
            .setContentIntent(openTomorrow(context)).build(),
    )

    fun homeworkProblem(context: Context, text: String) =
        manager(context).notify(ID_PROBLEM, builder(context, HOMEWORK, "Ödev takibi", text).setContentIntent(openHomework(context)).build())

    fun watching(context: Context, lastCheck: Long): Notification {
        val time = if (lastCheck == 0L) "henüz yok" else
            Instant.ofEpochMilli(lastCheck).atZone(SITE_ZONE).format(DateTimeFormatter.ofPattern("HH:mm"))
        return builder(context, WATCH, "Ödevler izleniyor", "Son kontrol: $time")
            .setContentIntent(openHomework(context))
            .setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(true).build()
    }

    fun updateWatching(context: Context, lastCheck: Long) =
        manager(context).notify(ID_WATCH, watching(context, lastCheck))

    private val DAY = DateTimeFormatter.ofPattern("dd.MM.yyyy")
}
