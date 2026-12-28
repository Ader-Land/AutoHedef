package com.autohedef.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.autohedef.notify.Notifier
import com.autohedef.ui.MainActivity
import com.autohedef.update.Updater
import java.time.LocalDate
import java.time.ZonedDateTime

enum class AlarmKind { NOTIFY, SUBMIT, RETRY, FINAL, APPROVE, ROLLOVER, CHECK, EVENING }

object Alarms {
    private const val DATE = "date"

    private fun pending(context: Context, kind: AlarmKind, date: LocalDate?): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).setAction(kind.name)
        if (date != null) intent.putExtra(DATE, date.toString())
        return PendingIntent.getBroadcast(
            context, kind.ordinal, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun approveIntent(context: Context, date: LocalDate) = pending(context, AlarmKind.APPROVE, date)

    fun canExact(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
        context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Çalar saat alarmı kullanılır: pil tasarrufunda ertelenmez. */
    fun set(context: Context, kind: AlarmKind, date: LocalDate, at: ZonedDateTime) {
        val manager = context.getSystemService(AlarmManager::class.java)
        val millis = at.toInstant().toEpochMilli()
        val operation = pending(context, kind, date)
        // Bunlar durum çubuğunda alarm olarak görünmesin.
        if (kind == AlarmKind.CHECK || kind == AlarmKind.EVENING) {
            if (canExact(context)) {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
            } else {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
            }
        } else if (kind != AlarmKind.ROLLOVER && canExact(context)) {
            val show = PendingIntent.getActivity(
                context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), operation)
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, operation)
        }
    }

    fun cancel(context: Context, vararg kinds: AlarmKind) {
        val manager = context.getSystemService(AlarmManager::class.java)
        kinds.forEach { manager.cancel(pending(context, it, null)) }
    }

    fun date(intent: Intent): LocalDate? = intent.getStringExtra(DATE)?.let(LocalDate::parse)
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kind = AlarmKind.entries.firstOrNull { it.name == intent.action } ?: return
        val date = Alarms.date(intent) ?: return
        val controller = Controller(context)
        when (kind) {
            AlarmKind.NOTIFY, AlarmKind.ROLLOVER -> controller.refresh()
            AlarmKind.SUBMIT, AlarmKind.RETRY -> SubmitWorker.enqueue(context, date)
            AlarmKind.FINAL -> controller.finalWarning(date)
            AlarmKind.APPROVE -> controller.approve(date)
            AlarmKind.CHECK -> CheckWorker.enqueue(context, date)
            AlarmKind.EVENING -> Evening.refresh(context)
        }
    }
}

/** Yeniden başlatma, güncelleme ve saat değişiminden sonra alarmları yeniden kurar. */
class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            -> {
                Controller(context).refresh()
                HomeworkService.apply(context)
                Evening.refresh(context)
                if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED && Updater.consumeInstalled(context)) {
                    Notifier.updated(context)
                }
            }
        }
    }
}
