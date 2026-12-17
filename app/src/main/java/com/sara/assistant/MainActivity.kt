package com.sara.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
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
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var web: WebView
    private lateinit var brain: SaraBrain
    private lateinit var tts: TextToSpeech
    private var recognizer: SpeechRecognizer? = null
    private var player: MediaPlayer? = null
    private var ttsReady = false
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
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
        if (status == TextToSpeech.SUCCESS) ttsReady = true
    }

    private fun cfg(): JSONObject = JSONObject(prefs.getString("settings", "{}") ?: "{}")

    private fun js(code: String) = runOnUiThread { web.evaluateJavascript(code, null) }

    // Phone ki apni awaaz se bolna (preset ke pitch aur speed ke saath)
    private fun speakTts(text: String, preset: String) = runOnUiThread {
        if (!ttsReady) {
            js("setState('ready')")
            return@runOnUiThread
        }
        val p = VoicePresets.get(preset)
        tts.language = Locale.forLanguageTag(cfg().optString("language", "en-IN"))
        tts.setPitch(p.pitch)
        tts.setSpeechRate(p.rate)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = js("setState('speaking')")
            override fun onDone(utteranceId: String?) = js("setState('ready')")
            override fun onError(utteranceId: String?) = js("setState('ready')")
        })
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sara")
    }

    // Agar ElevenLabs key aur us voice ka ID dono hon to ElevenLabs se awaaz, warna phone ki awaaz
    private fun speak(text: String, preset: String = cfg().optString("voicePreset", "normal")) {
        val c = cfg()
        val key = c.optString("elevenKey")
        val voiceId = c.optJSONObject("elevenVoices")?.optString(preset).orEmpty()
        if (key.isNotBlank() && voiceId.isNotBlank()) {
            scope.launch {
                val file = try {
                    fetchEleven(text, key, voiceId)
                } catch (e: Exception) {
                    js("window.onVoiceError(${JSONObject.quote("ElevenLabs error: ${e.message}. Phone ki awaaz use ho rahi hai.")})")
                    null
                }
                if (file != null) playFile(file) else speakTts(text, preset)
            }
        } else {
            speakTts(text, preset)
        }
    }

    private suspend fun fetchEleven(text: String, key: String, voiceId: String): File =
        withContext(Dispatchers.IO) {
            val body = JSONObject()
                .put("text", text)
                .put("model_id", "eleven_multilingual_v2")
                .toString()
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                .header("xi-api-key", key)
                .header("Accept", "audio/mpeg")
                .post(body.toRequestBody("application/json".toMediaType()))
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw IllegalStateException("ElevenLabs error ${res.code}")
                val f = File(cacheDir, "sara_voice.mp3")
                f.outputStream().use { out -> res.body!!.byteStream().copyTo(out) }
                f
            }
        }

    private fun playFile(f: File) = runOnUiThread {
        player?.release()
        player = null
        try {
            val mp = MediaPlayer()
            player = mp
            mp.setDataSource(f.absolutePath)
            mp.setOnPreparedListener { js("setState('speaking')"); it.start() }
            mp.setOnCompletionListener { js("setState('ready')"); it.release(); player = null }
            mp.setOnErrorListener { p, _, _ -> js("setState('ready')"); p.release(); player = null; true }
            mp.prepareAsync()
        } catch (e: Exception) {
            js("setState('ready')")
        }
    }

    private fun startListening() = runOnUiThread {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, "Mic permission do", Toast.LENGTH_SHORT).show()
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return@runOnUiThread
        }
        if (tts.isSpeaking) tts.stop()
        player?.release()
        player = null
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
        player?.release()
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
            val old = cfg()
            // Khaali key ka matlab "purani key rakho"
            if (incoming.optString("apiKey").isBlank()) incoming.put("apiKey", old.optString("apiKey"))
            if (incoming.optString("elevenKey").isBlank()) incoming.put("elevenKey", old.optString("elevenKey"))
            if (incoming.optString("openRouterKey").isBlank()) incoming.put("openRouterKey", old.optString("openRouterKey"))
            prefs.edit().putString("settings", incoming.toString()).apply()
        }

        @JavascriptInterface
        fun clearKey(which: String) {
            val c = cfg()
            if (which == "eleven") c.put("elevenKey", "") else c.put("apiKey", "")
            prefs.edit().putString("settings", c.toString()).apply()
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

        @JavascriptInterface
        fun testVoice(preset: String) = runOnUiThread {
            speak("Namaste, main SARA hoon. Ye meri $preset awaaz hai.", preset)
        }
    }
}
