# SARA AI (updated starter build)

## Included in this update
- Local conversation history persists between app launches. The memory file is capped at approximately 30 MiB and keeps the newest messages when full.
- Home screen shortcuts open the Android Clock/Alarm screen, Calendar event insertion screen, and Bluetooth settings. Android/device behavior may vary by manufacturer.
- Existing Gemini chat, speech recognition, and text-to-speech features are retained.

## Important limitations
- The 30 MiB store is local chat-history storage, not a guaranteed human-like long-term memory or a cloud backup.
- Alarm and Calendar shortcuts open Android system screens; they do not yet parse natural-language requests or silently create events.
- Bluetooth shortcut opens system settings; Android does not allow ordinary apps to freely connect/disconnect devices without user/system authorization.
- The current animated orb is not a 3D human avatar and does not provide facial expressions or lip-sync.

## Build
Open this folder in Android Studio with Android SDK installed, sync Gradle, add your Gemini API key in Settings, then build the debug APK.

The source project does not include a Gradle wrapper; Android Studio can import the Gradle project.
