package com.autohedef.data

import android.content.Context
import android.content.SharedPreferences
import com.autohedef.domain.Homework
import com.autohedef.domain.HwDetail
import com.autohedef.domain.HwState
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Ödevler ve takip ayarları. Listeyi değiştiren herkes [update] kullanır. */
class HomeworkStore(context: Context) {
    val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("homework", Context.MODE_PRIVATE)
    private val secrets = Store(context)

    var account: Pair<String, String>?
        get() {
            val username = prefs.getString("user", null) ?: return null
            val password = prefs.getString("pass", null)?.let { secrets.decrypt(it) } ?: return null
            return username to password
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) {
                    remove("user"); remove("pass")
                } else {
                    putString("user", value.first)
                    putString("pass", secrets.encrypt(value.second))
                }
            }.apply()
        }

    /** Şifreyi çözmeden bakar. */
    val signedIn: Boolean get() = prefs.contains("user")

    var tracking: Boolean
        get() = prefs.getBoolean("tracking", false)
        set(value) = prefs.edit().putBoolean("tracking", value).apply()

    var interval: Int
        get() = prefs.getInt("interval", 2)
        set(value) = prefs.edit().putInt("interval", value).apply()

    var nightSlow: Boolean
        get() = prefs.getBoolean("nightSlow", true)
        set(value) = prefs.edit().putBoolean("nightSlow", value).apply()

    var reminderHour: Int
        get() = prefs.getInt("reminderHour", 18)
        set(value) = prefs.edit().putInt("reminderHour", value).apply()

    /** Akşam özeti açık mı. */
    var evening: Boolean
        get() = prefs.getBoolean("evening", true)
        set(value) = prefs.edit().putBoolean("evening", value).apply()

    var lastCheck: Long
        get() = prefs.getLong("lastCheck", 0)
        set(value) = prefs.edit().putLong("lastCheck", value).apply()

    var error: String
        get() = prefs.getString("error", "") ?: ""
        set(value) = prefs.edit().putString("error", value).apply()

    var failures: Int
        get() = prefs.getInt("failures", 0)
        set(value) = prefs.edit().putInt("failures", value).apply()

    /** İlk eşitleme yapıldı mı (yapılmadıysa tek tek bildirim gönderilmez). */
    var synced: Boolean
        get() = prefs.getBoolean("synced", false)
        set(value) = prefs.edit().putBoolean("synced", value).apply()

    val list: List<Homework>
        get() {
            val array = JSONArray(prefs.getString("list", null) ?: return emptyList())
            return (0 until array.length()).map { read(array.getJSONObject(it)) }
        }

    fun update(change: (List<Homework>) -> List<Homework>) = synchronized(lock) {
        val array = JSONArray()
        change(list).forEach { array.put(write(it)) }
        prefs.edit().putString("list", array.toString()).apply()
    }

    fun edit(id: String, change: (Homework) -> Homework) =
        update { list -> list.map { if (it.id == id) change(it) else it } }

    fun signOut() {
        prefs.edit().clear().apply()
    }

    private fun write(item: Homework) = JSONObject()
        .put("id", item.id).put("title", item.title).put("course", item.course).put("teacher", item.teacher)
        .put("due", item.due.toString()).put("school", item.school).put("state", item.state.name)
        .put("planned", item.planned?.toString()).put("removed", item.removed)
        .put("reminded", JSONArray(item.reminded.toList()))
        .put(
            "detail",
            item.detail?.let {
                JSONObject().put("type", it.type).put("given", it.given).put("body", it.body)
                    .put("attachments", JSONArray(it.attachments))
            },
        )

    private fun read(json: JSONObject) = Homework(
        id = json.getString("id"),
        title = json.getString("title"),
        course = json.getString("course"),
        teacher = json.getString("teacher"),
        due = LocalDate.parse(json.getString("due")),
        school = json.getString("school"),
        state = HwState.valueOf(json.getString("state")),
        planned = if (json.has("planned")) LocalDate.parse(json.getString("planned")) else null,
        removed = json.getBoolean("removed"),
        reminded = strings(json.getJSONArray("reminded")).toSet(),
        detail = json.optJSONObject("detail")?.let {
            HwDetail(it.getString("type"), it.getString("given"), it.getString("body"), strings(it.getJSONArray("attachments")))
        },
    )

    private fun strings(array: JSONArray) = (0 until array.length()).map { array.getString(it) }

    private companion object {
        val lock = Any()
    }
}
