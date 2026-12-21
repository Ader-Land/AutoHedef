package com.autohedef.schedule

import android.content.Context
import com.autohedef.data.HomeworkStore
import com.autohedef.domain.HwChange
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Tracker
import com.autohedef.notify.Notifier
import com.autohedef.site.LoginException
import com.autohedef.site.OkulSisClient
import com.autohedef.site.SessionExpiredException
import java.io.IOException
import java.time.LocalDateTime

/** Siteyle konuşan tek yer. Ağ işlemi yapar; ana iş parçacığında çağrılmamalı. */
object HomeworkSync {
    private const val DETAILS_PER_CHECK = 5

    /** Oturum yeniden kullanılır; her kontrolde giriş yapılmaz. */
    private var client: OkulSisClient? = null

    private fun <T> withSession(store: HomeworkStore, action: (OkulSisClient) -> T): T {
        val (username, password) = store.account ?: throw LoginException("OkulSis bilgisi girilmedi.")
        fun fresh() = OkulSisClient().also { it.login(username, password); client = it }
        return try {
            action(client ?: fresh())
        } catch (e: SessionExpiredException) {
            action(fresh())
        }
    }

    /** Giriş sayfasından gelen bilgileri dener, tutarsa saklar. */
    @Synchronized
    fun signIn(context: Context, username: String, password: String) {
        val fresh = OkulSisClient()
        fresh.login(username, password)
        fresh.list()
        client = fresh
        val store = HomeworkStore(context)
        store.account = username to password
        store.error = ""
        store.tracking = true
        // Giriş ekranı detayları beklemesin; sonraki kontrollerde alınır.
        sync(context, details = false)
    }

    @Synchronized
    fun signOut(context: Context) {
        client = null
        HomeworkStore(context).signOut()
    }

    @Synchronized
    fun sync(context: Context, details: Boolean = true) {
        val store = HomeworkStore(context)
        if (store.account == null) return
        try {
            val site = withSession(store) { it.list() }
            val first = !store.synced
            var changes = emptyList<HwChange>()
            store.update { old -> Tracker.merge(old, site).also { changes = it.changes }.list }
            if (first) {
                Notifier.homeworkImported(context, site.size)
                store.synced = true
            } else {
                changes.forEach { Notifier.homework(context, it) }
            }
            store.lastCheck = System.currentTimeMillis()
            store.failures = 0
            store.error = ""
            if (details) fetchMissingDetails(store)
        } catch (e: LoginException) {
            // Yanlış şifreyle denemeyi sürdürmek hesabı kilitletebilir.
            client = null
            store.tracking = false
            store.error = e.message ?: "OkulSis girişi başarısız."
            Notifier.homeworkProblem(context, "${store.error} Ödev takibi durduruldu.")
        } catch (e: Exception) {
            client = null
            store.failures++
            store.error = e.message ?: "OkulSis'e bağlanılamadı."
            if (store.failures == 5) Notifier.homeworkProblem(context, "Ödevler kontrol edilemiyor: ${store.error}")
        }
        remind(context, store)
    }

    /**
     * Aramada açıklamalar da bulunsun diye eksik detayları azar azar alır. Alınan ödev sitede "Görüldü" olur,
     * kendi durumu değişmez.
     */
    private fun fetchMissingDetails(store: HomeworkStore) {
        // Sırayı karıştırmak, alınamayan bir ödevin diğerlerini bekletmesini önler.
        store.list.filter { !it.removed && it.detail == null }.shuffled().take(DETAILS_PER_CHECK).forEach { item ->
            Thread.sleep(1000)
            try {
                val detail = withSession(store) { it.detail(item.title, item.course, item.teacher, item.due) }
                store.edit(item.id) { it.copy(detail = detail) }
            } catch (e: LoginException) {
                throw e
            } catch (e: IOException) {
                // Sonraki kontrolde yeniden denenir.
            }
        }
    }

    private fun remind(context: Context, store: HomeworkStore) {
        val now = LocalDateTime.now(SITE_ZONE)
        if (now.hour < store.reminderHour) return
        Tracker.reminders(store.list, now.toLocalDate()).forEach { reminder ->
            Notifier.reminder(context, reminder)
            store.edit(reminder.homework.id) { it.copy(reminded = it.reminded + reminder.tag) }
        }
    }

    /** Kart açılınca, henüz alınmadıysa detayı siteden alır; ödev sitede "Görüldü" olur. */
    @Synchronized
    fun loadDetail(context: Context, id: String) {
        val store = HomeworkStore(context)
        val item = store.list.firstOrNull { it.id == id } ?: return
        val detail = withSession(store) { it.detail(item.title, item.course, item.teacher, item.due) }
        store.edit(id) { it.copy(detail = detail) }
    }
}
