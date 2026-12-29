package com.example.hardware

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.core.logging.LauncherErrorLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class VoiceUiState(
    val listening: Boolean = false,
    val lastTranscript: String = "",
    val statusMessage: String = "Tap mic to speak a command",
    val available: Boolean = true
)

/**
 * Real on-device Android SpeechRecognizer engine for hands-free launcher voice commands.
 */
class VoiceControlEngine(
    private val context: Context,
    private val onCommandRecognized: (transcript: String, latencyMs: Long) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    private var listenStartedMs: Long = 0L

    private val _state = MutableStateFlow(
        VoiceUiState(available = SpeechRecognizer.isRecognitionAvailable(context))
    )
    val state: StateFlow<VoiceUiState> = _state.asStateFlow()

    fun startListening(languageCode: String = "en") {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            _state.value = _state.value.copy(
                available = false,
                listening = false,
                statusMessage = "Speech recognition service unavailable on this device"
            )
            LauncherErrorLogger.record("WARN", "VoiceControl", "SpeechRecognizer unavailable")
            return
        }
        stopListening()
        listenStartedMs = System.currentTimeMillis()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(
                    listening = true,
                    statusMessage = "Listening... Say \"Open...\", \"Dark mode\", \"Dashboard\", or \"Backup\""
                )
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(listening = false, statusMessage = "Processing voice command...")
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required"
                    SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out"
                    else -> "Voice recognition error ($error)"
                }
                _state.value = _state.value.copy(listening = false, statusMessage = msg)
                LauncherErrorLogger.record("WARN", "VoiceControl", msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                val latency = (System.currentTimeMillis() - listenStartedMs).coerceAtLeast(1L)
                _state.value = _state.value.copy(
                    listening = false,
                    lastTranscript = transcript,
                    statusMessage = if (transcript.isNotBlank()) "Executed: \"$transcript\"" else "No command heard"
                )
                if (transcript.isNotBlank()) {
                    onCommandRecognized(transcript, latency)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    _state.value = _state.value.copy(lastTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val localeTag = when (languageCode.uppercase()) {
            "HINGLISH" -> "en-IN"
            "KANNADA", "KN" -> "kn-IN"
            "HINDI", "HI" -> "hi-IN"
            "TAMIL", "TA" -> "ta-IN"
            "TELUGU", "TE" -> "te-IN"
            "ES" -> "es-ES"
            "FR" -> "fr-FR"
            "DE" -> "de-DE"
            "JA" -> "ja-JP"
            else -> "en-IN"
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        try {
            sr.startListening(intent)
        } catch (e: Exception) {
            _state.value = _state.value.copy(listening = false, statusMessage = "Unable to start microphone")
            LauncherErrorLogger.record("ERROR", "VoiceControl", "startListening failed", e.message ?: "")
        }
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
        _state.value = _state.value.copy(listening = false)
    }
}
