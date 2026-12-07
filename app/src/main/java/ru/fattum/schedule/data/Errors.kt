package ru.fattum.schedule.data

import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** Понятное сообщение об ошибке сети вместо текста исключения. */
fun friendlyError(error: Throwable): String = when (error) {
    is UnknownHostException, is ConnectException -> "Нет подключения к интернету"
    is SocketTimeoutException -> "Сайт вуза не отвечает"
    is SSLException -> "Не удалось проверить сертификат сайта вуза"
    else -> error.message ?: "Не удалось обновить"
}
