package com.autohedef.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.autohedef.notify.Notifier
import com.autohedef.schedule.Controller
import com.autohedef.schedule.HomeworkService
import com.autohedef.ui.nav.App
import com.autohedef.ui.theme.AutoHedefTheme
import com.autohedef.update.Updater

class MainActivity : ComponentActivity() {
    /** Ödev bildirimine dokunuldu; ekran açılınca söner. */
    private val homeworkRequested = mutableStateOf(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Notifier.EXTRA_HOMEWORK, false)) homeworkRequested.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null && intent.getBooleanExtra(Notifier.EXTRA_HOMEWORK, false)) homeworkRequested.value = true
        setContent { AutoHedefTheme { App(homeworkRequested.value) { homeworkRequested.value = false } } }
    }

    override fun onResume() {
        super.onResume()
        Controller(this).refresh()
        HomeworkService.apply(this)
        Updater.check(this, manual = false)
    }
}
