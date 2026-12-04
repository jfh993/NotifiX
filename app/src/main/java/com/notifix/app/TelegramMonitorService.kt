package com.notifix.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

class TelegramMonitorService : Service() {
    private var session: TelegramSession? = null
    private val notificationManager by lazy { getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager }

    override fun onCreate() {
        super.onCreate()
        createChannels()
        startForeground(FOREGROUND_ID, buildServiceNotification("Подключаемся к Telegram…"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                if (session == null) startSession() else {
                    val saved = getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_STATUS, "Подключаемся к Telegram…") ?: "Подключаемся к Telegram…"
                    broadcastStatus(saved)
                    session?.refreshChats()
                }
            }
            ACTION_PHONE -> session?.submitPhone(intent.getStringExtra(EXTRA_VALUE).orEmpty())
            ACTION_CODE -> session?.submitCode(intent.getStringExtra(EXTRA_VALUE).orEmpty())
            ACTION_PASSWORD -> session?.submitPassword(intent.getStringExtra(EXTRA_VALUE).orEmpty())
            ACTION_SELECT -> updateSelection(intent.getLongExtra(EXTRA_CHAT_ID, 0L), intent.getBooleanExtra(EXTRA_SELECTED, false))
        }
        return START_STICKY
    }

    private fun startSession() {
        if (session != null) return
        val (id, hash) = ApiCredentialsStore.load(this)
        val apiId = id.toIntOrNull()
        if (apiId == null || hash.isBlank()) {
            broadcastStatus("Сначала укажи API ID и API Hash")
            stopSelf()
            return
        }
        session = TelegramSession(
            this,
            onStatus = { status ->
                broadcastStatus(status)
                notificationManager.notify(FOREGROUND_ID, buildServiceNotification(status))
            },
            onChats = { chats ->
                val intent = Intent(ACTION_CHATS).setPackage(packageName)
                intent.putExtra(EXTRA_CHAT_IDS, chats.map { it.id }.toLongArray())
                intent.putStringArrayListExtra(EXTRA_CHAT_TITLES, ArrayList(chats.map { it.title }))
                sendBroadcast(intent)
            },
            onMessage = { chatId, title, text, outgoing ->
                val body = if (text.isBlank()) "Новое сообщение" else text
                val prefix = if (outgoing) "Вы: " else ""
                val notification = Notification.Builder(this, MESSAGE_CHANNEL)
                    .setSmallIcon(android.R.drawable.sym_action_chat)
                    .setContentTitle(title)
                    .setContentText(prefix + body)
                    .setStyle(Notification.BigTextStyle().bigText(prefix + body))
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .build()
                notificationManager.notify((chatId xor System.nanoTime()).toInt(), notification)
            }
        )
        session?.start(apiId, hash)
    }

    private fun updateSelection(chatId: Long, selected: Boolean) {
        if (chatId == 0L) return
        val prefs = getSharedPreferences(TelegramSession.PREFS, MODE_PRIVATE)
        val values = prefs.getStringSet(TelegramSession.SELECTED, emptySet()).orEmpty().toMutableSet()
        if (selected) values.add(chatId.toString()) else values.remove(chatId.toString())
        prefs.edit().putStringSet(TelegramSession.SELECTED, values).apply()
    }

    private fun broadcastStatus(status: String) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_STATUS, status).apply()
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_VALUE, status))
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(SERVICE_CHANNEL, "Работа NotifiX", NotificationManager.IMPORTANCE_LOW)
            )
            notificationManager.createNotificationChannel(
                NotificationChannel(MESSAGE_CHANNEL, "Сообщения Telegram", NotificationManager.IMPORTANCE_HIGH)
            )
        }
    }

    private fun buildServiceNotification(status: String): Notification {
        val launch = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(this, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, SERVICE_CHANNEL)
            .setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("NotifiX")
            .setContentText(status)
            .setContentIntent(pending)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.notifix.app.START"
        const val ACTION_PHONE = "com.notifix.app.PHONE"
        const val ACTION_CODE = "com.notifix.app.CODE"
        const val ACTION_PASSWORD = "com.notifix.app.PASSWORD"
        const val ACTION_SELECT = "com.notifix.app.SELECT"
        const val ACTION_STATUS = "com.notifix.app.STATUS"
        const val ACTION_CHATS = "com.notifix.app.CHATS"
        const val EXTRA_VALUE = "value"
        const val EXTRA_CHAT_ID = "chat_id"
        const val EXTRA_SELECTED = "selected"
        const val EXTRA_CHAT_IDS = "chat_ids"
        const val EXTRA_CHAT_TITLES = "chat_titles"
        private const val SERVICE_CHANNEL = "notifix_service"
        private const val MESSAGE_CHANNEL = "notifix_messages"
        private const val FOREGROUND_ID = 7001
        private const val PREFS = "notifix_monitoring"
        private const val KEY_STATUS = "last_status"
    }
}
