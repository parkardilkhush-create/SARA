package com.sara.ai.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Local conversation memory. Keeps the newest messages within a 30 MiB file budget. */
class MemoryStore(context: Context) {
    private val file = File(context.filesDir, "sara_memory.json")
    private val maxBytes = 30L * 1024L * 1024L

    @Synchronized fun load(): List<MemoryMessage> {
        return try {
            if (!file.exists()) emptyList() else {
                val arr = JSONArray(file.readText())
                (0 until arr.length()).mapNotNull { i ->
                    val o = arr.optJSONObject(i) ?: return@mapNotNull null
                    MemoryMessage(o.optLong("id"), o.optBoolean("fromSara"), o.optString("text"), o.optBoolean("isError"))
                }
            }
        } catch (_: Exception) { emptyList() }
    }

    @Synchronized fun save(messages: List<MemoryMessage>) {
        try {
            val kept = messages.toMutableList()
            fun encode(): String {
                val arr = JSONArray()
                kept.forEach { m -> arr.put(JSONObject().put("id", m.id).put("fromSara", m.fromSara).put("text", m.text).put("isError", m.isError)) }
                return arr.toString()
            }
            var json = encode()
            while (json.toByteArray(Charsets.UTF_8).size > maxBytes && kept.size > 1) { kept.removeAt(0); json = encode() }
            file.writeText(json)
        } catch (_: Exception) { /* Chat remains usable if storage is unavailable. */ }
    }
}

data class MemoryMessage(val id: Long, val fromSara: Boolean, val text: String, val isError: Boolean)
