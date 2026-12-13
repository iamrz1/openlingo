package dev.openlingo.shared.ai

enum class GeminiFailure {
    MissingKey,
    InvalidKey,
    QuotaExceeded,
    ModelUnavailable,
    Offline,
    TemporaryFailure,
    MalformedResponse,
    Unknown,
}

class GeminiException(
    val reason: GeminiFailure,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** mapGeminiError turns a non-200 response into an exception with a message fit for the UI. */
fun mapGeminiError(status: Int, body: String): GeminiException {
    val reason = when {
        status == 401 || status == 403 -> GeminiFailure.InvalidKey
        status == 400 && body.contains("API key not valid", ignoreCase = true) -> GeminiFailure.InvalidKey
        status == 429 -> GeminiFailure.QuotaExceeded
        status == 404 -> GeminiFailure.ModelUnavailable
        status in 500..599 -> GeminiFailure.TemporaryFailure
        else -> GeminiFailure.Unknown
    }
    val message = when (reason) {
        GeminiFailure.InvalidKey -> "The API key was rejected. Check it and try again."
        GeminiFailure.QuotaExceeded -> "The Gemini quota is used up. Try again later."
        GeminiFailure.ModelUnavailable -> "This model is not available. Pick another one in Settings."
        GeminiFailure.TemporaryFailure -> "Gemini is having problems. Try again in a moment."
        else -> "Gemini returned an unexpected error (HTTP $status)."
    }
    return GeminiException(reason, message)
}
