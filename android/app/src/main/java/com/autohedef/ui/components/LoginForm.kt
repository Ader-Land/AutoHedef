package com.autohedef.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.autohedef.R
import com.autohedef.ui.errorText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** ASO Hedef ve OkulSis girişleri. [signIn] arka planda çalışır ve hata fırlatabilir. */
@Composable
fun LoginForm(
    title: String,
    explanation: String,
    usernameLabel: String,
    modifier: Modifier = Modifier,
    signIn: (String, String) -> Unit,
    onDone: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("") }
    // Şifre durum paketine yazılmaz.
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val ready = !busy && username.isNotBlank() && password.isNotEmpty()

    fun submit() {
        if (!ready) return
        busy = true
        error = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { signIn(username.trim(), password) }
                onDone()
            } catch (e: Exception) {
                error = errorText(e)
            }
            busy = false
        }
    }

    Column(
        modifier.imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Text(explanation, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            username, { username = it },
            Modifier.fillMaxWidth().semantics { contentType = ContentType.Username },
            label = { Text(usernameLabel) }, singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            password, { password = it },
            Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
            label = { Text("Şifre") }, singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                ActionIcon(R.drawable.ic_visibility, if (visible) "Şifreyi gizle" else "Şifreyi göster", { visible = !visible })
            },
            isError = error.isNotEmpty(),
            supportingText = if (error.isEmpty()) null else {
                { Text(error) }
            },
        )
        Button(::submit, Modifier.fillMaxWidth(), enabled = ready) {
            Text(if (busy) "Giriş yapılıyor…" else "Giriş yap")
        }
    }
}
