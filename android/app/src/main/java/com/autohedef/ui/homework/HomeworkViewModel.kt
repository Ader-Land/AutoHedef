package com.autohedef.ui.homework

import android.app.Application
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autohedef.data.HomeworkStore
import com.autohedef.domain.Homework
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.HwState
import com.autohedef.schedule.Evening
import com.autohedef.schedule.HomeworkService
import com.autohedef.schedule.HomeworkSync
import com.autohedef.ui.errorText
import com.autohedef.ui.readableMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class HomeworkState(
    val loaded: Boolean = false,
    val signedIn: Boolean = false,
    val tracking: Boolean = false,
    val interval: Int = 2,
    val nightSlow: Boolean = true,
    val evening: Boolean = true,
    val reminderHour: Int = 18,
    val lastCheck: Long = 0,
    val error: String = "",
    val list: List<Homework> = emptyList(),
)

class HomeworkViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val store = HomeworkStore(context)
    private val mutable = MutableStateFlow(HomeworkState())
    val state = mutable.asStateFlow()

    var view by mutableStateOf(HomeworkView.UPCOMING)
    var query by mutableStateOf(HomeworkQuery())
    var customSort by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
        private set

    private val changes = MutableStateFlow(0)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changes.value++ }

    init {
        store.prefs.registerOnSharedPreferenceChangeListener(listener)
        // Liste ayrıştırma ve şifre çözme ana iş parçacığında yapılmaz.
        viewModelScope.launch {
            changes.collectLatest { mutable.value = withContext(Dispatchers.IO) { read() } }
        }
    }

    override fun onCleared() {
        store.prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun read() = HomeworkState(
        loaded = true,
        signedIn = store.account != null,
        tracking = store.tracking,
        interval = store.interval,
        nightSlow = store.nightSlow,
        evening = store.evening,
        reminderHour = store.reminderHour,
        lastCheck = store.lastCheck,
        error = readableMessage(store.error),
        list = store.list,
    )

    fun signIn(username: String, password: String) {
        HomeworkSync.signIn(context, username, password)
        HomeworkService.apply(context)
        Evening.refresh(context)
    }

    fun signOut() {
        store.tracking = false
        HomeworkService.apply(context)
        // Süren bir kontrol varsa bitmesini bekler; arayüzü kilitlemesin.
        viewModelScope.launch(Dispatchers.IO) {
            HomeworkSync.signOut(context)
            Evening.refresh(context)
        }
    }

    fun refresh() {
        if (refreshing) return
        refreshing = true
        viewModelScope.launch {
            withContext(Dispatchers.IO) { HomeworkSync.sync(context, manual = true) }
            refreshing = false
        }
    }

    fun setState(id: String, state: HwState, planned: LocalDate? = null) {
        store.edit(id) { it.copy(state = state, planned = planned ?: it.planned) }
    }

    /** Detayı siteden alır; başarısızsa Türkçe hata metni döner. */
    suspend fun loadDetail(id: String): String? = withContext(Dispatchers.IO) {
        runCatching { HomeworkSync.loadDetail(context, id) }.exceptionOrNull()?.let(::errorText)
    }

    fun setTracking(on: Boolean) = apply { store.tracking = on }
    fun setInterval(minutes: Int) = apply { store.interval = minutes }
    fun setNightSlow(on: Boolean) = apply { store.nightSlow = on }

    fun setReminderHour(hour: Int) {
        store.reminderHour = hour
        Evening.refresh(context)
    }

    fun setEvening(on: Boolean) {
        store.evening = on
        Evening.refresh(context)
    }

    private fun apply(change: () -> Unit) {
        change()
        HomeworkService.apply(context)
    }
}
