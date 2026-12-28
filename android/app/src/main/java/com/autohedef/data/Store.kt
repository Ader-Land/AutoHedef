package com.autohedef.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.autohedef.domain.DaySchedule
import com.autohedef.domain.Settings
import com.autohedef.domain.Subject
import com.autohedef.domain.SubjectConfig
import org.json.JSONObject
import java.security.KeyStore
import java.time.LocalDate
import java.time.LocalTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Status { PENDING, DONE, MISSED }

data class DayPlan(
    val date: LocalDate,
    val values: Map<Subject, Int>,
    val time: LocalTime,
    val approved: Boolean = false,
    val notified: Boolean = false,
    val failed: Boolean = false,
    val status: Status = Status.PENDING,
)

/** Girişten önceki denetimin saklanan sonucu. */
enum class CheckState { READY, RETRYING, PROBLEM }

data class SiteCheck(val date: LocalDate, val state: CheckState, val time: LocalTime, val text: String = "")

data class Account(val username: String, val password: String, val studentId: String)

class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("autohedef", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", false)
        set(value) = prefs.edit().putBoolean("enabled", value).apply()

    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(value) = prefs.edit().putBoolean("onboarded", value).apply()

    var lastMessage: String
        get() = prefs.getString("message", "") ?: ""
        set(value) = prefs.edit().putString("message", value).apply()

    var check: SiteCheck?
        get() {
            val json = JSONObject(prefs.getString("check", null) ?: return null)
            return SiteCheck(
                LocalDate.parse(json.getString("date")), CheckState.valueOf(json.getString("state")),
                LocalTime.parse(json.getString("time")), json.getString("text"),
            )
        }
        set(value) {
            val json = value?.let {
                JSONObject().put("date", it.date.toString()).put("state", it.state.name)
                    .put("time", it.time.toString()).put("text", it.text)
            }
            prefs.edit().putString("check", json?.toString()).apply()
        }

    var account: Account?
        get() {
            val username = prefs.getString("user", null) ?: return null
            val password = prefs.getString("pass", null)?.let { decrypt(it) } ?: return null
            return Account(username, password, prefs.getString("student", "") ?: "")
        }
        set(value) {
            prefs.edit().apply {
                if (value == null) {
                    remove("user"); remove("pass"); remove("student")
                } else {
                    putString("user", value.username)
                    putString("pass", encrypt(value.password))
                    putString("student", value.studentId)
                }
            }.apply()
        }

    var settings: Settings
        get() {
            val json = JSONObject(prefs.getString("settings", null) ?: return Settings())
            val subjects = json.getJSONObject("subjects")
            return Settings(
                weekday = schedule(json.getJSONObject("weekday")),
                weekend = schedule(json.getJSONObject("weekend")),
                subjects = Subject.entries.associateWith { subject ->
                    val s = subjects.optJSONObject(subject.key) ?: return@associateWith SubjectConfig()
                    SubjectConfig(
                        fixed = if (s.has("fixed")) s.getInt("fixed") else null,
                        weight = s.getInt("weight"),
                        min = s.getInt("min"),
                        max = s.getInt("max"),
                    )
                },
            )
        }
        set(value) {
            val subjects = JSONObject()
            value.subjects.forEach { (subject, c) ->
                subjects.put(
                    subject.key,
                    JSONObject().put("fixed", c.fixed).put("weight", c.weight).put("min", c.min).put("max", c.max),
                )
            }
            val json = JSONObject().put("weekday", json(value.weekday)).put("weekend", json(value.weekend))
                .put("subjects", subjects)
            prefs.edit().putString("settings", json.toString()).apply()
        }

    var lastDone: Map<Subject, LocalDate>
        get() {
            val json = JSONObject(prefs.getString("lastDone", null) ?: return emptyMap())
            return Subject.entries.filter { json.has(it.key) }
                .associateWith { LocalDate.parse(json.getString(it.key)) }
        }
        set(value) {
            val json = JSONObject()
            value.forEach { (subject, date) -> json.put(subject.key, date.toString()) }
            prefs.edit().putString("lastDone", json.toString()).apply()
        }

    var plans: Map<LocalDate, DayPlan>
        get() {
            val json = JSONObject(prefs.getString("plans", null) ?: return emptyMap())
            return json.keys().asSequence().map { key ->
                val p = json.getJSONObject(key)
                val values = p.getJSONObject("values")
                val date = LocalDate.parse(key)
                date to DayPlan(
                    date = date,
                    values = Subject.entries.associateWith { values.optInt(it.key) },
                    time = LocalTime.parse(p.getString("time")),
                    approved = p.getBoolean("approved"),
                    notified = p.getBoolean("notified"),
                    failed = p.getBoolean("failed"),
                    status = Status.valueOf(p.getString("status")),
                )
            }.toMap()
        }
        set(value) {
            val json = JSONObject()
            value.values.forEach { plan ->
                val values = JSONObject()
                plan.values.forEach { (subject, count) -> values.put(subject.key, count) }
                json.put(
                    plan.date.toString(),
                    JSONObject().put("values", values).put("time", plan.time.toString())
                        .put("approved", plan.approved).put("notified", plan.notified)
                        .put("failed", plan.failed).put("status", plan.status.name),
                )
            }
            prefs.edit().putString("plans", json.toString()).apply()
        }

    fun save(plan: DayPlan) {
        plans = plans + (plan.date to plan)
    }

    private fun schedule(json: JSONObject) = DaySchedule(
        LocalTime.parse(json.getString("notify")),
        LocalTime.parse(json.getString("start")),
        LocalTime.parse(json.getString("end")),
    )

    private fun json(s: DaySchedule) =
        JSONObject().put("notify", s.notify.toString()).put("start", s.start.toString()).put("end", s.end.toString())

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build(),
            )
        }.generateKey()
    }

    fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORM).apply { init(Cipher.ENCRYPT_MODE, key()) }
        return Base64.encodeToString(cipher.iv + cipher.doFinal(text.toByteArray()), Base64.NO_WRAP)
    }

    fun decrypt(data: String): String? = runCatching {
        val bytes = Base64.decode(data, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM).apply {
            init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        }
        String(cipher.doFinal(bytes, 12, bytes.size - 12))
    }.getOrNull()

    private companion object {
        const val ALIAS = "autohedef-password"
        const val TRANSFORM = "AES/GCM/NoPadding"
    }
}
