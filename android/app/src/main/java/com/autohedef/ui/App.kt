package com.autohedef.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.autohedef.schedule.Controller

private val Navy = Color(0xFF003869)

@Composable
fun AutoHedefTheme(content: @Composable () -> Unit) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(
            primary = Color(0xFF9CC9FF), onPrimary = Color(0xFF00325C),
            background = Color(0xFF0C1622), surface = Color(0xFF0C1622),
        )
    } else {
        lightColorScheme(primary = Navy, background = Color(0xFFF6F7F9), surface = Color(0xFFF6F7F9))
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun App(controller: Controller, resumes: Int, homeworkRequests: Int) {
    Surface(Modifier.fillMaxSize()) {
        var version by remember { mutableIntStateOf(0) }
        var signedIn by remember { mutableStateOf(controller.store.account != null) }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        var onboarded by remember { mutableStateOf(controller.store.onboarded) }
        var section by rememberSaveable { mutableIntStateOf(0) }
        // Ödev bildirimine dokunulunca ödevler açılır.
        LaunchedEffect(homeworkRequests) { if (homeworkRequests > 0) section = 1 }
        val changed = {
            version++
            signedIn = controller.store.account != null
            onboarded = controller.store.onboarded
        }

        Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
            if (!signedIn) {
                Screen { LoginScreen(controller, changed) }
            } else if (!onboarded) {
                Onboarding {
                    controller.store.onboarded = true
                    tab = 0
                    changed()
                }
            } else {
                Column(Modifier.weight(1f)) {
                    if (section == 1) {
                        HomeworkSection()
                    } else {
                        PrimaryTabRow(selectedTabIndex = tab) {
                            listOf("Bugün", "Dersler", "Saatler", "Kurulum").forEachIndexed { i, title ->
                                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title, maxLines = 1) })
                            }
                        }
                        Screen {
                            val key = resumes + version
                            when (tab) {
                                0 -> TodayScreen(controller, key, changed)
                                1 -> SubjectsScreen(controller)
                                2 -> TimesScreen(controller)
                                else -> SetupScreen(controller, key, changed)
                            }
                        }
                    }
                }
                NavigationBar(windowInsets = WindowInsets(0, 0, 0, 0)) {
                    listOf("📝" to "Soru girişi", "📚" to "Ödevler").forEachIndexed { i, (icon, title) ->
                        NavigationBarItem(
                            selected = section == i,
                            onClick = { section = i },
                            icon = { Text(icon) },
                            label = { Text(title) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { text -> if (text.length <= 3 && text.all { it.isDigit() }) onChange(text) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier,
    )
}
