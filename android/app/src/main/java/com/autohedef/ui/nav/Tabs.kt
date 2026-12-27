package com.autohedef.ui.nav

import com.autohedef.R

enum class Tab(val route: String, val label: String, val icon: Int) {
    TODAY("today", "Bugün", R.drawable.ic_today),
    HOMEWORK("homework", "Ödevler", R.drawable.ic_assignment),
    SETTINGS("settings", "Ayarlar", R.drawable.ic_settings),
}

/** Yalnız bağlı hesabın bölümleri görünür. */
fun tabsFor(hedef: Boolean, school: Boolean): List<Tab> = listOfNotNull(
    Tab.TODAY.takeIf { hedef },
    Tab.HOMEWORK.takeIf { school },
    Tab.SETTINGS,
)
