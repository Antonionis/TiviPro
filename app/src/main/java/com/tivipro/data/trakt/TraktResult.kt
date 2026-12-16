package com.tivipro.data.trakt

import retrofit2.Response

/**
 * Wrapper sellado para controlar las respuestas y excepciones de Trakt.tv API v2
 */
sealed class TraktResult<out T> {
    data class Success<out T>(val data: T) : TraktResult<T>()
    data class Error(val code: Int? = null, val message: String) : TraktResult<Nothing>()
    object SessionExpired : TraktResult<Nothing>()
    data class LimitExceeded(val message: String = "Límite de la cuenta gratuita alcanzado (listas o elementos máximos).") : TraktResult<Nothing>()
    data class VipRequired(val message: String = "Esta función requiere una suscripción Trakt VIP activa.") : TraktResult<Nothing>()
    data class RateLimitExceeded(val retryAfterSeconds: Int) : TraktResult<Nothing>()
}

/**
 * Función utilitaria para ejecutar llamadas API de Retrofit y retornar `TraktResult` manejando los códigos HTTP.
 */
suspend fun <T> safeTraktCall(apiCall: suspend () -> Response<T>): TraktResult<T> {
    return try {
        val response = apiCall()
        val code = response.code()

        when {
            response.isSuccessful -> {
                val body = response.body()
                if (body != null) {
                    TraktResult.Success(body)
                } else {
                    @Suppress("UNCHECKED_CAST")
                    TraktResult.Success(Unit as T)
                }
            }
            code == 401 -> TraktResult.SessionExpired
            code == 420 -> TraktResult.LimitExceeded()
            code == 426 -> TraktResult.VipRequired()
            code == 429 -> {
                val retryAfter = response.headers()["Retry-After"]?.toIntOrNull() ?: 1
                TraktResult.RateLimitExceeded(retryAfterSeconds = retryAfter)
            }
            else -> {
                val errorBody = response.errorBody()?.string()?.ifBlank { null }
                TraktResult.Error(code = code, message = errorBody ?: "Error HTTP $code devuelto por Trakt.tv")
            }
        }
    } catch (e: Exception) {
        TraktResult.Error(message = e.localizedMessage ?: "Error de conexión con Trakt.tv: ${e.message}")
    }
}
