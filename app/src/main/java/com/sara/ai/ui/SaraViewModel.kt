package com.sara.ai.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sara.ai.ai.AIConfig
import com.sara.ai.ai.AIResult
import com.sara.ai.ai.AIRouter
import com.sara.ai.ai.ChatTurn
import com.sara.ai.ai.GeminiProvider
import com.sara.ai.ai.OpenRouterProvider
import com.sara.ai.data.AppSettings
import com.sara.ai.data.SettingsRepository
import com.sara.ai.data.MemoryStore
import com.sara.ai.data.MemoryMessage
import com.sara.ai.voice.SpeechRecognizerManager
import com.sara.ai.voice.TTSManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OrbState { IDLE, LISTENING, THINKING, SPEAKING, EXECUTING, ERROR }

data class ChatMessage(
    val id: Long,
    val fromSara: Boolean,
    val text: String,
    val isError: Boolean = false
)

data class SaraUiState(
    val orb: OrbState = OrbState.IDLE,
    val statusText: String = "Ready",
    val messages: List<ChatMessage> = emptyList(),
    val partialSpeech: String = "",
    val hasGeminiKey: Boolean = false,
    val hasOpenRouterKey: Boolean = false,
    val settings: AppSettings = AppSettings(),
    val testResult: String? = null
) {
    val hasApiKey: Boolean get() = hasGeminiKey || hasOpenRouterKey
}

class SaraViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = SettingsRepository(app)
    private val memory = MemoryStore(app)
    private val router = AIRouter()
    private var nextId = 1L

    private val _state = MutableStateFlow(
        SaraUiState(
            settings = repo.load(),
            hasGeminiKey = repo.hasKey(AIRouter.PROVIDER_GEMINI),
            hasOpenRouterKey = repo.hasKey(AIRouter.PROVIDER_OPENROUTER),
            messages = memory.load().map { ChatMessage(it.id, it.fromSara, it.text, it.isError) }
                .ifEmpty { listOf(ChatMessage(0L, true, welcomeText(repo.hasAnyKey()))) }
        )
    )
    val state: StateFlow<SaraUiState> = _state.asStateFlow()

    init { nextId = (_state.value.messages.maxOfOrNull { it.id } ?: 0L) + 1L }

    private val tts = TTSManager(
        context = app,
        onReady = { applyVoiceSettings() },
        onSpeakingDone = { onSpeakingFinished() }
    )

    private val stt = SpeechRecognizerManager(app, object : SpeechRecognizerManager.Listener {
        override fun onListeningStarted() = setOrb(OrbState.LISTENING, "Listening...")

        override fun onPartialText(text: String) {
            _state.update { it.copy(partialSpeech = text) }
        }

        override fun onFinalText(text: String) {
            _state.update { it.copy(partialSpeech = "") }
            sendText(text)
        }

        override fun onFailed(message: String) {
            _state.update { it.copy(partialSpeech = "") }
            append(fromSara = true, text = message, isError = true)
            setOrb(OrbState.ERROR, "Something went wrong")
        }
    })

    // ---------- Chat ----------

    fun sendText(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || _state.value.orb == OrbState.THINKING) return

        append(fromSara = false, text = text)
        _state.update { it.copy(partialSpeech = "") }
        setOrb(OrbState.THINKING, "Thinking...")

        val history = buildHistory()
        val settings = _state.value.settings
        val routes = buildRoutes(settings)

        viewModelScope.launch {
            when (val result = router.generate(history, routes)) {
                is AIResult.Success -> {
                    append(fromSara = true, text = result.text)
                    if (settings.autoSpeak && tts.isReady) {
                        setOrb(OrbState.SPEAKING, "Speaking...")
                        tts.speak(result.text)
                    } else {
                        setOrb(OrbState.IDLE, "Ready")
                    }
                }
                is AIResult.Failure -> {
                    append(fromSara = true, text = result.detail, isError = true)
                    setOrb(OrbState.ERROR, "Something went wrong")
                }
            }
        }
    }

    fun comingSoon(feature: String) {
        append(
            fromSara = true,
            text = "$feature will arrive in a later build. For now, I can chat with you here."
        )
    }

    fun clearChat() {
        _state.update {
            it.copy(messages = listOf(ChatMessage(nextIdAndIncrement(), true, welcomeText(it.hasApiKey))))
        }
        persistMemory()
    }

    // ---------- Voice ----------

    fun startVoice() {
        tts.stop()
        stt.start(_state.value.settings.languageTag)
    }

    fun stopVoice() {
        stt.stop()
        setOrb(OrbState.IDLE, "Ready")
    }

    fun reportMicDenied() {
        append(
            fromSara = true,
            text = "Microphone permission is needed for voice. You can still type to me.",
            isError = true
        )
    }

    private fun applyVoiceSettings() {
        val s = _state.value.settings
        tts.configure(s.languageTag, s.speechRate, s.pitch)
    }

    private fun onSpeakingFinished() {
        _state.update {
            if (it.orb == OrbState.SPEAKING) it.copy(orb = OrbState.IDLE, statusText = "Ready") else it
        }
    }

    // ---------- Settings ----------

    fun saveSettings(geminiDraft: String, openRouterDraft: String, settings: AppSettings) {
        if (geminiDraft.isNotBlank()) repo.saveKey(AIRouter.PROVIDER_GEMINI, geminiDraft)
        if (openRouterDraft.isNotBlank()) repo.saveKey(AIRouter.PROVIDER_OPENROUTER, openRouterDraft)
        repo.save(settings)
        _state.update {
            it.copy(
                settings = settings,
                hasGeminiKey = repo.hasKey(AIRouter.PROVIDER_GEMINI),
                hasOpenRouterKey = repo.hasKey(AIRouter.PROVIDER_OPENROUTER),
                testResult = "Settings saved."
            )
        }
        applyVoiceSettings()
    }

    /** Tests every provider that has a key (typed draft or saved). */
    fun testConnection(geminiDraft: String, openRouterDraft: String, settings: AppSettings) {
        val geminiKey = geminiDraft.trim().ifBlank { repo.getKey(AIRouter.PROVIDER_GEMINI).orEmpty() }
        val openRouterKey = openRouterDraft.trim().ifBlank { repo.getKey(AIRouter.PROVIDER_OPENROUTER).orEmpty() }

        if (geminiKey.isBlank() && openRouterKey.isBlank()) {
            _state.update { it.copy(testResult = "Add a Gemini or OpenRouter key first.") }
            return
        }
        _state.update { it.copy(testResult = "Testing connection...") }

        viewModelScope.launch {
            val lines = mutableListOf<String>()

            if (geminiKey.isNotBlank()) {
                val config = AIConfig(
                    geminiKey, settings.model, settings.temperature,
                    settings.maxOutputTokens, settings.systemPrompt
                )
                lines += describeTest("Gemini", GeminiProvider().testConnection(config))
            }
            if (openRouterKey.isNotBlank()) {
                val config = AIConfig(
                    openRouterKey, settings.openRouterModel, settings.temperature,
                    settings.maxOutputTokens, settings.systemPrompt
                )
                lines += describeTest("OpenRouter", OpenRouterProvider().testConnection(config))
            }

            _state.update { it.copy(testResult = lines.joinToString("\n")) }
        }
    }

    fun clearKey(provider: String) {
        repo.clearKey(provider)
        val label = if (provider == AIRouter.PROVIDER_OPENROUTER) "OpenRouter" else "Gemini"
        _state.update {
            it.copy(
                hasGeminiKey = repo.hasKey(AIRouter.PROVIDER_GEMINI),
                hasOpenRouterKey = repo.hasKey(AIRouter.PROVIDER_OPENROUTER),
                testResult = "$label key cleared."
            )
        }
    }

    // ---------- Helpers ----------

    private fun buildRoutes(
        s: AppSettings,
        geminiKey: String = repo.getKey(AIRouter.PROVIDER_GEMINI).orEmpty(),
        openRouterKey: String = repo.getKey(AIRouter.PROVIDER_OPENROUTER).orEmpty()
    ): List<AIRouter.Route> = router.routes(
        preferred = s.provider,
        fallbackEnabled = s.fallbackEnabled,
        geminiKey = geminiKey,
        geminiModel = s.model,
        openRouterKey = openRouterKey,
        openRouterModel = s.openRouterModel,
        temperature = s.temperature,
        maxTokens = s.maxOutputTokens,
        systemPrompt = s.systemPrompt
    )

    private fun describeTest(name: String, r: AIResult): String = when (r) {
        is AIResult.Success -> "$name connected. Replied: ${r.text.take(40)}"
        is AIResult.Failure -> "$name: ${r.detail}"
    }

    private fun nextIdAndIncrement(): Long = nextId++

    private fun append(fromSara: Boolean, text: String, isError: Boolean = false) {
        val id = nextIdAndIncrement()
        _state.update { it.copy(messages = it.messages + ChatMessage(id, fromSara, text, isError)) }
        persistMemory()
    }

    private fun persistMemory() {
        memory.save(_state.value.messages.map { MemoryMessage(it.id, it.fromSara, it.text, it.isError) })
    }

    private fun setOrb(orb: OrbState, status: String) {
        _state.update { it.copy(orb = orb, statusText = status) }
    }

    private fun buildHistory(): List<ChatTurn> = _state.value.messages
        .filter { !it.isError }
        .takeLast(MAX_HISTORY_TURNS)
        .map { ChatTurn(if (it.fromSara) ChatTurn.Role.MODEL else ChatTurn.Role.USER, it.text) }
        .dropWhile { it.role != ChatTurn.Role.USER }   // Both APIs expect the conversation to start with the user

    override fun onCleared() {
        super.onCleared()
        tts.shutdown()
        stt.stop()
    }

    private companion object {
        const val MAX_HISTORY_TURNS = 20

        fun welcomeText(hasKey: Boolean): String {
            val base = "Hi, I'm SARA, your AI assistant. I'm an AI, not a human. " +
                "Tap the mic or type a message to begin."
            return if (hasKey) base else "$base Add a Gemini or OpenRouter API key in Settings to start."
        }
    }
}
