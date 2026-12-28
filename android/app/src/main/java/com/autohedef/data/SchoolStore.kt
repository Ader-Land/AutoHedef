package com.autohedef.data

import android.content.Context
import android.content.SharedPreferences
import com.autohedef.domain.Lesson
import com.autohedef.domain.Menu
import com.autohedef.domain.SchoolCalendar
import com.autohedef.domain.Timetable
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Ders programı, yemek menüsü ve gün işaretleri. */
class SchoolStore(context: Context) {
    val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("school", Context.MODE_PRIVATE)

    var timetable: Timetable
        get() {
            val json = JSONObject(prefs.getString("timetable", null) ?: return emptyMap())
            return json.keys().asSequence().associate { key ->
                val lessons = json.getJSONArray(key)
                DayOfWeek.valueOf(key) to (0 until lessons.length()).map { i ->
                    val l = lessons.getJSONObject(i)
                    Lesson(
                        LocalTime.parse(l.getString("start")), LocalTime.parse(l.getString("end")),
                        l.getString("course"), strings(l.getJSONArray("teachers")),
                    )
                }
            }
        }
        set(value) {
            val json = JSONObject()
            value.forEach { (day, lessons) ->
                val array = JSONArray()
                lessons.forEach {
                    array.put(
                        JSONObject().put("start", it.start.toString()).put("end", it.end.toString())
                            .put("course", it.course).put("teachers", JSONArray(it.teachers)),
                    )
                }
                json.put(day.name, array)
            }
            prefs.edit().putString("timetable", json.toString()).apply()
        }

    /** Programın siteden son alındığı an. */
    var fetchedAt: Long
        get() = prefs.getLong("fetchedAt", 0)
        set(value) = prefs.edit().putLong("fetchedAt", value).apply()

    /** Son deneme; site cevap vermiyorsa her kontrolde yeniden istenmesin. */
    var triedAt: Long
        get() = prefs.getLong("triedAt", 0)
        set(value) = prefs.edit().putLong("triedAt", value).apply()

    /** Program son denemede neden alınamadı; alındıysa boş. */
    var error: String
        get() = prefs.getString("error", "") ?: ""
        set(value) = prefs.edit().putString("error", value).apply()

    /** Akşam özetinin son gönderildiği gün. */
    var eveningSent: LocalDate?
        get() = prefs.getString("eveningSent", null)?.let(LocalDate::parse)
        set(value) = prefs.edit().putString("eveningSent", value?.toString()).apply()

    val menu: Menu
        get() {
            val json = JSONObject(prefs.getString("menu", null) ?: return Menu())
            val days = json.getJSONObject("days")
            return Menu(
                days.keys().asSequence().associate { LocalDate.parse(it) to strings(days.getJSONArray(it)) },
                strings(json.getJSONArray("holidays")).map(LocalDate::parse).toSet(),
            )
        }

    /** Yeni ay eskisinin yanına eklenir; aynı günler yenilenir, eski aylar silinir. */
    fun addMenu(added: Menu, today: LocalDate) {
        val old = menu
        val replaced = added.days.keys + added.holidays
        val limit = today.minusDays(40)
        val days = JSONObject()
        (old.days.filterKeys { it !in replaced } + added.days).filterKeys { it >= limit }
            .forEach { (date, dishes) -> days.put(date.toString(), JSONArray(dishes)) }
        val holidays = (old.holidays.filter { it !in replaced } + added.holidays).filter { it >= limit }
        prefs.edit().putString(
            "menu",
            JSONObject().put("days", days).put("holidays", JSONArray(holidays.map { it.toString() })).toString(),
        ).apply()
    }

    /** Kullanıcının "ders yok" (false) ya da "ders var" (true) dediği günler. */
    var marks: Map<LocalDate, Boolean>
        get() {
            val json = JSONObject(prefs.getString("marks", null) ?: return emptyMap())
            return json.keys().asSequence().associate { LocalDate.parse(it) to json.getBoolean(it) }
        }
        set(value) {
            val json = JSONObject()
            value.forEach { (date, open) -> json.put(date.toString(), open) }
            prefs.edit().putString("marks", json.toString()).apply()
        }

    fun calendar() = SchoolCalendar(timetable, menu, marks)

    fun signOut() {
        prefs.edit().clear().apply()
    }

    private fun strings(array: JSONArray) = (0 until array.length()).map { array.getString(it) }
}
