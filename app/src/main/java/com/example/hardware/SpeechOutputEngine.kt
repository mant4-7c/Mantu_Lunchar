package com.example.hardware

import android.content.Context
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Real Android TextToSpeech engine for natural spoken AI replies, caller name announcements,
 * and audio news briefings across English, Hinglish, Kannada, Hindi, Tamil, and Telugu.
 */
class SpeechOutputEngine(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    override fun onInit(status: Int) {
        ready = (status == TextToSpeech.SUCCESS)
        if (ready) {
            tts?.language = Locale("en", "IN")
        }
    }

    fun speak(text: String, languageMode: String = "HINGLISH") {
        if (!ready || text.isBlank()) return
        val locale = when (languageMode) {
            "KANNADA" -> Locale("kn", "IN")
            "HINDI" -> Locale("hi", "IN")
            "TAMIL" -> Locale("ta", "IN")
            "TELUGU" -> Locale("te", "IN")
            "HINGLISH" -> Locale("en", "IN")
            else -> Locale.US
        }
        runCatching { tts?.language = locale }
        _speaking.value = true
        val cleaned = text.replace("*", "").replace("#", "").take(600)
        tts?.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, "mantu_tts_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
        _speaking.value = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        _speaking.value = false
    }
}
