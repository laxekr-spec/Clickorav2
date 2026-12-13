package com.clickora.app

import android.content.Context
import io.github.tdlibandroid.ktx.TdClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.io.File

data class TelegramUiState(
    val status: String = "Не подключено",
    val needsPhone: Boolean = false,
    val needsCode: Boolean = false,
    val needsPassword: Boolean = false,
    val authorized: Boolean = false
)

/**
 * Process-wide TDLib owner. Its database lives in the app-private files directory,
 * so Telegram authorization survives Activity recreation and normal app restarts.
 */
object TelegramRuntime {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(TelegramUiState())
    val state: StateFlow<TelegramUiState> = mutableState.asStateFlow()

    @Volatile
    private var client: TdClient? = null

    @Synchronized
    fun start(context: Context) {
        if (client != null) return
        val credentials = SecureTelegramCredentials.load(context)
        if (credentials == null) {
            mutableState.value = TelegramUiState(status = "Сначала сохрани API ID и API Hash")
            return
        }
        val apiId = credentials.first.toIntOrNull()
        if (apiId == null) {
            mutableState.value = TelegramUiState(status = "Некорректный API ID")
            return
        }

        try {
            System.loadLibrary("tdjni")
            val appContext = context.applicationContext
            val td = TdClient(
                filesDir = File(appContext.filesDir, "tdlib").absolutePath,
                verbosityLevel = 1,
                apiId = apiId,
                apiHash = credentials.second
            )
            client = td
            mutableState.value = TelegramUiState(status = "Подключаемся к Telegram…")

            // Subscribe before init so the first authorization updates are not missed.
            scope.launch {
                td.updates.collect { update ->
                    if (update is TdApi.UpdateAuthorizationState) {
                        when (update.authorizationState) {
                            is TdApi.AuthorizationStateWaitPhoneNumber ->
                                mutableState.value = TelegramUiState(status = "Введите номер телефона", needsPhone = true)
                            is TdApi.AuthorizationStateWaitCode ->
                                mutableState.value = TelegramUiState(status = "Введите код из Telegram", needsCode = true)
                            is TdApi.AuthorizationStateWaitPassword ->
                                mutableState.value = TelegramUiState(status = "Введите пароль двухэтапной проверки", needsPassword = true)
                            is TdApi.AuthorizationStateReady ->
                                mutableState.value = TelegramUiState(status = "Telegram подключён", authorized = true)
                            is TdApi.AuthorizationStateLoggingOut ->
                                mutableState.value = TelegramUiState(status = "Выход из Telegram…")
                            is TdApi.AuthorizationStateClosing ->
                                mutableState.value = TelegramUiState(status = "Закрываем соединение…")
                            is TdApi.AuthorizationStateClosed ->
                                mutableState.value = TelegramUiState(status = "Соединение закрыто")
                        }
                    }
                }
            }
            scope.launch(Dispatchers.IO) {
                try {
                    td.init()
                } catch (error: Exception) {
                    mutableState.value = TelegramUiState(status = error.message ?: "Не удалось запустить TDLib")
                }
            }
        } catch (error: Throwable) {
            client = null
            mutableState.value = TelegramUiState(status = error.message ?: "Не удалось загрузить TDLib")
        }
    }

    fun submitPhone(phone: String) = send(TdApi.SetAuthenticationPhoneNumber(phone.trim(), null))
    fun submitCode(code: String) = send(TdApi.CheckAuthenticationCode(code.trim()))
    fun submitPassword(password: String) = send(TdApi.CheckAuthenticationPassword(password))

    private fun send(request: TdApi.Function<*>) {
        val td = client
        if (td == null) {
            mutableState.value = TelegramUiState(status = "Сначала подключите TDLib")
            return
        }
        scope.launch(Dispatchers.IO) {
            try {
                @Suppress("UNCHECKED_CAST")
                td.send(request as TdApi.Function<TdApi.Object>)
            } catch (error: Exception) {
                val previous = mutableState.value
                mutableState.value = previous.copy(
                    status = error.message ?: "Telegram отклонил запрос"
                )
            }
        }
    }
}
