package com.sara.ai.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

class TTSManager(
    context: Context,
    private val onReady: () -> Unit,
    private val onSpeakingDone: () -> Unit
) {
    @Volatile
    var isReady: Boolean = false
        private set

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        isReady = status == TextToSpeech.SUCCESS
        if (isReady) onReady()
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = onSpeakingDone()
            override fun onError(utteranceId: String?) = onSpeakingDone()
        })
    }

    /** Applies language, speed, pitch and (if the device has one) a female voice. */
    fun configure(languageTag: String, rate: Float, pitch: Float) {
        if (!isReady) return
        val locale = Locale.forLanguageTag(languageTag)
        val result = tts.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US)
        }
        tts.setSpeechRate(rate)
        tts.setPitch(pitch)
        pickFemaleVoice(locale)
    }

    private fun pickFemaleVoice(locale: Locale) {
        val voices = tts.voices ?: return
        val candidates = voices.filter {
            !it.isNetworkConnectionRequired && it.locale.language == locale.language
        }
        // Voice names differ by TTS engine. These heuristics pick a female-tagged
        // voice when the engine exposes one, and fall back to the first match.
        val female = candidates.firstOrNull {
            it.name.contains("female", ignoreCase = true) ||
                it.name.contains("tpf", ignoreCase = true) ||
                it.name.contains("sfg", ignoreCase = true)
        }
        val chosen = female ?: candidates.firstOrNull() ?: return
        tts.voice = chosen
    }

    fun speak(text: String) {
        if (!isReady) {
            onSpeakingDone()
            return
        }
        tts.speak(cleanForSpeech(text), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stop() {
        tts.stop()
    }

    fun shutdown() {
        tts.stop()
        tts.shutdown()
    }

    /** Removes markdown symbols so SARA does not read them aloud. */
    private fun cleanForSpeech(text: String): String =
        text.replace(Regex("[*_#`>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
}
