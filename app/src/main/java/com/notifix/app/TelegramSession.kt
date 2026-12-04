package com.notifix.app

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File

/**
 * Local TDLib session. The TDLib database stays inside app-private internal storage.
 * Never log authentication codes, passwords, API hashes, or session data.
 */
internal class TelegramSession(
    context: Context,
    private val onStatus: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var client: Client? = null
    @Volatile private var configured = false

    fun start(apiId: Int, apiHash: String) {
        if (client != null) return
        try {
            val database = File(appContext.filesDir, "telegram-session")
            if (!database.exists() && !database.mkdirs()) {
                publish("Не удалось создать локальную папку сессии")
                return
            }
            client = Client.create({ update ->
                if (update is TdApi.UpdateAuthorizationState) {
                    handleAuthorizationState(update.authorizationState, apiId, apiHash)
                }
            }, { error ->
                publish("Ошибка TDLib: ${error.message ?: "неизвестная ошибка"}")
            }, { error ->
                publish("Ошибка TDLib: ${error.message ?: "неизвестная ошибка"}")
            })
            publish("Подключаемся к Telegram…")
        } catch (error: Throwable) {
            publish("Не удалось запустить TDLib: ${error.message ?: error.javaClass.simpleName}")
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
                request.applicationVersion = "NotifiX 0.1.0"
                client?.send(request) { result ->
                    if (result is TdApi.Error) publish("Ошибка параметров Telegram: ${result.message}")
                }
                publish("Подготовка авторизации…")
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> publish("Ожидается номер телефона")
            is TdApi.AuthorizationStateWaitCode -> publish("Ожидается код Telegram")
            is TdApi.AuthorizationStateWaitPassword -> publish("Ожидается пароль двухэтапной проверки")
            is TdApi.AuthorizationStateReady -> publish("Аккаунт Telegram подключён")
            is TdApi.AuthorizationStateWaitEmailAddress -> publish("Telegram запросил адрес электронной почты")
            is TdApi.AuthorizationStateWaitEmailCode -> publish("Telegram отправил код на электронную почту")
            is TdApi.AuthorizationStateWaitRegistration -> publish("Для аккаунта требуется регистрация")
            is TdApi.AuthorizationStateLoggingOut -> publish("Выход из Telegram…")
            is TdApi.AuthorizationStateClosing -> publish("Закрытие сессии…")
            is TdApi.AuthorizationStateClosed -> publish("Сессия Telegram закрыта")
            else -> publish("Состояние авторизации Telegram обновлено")
        }
    }

    fun submitPhone(phone: String) {
        send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
    }

    fun submitCode(code: String) {
        send(TdApi.CheckAuthenticationCode(code.trim()))
    }

    fun submitPassword(password: String) {
        send(TdApi.CheckAuthenticationPassword(password))
    }

    private fun send(function: TdApi.Function<*>) {
        val active = client
        if (active == null) {
            publish("Сначала запусти подключение")
            return
        }
        active.send(function) { result ->
            if (result is TdApi.Error) publish("Telegram: ${result.message}")
        }
    }

    private fun publish(message: String) {
        main.post { onStatus(message) }
    }
}
