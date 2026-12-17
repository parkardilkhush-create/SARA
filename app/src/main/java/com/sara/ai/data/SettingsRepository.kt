package com.sara.ai.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sara.ai.ai.AIRouter
import com.sara.ai.ai.PromptManager

data class AppSettings(
    val provider: String = AIRouter.PROVIDER_GEMINI,
    val fallbackEnabled: Boolean = true,
    val model: String = "gemini-2.5-flash",
    val openRouterModel: String = "google/gemini-2.5-flash",
    val temperature: Float = 0.7f,
    val maxOutputTokens: Int = 1024,
    val systemPrompt: String = PromptManager.DEFAULT_SYSTEM_PROMPT,
    val languageTag: String = "en-IN",
    val speechRate: Float = 1.0f,
    val pitch: Float = 1.15f,
    val autoSpeak: Boolean = true
)

class SettingsRepository(context: Context) {

    private val defaults = AppSettings()

    // API keys live in encrypted storage (AES256 master key in Android Keystore).
    private val securePrefs = EncryptedSharedPreferences.create(
        context,
        "sara_secure_prefs",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val prefs = context.getSharedPreferences("sara_prefs", Context.MODE_PRIVATE)

    // Keys are stored per provider. The Gemini key name is unchanged so existing keys still work.
    fun getKey(provider: String): String? = securePrefs.getString(keyName(provider), null)

    fun hasKey(provider: String): Boolean = !getKey(provider).isNullOrBlank()

    fun hasAnyKey(): Boolean =
        hasKey(AIRouter.PROVIDER_GEMINI) || hasKey(AIRouter.PROVIDER_OPENROUTER)

    fun saveKey(provider: String, key: String) {
        securePrefs.edit().putString(keyName(provider), key.trim()).apply()
    }

    fun clearKey(provider: String) {
        securePrefs.edit().remove(keyName(provider)).apply()
    }

    fun load(): AppSettings = AppSettings(
        provider = prefs.getString(K_PROVIDER, defaults.provider) ?: defaults.provider,
        fallbackEnabled = prefs.getBoolean(K_FALLBACK, defaults.fallbackEnabled),
        model = prefs.getString(K_MODEL, defaults.model) ?: defaults.model,
        openRouterModel = prefs.getString(K_OR_MODEL, defaults.openRouterModel) ?: defaults.openRouterModel,
        temperature = prefs.getFloat(K_TEMP, defaults.temperature),
        maxOutputTokens = prefs.getInt(K_MAX_TOKENS, defaults.maxOutputTokens),
        systemPrompt = prefs.getString(K_PROMPT, defaults.systemPrompt) ?: defaults.systemPrompt,
        languageTag = prefs.getString(K_LANG, defaults.languageTag) ?: defaults.languageTag,
        speechRate = prefs.getFloat(K_RATE, defaults.speechRate),
        pitch = prefs.getFloat(K_PITCH, defaults.pitch),
        autoSpeak = prefs.getBoolean(K_AUTO_SPEAK, defaults.autoSpeak)
    )

    fun save(settings: AppSettings) {
        prefs.edit()
            .putString(K_PROVIDER, settings.provider)
            .putBoolean(K_FALLBACK, settings.fallbackEnabled)
            .putString(K_MODEL, settings.model)
            .putString(K_OR_MODEL, settings.openRouterModel)
            .putFloat(K_TEMP, settings.temperature)
            .putInt(K_MAX_TOKENS, settings.maxOutputTokens)
            .putString(K_PROMPT, settings.systemPrompt)
            .putString(K_LANG, settings.languageTag)
            .putFloat(K_RATE, settings.speechRate)
            .putFloat(K_PITCH, settings.pitch)
            .putBoolean(K_AUTO_SPEAK, settings.autoSpeak)
            .apply()
    }

    private fun keyName(provider: String): String =
        if (provider == AIRouter.PROVIDER_OPENROUTER) K_OPENROUTER_KEY else K_GEMINI_KEY

    private companion object {
        const val K_GEMINI_KEY = "gemini_api_key"
        const val K_OPENROUTER_KEY = "openrouter_api_key"
        const val K_PROVIDER = "provider"
        const val K_FALLBACK = "fallback_enabled"
        const val K_MODEL = "model"
        const val K_OR_MODEL = "openrouter_model"
        const val K_TEMP = "temperature"
        const val K_MAX_TOKENS = "max_tokens"
        const val K_PROMPT = "system_prompt"
        const val K_LANG = "language_tag"
        const val K_RATE = "speech_rate"
        const val K_PITCH = "pitch"
        const val K_AUTO_SPEAK = "auto_speak"
    }
}
