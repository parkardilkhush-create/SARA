package com.sara.assistant

data class VoiceProfile(val pitch: Float, val rate: Float)

object VoicePresets {
    private val all = linkedMapOf(
        "ladki" to VoiceProfile(1.5f, 1.0f),
        "ladka" to VoiceProfile(0.85f, 1.0f),
        "danger" to VoiceProfile(0.55f, 0.9f),
        "normal" to VoiceProfile(1.0f, 1.0f),
        "robot" to VoiceProfile(0.9f, 1.15f),
        "dheema" to VoiceProfile(1.1f, 0.75f),
        "tez" to VoiceProfile(1.2f, 1.35f),
        "bachcha" to VoiceProfile(1.9f, 1.15f),
        "narrator" to VoiceProfile(0.7f, 0.85f)
    )

    fun get(id: String): VoiceProfile = all[id] ?: all.getValue("normal")
}
