package com.notifix.app

import android.os.Bundle
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
    val context = LocalContext.current
    val savedCredentials = rememberSaveable { ApiCredentialsStore.load(context) }
    var russian by rememberSaveable { mutableStateOf(true) }
    var step by rememberSaveable { mutableStateOf(0) }
    var apiId by rememberSaveable { mutableStateOf(savedCredentials.first) }
    var apiHash by rememberSaveable { mutableStateOf(savedCredentials.second) }
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var storageError by rememberSaveable { mutableStateOf(false) }
    var authStatus by rememberSaveable { mutableStateOf("Не подключено") }
    var password by rememberSaveable { mutableStateOf("") }
    val telegramSession = remember(context) { TelegramSession(context) { authStatus = it } }

    val language = if (russian) "English" else "Русский"
    val title = if (russian) "Вход в NotifiX" else "Sign in to NotifiX"
    val noticeTitle = if (storageError) { if (russian) "Не удалось сохранить ключи" else "Could not save credentials" } else if (russian) "Подключение пока не готово" else "Telegram connection is not ready"
    val notice = if (storageError) {
        if (russian) "Android не смог сохранить API-данные в защищённом хранилище. Попробуй ещё раз." else "Android could not save the API data in secure storage. Please try again."
    } else if (russian) {
        "API ID и API Hash сохраняются локально с шифрованием Android Keystore. Но TDLib ещё не подключена: NotifiX пока не отправляет запросы Telegram и не проверяет код."
    } else {
        "API ID and API Hash are stored locally using Android Keystore encryption. TDLib is not integrated yet, so NotifiX does not send Telegram requests or verify codes."
    }

    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false; storageError = false },
            title = { Text(noticeTitle) },
            text = { Text(notice) },
            confirmButton = {
                TextButton(onClick = { showInfo = false; storageError = false }) {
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

        when (step) {
            0 -> {
                Text(
                    if (russian) "Параметры Telegram API" else "Telegram API settings",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    if (russian) "Введи API ID и API Hash, полученные для своего приложения."
                    else "Enter the API ID and API Hash issued for your application.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = apiId,
                    onValueChange = { apiId = it.filter(Char::isDigit).take(12) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API ID") },
                    placeholder = { Text(if (russian) "Только цифры" else "Digits only") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = apiHash,
                    onValueChange = { apiHash = it.trim().take(128) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("API Hash") },
                    placeholder = { Text(if (russian) "Строка API Hash" else "API Hash string") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Button(
                    onClick = {
                        try {
                            ApiCredentialsStore.save(context, apiId, apiHash)
                            telegramSession.start(apiId.toInt(), apiHash)
                            step = 1
                        } catch (_: Exception) {
                            storageError = true
                            showInfo = true
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = apiId.isNotBlank() && apiHash.isNotBlank()
                ) { Text(if (russian) "Далее" else "Continue") }
                Text(
                    if (russian) "Ключи хранятся только на этом телефоне в зашифрованном виде. Подключение Telegram ещё не включено."
                    else "Credentials are stored encrypted on this phone only. Telegram connectivity is not enabled yet.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            1 -> {
                Text(
                    if (russian) "Номер телефона" else "Phone number",
                    style = MaterialTheme.typography.titleMedium
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(if (russian) "Международный формат, например +7..." else "International format, e.g. +1...") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                Button(
                    onClick = { telegramSession.submitPhone(phone); step = 2 },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = phone.trim().length >= 6
                ) { Text(if (russian) "Продолжить" else "Continue") }
                TextButton(onClick = { step = 0 }) {
                    Text(if (russian) "Назад к API" else "Back to API")
                }
            }
            else -> {
                Text(
                    if (russian) "Код подтверждения" else "Login code",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(if (russian) "Номер: $phone" else "Phone: $phone")
                Text(authStatus, style = MaterialTheme.typography.bodyMedium)
                if (authStatus.contains("пароль", ignoreCase = true) || authStatus.contains("password", ignoreCase = true)) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(if (russian) "Пароль двухэтапной проверки" else "Two-step verification password") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    Button(
                        onClick = { telegramSession.submitPassword(password) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = password.isNotBlank()
                    ) { Text(if (russian) "Подтвердить пароль" else "Submit password") }
                } else {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it.filter(Char::isDigit).take(8) },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(if (russian) "Код из Telegram" else "Code from Telegram") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    Button(
                        onClick = { telegramSession.submitCode(code) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = code.isNotBlank()
                    ) { Text(if (russian) "Проверить код" else "Verify code") }
                }
                TextButton(onClick = { step = 1; code = "" }) {
                    Text(if (russian) "Назад" else "Back")
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            if (russian) "Сессия Telegram хранится только во внутренней памяти приложения."
            else "The Telegram session is stored only in the app private storage.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
