package com.sara.assistant

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object OpenRouterBrain {

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    // geminiHistory: Gemini format [{role: "user"|"model", parts: [{text}]}]
    fun call(cfg: JSONObject, geminiHistory: JSONArray): String {
        val key = cfg.optString("openRouterKey")
        require(key.isNotBlank()) { "OpenRouter key nahi hai. Settings mein daalo." }
        val model = cfg.optString("openRouterModel").ifBlank { "meta-llama/llama-3.3-70b-instruct" }

        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system").put("content", cfg.optString("systemPrompt")))
        for (i in 0 until geminiHistory.length()) {
            val turn = geminiHistory.getJSONObject(i)
            val text = turn.optJSONArray("parts")?.optJSONObject(0)?.optString("text").orEmpty()
            if (text.isBlank()) continue
            val role = if (turn.optString("role") == "model") "assistant" else "user"
            messages.put(JSONObject().put("role", role).put("content", text))
        }

        val body = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("temperature", cfg.optDouble("temperature", 0.7))
            .put("max_tokens", cfg.optInt("maxTokens", 1024))

        val req = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer $key")
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(req).execute().use { res ->
            val json = JSONObject(res.body!!.string())
            if (json.has("error")) {
                throw IllegalStateException("OpenRouter: " + json.getJSONObject("error").optString("message"))
            }
            return json.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content")
        }
    }
}
