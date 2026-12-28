package com.autohedef.schedule

import android.content.Context
import com.autohedef.data.Account
import com.autohedef.data.CheckState
import com.autohedef.data.DayPlan
import com.autohedef.data.SiteCheck
import com.autohedef.data.Status
import com.autohedef.data.Store
import com.autohedef.domain.Planner
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Settings
import com.autohedef.domain.Subject
import com.autohedef.notify.Notifier
import com.autohedef.site.HedefClient
import com.autohedef.site.Inspection
import com.autohedef.site.LoginException
import com.autohedef.site.SubmitResult
import com.autohedef.site.inspect
import com.autohedef.site.nextInspection
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/** Günlük akışın tamamı. Durumu değiştiren her işlem [lock] altında yapılır. */
class Controller(context: Context) {
    private val context = context.applicationContext
    val store = Store(context)

    private fun now(): ZonedDateTime = ZonedDateTime.now(SITE_ZONE)
    private fun today(): LocalDate = now().toLocalDate()
    private fun LocalDate.at(time: LocalTime): ZonedDateTime = atTime(time).atZone(SITE_ZONE)

    private fun ensurePlan(date: LocalDate): DayPlan {
        store.plans[date]?.let { return it }
        val settings = store.settings
        val lastDone = Subject.entries.associateWith { store.lastDone[it] ?: date.minusDays(1) }
        store.lastDone = lastDone
        val plan = DayPlan(
            date = date,
            values = Planner.values(date, settings, lastDone, Random.Default),
            time = Planner.pickTime(settings.scheduleFor(date), Random.Default),
        )
        store.save(plan)
        return plan
    }

    /** Duruma bakıp sıradaki bildirimi ve alarmları kurar. Defalarca çağrılabilir. */
    fun refresh(): Unit = synchronized(lock) {
        if (!store.enabled || store.account == null) {
            Alarms.cancel(
                context, AlarmKind.NOTIFY, AlarmKind.SUBMIT, AlarmKind.RETRY, AlarmKind.FINAL, AlarmKind.ROLLOVER,
                AlarmKind.CHECK,
            )
            return
        }
        val today = today()
        // Gün hiç girilemese bile ertesi günün akışı kurulsun.
        val tomorrow = today.plusDays(1)
        Alarms.set(context, AlarmKind.ROLLOVER, tomorrow, tomorrow.at(LocalTime.of(0, 5)))
        store.plans.values.filter { it.date < today && it.status == Status.PENDING }.forEach {
            store.save(it.copy(status = Status.MISSED))
            val text = "${format(it.date)} günü girilemedi. Siteden elle girebilirsin (sonradan girildi görünür)."
            store.lastMessage = text
            Notifier.urgent(context, "Kaçan gün var", text)
        }
        store.plans = store.plans.filterKeys { it >= today.minusDays(3) }

        val target = if (ensurePlan(today).status == Status.PENDING) today else today.plusDays(1)
        val plan = ensurePlan(target)
        val notifyAt = target.at(store.settings.scheduleFor(target).notify)
        val now = now()

        if (!plan.notified) {
            if (now < notifyAt) {
                Alarms.set(context, AlarmKind.NOTIFY, target, notifyAt)
            } else {
                if (!plan.approved) Notifier.approval(context, plan)
                store.save(plan.copy(notified = true))
            }
        }
        val submitAt = target.at(plan.time)
        val check = store.check?.takeIf { it.date == target }
        if (now >= notifyAt && now < submitAt && (check == null || check.state == CheckState.RETRYING)) {
            CheckWorker.enqueue(context, target)
        }
        val soon = now.plusSeconds(20)
        Alarms.set(context, AlarmKind.SUBMIT, target, maxOf(submitAt, soon))
        val last = target.at(FINAL_WARNING)
        if (last > now) Alarms.set(context, AlarmKind.FINAL, target, last)
    }

    fun approve(date: LocalDate, values: Map<Subject, Int>? = null): Unit = synchronized(lock) {
        val plan = store.plans[date] ?: return
        if (plan.status != Status.PENDING) return
        store.save(plan.copy(values = values ?: plan.values, approved = true))
        Notifier.cancelApproval(context)
    }

    fun setEnabled(enabled: Boolean): Unit = synchronized(lock) {
        store.enabled = enabled
        if (enabled) {
            val today = today()
            // Kapalıyken geçen günler "kaçan gün" sayılmaz, 14 günlük sayaç da birikmez.
            store.plans = store.plans.filterValues { it.date >= today || it.status != Status.PENDING }
                .mapValues { (_, plan) -> plan.copy(notified = false, failed = false) }
            store.lastDone = store.lastDone.mapValues { (_, date) ->
                if (date < today.minusDays(Planner.CYCLE_DAYS - 1L)) today.minusDays(1) else date
            }
        } else {
            Notifier.cancelAll(context)
        }
        refresh()
    }

    /** Onaylanmamış öneriler yeni ayarlarla baştan üretilir; onaylananların yalnızca saati yenilenir. */
    fun updateSettings(settings: Settings): Unit = synchronized(lock) {
        store.settings = settings
        store.plans = store.plans.values.mapNotNull { plan ->
            when {
                plan.status != Status.PENDING -> plan
                plan.approved -> plan.copy(time = Planner.pickTime(settings.scheduleFor(plan.date), Random.Default))
                else -> null
            }
        }.associateBy { it.date }
        Notifier.cancelApproval(context)
        refresh()
    }

