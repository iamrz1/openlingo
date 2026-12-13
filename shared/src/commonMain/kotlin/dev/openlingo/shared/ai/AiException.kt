package dev.openlingo.shared.ai

enum class AiFailure {
    MissingKey,
    InvalidKey,
    QuotaExceeded,
    ModelUnavailable,
    Offline,
    TemporaryFailure,
    MalformedResponse,
    Unknown,
}

/** AiException is what every [AiProvider] throws, with a message that is fit to show to the user. */
class AiException(
    val reason: AiFailure,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
