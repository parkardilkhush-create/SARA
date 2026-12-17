package com.sara.ai.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** OpenRouter exposes an OpenAI-compatible chat API that routes to many models, including Gemini. */
class OpenRouterProvider : AIProvider {

    override val displayName = "OpenRouter"

    override suspend fun generate(history: List<ChatTurn>, config: AIConfig): AIResult =
        withContext(Dispatchers.IO) {
            if (config.apiKey.isBlank()) {
                return@withContext AIResult.Failure(AIError.NO_KEY, "OpenRouter API key is not set.")
            }

            val body = buildBody(history, config)
            val conn = URL(ENDPOINT).openConnection() as HttpURLConnection

            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                conn.setRequestProperty("X-Title", "SARA AI")

                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code in 200..299) parseResponse(raw) else mapHttpError(code, raw)
            } catch (e: UnknownHostException) {
                AIResult.Failure(AIError.NO_INTERNET, "No internet connection.")
            } catch (e: SocketTimeoutException) {
                AIResult.Failure(AIError.TIMEOUT, "OpenRouter took too long to respond.")
            } catch (e: IOException) {
                AIResult.Failure(AIError.NO_INTERNET, e.message ?: "Network error.")
            } finally {
                conn.disconnect()
            }
        }

    private fun buildBody(history: List<ChatTurn>, config: AIConfig): JSONObject {
        val messages = JSONArray()
        messages.put(
            JSONObject()
                .put("role", "system")
                .put("content", PromptManager.buildSystemPrompt(config.systemPrompt))
        )
        history.forEach { turn ->
            messages.put(
                JSONObject()
                    .put("role", if (turn.role == ChatTurn.Role.USER) "user" else "assistant")
                    .put("content", turn.text)
            )
        }

        return JSONObject()
            .put("model", config.model)
            .put("messages", messages)
            .put("temperature", config.temperature.toDouble())
            .put("max_tokens", config.maxOutputTokens)
    }

    private fun parseResponse(raw: String): AIResult = try {
        val json = JSONObject(raw)
        val message = json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
        val text = message?.optString("content").orEmpty().trim()

        if (text.isEmpty()) {
            AIResult.Failure(AIError.EMPTY_RESPONSE, "OpenRouter returned an empty reply.")
        } else {
            AIResult.Success(text)
        }
    } catch (e: Exception) {
        AIResult.Failure(AIError.API_ERROR, "Could not read OpenRouter's response.")
    }

    private fun mapHttpError(code: Int, raw: String): AIResult {
        val apiMessage = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull().orEmpty()

        return when (code) {
            401, 403 ->
                AIResult.Failure(AIError.INVALID_KEY, "OpenRouter API key is invalid or not permitted.")
            429 ->
                AIResult.Failure(AIError.RATE_LIMIT, "OpenRouter rate limit reached. Please wait a moment.")
            else ->
                AIResult.Failure(
                    AIError.API_ERROR,
                    "OpenRouter error $code: ${apiMessage.ifBlank { "unknown error" }}"
                )
        }
    }

    private companion object {
        const val ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
    }
}
