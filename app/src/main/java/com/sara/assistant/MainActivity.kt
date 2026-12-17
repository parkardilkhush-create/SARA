package com.sara.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var web: WebView
    private lateinit var brain: SaraBrain
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private var ttsReady = false
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val prefs by lazy { getSharedPreferences("sara_prefs", MODE_PRIVATE) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        brain = SaraBrain(this)
        tts = TextToSpeech(this, this)

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            setBackgroundColor(0xFF050810.toInt())
            webChromeClient = WebChromeClient()
            addJavascriptInterface(Bridge(), "Android")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(web)

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE), 1)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            ttsReady = true
            applyVoice()
        }
    }

    private fun cfg(): JSONObject = JSONObject(prefs.getString("settings", "{}") ?: "{}")

    private fun applyVoice() {
        val c = cfg()
        tts.language = Locale.forLanguageTag(c.optString("language", "en-IN"))
        tts.setSpeechRate(c.optDouble("speed", 1.0).toFloat())
        tts.setPitch(c.optDouble("pitch", 1.0).toFloat())
    }

    private fun js(code: String) = runOnUiThread { web.evaluateJavascript(code, null) }

    private fun speak(text: String) {
        if (!ttsReady) {
            js("setState('ready')")
            return
        }
        applyVoice()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = js("setState('speaking')")
            override fun onDone(utteranceId: String?) = js("setState('ready')")
            override fun onError(utteranceId: String?) = js("setState('ready')")
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sara")
    }

    private fun startListening() = runOnUiThread {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Mic permission do", Toast.LENGTH_SHORT).show()
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return@runOnUiThread
        }
        if (tts.isSpeaking) tts.stop()
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onError(error: Int) = js("setState('ready')")
                override fun onResults(results: Bundle?) {
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (text.isNullOrBlank()) js("setState('ready')") else handleUserText(text)
                }
            })
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, cfg().optString("language", "en-IN"))
        }
        js("setState('listening')")
        recognizer?.startListening(intent)
    }

    private fun handleUserText(text: String) {
        js("window.onHeard(${JSONObject.quote(text)})")
        scope.launch {
            js("setState('thinking')")
            val reply = try {
                brain.ask(text, cfg())
            } catch (e: Exception) {
                "Error: ${e.message}"
            }
            js("window.onReply(${JSONObject.quote(reply)})")
            if (cfg().optBoolean("autoSpeak", true)) speak(reply) else js("setState('ready')")
        }
    }

    override fun onDestroy() {
        scope.cancel()
        recognizer?.destroy()
        tts.shutdown()
        super.onDestroy()
    }

    // JavaScript (index.html) se ye functions call hote hain: window.Android.xxx()
    inner class Bridge {
        @JavascriptInterface
        fun startListening() = this@MainActivity.startListening()

        @JavascriptInterface
        fun ask(text: String) = runOnUiThread { handleUserText(text) }

        @JavascriptInterface
        fun loadSettings(): String = prefs.getString("settings", "{}") ?: "{}"

        @JavascriptInterface
        fun saveSettings(json: String) {
            val incoming = JSONObject(json)
            // Khaali key ka matlab "purani key rakho"
            if (incoming.optString("apiKey").isBlank()) {
                incoming.put("apiKey", cfg().optString("apiKey"))
            }
            prefs.edit().putString("settings", incoming.toString()).apply()
            runOnUiThread { applyVoice() }
        }

        @JavascriptInterface
        fun clearKey() {
            prefs.edit().putString("settings", cfg().put("apiKey", "").toString()).apply()
        }

        @JavascriptInterface
        fun clearChat() {
            brain.clearHistory()
        }

        @JavascriptInterface
        fun testConnection() {
            scope.launch {
                val result = try {
                    brain.testKey(cfg())
                } catch (e: Exception) {
                    "Error: ${e.message}"
                }
                js("window.onTest(${JSONObject.quote(result)})")
            }
        }
    }
}
