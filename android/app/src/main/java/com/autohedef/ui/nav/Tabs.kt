package com.autohedef.ui.nav

import com.autohedef.R
import com.autohedef.data.MenuSource

enum class Tab(val route: String, val label: String, val icon: Int) {
    TODAY("today", "Bugün", R.drawable.ic_today),
    TOMORROW("tomorrow", "Yarın", R.drawable.ic_school),
    HOMEWORK("homework", "Ödevler", R.drawable.ic_assignment),
    SETTINGS("settings", "Ayarlar", R.drawable.ic_settings),
}

/** Yalnız bağlı hesabın bölümleri görünür. */
fun tabsFor(hedef: Boolean, school: Boolean): List<Tab> = listOfNotNull(
    Tab.TODAY.takeIf { hedef },
    Tab.TOMORROW.takeIf { school },
    Tab.HOMEWORK.takeIf { school },
    Tab.SETTINGS,
)

/** Uygulamayı açan bildirimin ya da paylaşımın istediği yer. */
data class OpenRequest(val tab: Tab, val menu: MenuSource? = null)
