package com.autohedef.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.autohedef.schedule.Controller

class MainActivity : ComponentActivity() {
    /** Uygulama öne geldikçe artar; ekranlar durumu yeniden okur. */
    private val resumes = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val controller = Controller(this)
        setContent { AutoHedefTheme { App(controller, resumes.intValue) } }
    }

    override fun onResume() {
        super.onResume()
        Controller(this).refresh()
        resumes.intValue++
    }
}
