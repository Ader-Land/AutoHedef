package com.autohedef.update

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.autohedef.ui.errorText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UpdateState(
    val available: Release? = null,
    val checking: Boolean = false,
    /** İndirilirken 0–1; kurulum beklerken 1. */
    val progress: Float? = null,
    val message: String = "",
    /** Açılır pencere gösterilsin mi. */
    val prompt: Boolean = false,
)

/** Sürüm denetimi, indirme ve kurulum. Alıcı da eriştiği için tek nesne. */
object Updater {
    private const val INTERVAL = 6 * 60 * 60 * 1000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutable = MutableStateFlow(UpdateState())
    val state = mutable.asStateFlow()

    private fun prefs(context: Context) = context.getSharedPreferences("update", Context.MODE_PRIVATE)

    fun installedVersion(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    private fun saved(context: Context): Release? {
        val prefs = prefs(context)
        val release = Release(
            prefs.getString("version", null) ?: return null,
            prefs.getString("url", null) ?: return null,
            prefs.getString("sha256", null) ?: return null,
            prefs.getString("notes", null).orEmpty(),
        )
        return release.takeIf { isNewer(it.version, installedVersion(context)) }
    }

    private fun prompts(context: Context, release: Release?): Boolean {
        val prefs = prefs(context)
        return release != null && shouldPrompt(
            release.version, prefs.getString("snoozed", null), prefs.getLong("snoozedAt", 0), System.currentTimeMillis(),
        )
    }

    /** Açılır pencereyi kapatır; süren indirme arkada devam eder. */
    fun snooze(context: Context) {
        prefs(context.applicationContext).edit()
            .putString("snoozed", mutable.value.available?.version)
            .putLong("snoozedAt", System.currentTimeMillis())
            .apply()
        mutable.update { it.copy(prompt = false) }
    }

    /** [manual] değilse en sık 6 saatte bir denetler ve hataları sessizce geçer. */
    fun check(context: Context, manual: Boolean) {
        val app = context.applicationContext
        if (mutable.value.checking || mutable.value.progress != null) return
        val known = saved(app)
        // Elle denetlemede düğme zaten Ayarlar satırında çıkar; ayrıca pencere açılmaz.
        mutable.update {
            it.copy(
                available = known, message = if (manual) "" else it.message,
                prompt = !manual && prompts(app, known),
            )
        }
        val now = System.currentTimeMillis()
        if (!manual && now - prefs(app).getLong("checkedAt", 0) in 0 until INTERVAL) return
        mutable.update { it.copy(checking = true) }
        scope.launch {
            try {
                val latest = UpdateClient().latest()
                val newer = latest.takeIf { isNewer(it.version, installedVersion(app)) }
                prefs(app).edit()
                    .putLong("checkedAt", now)
                    .putString("version", newer?.version)
                    .putString("url", newer?.url)
                    .putString("sha256", newer?.sha256)
                    .putString("notes", newer?.notes)
                    .apply()
                mutable.update {
                    it.copy(
                        available = newer, message = if (manual && newer == null) "Uygulama güncel." else "",
                        prompt = !manual && prompts(app, newer),
                    )
                }
            } catch (e: Exception) {
                if (manual) mutable.update { it.copy(message = errorText(e)) }
            }
            mutable.update { it.copy(checking = false) }
        }
    }

    fun install(context: Context) {
        val app = context.applicationContext
        val release = mutable.value.available ?: return
        if (mutable.value.progress != null && mutable.value.progress != 1f) return
        if (!app.packageManager.canRequestPackageInstalls()) {
            mutable.update { it.copy(message = "Yükleme iznini ver, sonra Güncelle'ye tekrar dokun.") }
            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${app.packageName}"))
            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            return
        }
        mutable.update { it.copy(progress = 0f, message = "") }
        scope.launch {
            val file = File(app.cacheDir, "update.apk")
            try {
                UpdateClient().download(release, file) { value -> mutable.update { it.copy(progress = value) } }
                verify(app, file)
                mutable.update { it.copy(progress = 1f) }
                commit(app, file)
            } catch (e: Exception) {
                failed(errorText(e))
            } finally {
                file.delete()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun code(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    /** İmzayı Android kurarken denetler; burada paket ve sürüm kontrol edilir. */
    private fun verify(context: Context, file: File) {
        val manager = context.packageManager
        val new = manager.getPackageArchiveInfo(file.path, 0)
        val old = manager.getPackageInfo(context.packageName, 0)
        if (new == null || new.packageName != context.packageName || code(new) <= code(old)) {
            throw com.autohedef.site.SiteException("İndirilen dosya bu uygulamanın yeni sürümü değil.")
        }
    }

    @SuppressLint("RequestInstallPackagesPolicy")
    private fun commit(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("apk", 0, file.length()).use { output ->
                file.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            // Sistem sonucu ek bilgilerle doldurduğu için değiştirilebilir olmalı.
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(context, id, Intent(context, UpdateReceiver::class.java), flags)
            prefs(context).edit().putBoolean("installing", true).apply()
            session.commit(result.intentSender)
        }
    }

    fun failed(message: String) = mutable.update { it.copy(progress = null, message = message) }

    /** Güncelleme uygulamanın içinden başlatıldıysa bir kez true döner. */
    fun consumeInstalled(context: Context): Boolean {
        val prefs = prefs(context)
        if (!prefs.getBoolean("installing", false)) return false
        prefs.edit().clear().apply()
        return true
    }
}
