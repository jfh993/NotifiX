package com.notifix.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal data class MonitoredChat(val id: Long, val title: String)

internal class TelegramSession(
    context: Context,
    private val onStatus: (String) -> Unit,
    private val onChats: (List<MonitoredChat>) -> Unit,
    private val onMessage: (Long, String, String, Boolean) -> Unit
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var client: Client? = null
    @Volatile private var configured = false
    private val chats = ConcurrentHashMap<Long, MonitoredChat>()
    private val selected get() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getStringSet(SELECTED, emptySet()).orEmpty()

    fun start(apiId: Int, apiHash: String) {
        if (client != null) return
        try {
            val database = File(appContext.filesDir, "telegram-session")
            if (!database.exists() && !database.mkdirs()) {
                publishStatus("Не удалось создать локальную папку сессии")
                return
            }
            client = Client.create({ update ->
                when (update) {
                    is TdApi.UpdateAuthorizationState ->
                        handleAuthorizationState(update.authorizationState, apiId, apiHash)
                    is TdApi.UpdateNewChat -> acceptChat(update.chat)
                    is TdApi.UpdateNewMessage -> acceptMessage(update.message)
                }
            }, { error ->
                publishStatus("Ошибка TDLib: ${error.message ?: "неизвестная ошибка"}")
            }, { error ->
                publishStatus("Ошибка TDLib: ${error.message ?: "неизвестная ошибка"}")
            })
            publishStatus("Подключаемся к Telegram…")
        } catch (error: Throwable) {
            publishStatus("Не удалось запустить TDLib: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState, apiId: Int, apiHash: String) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                if (configured) return
                configured = true
                val request = TdApi.SetTdlibParameters()
                request.databaseDirectory = File(appContext.filesDir, "telegram-session").absolutePath
                request.useMessageDatabase = true
                request.useSecretChats = false
                request.apiId = apiId
                request.apiHash = apiHash
                request.systemLanguageCode = java.util.Locale.getDefault().language.ifBlank { "en" }
                request.deviceModel = android.os.Build.MODEL ?: "Android"
                request.applicationVersion = "NotifiX 0.2.0"
                client?.send(request) { result ->
                    if (result is TdApi.Error) publishStatus("Ошибка параметров Telegram: ${result.message}")
                }
                publishStatus("Подготовка авторизации…")
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> publishStatus("Ожидается номер телефона")
            is TdApi.AuthorizationStateWaitCode -> publishStatus("Ожидается код Telegram")
            is TdApi.AuthorizationStateWaitPassword -> publishStatus("Ожидается пароль двухэтапной проверки")
            is TdApi.AuthorizationStateReady -> {
                publishStatus("Аккаунт Telegram подключён")
                loadChats()
            }
            is TdApi.AuthorizationStateWaitEmailAddress -> publishStatus("Telegram запросил адрес электронной почты — этот способ входа пока не поддержан")
            is TdApi.AuthorizationStateWaitEmailCode -> publishStatus("Telegram отправил код на электронную почту — этот способ входа пока не поддержан")
            is TdApi.AuthorizationStateWaitRegistration -> publishStatus("Для аккаунта требуется регистрация — пока не поддерживается")
            is TdApi.AuthorizationStateLoggingOut -> publishStatus("Выход из Telegram…")
            is TdApi.AuthorizationStateClosing -> publishStatus("Закрытие сессии…")
            is TdApi.AuthorizationStateClosed -> publishStatus("Сессия Telegram закрыта")
            else -> publishStatus("Состояние авторизации Telegram обновлено")
        }
    }

    fun refreshChats() {\n        publishChats()\n        loadChats()\n    }\n\n    private fun loadChats() {
        client?.send(TdApi.GetChats(TdApi.ChatListMain(), 100)) { result ->
            if (result is TdApi.Chats) {
                result.chatIds.forEach { id ->
                    client?.send(TdApi.GetChat(id)) { chatResult ->
                        if (chatResult is TdApi.Chat) acceptChat(chatResult)
                    }
                }
            } else if (result is TdApi.Error) {
                publishStatus("Не удалось загрузить список чатов: ${result.message}")
            }
        }
    }

    private fun acceptChat(chat: TdApi.Chat) {
        if (chat.type !is TdApi.ChatTypePrivate) return
        chats[chat.id] = MonitoredChat(chat.id, chat.title)
        publishChats()
    }

    private fun publishChats() {
        val result = chats.values.sortedBy { it.title.lowercase() }
        main.post { onChats(result) }
    }

    private fun acceptMessage(message: TdApi.Message) {
        val text = when (val content = message.content) {
            is TdApi.MessageText -> content.text.text
            is TdApi.MessagePhoto -> content.caption.text.ifBlank { "Фото" }
            is TdApi.MessageVideo -> content.caption.text.ifBlank { "Видео" }
            is TdApi.MessageDocument -> content.caption.text.ifBlank { "Документ" }
            is TdApi.MessageAudio -> content.caption.text.ifBlank { "Аудио" }
            is TdApi.MessageVoiceNote -> "Голосовое сообщение"
            is TdApi.MessageVideoNote -> "Видеосообщение"
            is TdApi.MessageSticker -> "Стикер"
            is TdApi.MessageAnimation -> content.caption.text.ifBlank { "GIF" }
            is TdApi.MessageLocation -> "Геопозиция"
            is TdApi.MessageContact -> "Контакт"
            else -> "Новое сообщение"
        }
        if (message.chatId.toString() !in selected) return
        val title = chats[message.chatId]?.title ?: "Telegram"
        main.post { onMessage(message.chatId, title, text, message.isOutgoing) }
    }

    fun submitPhone(phone: String) = send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
    fun submitCode(code: String) = send(TdApi.CheckAuthenticationCode(code.trim()))
    fun submitPassword(password: String) = send(TdApi.CheckAuthenticationPassword(password))

    private fun send(function: TdApi.Function<*>) {
        val active = client
        if (active == null) {
            publishStatus("Сначала запусти подключение")
            return
        }
        active.send(function) { result ->
            if (result is TdApi.Error) publishStatus("Telegram: ${result.message}")
        }
    }

    private fun publishStatus(message: String) = main.post { onStatus(message) }

    companion object {
        const val PREFS = "notifix_monitoring"
        const val SELECTED = "selected_private_chats"
    }
}
