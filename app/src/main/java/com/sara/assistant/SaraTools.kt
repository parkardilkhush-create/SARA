package com.sara.assistant

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

object SaraTools {

    private val packages = mapOf(
        "whatsapp" to "com.whatsapp",
        "youtube" to "com.google.android.youtube",
        "chrome" to "com.android.chrome",
        "instagram" to "com.instagram.android",
        "maps" to "com.google.android.apps.maps",
        "gmail" to "com.google.android.gm",
        "spotify" to "com.spotify.music",
        "settings" to "com.android.settings"
    )

    private val settingsPages = mapOf(
        "wifi" to Settings.ACTION_WIFI_SETTINGS,
        "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
        "display" to Settings.ACTION_DISPLAY_SETTINGS,
        "sound" to Settings.ACTION_SOUND_SETTINGS,
        "battery" to Settings.ACTION_BATTERY_SAVER_SETTINGS,
        "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
        "apps" to Settings.ACTION_APPLICATION_SETTINGS,
        "accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS
    )

    // Gemini ko batate hain ki SARA kya kya kar sakti hai
    fun declarations(): JSONArray = JSONArray("""
    [
      {"name":"open_app","description":"Phone par koi app kholo",
       "parameters":{"type":"OBJECT","properties":{
         "app_name":{"type":"STRING","description":"whatsapp, youtube, chrome, instagram, maps, gmail, spotify, settings"}},
       "required":["app_name"]}},
      {"name":"youtube_search","description":"YouTube par search karke results kholo",
       "parameters":{"type":"OBJECT","properties":{
         "query":{"type":"STRING"}},"required":["query"]}},
      {"name":"whatsapp_send","description":"WhatsApp par message bhejo. Sirf user ki confirmation ke baad call karo.",
       "parameters":{"type":"OBJECT","properties":{
         "phone":{"type":"STRING","description":"Country code ke saath number, jaise 919876543210"},
         "message":{"type":"STRING"}},"required":["phone","message"]}},
      {"name":"call_number","description":"Phone number par call lagao. Sirf user ki confirmation ke baad.",
       "parameters":{"type":"OBJECT","properties":{
         "phone":{"type":"STRING"}},"required":["phone"]}},
      {"name":"set_volume","description":"Media volume set karo",
       "parameters":{"type":"OBJECT","properties":{
         "percent":{"type":"INTEGER","description":"0 se 100"}},"required":["percent"]}},
      {"name":"open_settings","description":"Phone settings ka koi page kholo",
       "parameters":{"type":"OBJECT","properties":{
         "page":{"type":"STRING","description":"wifi, bluetooth, display, sound, battery, location, apps, accessibility"}},
       "required":["page"]}},
      {"name":"system_action","description":"Phone ka navigation action",
       "parameters":{"type":"OBJECT","properties":{
         "action":{"type":"STRING","description":"home, back, recents, notifications, quick_settings"}},
       "required":["action"]}},
      {"name":"set_alarm","description":"Alarm set karne ka screen kholo",
       "parameters":{"type":"OBJECT","properties":{
         "hour":{"type":"INTEGER"},"minute":{"type":"INTEGER"},"label":{"type":"STRING"}},
       "required":["hour","minute"]}},
      {"name":"flashlight","description":"Torch on ya off karo",
       "parameters":{"type":"OBJECT","properties":{
         "on":{"type":"BOOLEAN"}},"required":["on"]}},
      {"name":"tap_text","description":"Screen par wo text wala button dabao (jaise Send, Play, Subscribe)",
       "parameters":{"type":"OBJECT","properties":{
         "text":{"type":"STRING"}},"required":["text"]}},
      {"name":"type_text","description":"Abhi focus mein jo input field hai usme text likho",
       "parameters":{"type":"OBJECT","properties":{
         "text":{"type":"STRING"}},"required":["text"]}},
      {"name":"scroll","description":"Screen scroll karo",
       "parameters":{"type":"OBJECT","properties":{
         "direction":{"type":"STRING","description":"up ya down"}},"required":["direction"]}}
    ]
    """.trimIndent())

    // Gemini ka function call asli kaam mein badalna
    suspend fun execute(ctx: Context, name: String, a: JSONObject): String {
        val a11y = SaraAccessibilityService.instance
        return try {
            when (name) {
                "open_app" -> {
                    val pkg = packages[a.getString("app_name").lowercase()]
                        ?: return "Ye app pehchani nahi"
                    val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
                        ?: return "Ye app phone par install nahi hai"
                    ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "App khul gayi"
                }

                "youtube_search" -> {
                    val q = URLEncoder.encode(a.getString("query"), "UTF-8")
                    val intent = Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=$q"))
                        .setPackage("com.google.android.youtube")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    "YouTube par search khul gaya"
                }

                "whatsapp_send" -> {
                    val phone = a.getString("phone").filter { it.isDigit() }
                    val msg = URLEncoder.encode(a.getString("message"), "UTF-8")
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$phone?text=$msg"))
                        .setPackage("com.whatsapp")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    delay(2500)
                    if (a11y?.clickByText("Send") == true) "Message bhej diya"
                    else "Chat khul gayi, par Send button auto-tap nahi ho paya. Ek baar khud Send dabayein."
                }

                "call_number" -> {
                    val intent = Intent(Intent.ACTION_CALL, Uri.parse("tel:${a.getString("phone")}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    "Call laga di"
                }

                "set_volume" -> {
                    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val p = a.getInt("percent").coerceIn(0, 100)
                    am.setStreamVolume(AudioManager.STREAM_MUSIC, max * p / 100, AudioManager.FLAG_SHOW_UI)
                    "Volume $p% kar diya"
                }

                "open_settings" -> {
                    val action = settingsPages[a.getString("page").lowercase()]
                        ?: return "Ye settings page nahi mila"
                    ctx.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    "Settings khol di"
                }

                "system_action" -> {
                    val code = when (a.getString("action")) {
                        "home" -> AccessibilityService.GLOBAL_ACTION_HOME
                        "back" -> AccessibilityService.GLOBAL_ACTION_BACK
                        "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
                        "notifications" -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
                        "quick_settings" -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                        else -> return "Ye action supported nahi hai"
                    }
                    if (a11y?.performGlobalAction(code) == true) "Ho gaya" else "Accessibility ON karein"
                }

                "set_alarm" -> {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM)
                        .putExtra(AlarmClock.EXTRA_HOUR, a.getInt("hour"))
                        .putExtra(AlarmClock.EXTRA_MINUTES, a.getInt("minute"))
                        .putExtra(AlarmClock.EXTRA_MESSAGE, a.optString("label", "SARA"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ctx.startActivity(intent)
                    "Alarm screen khul gaya"
                }

                "flashlight" -> {
                    val on = a.getBoolean("on")
                    val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                    cm.setTorchMode(cm.cameraIdList[0], on)
                    if (on) "Torch on" else "Torch off"
                }

                "tap_text" -> if (a11y?.clickByText(a.getString("text")) == true)
                    "Tap ho gaya" else "Ye text screen par nahi mila"

                "type_text" -> if (a11y?.typeText(a.getString("text")) == true)
                    "Likh diya" else "Koi input field focus mein nahi hai"

                "scroll" -> if (a11y?.scroll(a.getString("direction") == "down") == true)
                    "Scroll ho gaya" else "Scroll nahi ho paya"

                else -> "Ye tool abhi supported nahi hai"
            }
        } catch (e: Exception) {
            "Error: ${e.message}"
        }
    }
}
