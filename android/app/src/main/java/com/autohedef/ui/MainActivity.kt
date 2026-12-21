package com.autohedef.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.autohedef.notify.Notifier
import com.autohedef.schedule.Controller
import com.autohedef.schedule.HomeworkService

class MainActivity : ComponentActivity() {
    /** Uygulama öne geldikçe artar; ekranlar durumu yeniden okur. */
    private val resumes = mutableIntStateOf(0)

    private val homeworkRequests = mutableIntStateOf(0)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Notifier.EXTRA_HOMEWORK, false)) homeworkRequests.intValue++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = Controller(this)
        if (savedInstanceState == null && intent.getBooleanExtra(Notifier.EXTRA_HOMEWORK, false)) homeworkRequests.intValue++
        setContent { AutoHedefTheme { App(controller, resumes.intValue, homeworkRequests.intValue) } }
    }

    override fun onResume() {
        super.onResume()
        Controller(this).refresh()
        HomeworkService.apply(this)
        resumes.intValue++
    }
}
