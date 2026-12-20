package com.rustyneko.app.core

import com.rustyneko.app.domain.model.Provider

/** Errors that UI and ViewModels can render without knowing about HTTP or GraphQL details. */
sealed class AppError(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    data class Network(val provider: Provider? = null, val detail: String? = null) :
        AppError(detail ?: "Network unavailable. Check your connection and try again.")

    data class Unauthorized(val provider: Provider? = null) :
        AppError("Your session has expired. Reconnect the account.")

    data class RateLimited(val provider: Provider? = null, val retryAfterSeconds: Long? = null) :
        AppError(if (retryAfterSeconds != null) "Rate limited. Try again in $retryAfterSeconds seconds." else "Rate limited. Try again shortly.")

    data class NotFound(val provider: Provider? = null, val detail: String? = null) :
        AppError(detail ?: "That anime could not be found.")

    data class Server(val provider: Provider? = null, val httpCode: Int? = null, val detail: String? = null) :
        AppError(detail ?: "The service returned an error${if (httpCode != null) " ($httpCode)" else ""}.")

    data class Parse(val provider: Provider? = null, val detail: String? = null) :
        AppError(detail ?: "The service returned data rustyNEKO could not read.")

    data class Configuration(val provider: Provider? = null, val detail: String? = null) :
        AppError(detail ?: "This provider is not configured yet.")

    data class Validation(val field: String? = null, val detail: String) : AppError(detail)

    data class Conflict(val provider: Provider? = null, val detail: String) : AppError(detail)

    data class Unknown(val detail: String? = null, override val cause: Throwable? = null) :
        AppError(detail ?: "Something went wrong. Please try again.", cause)
}

class ProviderException(
    val error: AppError,
    cause: Throwable? = null,
    message: String = error.message ?: "Provider request failed",
) : Exception(message, cause)

fun AppError.userMessage(): String = message ?: "Something went wrong. Please try again."