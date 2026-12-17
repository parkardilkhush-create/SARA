package com.sara.ai.ai

data class ChatTurn(val role: Role, val text: String) {
    enum class Role { USER, MODEL }
}

data class AIConfig(
    val apiKey: String,
    val model: String,
    val temperature: Float,
    val maxOutputTokens: Int,
    val systemPrompt: String
)

enum class AIError {
    NO_KEY, NO_INTERNET, INVALID_KEY, RATE_LIMIT, TIMEOUT, API_ERROR, EMPTY_RESPONSE
}

sealed class AIResult {
    data class Success(val text: String) : AIResult()
    data class Failure(val error: AIError, val detail: String) : AIResult()
}

/**
 * Abstraction over any AI brain. GeminiProvider is the primary implementation.
 * Future providers (OpenAI, Claude, local models) implement this same interface.
 */
interface AIProvider {
    val displayName: String

    suspend fun generate(history: List<ChatTurn>, config: AIConfig): AIResult

    suspend fun testConnection(config: AIConfig): AIResult =
        generate(
            listOf(ChatTurn(ChatTurn.Role.USER, "Reply with exactly one word: ready")),
            config.copy(maxOutputTokens = 16)
        )
}
