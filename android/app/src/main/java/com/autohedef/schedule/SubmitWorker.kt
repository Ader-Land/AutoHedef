package com.autohedef.schedule

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.autohedef.R
import java.time.LocalDate

class SubmitWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val date = inputData.getString(DATE)?.let(LocalDate::parse) ?: return Result.failure()
        Controller(applicationContext).submit(date)
        return Result.success()
    }

    /** Android 11 ve altında hızlandırılmış iş için gerekli. */
    override fun getForegroundInfo(): ForegroundInfo {
        applicationContext.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("working", "Giriş yapılıyor", NotificationManager.IMPORTANCE_LOW),
        )
        val notification = Notification.Builder(applicationContext, "working")
            .setSmallIcon(R.drawable.ic_check)
            .setContentTitle("Giriş yapılıyor")
            .build()
        return ForegroundInfo(10, notification)
    }

    companion object {
        private const val DATE = "date"

        fun enqueue(context: Context, date: LocalDate) {
            val request = OneTimeWorkRequestBuilder<SubmitWorker>()
                .setInputData(workDataOf(DATE to date.toString()))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("submit", ExistingWorkPolicy.KEEP, request)
        }
    }
}
