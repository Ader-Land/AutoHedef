package com.autohedef.schedule

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.time.LocalDate

/** Bildirim saatinde sitenin girişe hazır olup olmadığına bakar. */
class CheckWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val date = inputData.getString(DATE)?.let(LocalDate::parse) ?: return Result.failure()
        Controller(applicationContext).check(date)
        return Result.success()
    }

    override fun getForegroundInfo(): ForegroundInfo = workingInfo(applicationContext, "Site denetleniyor", 11)

    companion object {
        private const val DATE = "date"

        fun enqueue(context: Context, date: LocalDate) {
            val request = OneTimeWorkRequestBuilder<CheckWorker>()
                .setInputData(workDataOf(DATE to date.toString()))
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("check", ExistingWorkPolicy.KEEP, request)
        }
    }
}
