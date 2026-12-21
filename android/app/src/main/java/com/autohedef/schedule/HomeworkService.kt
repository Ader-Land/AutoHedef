package com.autohedef.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.autohedef.data.HomeworkStore
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Tracker
import com.autohedef.notify.Notifier
import java.time.LocalDateTime
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

/**
 * Ödevleri 1-2 dakikada bir kontrol eden ön plan servisi. Gündüz işlemciyi uyanık tutar (yoksa ekran
 * kapalıyken sayaç durur); gece uyutup alarmla uyanır.
 */
class HomeworkService : Service() {
    private val executor = Executors.newSingleThreadScheduledExecutor()
    private var next: ScheduledFuture<*>? = null
    private lateinit var wakeLock: PowerManager.WakeLock

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "autohedef:homework")
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = Notifier.watching(this, HomeworkStore(this).lastCheck)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(Notifier.ID_WATCH, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(Notifier.ID_WATCH, notification)
        }
        if (!HomeworkStore(this).tracking) {
            stopSelf()
            return START_NOT_STICKY
        }
        wakeLock.acquire(WAKE_LIMIT)
        schedule(0)
        return START_STICKY
    }

    /** Sırada tek bir kontrol kalır; yoksa her yeniden başlatma yeni bir döngü eklerdi. */
    @Synchronized
    private fun schedule(seconds: Long) {
        next?.cancel(false)
        next = executor.schedule(::tick, seconds, TimeUnit.SECONDS)
    }

    private fun tick() {
        wakeLock.acquire(WAKE_LIMIT)
        val store = HomeworkStore(this)
        runCatching { HomeworkSync.sync(this) }
        if (!store.tracking) {
            stopSelf()
            return
        }
        Notifier.updateWatching(this, store.lastCheck)
        val now = LocalDateTime.now(SITE_ZONE)
        val delay = Tracker.delayMinutes(now, store.interval, store.nightSlow, store.failures).toLong()
        if (store.nightSlow && Tracker.isNight(now)) {
            getSystemService(AlarmManager::class.java).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delay * 60_000, wakeIntent(this),
            )
            if (wakeLock.isHeld) wakeLock.release()
        } else {
            schedule(delay * 60)
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    companion object {
        /** Her kontrolde yenilenir; bir şey takılırsa kilit sonsuza kadar kalmaz. */
        private const val WAKE_LIMIT = 20 * 60_000L
        private const val BACKUP = "homework-backup"

        private fun wakeIntent(context: Context): PendingIntent = PendingIntent.getForegroundService(
            context, 0, Intent(context, HomeworkService::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Takip açıksa servisi ve yedek kontrolü başlatır, kapalıysa durdurur. */
        fun apply(context: Context) {
            val work = WorkManager.getInstance(context)
            if (HomeworkStore(context).tracking) {
                work.enqueueUniquePeriodicWork(
                    BACKUP, ExistingPeriodicWorkPolicy.KEEP,
                    PeriodicWorkRequestBuilder<HomeworkWorker>(15, TimeUnit.MINUTES).build(),
                )
                start(context)
            } else {
                work.cancelUniqueWork(BACKUP)
                context.getSystemService(AlarmManager::class.java).cancel(wakeIntent(context))
                context.stopService(Intent(context, HomeworkService::class.java))
            }
        }

        fun start(context: Context) {
            // Pil kısıtlaması açıksa arka plandan başlatmaya izin verilmeyebilir.
            runCatching { context.startForegroundService(Intent(context, HomeworkService::class.java)) }
        }
    }
}

/** Telefon servisi kapattıysa yeniden başlatır ve bir kontrol yapar. */
class HomeworkWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        if (HomeworkStore(applicationContext).tracking) {
            HomeworkService.start(applicationContext)
            HomeworkSync.sync(applicationContext)
        }
        return Result.success()
    }
}
