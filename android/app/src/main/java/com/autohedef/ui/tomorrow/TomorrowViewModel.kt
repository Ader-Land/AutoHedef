package com.autohedef.ui.tomorrow

import android.app.Application
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autohedef.data.MenuReader
import com.autohedef.data.MenuSource
import com.autohedef.data.SchoolStore
import com.autohedef.domain.Menu
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.SchoolCalendar
import com.autohedef.domain.Timetable
import com.autohedef.ui.errorText
import com.autohedef.ui.readableMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class TomorrowState(
    val loaded: Boolean = false,
    val timetable: Timetable = emptyMap(),
    val menu: Menu = Menu(),
    val marks: Map<LocalDate, Boolean> = emptyMap(),
    val fetchedAt: Long = 0,
    val error: String = "",
) {
    val calendar = SchoolCalendar(timetable, menu, marks)
}

sealed interface MenuImport {
    data object Reading : MenuImport
    data class Ready(val menu: Menu) : MenuImport
    data class Failed(val reason: String) : MenuImport
}

class TomorrowViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext
    private val store = SchoolStore(context)
    private val mutable = MutableStateFlow(TomorrowState())
    val state = mutable.asStateFlow()

    /** Şeritte seçilen gün; uygulamadan çıkınca sıradaki okul gününe döner. */
    var picked by mutableStateOf<LocalDate?>(null)

    /** Okunan ama henüz kaydedilmemiş menü. */
    var importing by mutableStateOf<MenuImport?>(null)
        private set
    private var job: Job? = null

    private val changes = MutableStateFlow(0)
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> changes.value++ }

    init {
        store.prefs.registerOnSharedPreferenceChangeListener(listener)
        viewModelScope.launch {
            changes.collectLatest {
                mutable.value = withContext(Dispatchers.IO) {
                    TomorrowState(true, store.timetable, store.menu, store.marks, store.fetchedAt, readableMessage(store.error))
                }
            }
        }
    }

    override fun onCleared() {
        store.prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun read(source: MenuSource) {
        job?.cancel()
        importing = MenuImport.Reading
        job = viewModelScope.launch {
            importing = withContext(Dispatchers.IO) {
                runCatching { MenuReader.read(context, source) }
                    .fold({ MenuImport.Ready(it) }, { MenuImport.Failed(errorText(it)) })
            }
        }
    }

    fun saveMenu(menu: Menu) {
        store.addMenu(menu, LocalDate.now(SITE_ZONE))
        importing = null
    }

    fun closeImport() {
        job?.cancel()
        importing = null
    }

    /** Günü derslere açar ya da kapatır. */
    fun mark(date: LocalDate, open: Boolean) {
        val unmarked = SchoolCalendar(store.timetable, store.menu).day(date).holiday == null
        // İşaret, listedeki durumla aynıysa saklamaya gerek yok.
        store.marks = if (unmarked == open) store.marks - date else store.marks + (date to open)
    }
}
