package com.autohedef.ui.nav

import android.widget.Toast
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.autohedef.data.Account
import com.autohedef.data.HomeworkStore
import com.autohedef.domain.HomeworkQuery
import com.autohedef.domain.MISSED
import com.autohedef.domain.Planner
import com.autohedef.domain.SITE_ZONE
import com.autohedef.domain.Settings
import com.autohedef.domain.Tracker
import com.autohedef.schedule.Alarms
import com.autohedef.schedule.Controller
import com.autohedef.site.HedefClient
import com.autohedef.ui.components.LoginForm
import com.autohedef.ui.components.ScreenScaffold
import com.autohedef.ui.components.UpdateDialog
import com.autohedef.ui.components.batteryUnrestricted
import com.autohedef.ui.components.notificationsAllowed
import com.autohedef.ui.homework.DetailScreen
import com.autohedef.ui.homework.HomeworkScreen
import com.autohedef.ui.homework.HomeworkView
import com.autohedef.ui.homework.HomeworkViewModel
import com.autohedef.ui.homework.ReportScreen
import com.autohedef.ui.homework.SchoolLogin
import com.autohedef.ui.onboarding.Onboarding
import com.autohedef.ui.onboarding.StartScreen
import com.autohedef.ui.settings.PermissionsScreen
import com.autohedef.ui.settings.SettingsScreen
import com.autohedef.ui.settings.SubjectsScreen
import com.autohedef.ui.settings.TimesScreen
import com.autohedef.ui.today.TodayScreen
import com.autohedef.ui.today.TodayViewModel
import com.autohedef.ui.tomorrow.MenuDialog
import com.autohedef.ui.tomorrow.MenuGuideScreen
import com.autohedef.ui.tomorrow.TomorrowScreen
import com.autohedef.ui.tomorrow.TomorrowViewModel
import java.time.LocalDate

private fun signInHedef(controller: Controller, username: String, password: String) {
    val client = HedefClient()
    val id = client.login(username, password)
    val history = client.fetchDaily(id).history
    controller.signIn(Account(username, password, id), Settings(subjects = Planner.subjectsFromHistory(history)))
}

@Composable
private fun HedefLogin(controller: Controller, modifier: Modifier = Modifier, onDone: () -> Unit) {
    LoginForm(
        title = "Soru girişi",
        explanation = "ASO Hedef bilgilerin yalnızca bu telefonda, şifrelenerek saklanır.",
        usernameLabel = "Kullanıcı adı veya okul numarası",
        modifier = modifier,
        signIn = { user, password -> signInHedef(controller, user, password) },
        onDone = onDone,
    )
}

