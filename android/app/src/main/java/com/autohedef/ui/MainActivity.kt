package com.autohedef.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.IntentCompat
import com.autohedef.data.MenuSource
import com.autohedef.notify.Notifier
import com.autohedef.schedule.Controller
import com.autohedef.schedule.Evening
import com.autohedef.schedule.HomeworkService
import com.autohedef.ui.nav.App
import com.autohedef.ui.nav.OpenRequest
import com.autohedef.ui.nav.Tab
import com.autohedef.ui.theme.AutoHedefTheme
import com.autohedef.update.Updater

class MainActivity : ComponentActivity() {
    /** Bildirime dokunuldu ya da menü paylaşıldı; ekran açılınca söner. */
    private val request = mutableStateOf<OpenRequest?>(null)

    private fun requestOf(intent: Intent): OpenRequest? = when {
        intent.action == Intent.ACTION_SEND -> {
            // Yalnız başka uygulamanın sunduğu dosya; dosya yolu kabul edilmez.
            val file = IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?.takeIf { it.scheme == "content" }
            val source = file?.let { MenuSource.File(it) }
                ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.let { MenuSource.Link(it) }
            source?.let { OpenRequest(Tab.TOMORROW, it) }
        }
        intent.getBooleanExtra(Notifier.EXTRA_TOMORROW, false) -> OpenRequest(Tab.TOMORROW)
        intent.getBooleanExtra(Notifier.EXTRA_HOMEWORK, false) -> OpenRequest(Tab.HOMEWORK)
        else -> null
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestOf(intent)?.let { request.value = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Son kullanılanlardan açılınca eski paylaşım yeniden işlenmesin.
        val old = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        if (savedInstanceState == null && !old) request.value = requestOf(intent)
        setContent { AutoHedefTheme { App(request.value) { request.value = null } } }
    }

    override fun onResume() {
        super.onResume()
        Controller(this).refresh()
        HomeworkService.apply(this)
        Evening.refresh(this)
        Updater.check(this, manual = false)
    }
}
