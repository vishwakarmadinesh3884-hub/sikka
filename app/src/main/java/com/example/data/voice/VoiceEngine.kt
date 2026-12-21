package com.example.data.voice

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
import android.util.Log
import com.example.model.VoiceLanguage
import com.example.model.VoiceProfile
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "JarvisVoiceEngine"

data class SpeechErrorEvent(
    val message: String,
    val isSilenceOrTimeout: Boolean,
    val shouldTriggerDialogFallback: Boolean = false,
    val isPermissionError: Boolean = false
)

class VoiceEngine(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var retriedWithDefaultLocale = false
    private var activePitch = 1.0f
    private var activeSpeechRate = 1.04f
    private var pendingSpeech: Pair<String, VoiceLanguage>? = null
    private var lastUtteranceId: String? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _spokenResults = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val spokenResults: SharedFlow<String> = _spokenResults.asSharedFlow()

    private val _speechErrors = MutableSharedFlow<SpeechErrorEvent>(extraBufferCapacity = 8)
    val speechErrors: SharedFlow<SpeechErrorEvent> = _speechErrors.asSharedFlow()

    private val _speechCompleted = MutableSharedFlow<Unit>(extraBufferCapacity = 8)
    val speechCompleted: SharedFlow<Unit> = _speechCompleted.asSharedFlow()

    init {
        initTextToSpeech()
    }

    fun updateVoiceTuning(profile: VoiceProfile, customPitch: Float, customSpeed: Float) {
        if (profile == VoiceProfile.CUSTOM) {
            activePitch = customPitch.coerceIn(0.5f, 2.0f)
            activeSpeechRate = customSpeed.coerceIn(0.5f, 2.0f)
        } else {
            activePitch = profile.pitch
            activeSpeechRate = profile.speechRate
        }
        if (ttsReady) {
            textToSpeech?.setPitch(activePitch)
            textToSpeech?.setSpeechRate(activeSpeechRate)
        }
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                textToSpeech?.setPitch(activePitch)
                textToSpeech?.setSpeechRate(activeSpeechRate)
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == null || utteranceId == lastUtteranceId) {
                            _isSpeaking.value = false
                            _speechCompleted.tryEmit(Unit)
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        _speechCompleted.tryEmit(Unit)
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        _speechCompleted.tryEmit(Unit)
                    }
                })
                pendingSpeech?.let { (queuedText, queuedLang) ->
                    pendingSpeech = null
                    mainHandler.post { speak(queuedText, queuedLang) }
                }
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            }
        }
    }

    fun startListening(language: VoiceLanguage, allowDialogFallback: Boolean = false) {
        retriedWithDefaultLocale = false
        startListeningInternal(
            languageTag = language.localeTag,
            originalLanguage = language,
            allowDialogFallback = allowDialogFallback
        )
    }

    private fun startListeningInternal(
        languageTag: String,
        originalLanguage: VoiceLanguage,
        allowDialogFallback: Boolean
    ) {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _speechErrors.tryEmit(
                    SpeechErrorEvent(
                        message = "Inline speech service unavailable on this device.",
                        isSilenceOrTimeout = false,
                        shouldTriggerDialogFallback = allowDialogFallback
                    )
                )
                return@post
            }

            stopSpeaking(notifyCompletion = false)
            destroyRecognizer()

            val recognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (e: Exception) {
                Log.e(TAG, "createSpeechRecognizer failed", e)
                _speechErrors.tryEmit(
                    SpeechErrorEvent(
                        message = e.localizedMessage ?: "Speech recognizer unavailable.",
                        isSilenceOrTimeout = false,
                        shouldTriggerDialogFallback = allowDialogFallback
                    )
                )
                return@post
            }

            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                    _partialTranscript.value = ""
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    _rmsLevel.value = normalized
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    _rmsLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    _partialTranscript.value = ""
                    destroyRecognizer()

                    // Error 12 (ERROR_LANGUAGE_NOT_SUPPORTED) or 13 (ERROR_LANGUAGE_UNAVAILABLE)
                    if ((error == 12 || error == 13) && !retriedWithDefaultLocale) {
                        retriedWithDefaultLocale = true
                        val fallbackTag = Locale.getDefault().toLanguageTag()
                        Log.w(TAG, "Language $languageTag unsupported ($error), retrying with $fallbackTag")
                        startListeningInternal(fallbackTag, originalLanguage, allowDialogFallback = false)
                        return
                    }

                    val event = when (error) {
                        SpeechRecognizer.ERROR_AUDIO ->
                            SpeechErrorEvent("Microphone audio capture error.", false)
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            SpeechErrorEvent(
                                message = "Microphone permission required.",
                                isSilenceOrTimeout = false,
                                shouldTriggerDialogFallback = false,
                                isPermissionError = true
                            )
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            SpeechErrorEvent("Network error during speech recognition.", false)
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            SpeechErrorEvent("Could not catch that clearly. Please speak again.", true)
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                            SpeechErrorEvent("Voice engine busy. Try again in a moment.", false)
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            SpeechErrorEvent("No speech detected.", true)
                        SpeechRecognizer.ERROR_CLIENT, 11 ->
                            SpeechErrorEvent(
                                message = if (allowDialogFallback) {
                                    "Switching to system voice input…"
                                } else {
                                    "Inline voice recognizer unavailable; tap Mic or type command below."
                                },
                                isSilenceOrTimeout = false,
                                shouldTriggerDialogFallback = allowDialogFallback
                            )
                        12, 13 ->
                            SpeechErrorEvent(
                                message = "Voice language pack unavailable on device; try English or type below.",
                                isSilenceOrTimeout = false,
                                shouldTriggerDialogFallback = allowDialogFallback
                            )
                        else -> SpeechErrorEvent("Voice recognition error ($error).", false)
                    }
                    _speechErrors.tryEmit(event)
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    _rmsLevel.value = 0f
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val best = matches?.firstOrNull()?.trim().orEmpty()
                    _partialTranscript.value = ""
                    destroyRecognizer()
                    if (best.isNotEmpty()) {
                        _spokenResults.tryEmit(best)
                    } else {
                        _speechErrors.tryEmit(
                            SpeechErrorEvent("Could not hear anything. Try again.", true)
                        )
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _partialTranscript.value = partial
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
            }

            try {
                recognizer.startListening(intent)
                _isListening.value = true
            } catch (e: Exception) {
                Log.e(TAG, "startListening threw exception", e)
                _isListening.value = false
                destroyRecognizer()
                _speechErrors.tryEmit(
                    SpeechErrorEvent(
                        message = e.localizedMessage ?: "Failed to start microphone.",
                        isSilenceOrTimeout = false,
                        shouldTriggerDialogFallback = allowDialogFallback
                    )
                )
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
            }
            _isListening.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun speak(rawText: String, preferredLanguage: VoiceLanguage) {
        val cleaned = sanitizeForSpeech(rawText)
        if (cleaned.isBlank()) {
            _speechCompleted.tryEmit(Unit)
            return
        }
        if (!ttsReady) {
            pendingSpeech = cleaned to preferredLanguage
            return
        }

        val containsDevanagari = cleaned.any { it in '\u0900'..'\u097F' }
        val targetLocale = when {
            containsDevanagari || preferredLanguage == VoiceLanguage.HINDI -> Locale("hi", "IN")
            else -> Locale("en", "IN")
        }

        val tts = textToSpeech ?: run {
            _speechCompleted.tryEmit(Unit)
            return
        }

        val chosen = when {
            tts.isLanguageAvailable(targetLocale) >= TextToSpeech.LANG_AVAILABLE -> targetLocale
            tts.isLanguageAvailable(Locale("en", "IN")) >= TextToSpeech.LANG_AVAILABLE -> Locale("en", "IN")
            tts.isLanguageAvailable(Locale.US) >= TextToSpeech.LANG_AVAILABLE -> Locale.US
            else -> tts.defaultVoice?.locale ?: Locale.getDefault()
        }
        tts.language = chosen
        tts.setPitch(activePitch)
        tts.setSpeechRate(activeSpeechRate)

        val chunks = splitForTts(cleaned, maxChunkChars = 2800)
        if (chunks.isEmpty()) {
            _speechCompleted.tryEmit(Unit)
            return
        }

        var hadError = false
        chunks.forEachIndexed { index, chunk ->
            val utteranceId = UUID.randomUUID().toString()
            if (index == chunks.lastIndex) {
                lastUtteranceId = utteranceId
            }
            val queueMode = if (index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val result = tts.speak(chunk, queueMode, null, utteranceId)
            if (result == TextToSpeech.ERROR) {
                hadError = true
            }
        }

        if (hadError) {
            _isSpeaking.value = false
            _speechCompleted.tryEmit(Unit)
        }
    }

    fun stopSpeaking(notifyCompletion: Boolean = false) {
        pendingSpeech = null
        lastUtteranceId = null
        try {
            textToSpeech?.stop()
        } catch (_: Exception) {
        }
        _isSpeaking.value = false
        if (notifyCompletion) {
            _speechCompleted.tryEmit(Unit)
        }
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        mainHandler.post {
            destroyRecognizer()
        }
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }

    private fun sanitizeForSpeech(text: String): String {
        return text
            .replace(Regex("```[\\s\\S]*?```"), "code snippet")
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun splitForTts(text: String, maxChunkChars: Int): List<String> {
        if (text.length <= maxChunkChars) return listOf(text)
        val chunks = mutableListOf<String>()
        var remaining = text
        while (remaining.length > maxChunkChars) {
            val window = remaining.substring(0, maxChunkChars)
            val splitAt = window.lastIndexOfAny(charArrayOf('.', '।', '!', '?', '\n'))
                .takeIf { it > maxChunkChars / 3 }
                ?: window.lastIndexOf(' ').takeIf { it > maxChunkChars / 3 }
                ?: maxChunkChars
            chunks.add(remaining.substring(0, splitAt).trim())
            remaining = remaining.substring(splitAt).trim()
        }
        if (remaining.isNotBlank()) {
            chunks.add(remaining)
        }
        return chunks
    }
}
