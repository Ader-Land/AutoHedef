package com.autohedef.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.autohedef.R
import com.autohedef.ui.components.Group
import com.autohedef.ui.components.MAX_CONTENT_WIDTH
import com.autohedef.ui.components.UpdateCard
import com.autohedef.ui.components.clearListItemColors

/** Hiç hesap yokken: hangi bölüm kullanılacaksa onun girişi açılır. */
@Composable
fun StartScreen(hedefLogin: @Composable () -> Unit, schoolLogin: @Composable () -> Unit) {
    var choice by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = choice != null) { choice = null }

    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        when (choice) {
            "hedef" -> hedefLogin()
            "school" -> schoolLogin()
            else -> Column(
                Modifier.widthIn(max = MAX_CONTENT_WIDTH).verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "AutoHedef",
                    Modifier.padding(horizontal = 24.dp).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    "Ne için kullanacaksın? Diğerini sonradan Ayarlar'dan ekleyebilirsin.",
                    Modifier.padding(horizontal = 24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                UpdateCard()
                Choice("Soru girişi", "ASO Hedef hesabıyla günlük soru sayısı", R.drawable.ic_today) { choice = "hedef" }
                Choice("Ödev takibi", "OkulSis hesabıyla ödevler ve bildirimler", R.drawable.ic_assignment) {
                    choice = "school"
                }
            }
        }
    }
}

@Composable
private fun Choice(title: String, text: String, icon: Int, onClick: () -> Unit) {
    Group {
        ListItem(
            headlineContent = { Text(title) },
            supportingContent = { Text(text) },
            leadingContent = { Icon(painterResource(icon), null) },
            trailingContent = { Icon(painterResource(R.drawable.ic_chevron), null) },
            colors = clearListItemColors(),
            modifier = Modifier.clickable(onClick = onClick),
        )
    }
}
