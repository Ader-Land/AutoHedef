package com.autohedef.ui.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.autohedef.R
import com.autohedef.data.Account
import com.autohedef.domain.Planner
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Settings
import com.autohedef.domain.Tracker
import com.autohedef.schedule.Alarms
import com.autohedef.schedule.Controller
import com.autohedef.site.HedefClient
import com.autohedef.ui.components.LoginForm
import com.autohedef.ui.components.batteryUnrestricted
import com.autohedef.ui.components.notificationsAllowed
import com.autohedef.ui.homework.DetailScreen
import com.autohedef.ui.homework.HomeworkScreen
import com.autohedef.ui.homework.HomeworkViewModel
import com.autohedef.ui.onboarding.Onboarding
import com.autohedef.ui.settings.PermissionsScreen
import com.autohedef.ui.settings.SettingsScreen
import com.autohedef.ui.settings.SubjectsScreen
import com.autohedef.ui.settings.TimesScreen
import com.autohedef.ui.today.TodayScreen
import com.autohedef.ui.today.TodayViewModel
import java.time.LocalDate

private enum class Tab(val route: String, val label: String, val icon: Int) {
    TODAY("today", "Bugün", R.drawable.ic_today),
    HOMEWORK("homework", "Ödevler", R.drawable.ic_assignment),
    SETTINGS("settings", "Ayarlar", R.drawable.ic_settings),
}

private fun signInHedef(controller: Controller, username: String, password: String) {
    val client = HedefClient()
    val id = client.login(username, password)
    val history = client.fetchDaily(id).history
    controller.signIn(Account(username, password, id), Settings(subjects = Planner.subjectsFromHistory(history)))
}

@Composable
fun App(homeworkRequested: Boolean, onHomeworkShown: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val controller = remember { Controller(context) }
    var signedIn by remember { mutableStateOf(controller.store.account != null) }
    var onboarded by remember { mutableStateOf(controller.store.onboarded) }

    Surface(Modifier.fillMaxSize()) {
        when {
            !signedIn -> Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
                LoginForm(
                    title = "AutoHedef",
                    explanation = "ASO Hedef bilgilerin yalnızca bu telefonda, şifrelenerek saklanır.",
                    usernameLabel = "Kullanıcı adı veya okul numarası",
                    signIn = { user, password -> signInHedef(controller, user, password) },
                    onDone = { signedIn = true },
                )
            }
            !onboarded -> Onboarding {
                controller.store.onboarded = true
                onboarded = true
            }
            else -> Main(
                controller,
                homeworkRequested,
                onHomeworkShown,
                onTutorial = {
                    controller.store.onboarded = false
                    onboarded = false
                },
                onSignOut = {
                    controller.signOut()
                    signedIn = false
                },
            )
        }
    }
}

@Composable
private fun Main(
    controller: Controller,
    homeworkRequested: Boolean,
    onHomeworkShown: () -> Unit,
    onTutorial: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val nav = rememberNavController()
    val today: TodayViewModel = viewModel()
    val homework: HomeworkViewModel = viewModel()
    val homeworkState by homework.state.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var permissionMissing by remember { mutableStateOf(false) }

    LifecycleResumeEffect(Unit) {
        permissionMissing = !notificationsAllowed(context) || !batteryUnrestricted(context) || !Alarms.canExact(context)
        onPauseOrDispose {}
    }

    fun open(tab: Tab) {
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // Ödev bildirimine dokunulunca ödevler açılır.
    // route, gezinme grafiği kurulana kadar boştur.
    LaunchedEffect(homeworkRequested, route != null) {
        if (homeworkRequested && route != null) {
            open(Tab.HOMEWORK)
            onHomeworkShown()
        }
    }

    val now = LocalDate.now(SITE_ZONE)
    val upcoming = remember(homeworkState.list, now) {
        homeworkState.list
            .filter { Tracker.upcoming(it, now) && !it.removed && !it.state.closed }
            .sortedBy { it.due }
            .take(3)
    }

    Scaffold(
        bottomBar = {
            if (Tab.entries.any { it.route == route }) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { open(tab) },
                            icon = { Icon(painterResource(tab.icon), null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
        // Üst çubuk durum çubuğu payını kendisi alır.
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
    ) { padding ->
        NavHost(nav, Tab.TODAY.route, Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(Tab.TODAY.route) {
                TodayScreen(
                    today, upcoming, permissionMissing,
                    onPermissions = { nav.navigate("permissions") },
                    onHomework = { id -> nav.navigate("detail/${android.net.Uri.encode(id)}") },
                )
            }
            composable(Tab.HOMEWORK.route) {
                HomeworkScreen(homework) { id -> nav.navigate("detail/${android.net.Uri.encode(id)}") }
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(
                    homework,
                    onSubjects = { nav.navigate("subjects") },
                    onTimes = { nav.navigate("times") },
                    onPermissions = { nav.navigate("permissions") },
                    onTutorial = onTutorial,
                    onSignOut = onSignOut,
                )
            }
            composable("detail/{id}") { back ->
                DetailScreen(homework, back.arguments?.getString("id").orEmpty()) { nav.popBackStack() }
            }
            composable("subjects") { SubjectsScreen(controller) { nav.popBackStack() } }
            composable("times") { TimesScreen(controller) { nav.popBackStack() } }
            composable("permissions") { PermissionsScreen { nav.popBackStack() } }
        }
    }
}
