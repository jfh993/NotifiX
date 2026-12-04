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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    NotifiXHome()
                }
            }
        }
    }
}

@Composable
private fun NotifiXHome() {
    var russian by rememberSaveable { mutableStateOf(true) }
    val subtitle = if (russian) "Уведомления о новых сообщениях" else "New message notifications"
    val language = if (russian) "Русский" else "English"
    val status = if (russian) "Подключение Telegram пока не добавлено" else "Telegram connection is not implemented yet"
    val details = if (russian) {
        "Это тестовая сборка интерфейса. В следующих версиях появятся вход по номеру и коду, выбор чатов и уведомления о входящих и исходящих сообщениях."
    } else {
        "This is a test build of the app interface. Later versions will add phone-and-code sign-in, chat selection, and notifications for incoming and outgoing messages."
    }
    val switchLabel = if (russian) "Switch to English" else "Переключить на русский"

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("NotifiX", style = MaterialTheme.typography.headlineLarge)
            OutlinedButton(onClick = { russian = !russian }) { Text(language) }
        }
        Text(subtitle, style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(status, style = MaterialTheme.typography.titleMedium)
                Text(details, style = MaterialTheme.typography.bodyMedium)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Button(onClick = { russian = !russian }, modifier = Modifier.fillMaxWidth()) {
            Text(switchLabel)
        }
        Text(
            if (russian) "Важно: эта версия ещё не подключается к Telegram и не показывает реальные сообщения."
            else "Important: this version does not connect to Telegram or display real messages yet.",
            style = MaterialTheme.typography.bodySmall
        )
    }
}
