package com.sara.assistant

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class SaraBrain(private val ctx: Context) {

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private val history = mutableListOf<JSONObject>()

    private val rules = """
        Tum SARA ho, ek female AI personal assistant. Tum phone control kar sakti ho.
        Rules:
        1. WhatsApp message ya call se pehle user se confirm karo, jaise "Ye message bhejun?". User haan bole tab hi whatsapp_send ya call_number call karo.
        2. User jo bole wahi karo. Tool fail ho to seedha batao.
        3. Jawab chhota, friendly aur Hinglish mein do, kyunki ye voice mein sunaya jayega.
        4. Phone numbers country code ke saath lo (India ke liye 91 se shuru).
    """.trimIndent()

    fun clearHistory() = history.clear()

    suspend fun ask(userText: String, cfg: JSONObject): String = withContext(Dispatchers.IO) {
        history.add(textContent("user", userText))
        repeat(6) {
            val content = callWithFallback(cfg, JSONArray(history))
            history.add(content)
            val parts = content.getJSONArray("parts")
            val calls = (0 until parts.length())
                .map { parts.getJSONObject(it) }
                .filter { it.has("functionCall") }

            if (calls.isEmpty()) {
                return@withContext (0 until parts.length())
                    .mapNotNull { parts.getJSONObject(it).optString("text").takeIf { t -> t.isNotEmpty() } }
                    .joinToString(" ")
                    .ifBlank { "Samajh nahi aaya, dobara bolo." }
            }

            val responses = JSONArray()
            for (c in calls) {
                val fc = c.getJSONObject("functionCall")
                val name = fc.getString("name")
                val result = SaraTools.execute(ctx, name, fc.optJSONObject("args") ?: JSONObject())
                responses.put(JSONObject().put("functionResponse", JSONObject()
                    .put("name", name)
                    .put("response", JSONObject().put("result", result))))
            }
            history.add(JSONObject().put("role", "user").put("parts", responses))
        }
        "Kaam poora nahi ho paya."
    }

    suspend fun testKey(cfg: JSONObject): String = withContext(Dispatchers.IO) {
        val saved = history.toList()
        try {
            history.clear()
            "Connection theek hai. Jawab: " + ask("Sirf ek shabd mein OK likho.", cfg)
        } catch (e: Exception) {
            "Error: ${e.message}"
        } finally {
            history.clear()
            history.addAll(saved)
        }
    }

    private fun textContent(role: String, text: String) = JSONObject()
        .put("role", role)
        .put("parts", JSONArray().put(JSONObject().put("text", text)))

    private fun callGemini(cfg: JSONObject): JSONObject {
        val key = cfg.optString("apiKey")
        require(key.isNotBlank()) { "Gemini API key nahi hai. Settings mein daalo." }
        val model = cfg.optString("model", "gemini-2.0-flash")

        val system = cfg.optString("systemPrompt") + "\n\n" + rules
        val body = JSONObject()
            .put("systemInstruction", JSONObject()
                .put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray(history))
            .put("tools", JSONArray().put(JSONObject()
                .put("functionDeclarations", SaraTools.declarations())))
            .put("generationConfig", JSONObject()
                .put("temperature", cfg.optDouble("temperature", 0.7))
                .put("maxOutputTokens", cfg.optInt("maxTokens", 1024)))

        val req = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
            .header("x-goog-api-key", key)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        http.newCall(req).execute().use { res ->
            val json = JSONObject(res.body!!.string())
            if (json.has("error")) {
                throw IllegalStateException(json.getJSONObject("error").optString("message"))
            }
            return json.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
        }
    }
    // Gemini fail par OpenRouter chalega.
    private fun callWithFallback(cfg: JSONObject, history: JSONArray): JSONObject {
        return try {
            callGemini(cfg)
        } catch (e: Exception) {
            if (cfg.optString("openRouterKey").isBlank()) throw e
            val text = OpenRouterBrain.call(cfg, history)
            JSONObject().put("role", "model").put("parts", JSONArray().put(JSONObject().put("text", text)))
        }
    }

}
