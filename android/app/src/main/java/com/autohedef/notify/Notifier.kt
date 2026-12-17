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
import com.autohedef.schedule.Alarms
import com.autohedef.ui.MainActivity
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

    fun urgent(context: Context, title: String, text: String) =
        manager(context).notify(ID_URGENT, builder(context, URGENT, title, text).build())

    fun cancelAll(context: Context) = manager(context).cancelAll()
}
