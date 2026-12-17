# SARA - Personal AI Assistant (Android)

## Build kaise karein
1. Android Studio (Hedgehog ya naya) kholo -> Open -> SARA folder select karo.
2. Gradle sync hone do (File -> Sync Project with Gradle Files).
3. Build -> Build Bundle(s)/APK(s) -> Build APK(s). APK milega app/build/outputs/apk/debug/ mein.
4. Phone mein APK install karo (Unknown apps allow karni padegi).

## Phone par setup
1. App kholo, mic permission allow karo.
2. Settings (gear icon) mein Gemini API key daalo (Google AI Studio se milti hai) aur SAVE dabao.
3. Settings -> Accessibility -> Installed apps -> SARA -> ON karo.
4. Xiaomi/MIUI par: Apps -> Manage apps -> SARA -> Autostart ON, aur "Display pop-up windows while running in background" ON.

## Kya kya kar sakti hai
- Voice se baat (Speak to SARA)
- Apps kholna (WhatsApp, YouTube, Chrome, Instagram, Maps, Gmail, Spotify)
- YouTube search
- WhatsApp message (number ke saath, confirmation ke baad)
- Call lagana (confirmation ke baad)
- Volume set karna
- Settings pages kholna
- Home / Back / Recents / Notifications
- Alarm set karne ka screen
- Torch on/off
- Screen par button tap, text likhna, scroll (Accessibility ON hona zaroori)

## Limitations
- Brightness aur WiFi/Bluetooth direct toggle is version mein nahi hai.
- WhatsApp ke liye contact name nahi, number chahiye.
- Banking apps accessibility block karti hain.
- API key abhi phone ke SharedPreferences mein plain save hoti hai. Production ke liye EncryptedSharedPreferences use karein.