@Composable
fun App(request: OpenRequest?, onRequestHandled: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val controller = remember { Controller(context) }
    val homework: HomeworkViewModel = viewModel()
    val homeworkState by homework.state.collectAsStateWithLifecycle()
    var hedef by remember { mutableStateOf(controller.store.account != null) }
    var onboarded by remember { mutableStateOf(controller.store.onboarded) }
    // Liste okunana kadar saklı hesaba bakılır.
    val savedSchool = remember { HomeworkStore(context).account != null }
    val school = if (homeworkState.loaded) homeworkState.signedIn else savedSchool

    Surface(Modifier.fillMaxSize()) {
        when {
            !hedef && !school -> StartScreen(
                hedefLogin = { HedefLogin(controller) { hedef = true } },
                schoolLogin = { SchoolLogin(homework) },
            )
            !onboarded -> Onboarding(hedef, school) {
                controller.store.onboarded = true
                onboarded = true
            }
            else -> {
                // Açılış sekmesi değişirse gezinme baştan kurulur.
                key(tabsFor(hedef, school).first()) {
                    Main(
                        controller, homework, hedef, school, request, onRequestHandled,
                        onHedefSignedIn = { hedef = true },
                        onTutorial = {
                            controller.store.onboarded = false
                            onboarded = false
                        },
                        onHedefSignOut = {
                            controller.signOut()
                            hedef = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Main(
    controller: Controller,
    homework: HomeworkViewModel,
    hedef: Boolean,
    school: Boolean,
    request: OpenRequest?,
    onRequestHandled: () -> Unit,
    onHedefSignedIn: () -> Unit,
    onTutorial: () -> Unit,
    onHedefSignOut: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val nav = rememberNavController()
    val today: TodayViewModel = viewModel()
    val tomorrow: TomorrowViewModel = viewModel()
    val homeworkState by homework.state.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var permissionMissing by remember { mutableStateOf(false) }
    val tabs = tabsFor(hedef, school)
    val start = rememberSaveable { tabs.first().route }

    LifecycleResumeEffect(hedef) {
        permissionMissing = !notificationsAllowed(context) || !batteryUnrestricted(context) ||
            (hedef && !Alarms.canExact(context))
        onPauseOrDispose {}
    }

    LifecycleStartEffect(tomorrow) {
        onStopOrDispose { tomorrow.picked = null }
    }

    fun open(tab: Tab) {
        nav.navigate(tab.route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    fun filterHomework(query: HomeworkQuery, view: HomeworkView) {
        homework.query = query
        homework.view = view
    }
    // Bildirime dokunulunca ya da menü paylaşılınca ilgili sekme açılır.
    // route, gezinme grafiği kurulana kadar boştur.
    LaunchedEffect(request, route != null) {
        if (request != null && route != null) {
            if (request.tab in tabs) {
                // Rehber açık kaldıysa kapanır; yoksa sekmeyle birlikte geri gelirdi.
                nav.popBackStack("menu-guide", inclusive = true)
                open(request.tab)
                request.menu?.let(tomorrow::read)
            } else if (request.menu != null) {
                Toast.makeText(context, "Menü eklemek için önce OkulSis'e giriş yap.", Toast.LENGTH_LONG).show()
            }
            onRequestHandled()
        }
    }

    val now = LocalDate.now(SITE_ZONE)
    val upcoming = remember(homeworkState.list, now) {
        homeworkState.list
            .filter { Tracker.upcoming(it, now) && !it.removed && !it.state.closed }
            .sortedBy { it.due }
            .take(3)
    }

    // Hangi ekran açık olursa olsun okunan menü sorulur.
    MenuDialog(tomorrow)
    if (tomorrow.importing == null) UpdateDialog()

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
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
        NavHost(nav, start, Modifier.padding(padding).consumeWindowInsets(padding)) {
            composable(Tab.TODAY.route) {
                TodayScreen(
                    today, upcoming, permissionMissing,
                    onPermissions = { nav.navigate("permissions") },
                    onHomework = { id -> nav.navigate("detail/${android.net.Uri.encode(id)}") },
                )
            }
            composable(Tab.HOMEWORK.route) {
                HomeworkScreen(homework, onReport = { nav.navigate("report") }) { id ->
                    nav.navigate("detail/${android.net.Uri.encode(id)}")
                }
            }
            composable(Tab.TOMORROW.route) {
                TomorrowScreen(
                    tomorrow, homeworkState, homework.refreshing, homework::refresh,
                    onHomework = { id -> nav.navigate("detail/${android.net.Uri.encode(id)}") },
                    onCourse = {
                        filterHomework(HomeworkQuery(courses = setOf(it)), HomeworkView.UPCOMING)
                        open(Tab.HOMEWORK)
                    },
                    onAddMenu = { nav.navigate("menu-guide") },
                )
            }
            composable("menu-guide") {
                MenuGuideScreen(
                    onPick = {
                        nav.popBackStack()
                        tomorrow.read(it)
                    },
                ) { nav.popBackStack() }
            }
            composable("report") {
                ReportScreen(
                    homework,
                    onCourse = {
                        filterHomework(HomeworkQuery(courses = setOf(it), schools = MISSED), HomeworkView.ALL)
                        // Karne Ödevler'in üstünde açılır; geri dönünce süzülmüş liste görünür.
                        nav.popBackStack()
                    },
                ) { nav.popBackStack() }
            }
            composable(Tab.SETTINGS.route) {
                SettingsScreen(
                    homework, hedef,
                    onHedefLogin = { nav.navigate("login/hedef") },
                    onSchoolLogin = { nav.navigate("login/school") },
                    onSubjects = { nav.navigate("subjects") },
                    onTimes = { nav.navigate("times") },
                    onPermissions = { nav.navigate("permissions") },
                    onTutorial = onTutorial,
                    onSignOut = onHedefSignOut,
                )
            }
            composable("login/hedef") {
                ScreenScaffold("ASO Hedef", { nav.popBackStack() }) { modifier ->
                    HedefLogin(controller, modifier) {
                        nav.popBackStack()
                        onHedefSignedIn()
                    }
                }
            }
            composable("login/school") {
                ScreenScaffold("OkulSis", { nav.popBackStack() }) { modifier ->
                    SchoolLogin(homework, modifier) { nav.popBackStack() }
                }
            }
            composable("detail/{id}") { back ->
                DetailScreen(homework, back.arguments?.getString("id").orEmpty()) { nav.popBackStack() }
            }
            composable("subjects") { SubjectsScreen(controller) { nav.popBackStack() } }
            composable("times") { TimesScreen(controller) { nav.popBackStack() } }
            composable("permissions") { PermissionsScreen(hedef) { nav.popBackStack() } }
        }
    }
}
