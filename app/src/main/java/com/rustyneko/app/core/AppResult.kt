package com.rustyneko.app.core

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import java.io.IOException

sealed interface AppResult<out T> {
    data class Success<T>(val data: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>

    val isSuccess: Boolean get() = this is Success
    fun getOrNull(): T? = (this as? Success)?.data
    fun errorOrNull(): AppError? = (this as? Failure)?.error
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Failure -> this
}

inline fun <T, R> AppResult<T>.flatMap(transform: (T) -> AppResult<R>): AppResult<R> = when (this) {
    is AppResult.Success -> transform(data)
    is AppResult.Failure -> this
}

fun <T> AppResult<T>.getOrThrow(): T = when (this) {
    is AppResult.Success -> data
    is AppResult.Failure -> throw ProviderException(error)
}

suspend fun <T> appCall(block: suspend () -> T): AppResult<T> = try {
    AppResult.Success(block())
} catch (cancellation: CancellationException) {
    throw cancellation
} catch (provider: ProviderException) {
    AppResult.Failure(provider.error)
} catch (io: IOException) {
    AppResult.Failure(AppError.Network(detail = io.message))
} catch (serialization: SerializationException) {
    AppResult.Failure(AppError.Parse(detail = serialization.message))
} catch (illegal: IllegalArgumentException) {
    AppResult.Failure(AppError.Validation(detail = illegal.message ?: "Invalid value"))
} catch (throwable: Throwable) {
    AppResult.Failure(AppError.Unknown(throwable.message, throwable))
}