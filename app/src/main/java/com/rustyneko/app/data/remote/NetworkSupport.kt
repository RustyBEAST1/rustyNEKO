package com.rustyneko.app.data.remote

import com.rustyneko.app.core.AppError
import com.rustyneko.app.core.ProviderException
import com.rustyneko.app.domain.model.Provider
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import retrofit2.Response
import retrofit2.http.FieldMap
import retrofit2.http.FormUrlEncoded
import retrofit2.http.HeaderMap
import retrofit2.http.POST
import retrofit2.http.Url
import java.io.IOException

@OptIn(ExperimentalSerializationApi::class)
internal val NetworkJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
    coerceInputValues = true
}

internal val EmptyJsonObject: JsonObject = JsonObject(emptyMap())

internal fun JsonElement?.objOrNull(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arrOrNull(): JsonArray? = this as? JsonArray
internal fun JsonElement?.stringOrNull(): String? = (this as? JsonPrimitive)?.contentOrNull

internal fun JsonObject.obj(key: String): JsonObject? = (this[key] as? JsonObject)
internal fun JsonObject.arr(key: String): JsonArray? = (this[key] as? JsonArray)
internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
internal fun JsonObject.int(key: String): Int? = str(key)?.let { it.toIntOrNull() ?: it.toDoubleOrNull()?.toInt() }
internal fun JsonObject.long(key: String): Long? = str(key)?.let { it.toLongOrNull() ?: it.toDoubleOrNull()?.toLong() }
internal fun JsonObject.double(key: String): Double? = str(key)?.toDoubleOrNull()
internal fun JsonObject.bool(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

internal fun parseJsonObject(raw: String): JsonObject = try {
    NetworkJson.parseToJsonElement(raw) as JsonObject
} catch (t: Throwable) {
    throw ProviderException(AppError.Parse(detail = "The service returned malformed JSON."), t)
}

/** Maps a non-2xx Retrofit response to a UI-readable [AppError] without leaking response bodies to logs. */
internal fun Response<*>.providerError(provider: Provider): ProviderException {
    val raw = runCatching { errorBody()?.string() }.getOrNull().orEmpty()
    val parsed = runCatching { NetworkJson.parseToJsonElement(raw) as? JsonObject }.getOrNull()
    val detail = parsed?.arr("errors")?.firstOrNull()?.objOrNull()?.str("message")
        ?: parsed?.str("message")
        ?: parsed?.str("error_description")
        ?: parsed?.str("error")
        ?: raw.take(300).ifBlank { null }
    val error = when {
        code() == 401 -> AppError.Unauthorized(provider)
        code() == 400 && detail?.contains("Invalid token", ignoreCase = true) == true -> AppError.Unauthorized(provider)
        code() == 403 && detail?.contains("token", ignoreCase = true) == true -> AppError.Unauthorized(provider)
        code() == 404 -> AppError.NotFound(provider, detail)
        code() == 429 -> AppError.RateLimited(provider, headers()["Retry-After"]?.trim()?.toLongOrNull())
        code() == 400 && detail?.contains("not found", ignoreCase = true) == true -> AppError.NotFound(provider, detail)
        else -> AppError.Server(provider, code(), detail)
    }
    return ProviderException(error)
}

/** Runs a Retrofit call and converts transport and HTTP failures into [ProviderException]. */
internal suspend fun <T> apiCall(provider: Provider, block: suspend () -> Response<T>): T {
    val response = try {
        block()
    } catch (cancel: CancellationException) {
        throw cancel
    } catch (io: IOException) {
        throw ProviderException(AppError.Network(provider, io.message), io)
    }
    if (response.isSuccessful) {
        return response.body() ?: throw ProviderException(AppError.Parse(provider, "The response was empty."))
    }
    throw response.providerError(provider)
}

/** Form-encoded token endpoint used by MAL and Kitsu. Retrofit is reused so errors map the same way. */
internal interface OAuthTokenApi {
    @FormUrlEncoded
    @POST
    suspend fun token(
        @Url url: String,
        @FieldMap fields: Map<String, String>,
        @HeaderMap headers: Map<String, String>,
    ): Response<JsonObject>
}

internal fun formBody(fields: Map<String, String?>): Map<String, String> =
    fields.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()

internal fun String.isJsonNull(): Boolean = this == "null" || this == JsonNull.toString()