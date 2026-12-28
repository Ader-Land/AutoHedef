package com.autohedef.ui.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.autohedef.data.DayPlan
import com.autohedef.data.SiteCheck
import com.autohedef.data.Status
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Subject
import com.autohedef.schedule.Controller
import com.autohedef.ui.readableMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate

data class TodayState(
    val enabled: Boolean = false,
    val today: LocalDate = LocalDate.now(SITE_ZONE),
    /** Sıradaki, henüz girilmemiş gün. */
    val plan: DayPlan? = null,
    /** Sıradaki gün için yapılan denetim. */
    val check: SiteCheck? = null,
    val message: String = "",
)

class TodayViewModel(application: Application) : AndroidViewModel(application) {
    private val controller = Controller(application)
    private val mutable = MutableStateFlow(read())
    val state = mutable.asStateFlow()

    private fun read(): TodayState {
        val store = controller.store
        val today = LocalDate.now(SITE_ZONE)
        val plan = store.plans.values.filter { it.date >= today && it.status == Status.PENDING }.minByOrNull { it.date }
        return TodayState(
            enabled = store.enabled,
            today = today,
            plan = plan,
            check = store.check?.takeIf { it.date == plan?.date },
            message = readableMessage(store.lastMessage),
        )
    }

    fun reload() {
        mutable.value = read()
    }

    fun setEnabled(enabled: Boolean) {
        controller.setEnabled(enabled)
        reload()
    }

    fun approve(date: LocalDate, values: Map<Subject, Int>) {
        controller.approve(date, values)
        reload()
    }
}
