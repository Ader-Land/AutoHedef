package com.autohedef.schedule

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.autohedef.data.HomeworkStore
import com.autohedef.data.SchoolStore
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Tracker
import com.autohedef.domain.eveningSummary
import com.autohedef.notify.Notifier
import java.time.ZonedDateTime

/** Günde bir kez, seçilen saatte yarının özetini gönderir. Ödev izleme kapalıyken de çalışır. */
object Evening {
    /** Sıradaki alarmı kurar; bugünün özeti kaçtıysa hemen gönderir. Defalarca çağrılabilir. */
    fun refresh(context: Context) {
        val homework = HomeworkStore(context)
        if (!homework.evening || !homework.signedIn) {
            Alarms.cancel(context, AlarmKind.EVENING)
            return
        }
        val now = ZonedDateTime.now(SITE_ZONE)
        val at = now.toLocalDate().atTime(homework.reminderHour, 0).atZone(SITE_ZONE)
        val sent = SchoolStore(context).eveningSent == now.toLocalDate()
        if (!sent && now >= at) EveningWorker.enqueue(context)
        val next = if (now < at) at else at.plusDays(1)
        Alarms.set(context, AlarmKind.EVENING, next.toLocalDate(), next)
    }

    /** Ağ işlemi yapar; ana iş parçacığında çağrılmamalı. */
    fun send(context: Context) {
        val homework = HomeworkStore(context)
        val school = SchoolStore(context)
        val today = ZonedDateTime.now(SITE_ZONE).toLocalDate()
        if (!homework.evening || !homework.signedIn || school.eveningSent == today) return
        // İzleme açıkken liste zaten günceldir; program henüz hiç alınmadıysa önce o alınır.
        if (!homework.tracking || school.timetable.isEmpty()) HomeworkSync.sync(context, details = false)
        val reminders = Tracker.reminders(homework.list, today)
        val summary = eveningSummary(today, school.calendar().next(today), reminders)
        school.eveningSent = today
        if (summary == null) return
        Notifier.evening(context, summary)
        val tags = reminders.associate { it.homework.id to it.tag }
        homework.update { list -> list.map { item -> tags[item.id]?.let { item.copy(reminded = item.reminded + it) } ?: item } }
    }
}

class EveningWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        Evening.send(applicationContext)
        return Result.success()
    }

    override fun getForegroundInfo(): ForegroundInfo = workingInfo(applicationContext, "Yarının özeti hazırlanıyor", 12)

    companion object {
        fun enqueue(context: Context) {
            val request = OneTimeWorkRequestBuilder<EveningWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("evening", ExistingWorkPolicy.KEEP, request)
        }
    }
}
