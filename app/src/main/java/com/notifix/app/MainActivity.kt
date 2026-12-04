package com.notifix.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SignInScreen()
                }
            }
        }
    }
}

@Composable
private fun SignInScreen() {
    var russian by rememberSaveable { mutableStateOf(true) }
    var step by rememberSaveable { mutableStateOf(0) }
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var showInfo by rememberSaveable { mutableStateOf(false) }

    val title = if (russian) "Вход в NotifiX" else "Sign in to NotifiX"
    val intro = if (russian) "Подключение аккаунта Telegram" else "Connect your Telegram account"
    val phoneLabel = if (russian) "Номер телефона" else "Phone number"
    val codeLabel = if (russian) "Код подтверждения" else "Login code"
    val next = if (russian) "Далее" else "Continue"
    val back = if (russian) "Назад" else "Back"
    val language = if (russian) "English" else "Русский"
    val hint = if (russian) "Укажи номер в международном формате, например +7..." else "Enter your number in international format, e.g. +1..."
    val codeHint = if (russian) "Поле для кода из Telegram" else "Enter the code from Telegram"
    val noticeTitle = if (russian) "Подключение пока не готово" else "Telegram connection is not ready"
    val notice = if (russian) {
        "Экран входа готов, но отправка кода и проверка авторизации пока не подключены. Для настоящего входа нужны api_id и api_hash. Не вводи сюда пароль или код, пока подключение не будет реализовано."
    } else {
        "The sign-in screen is ready, but sending and verifying the login code are not connected yet. Real sign-in requires api_id and api_hash. Do not enter your password or code until the connection is implemented."
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(noticeTitle) },
            text = { Text(notice) },
            confirmButton = {
                TextButton(onClick = { showInfo = false }) {
                    Text(if (russian) "Понятно" else "OK")
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("NotifiX", style = MaterialTheme.typography.headlineLarge)
            OutlinedButton(onClick = { russian = !russian }) { Text(language) }
        }
        Text(title, style = MaterialTheme.typography.headlineSmall)
        Text(intro, style = MaterialTheme.typography.bodyLarge)

        if (step == 0) {
            Text(phoneLabel, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(hint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true
            )
            Button(
                onClick = { showInfo = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = phone.trim().length >= 6
            ) { Text(next) }
        } else {
            Text(codeLabel, style = MaterialTheme.typography.titleMedium)
            Text(if (russian) "Номер: $phone" else "Phone: $phone")
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.filter(Char::isDigit).take(8) },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(codeHint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true
            )
            Button(
                onClick = { showInfo = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = code.isNotBlank()
            ) { Text(if (russian) "Войти" else "Sign in") }
            TextButton(onClick = { step = 0; code = "" }) { Text(back) }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            if (russian) "Это пока экран интерфейса: он не отправляет код и не выполняет вход в Telegram."
            else "This is currently a UI screen: it does not send a code or sign in to Telegram.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