    fun signIn(account: Account, settings: Settings): Unit = synchronized(lock) {
        store.account = account
        store.check = null
        store.settings = settings
        store.plans = emptyMap()
        store.lastDone = emptyMap()
        refresh()
    }

    fun signOut(): Unit = synchronized(lock) {
        setEnabled(false)
        store.account = null
        store.plans = emptyMap()
        store.check = null
        store.lastMessage = ""
    }

    fun finalWarning(date: LocalDate) {
        val pending = synchronized(lock) {
            store.enabled && date == today() && store.plans[date]?.status == Status.PENDING
        }
        if (!pending) return
        Notifier.urgent(
            context, "BUGÜNÜN KAYDI HÂLÂ GİRİLMEDİ",
            "Gece yarısına 5 dakika kaldı. Hemen siteden elle gir: ${Notifier.summary(store.plans.getValue(date))}",
        )
        SubmitWorker.enqueue(context, date)
    }

    /** Ağ işlemi yapar; ana iş parçacığında çağrılmamalı. */
    fun submit(date: LocalDate) {
        val (account, plan) = synchronized(lock) {
            val account = store.account ?: return
            val plan = store.plans[date] ?: return
            if (!store.enabled || date != today() || plan.status != Status.PENDING) return
            account to plan
        }
        try {
            val client = HedefClient()
            val id = client.login(account.username, account.password)
            when (val result = client.submit(id, date, plan.values)) {
                SubmitResult.Saved -> finish(
                    date, plan.values, "Kaydedildi",
                    "${format(date)}: ${Notifier.summary(plan)}",
                )
                is SubmitResult.AlreadyExists -> finish(
                    date, result.values, "Zaten kayıt vardı",
                    "${format(date)} için sitedeki kayda dokunulmadı.",
                )
                is SubmitResult.WrongDate -> failed(date, "Sitedeki form ${format(result.formDate)} gününe ait.", 5)
            }
        } catch (e: LoginException) {
            // Yanlış şifreyle sık denemek hesabı kilitletebilir.
            failed(date, e.message ?: "Giriş başarısız.", 30)
        } catch (e: Exception) {
            failed(date, e.message ?: "Bağlantı kurulamadı.", 5)
        }
    }

    /** Girişten önce siteye bakar; hiçbir kayıt göndermez. Ağ işlemi yapar. */
    fun check(date: LocalDate) {
        val (account, plan) = synchronized(lock) {
            val account = store.account ?: return
            val plan = store.plans[date] ?: return
            if (!store.enabled || date != today() || plan.status != Status.PENDING) return
            account to plan
        }
        val result = HedefClient().inspect(account.username, account.password, date)
        synchronized(lock) {
            if (!store.enabled || store.plans[date]?.status != Status.PENDING) return
            val now = now()
            fun save(state: CheckState, text: String = "") {
                store.check = SiteCheck(date, state, now.toLocalTime().withNano(0), text)
            }
            fun problem(text: String) {
                save(CheckState.PROBLEM, text)
                Notifier.checkProblem(context, text)
            }
            when (result) {
                Inspection.Ready -> save(CheckState.READY)
                is Inspection.Recorded -> {
                    save(CheckState.READY)
                    finish(date, result.values, "Bugün zaten girilmiş", "${format(date)} için sitedeki kayda dokunulmadı.")
                }
                is Inspection.Changed -> problem("${result.reason} Bu akşam kaydı siteden elle gir.")
                // Yeniden denenmez: yanlış şifre hesabı kilitletebilir.
                is Inspection.BadLogin -> problem("${result.reason} Ayarlar'dan çıkıp yeniden giriş yap ya da kaydı elle gir.")
                is Inspection.Unreachable -> {
                    val next = nextInspection(now, date.at(plan.time))
                    if (next == null) {
                        problem("Siteye ulaşılamıyor. Giriş saatinde yeniden denenecek; olmazsa elle girmen gerekebilir.")
                    } else {
                        save(CheckState.RETRYING, result.reason)
                        Alarms.set(context, AlarmKind.CHECK, date, next)
                    }
                }
            }
        }
    }

    private fun finish(date: LocalDate, values: Map<Subject, Int>, title: String, text: String) = synchronized(lock) {
        val plan = store.plans[date]?.takeIf { it.status == Status.PENDING } ?: return
        store.lastDone = store.lastDone + values.filterValues { it > 0 }.mapValues { date }
        store.save(plan.copy(values = values, status = Status.DONE))
        store.lastMessage = "$title. $text"
        Alarms.cancel(context, AlarmKind.RETRY, AlarmKind.FINAL, AlarmKind.CHECK)
        Notifier.success(context, title, text)
        // Yarının önerisi güncel sayaçlarla üretilsin.
        store.plans = store.plans.filterKeys { it <= date }
        refresh()
    }

    private fun failed(date: LocalDate, reason: String, retryMinutes: Long) = synchronized(lock) {
        val plan = store.plans[date] ?: return
        if (!store.enabled || plan.status != Status.PENDING) return
        store.lastMessage = "${format(date)}: $reason"
        if (!plan.failed) Notifier.error(context, "$reason Denemeye devam edilecek.")
        store.save(plan.copy(failed = true))
        val next = now().plusMinutes(retryMinutes)
        if (next.toLocalDate() == date) Alarms.set(context, AlarmKind.RETRY, date, next)
    }

    private fun format(date: LocalDate) = date.format(DateTimeFormatter.ofPattern("dd.MM.yyyy"))

    private companion object {
        val lock = Any()
        val FINAL_WARNING: LocalTime = LocalTime.of(23, 55)
    }
}
