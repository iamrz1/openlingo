package dev.openlingo.shared.ai

data class GeminiModel(val id: String, val label: String)

object GeminiModels {
    const val DEFAULT_ID = "gemini-flash-lite-latest"

    val all = listOf(
        GeminiModel("gemini-flash-lite-latest", "Flash Lite (fast, cheap)"),
        GeminiModel("gemini-flash-latest", "Flash (balanced)"),
        GeminiModel("gemini-pro-latest", "Pro (best explanations)"),
    )
}
