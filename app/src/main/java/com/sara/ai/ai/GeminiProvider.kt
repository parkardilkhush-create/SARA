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

class GeminiProvider : AIProvider {

    override val displayName = "Gemini"

    override suspend fun generate(history: List<ChatTurn>, config: AIConfig): AIResult =
        withContext(Dispatchers.IO) {
            if (config.apiKey.isBlank()) {
                return@withContext AIResult.Failure(AIError.NO_KEY, "Gemini API key is not set.")
            }

            val body = buildBody(history, config)
            val url = URL("$BASE_URL/${config.model}:generateContent")
            val conn = url.openConnection() as HttpURLConnection

            try {
                conn.requestMethod = "POST"
                conn.connectTimeout = 15_000
                conn.readTimeout = 60_000
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json")
                // Key sent in a header, not the URL, so it stays out of logs.
                conn.setRequestProperty("x-goog-api-key", config.apiKey)

                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code in 200..299) parseResponse(raw) else mapHttpError(code, raw)
            } catch (e: UnknownHostException) {
                AIResult.Failure(AIError.NO_INTERNET, "No internet connection.")
            } catch (e: SocketTimeoutException) {
                AIResult.Failure(AIError.TIMEOUT, "Gemini took too long to respond.")
            } catch (e: IOException) {
                AIResult.Failure(AIError.NO_INTERNET, e.message ?: "Network error.")
            } finally {
                conn.disconnect()
            }
        }

    private fun buildBody(history: List<ChatTurn>, config: AIConfig): JSONObject {
        val contents = JSONArray()
        history.forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", if (turn.role == ChatTurn.Role.USER) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }

        val systemText = PromptManager.buildSystemPrompt(config.systemPrompt)

        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemText)))
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", config.temperature.toDouble())
                    .put("maxOutputTokens", config.maxOutputTokens)
            )
    }

    private fun parseResponse(raw: String): AIResult {
        return try {
            val json = JSONObject(raw)

            val blockReason = json.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
            if (blockReason.isNotBlank()) {
                return AIResult.Failure(AIError.API_ERROR, "Blocked by safety filters ($blockReason).")
            }

            val parts = json.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")

            val text = buildString {
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        append(parts.optJSONObject(i)?.optString("text").orEmpty())
                    }
                }
            }.trim()

            if (text.isEmpty()) {
                AIResult.Failure(AIError.EMPTY_RESPONSE, "Gemini returned an empty reply.")
            } else {
                AIResult.Success(text)
            }
        } catch (e: Exception) {
            AIResult.Failure(AIError.API_ERROR, "Could not read Gemini's response.")
        }
    }

    private fun mapHttpError(code: Int, raw: String): AIResult {
        val apiMessage = runCatching {
            JSONObject(raw).optJSONObject("error")?.optString("message")
        }.getOrNull().orEmpty()

        return when {
            (code == 400 && apiMessage.contains("API key", ignoreCase = true)) ||
                code == 401 || code == 403 ->
                AIResult.Failure(AIError.INVALID_KEY, "Gemini API key is invalid or not permitted.")

            code == 429 ->
                AIResult.Failure(AIError.RATE_LIMIT, "Gemini rate limit reached. Please wait a moment.")

            else ->
                AIResult.Failure(
                    AIError.API_ERROR,
                    "Gemini error $code: ${apiMessage.ifBlank { "unknown error" }}"
                )
        }
    }

    private companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    }
}
