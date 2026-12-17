package com.sara.ai.ai

/**
 * Chooses which provider answers. The preferred provider is tried first. If it fails
 * (quota exhausted, timeout, high demand, invalid key) and fallback is on, the other
 * provider is tried. Providers without a saved key are skipped.
 */
class AIRouter(
    private val gemini: AIProvider = GeminiProvider(),
    private val openRouter: AIProvider = OpenRouterProvider()
) {

    class Route(val provider: AIProvider, val config: AIConfig)

    fun routes(
        preferred: String,
        fallbackEnabled: Boolean,
        geminiKey: String,
        geminiModel: String,
        openRouterKey: String,
        openRouterModel: String,
        temperature: Float,
        maxTokens: Int,
        systemPrompt: String
    ): List<Route> {
        val geminiRoute = if (geminiKey.isNotBlank()) {
            Route(gemini, AIConfig(geminiKey, geminiModel, temperature, maxTokens, systemPrompt))
        } else null

        val openRouterRoute = if (openRouterKey.isNotBlank()) {
            Route(openRouter, AIConfig(openRouterKey, openRouterModel, temperature, maxTokens, systemPrompt))
        } else null

        val ordered = if (preferred == PROVIDER_OPENROUTER) {
            listOfNotNull(openRouterRoute, geminiRoute)
        } else {
            listOfNotNull(geminiRoute, openRouterRoute)
        }

        return if (fallbackEnabled) ordered else ordered.take(1)
    }

    suspend fun generate(history: List<ChatTurn>, routes: List<Route>): AIResult {
        if (routes.isEmpty()) {
            return AIResult.Failure(AIError.NO_KEY, "No API key set. Add a Gemini or OpenRouter key in Settings.")
        }

        val failures = mutableListOf<AIResult.Failure>()
        for (route in routes) {
            when (val result = route.provider.generate(history, route.config)) {
                is AIResult.Success -> return result
                is AIResult.Failure -> failures += result
            }
        }

        // Every route failed: report the last error code, with each provider's message.
        val last = failures.last()
        return if (failures.size == 1) last
        else AIResult.Failure(last.error, failures.joinToString(" ") { it.detail })
    }

    companion object {
        const val PROVIDER_GEMINI = "gemini"
        const val PROVIDER_OPENROUTER = "openrouter"
    }
}
