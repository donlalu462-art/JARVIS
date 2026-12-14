package com.jarvis.assistant.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.jarvis.assistant.model.JarvisLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class SpeechAndTtsManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var onTtsDoneCallback: (() -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isTtsMuted = MutableStateFlow(false)
    val isTtsMuted: StateFlow<Boolean> = _isTtsMuted.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                configureTtsLocale(JarvisLanguage.HINGLISH)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            val cb = onTtsDoneCallback
                            onTtsDoneCallback = null
                            cb?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in API 21")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        mainHandler.post {
                            val cb = onTtsDoneCallback
                            onTtsDoneCallback = null
                            cb?.invoke()
                        }
                    }
                })
            }
        }
    }

    fun configureTtsLocale(language: JarvisLanguage) {
        val engine = tts ?: return
        if (!ttsReady) return

        val desired = when (language) {
            JarvisLanguage.HINDI -> Locale("hi", "IN")
            JarvisLanguage.HINGLISH -> Locale("hi", "IN")
            JarvisLanguage.ENGLISH -> Locale("en", "IN")
        }
        val result = engine.setLanguage(desired)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("en", "IN"))
        }
        engine.setSpeechRate(1.0f)
    }

    fun speak(text: String, language: JarvisLanguage, onDone: (() -> Unit)? = null) {
        if (_isTtsMuted.value || !ttsReady || text.isBlank()) {
            onDone?.invoke()
            return
        }
        configureTtsLocale(language)
        onTtsDoneCallback = onDone
        val cleanText = text.replace(Regex("[*_`#]"), "").trim()
        tts?.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "jarvis_${System.currentTimeMillis()}")
    }

    fun toggleMute(): Boolean {
        val next = !_isTtsMuted.value
        _isTtsMuted.value = next
        if (next) {
            stopSpeaking()
        }
        return next
    }

    fun stopSpeaking() {
        onTtsDoneCallback = null
        _isSpeaking.value = false
        tts?.stop()
    }

    fun startListening(
        language: JarvisLanguage,
        onResult: (String) -> Unit,
        onError: (message: String, canAutoRetry: Boolean) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError(
                "Is phone par Google Speech Recognition service available nahi hai. Kripya neeche type karein.",
                false
            )
            return
        }

        stopSpeaking()
        stopListening()
        _partialTranscript.value = ""

        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _partialTranscript.value = ""
                val canRetry = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Aawaz clear nahi aayi, dubara bolein."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Koi aawaz nahi sunai di."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission denied hai."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Online speech recognition ke liye internet check karein."
                    else -> "Voice input error ($error). Dubara koshish karein."
                }
                onError(msg, canRetry)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _partialTranscript.value = ""
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty()
                if (best.isNotEmpty()) {
                    onResult(best)
                } else {
                    onError("Aawaz samajh nahi aayi.", true)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                _partialTranscript.value = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        _isListening.value = true
        recognizer.startListening(intent)
    }

    fun stopListening() {
        _isListening.value = false
        _partialTranscript.value = ""
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    fun release() {
        stopListening()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }
}
