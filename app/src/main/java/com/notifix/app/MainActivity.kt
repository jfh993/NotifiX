package com.notifix.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) { SignInScreen() }
            }
        }
    }
}

private fun serviceIntent(context: Context, action: String, value: String? = null): Intent {
    return Intent(context, TelegramMonitorService::class.java).apply {
        this.action = action
        if (value != null) putExtra(TelegramMonitorService.EXTRA_VALUE, value)
    }
}

private fun startMonitor(context: Context) {
    val intent = serviceIntent(context, TelegramMonitorService.ACTION_START)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(intent)
    else context.startService(intent)
}

@Composable
private fun SignInScreen() {
    val context = LocalContext.current
    val savedCredentials = remember { runCatching { ApiCredentialsStore.load(context) }.getOrDefault("" to "") }
    var russian by rememberSaveable { mutableStateOf(true) }
    var step by rememberSaveable { mutableStateOf(if (savedCredentials.first.isNotBlank()) 1 else 0) }
    var apiId by rememberSaveable { mutableStateOf(savedCredentials.first) }
    var apiHash by rememberSaveable { mutableStateOf(savedCredentials.second) }
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var authStatus by rememberSaveable { mutableStateOf("Не подключено") }
    var error by rememberSaveable { mutableStateOf("") }
    val chats = remember { mutableStateListOf<Pair<Long, String>>() }
    var selectedIds by remember {
        mutableStateOf(context.getSharedPreferences(TelegramSession.PREFS, Context.MODE_PRIVATE)
            .getStringSet(TelegramSession.SELECTED, emptySet()).orEmpty().toSet())
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (savedCredentials.first.isNotBlank() && savedCredentials.second.isNotBlank()) startMonitor(context)
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    TelegramMonitorService.ACTION_STATUS ->
                        authStatus = intent.getStringExtra(TelegramMonitorService.EXTRA_VALUE).orEmpty()
                    TelegramMonitorService.ACTION_CHATS -> {
                        val ids = intent.getLongArrayExtra(TelegramMonitorService.EXTRA_CHAT_IDS) ?: longArrayOf()
                        val titles = intent.getStringArrayListExtra(TelegramMonitorService.EXTRA_CHAT_TITLES) ?: arrayListOf()
                        chats.clear()
                        ids.forEachIndexed { index, id ->
                            chats.add(id to (titles.getOrNull(index) ?: "Чат $id"))
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(TelegramMonitorService.ACTION_STATUS)
            addAction(TelegramMonitorService.ACTION_CHATS)
        }
        if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") context.registerReceiver(receiver, filter)
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val language = if (russian) "English" else "Русский"
    val t: (String, String) -> String = { ru, en -> if (russian) ru else en }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("NotifiX", style = MaterialTheme.typography.headlineLarge)
            OutlinedButton(onClick = { russian = !russian }) { Text(language) }
        }
        Text(t("Уведомления о сообщениях Telegram", "Telegram message notifications"), style = MaterialTheme.typography.titleMedium)

        if (step == 0) {
            Text(t("Параметры Telegram API", "Telegram API settings"), style = MaterialTheme.typography.titleMedium)
            Text(t("Введи API ID и API Hash своего приложения. Они хранятся зашифрованными на этом телефоне.", "Enter your app's API ID and API Hash. They are encrypted and stored on this phone."))
            OutlinedTextField(
                value = apiId, onValueChange = { apiId = it.filter(Char::isDigit).take(12) },
                modifier = Modifier.fillMaxWidth(), label = { Text("API ID") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true
            )
            OutlinedTextField(
                value = apiHash, onValueChange = { apiHash = it.trim().take(128) },
                modifier = Modifier.fillMaxWidth(), label = { Text("API Hash") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true
            )
            Button(
                onClick = {
                    runCatching {
                        require(apiId.toIntOrNull() != null) { "API ID должен быть числом" }
                        require(apiHash.isNotBlank()) { "Укажи API Hash" }
                        ApiCredentialsStore.save(context, apiId, apiHash)
                        startMonitor(context)
                        step = 1
                        error = ""
                    }.onFailure { error = it.message ?: "Не удалось сохранить параметры" }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = apiId.isNotBlank() && apiHash.isNotBlank()
            ) { Text(t("Сохранить и продолжить", "Save and continue")) }
        } else {
            Text(t("Статус: ", "Status: ") + authStatus, style = MaterialTheme.typography.bodyMedium)
            if (!authStatus.contains("подключён", true) && !authStatus.contains("connected", true)) {
                Text(t("Вход в Telegram", "Telegram sign-in"), style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = phone, onValueChange = { phone = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text(t("Номер телефона", "Phone number")) },
                    placeholder = { Text("+123456789") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true
                )
                Button(
                    onClick = { context.startServiceOrForeground(serviceIntent(context, TelegramMonitorService.ACTION_PHONE, phone)); },
                    modifier = Modifier.fillMaxWidth(), enabled = phone.trim().length >= 6
                ) { Text(t("Отправить номер", "Submit phone number")) }
                OutlinedTextField(
                    value = code, onValueChange = { code = it.filter(Char::isDigit).take(8) },
                    modifier = Modifier.fillMaxWidth(), label = { Text(t("Код из Telegram", "Telegram code")) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), singleLine = true
                )
                Button(
                    onClick = { context.startServiceOrForeground(serviceIntent(context, TelegramMonitorService.ACTION_CODE, code)) },
                    modifier = Modifier.fillMaxWidth(), enabled = code.isNotBlank()
                ) { Text(t("Проверить код", "Verify code")) }
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(), label = { Text(t("Пароль двухэтапной проверки (если запрошен)", "Two-step password (if requested)")) },
                    visualTransformation = PasswordVisualTransformation(), singleLine = true
                )
                Button(
                    onClick = { context.startServiceOrForeground(serviceIntent(context, TelegramMonitorService.ACTION_PASSWORD, password)) },
                    modifier = Modifier.fillMaxWidth(), enabled = password.isNotBlank()
                ) { Text(t("Отправить пароль", "Submit password")) }
            } else {
                Text(t("Выбери личные чаты для отслеживания:", "Choose private chats to monitor:"), style = MaterialTheme.typography.titleMedium)
                if (chats.isEmpty()) Text(t("Загружаю список чатов…", "Loading chats…"))
                chats.forEach { (id, title) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Checkbox(
                            checked = id.toString() in selectedIds,
                            onCheckedChange = { checked ->
                                selectedIds = if (checked) selectedIds + id.toString() else selectedIds - id.toString()
                                context.startServiceOrForeground(
                                    Intent(context, TelegramMonitorService::class.java).apply {
                                        action = TelegramMonitorService.ACTION_SELECT
                                        putExtra(TelegramMonitorService.EXTRA_CHAT_ID, id)
                                        putExtra(TelegramMonitorService.EXTRA_SELECTED, checked)
                                    }
                                )
                            }
                        )
                        Text(title)
                    }
                }
                Text(t("Уведомления будут приходить на входящие и исходящие новые сообщения в отмеченных чатах.", "Notifications are sent for new incoming and outgoing messages in selected chats."))
            }
        }

        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(6.dp))
        Text(t("Сессия Telegram и локальная база TDLib остаются во внутренней памяти приложения. Для фоновой работы не ограничивай NotifiX настройками энергосбережения Tecno.", "The Telegram session and TDLib database stay in app-private storage. For background operation, exempt NotifiX from Tecno battery restrictions."), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { step = 0 }) { Text(t("Настройки API", "API settings")) }
    }
}

private fun Context.startServiceOrForeground(intent: Intent) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
    else startService(intent)
}
